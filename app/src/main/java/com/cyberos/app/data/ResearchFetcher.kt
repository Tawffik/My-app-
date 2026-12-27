package com.cyberos.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Incremental research sync.
 *
 * Each source is fetched with its cached validators (ETag / Last-Modified).
 * A 304, or a 200 whose SHA-256 matches the last processed body, skips
 * parsing and merging entirely. A changed body is parsed and only genuinely
 * new items (by the existing deduper) are added. Any failure — offline,
 * HTTP error, oversized or empty body — leaves the cached items untouched
 * and is recorded per source in [SourceSyncStore] instead of being
 * swallowed, so the UI can show what actually happened.
 */
class ResearchFetcher(
    private val sourceStore: ResearchSourceStore,
    private val itemStore: ResearchItemStore,
    private val syncStore: SourceSyncStore? = null
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    /** Back-compat: number of new items added. */
    suspend fun refreshAll(): Int = refreshAllReport().added

    suspend fun refreshAllReport(): SyncReport = withContext(Dispatchers.IO) {
        val sources = sourceStore.enabled()
        var added = 0
        var changed = 0
        var unchanged = 0
        var failed = 0
        for (source in sources) {
            when (val outcome = refreshSource(source)) {
                is Outcome.Changed -> { changed++; added += outcome.added }
                Outcome.Unchanged -> unchanged++
                Outcome.Failed -> failed++
            }
        }
        SyncReport(
            added = added,
            changedSources = changed,
            unchangedSources = unchanged,
            failedSources = failed,
            totalSources = sources.size
        )
    }

    private sealed class Outcome {
        data class Changed(val added: Int) : Outcome()
        object Unchanged : Outcome()
        object Failed : Outcome()
    }

    private fun refreshSource(source: ResearchSource): Outcome {
        // Pentest fix: source URLs can arrive via backup import; https-only
        // or the fetcher is a request-forgery primitive. Redirects are not
        // followed (followRedirects=false); a 3xx keeps cache as failure.
        if (!UrlPolicy.isHttpsUrl(source.url.trim())) {
            syncStore?.put(SourceSyncLogic.afterFailure(syncStore?.get(source.id), source.id, source.url, "Non-https source refused", System.currentTimeMillis()))
            return Outcome.Failed
        }
        val now = System.currentTimeMillis()
        val state = syncStore?.get(source.id)
        return try {
            val builder = Request.Builder()
                .url(source.url.trim())
                .header("User-Agent", "CyberOS-Research/1.0")
            SourceSyncLogic.conditionalHeaders(state, source.url)
                .forEach { (k, v) -> builder.header(k, v) }

            http.newCall(builder.build()).execute().use { resp ->
                val etag = resp.header("ETag") ?: ""
                val lastModified = resp.header("Last-Modified") ?: ""
                // Do not read a body we already know is unchanged/absent.
                val bodyBytes: ByteArray? = if (resp.code == 304) null else resp.body?.let { BoundedRead.bytes(it.byteStream(), (SourceSyncLogic.MAX_BODY_BYTES + 1).toInt()) }

                when (SourceSyncLogic.decide(state, resp.code, bodyBytes)) {
                    SourceSyncLogic.Decision.NOT_MODIFIED,
                    SourceSyncLogic.Decision.UNCHANGED_CHECKSUM -> {
                        syncStore?.put(
                            SourceSyncLogic.afterUnchanged(
                                state, source.id, source.url, etag, lastModified, now
                            )
                        )
                        Outcome.Unchanged
                    }
                    SourceSyncLogic.Decision.ERROR_KEEP_CACHE,
                    SourceSyncLogic.Decision.EMPTY_KEEP_CACHE -> {
                        val why = when {
                            resp.code !in 200..299 && resp.code != 304 -> "HTTP ${resp.code}"
                            (bodyBytes?.size ?: 0) > SourceSyncLogic.MAX_BODY_BYTES -> "Body too large"
                            else -> "Empty response"
                        }
                        syncStore?.put(
                            SourceSyncLogic.afterFailure(state, source.id, source.url, why, now)
                        )
                        Outcome.Failed
                    }
                    SourceSyncLogic.Decision.CHANGED -> {
                        val body = String(bodyBytes!!, Charsets.UTF_8)
                        val added = mergeParsed(source, body, now)
                        if (added < 0) {
                            // Non-empty body that parses to nothing: keep the old
                            // checksum so the next sync retries instead of
                            // caching a broken feed as "seen".
                            syncStore?.put(
                                SourceSyncLogic.afterFailure(
                                    state, source.id, source.url, "No items parsed", now
                                )
                            )
                            Outcome.Failed
                        } else {
                            syncStore?.put(
                                SourceSyncLogic.afterChanged(
                                    state, source.id, source.url, etag, lastModified,
                                    bodyBytes, itemStore.all().count { it.sourceId == source.id }, now
                                )
                            )
                            Outcome.Changed(added)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            syncStore?.put(
                SourceSyncLogic.afterFailure(
                    state, source.id, source.url,
                    e.message?.take(120) ?: e.javaClass.simpleName, now
                )
            )
            Outcome.Failed
        }
    }

    /** Parse + dedupe + store. Returns new-item count, or -1 when nothing parsed. */
    private fun mergeParsed(source: ResearchSource, body: String, now: Long): Int {
        val parsed: List<RssAtomParser.ParsedItem> = when (source.type.uppercase()) {
            "MARKDOWN" -> parseMarkdownWriteups(body, source.name)
            "LINKLIST" -> parseLinkList(body, source.name)
            else -> RssAtomParser.parse(body)
        }
        if (parsed.isEmpty()) return -1

        var nextId = itemStore.nextId()
        val existing = itemStore.all()
        val candidates = parsed.take(200).map { p ->
            val category = when (source.category) {
                "Bug Bounty", "Tips", "AI Security", "Web Security", "Authentication" -> source.category
                else -> ResearchCategorizer.categorize(p.title, p.summary)
            }
            val vulnType = BugBountyFilters.detectVulnType(p.title, p.summary)
            val tags = ResearchCategorizer.buildTags(p.title, p.summary)
            ResearchItem(
                id = nextId++,
                sourceId = source.id,
                title = p.title.take(RssAtomParser.MAX_TITLE),
                link = UrlPolicy.httpsOrBlank(p.link),
                author = p.author.ifBlank { source.name }.take(RssAtomParser.MAX_AUTHOR),
                summary = p.summary.take(RssAtomParser.MAX_SUMMARY),
                category = category,
                tags = tags,
                vulnerabilityType = vulnType,
                publishedAt = if (p.publishedAt > 0) p.publishedAt else now,
                retrievedAt = now
            )
        }
        val fresh = ResearchDeduplicator.dedupe(candidates, existing)
        if (fresh.isNotEmpty()) itemStore.addAll(fresh)
        return fresh.size
    }

    private fun parseMarkdownWriteups(markdown: String, sourceName: String): List<RssAtomParser.ParsedItem> {
        return DailyWriteupParser.parseReadme(markdown).map { w ->
            RssAtomParser.ParsedItem(
                title = w.title,
                link = w.link,
                author = sourceName,
                publishedAt = w.publishedAt,
                summary = if (w.dateLabel.isNotBlank()) "Writeup — ${w.dateLabel}" else "Curated writeup list"
            )
        }
    }

    private fun parseLinkList(text: String, sourceName: String): List<RssAtomParser.ParsedItem> {
        return DailyWriteupParser.parsePlainUrlList(text).map { w ->
            RssAtomParser.ParsedItem(
                title = w.title,
                link = w.link,
                author = sourceName,
                publishedAt = 0L,
                summary = "Disclosed report / writeup link"
            )
        }
    }
}
