package com.cyberos.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class ResearchFetcher(
    private val sourceStore: ResearchSourceStore,
    private val itemStore: ResearchItemStore
) {
    // Redirects are followed manually so a feed cannot bounce the fetcher
    // to http:// or an internal URL (sources are backup-importable).
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    companion object {
        const val MAX_BODY_BYTES = 5 * 1024 * 1024
        const val MAX_ITEMS = 200
        const val MAX_REDIRECTS = 5
    }

    suspend fun refreshAll(): Int = withContext(Dispatchers.IO) {
        var added = 0
        sourceStore.enabled().forEach { source -> added += refreshSource(source) }
        added
    }

    private fun refreshSource(source: ResearchSource): Int {
        // Source URLs can arrive via backup import: https-only, or the
        // fetcher becomes a request-forgery primitive against http/internal
        // addresses.
        if (!UrlPolicy.isHttpsUrl(source.url)) return 0
        return try {
            val body = fetchBounded(source.url.trim()) ?: return 0
            if (body.isBlank()) return 0

            val parsed: List<RssAtomParser.ParsedItem> = when (source.type.uppercase()) {
                "MARKDOWN" -> parseMarkdownWriteups(body, source.name)
                "LINKLIST" -> parseLinkList(body, source.name)
                else -> RssAtomParser.parse(body)
            }

            val now = System.currentTimeMillis()
            var nextId = itemStore.nextId()
            val existing = itemStore.all()
            val candidates = parsed.take(MAX_ITEMS).map { p ->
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
            fresh.size
        } catch (_: Exception) {
            0
        }
    }

    /** GET with https-only manual redirects and a hard body cap; null on any refusal. */
    private fun fetchBounded(startUrl: String): String? {
        var url = startUrl
        repeat(MAX_REDIRECTS + 1) {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "CyberOS-Research/1.0")
                .build()
            http.newCall(req).execute().use { resp ->
                if (resp.code in 300..399) {
                    val location = resp.header("Location") ?: return null
                    val next = try {
                        java.net.URI(url).resolve(location).toString()
                    } catch (_: Exception) { return null }
                    if (!UrlPolicy.isHttpsUrl(next)) return null
                    url = next
                    return@use
                }
                if (!resp.isSuccessful) return null
                val stream = resp.body?.byteStream() ?: return null
                return BoundedRead.text(stream, MAX_BODY_BYTES)
            }
        }
        return null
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
