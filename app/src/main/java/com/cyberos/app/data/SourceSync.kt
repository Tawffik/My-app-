package com.cyberos.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Incremental source-sync cache.
 *
 * Before this, every refresh re-downloaded and re-parsed every feed, and a
 * failed fetch was indistinguishable from "no news" (errors were swallowed).
 * Now each source carries validators (ETag / Last-Modified), a SHA-256
 * checksum of the last body we actually processed, and attempt/success
 * timestamps. A 304 or an identical checksum skips parsing entirely; any
 * failure keeps the already-cached research items untouched, so the library
 * stays fully readable offline.
 */
data class SourceSyncState(
    val sourceId: Long,
    val url: String,
    val etag: String = "",
    val lastModified: String = "",
    val checksumSha256: String = "",
    val cacheVersion: Int = SourceSyncLogic.CACHE_VERSION,
    val lastAttemptAt: Long = 0L,
    val lastSuccessAt: Long = 0L,
    val lastChangedAt: Long = 0L,
    val lastItemCount: Int = 0,
    val lastError: String = "",
    val consecutiveFailures: Int = 0
)

data class SyncReport(
    val added: Int = 0,
    val changedSources: Int = 0,
    val unchangedSources: Int = 0,
    val failedSources: Int = 0,
    val totalSources: Int = 0
) {
    val anySuccess: Boolean get() = changedSources + unchangedSources > 0
    fun summary(): String =
        "$added new · $changedSources changed · $unchangedSources unchanged (cached) · " +
            "$failedSources failed of $totalSources sources"
}

object SourceSyncLogic {
    /** Bump when the meaning of a cached checksum/state changes. */
    const val CACHE_VERSION = 1

    /** Refuse absurd feed bodies instead of parsing them into memory. */
    const val MAX_BODY_BYTES = 10L * 1024 * 1024

    enum class Decision { NOT_MODIFIED, UNCHANGED_CHECKSUM, CHANGED, ERROR_KEEP_CACHE, EMPTY_KEEP_CACHE }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    fun sha256Hex(text: String): String = sha256Hex(text.toByteArray(Charsets.UTF_8))

    fun isValidSha256(value: String): Boolean =
        value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' }

    /**
     * Conditional-request headers for [sourceUrl]. Validators are only sent
     * when they were recorded for the exact same URL and cache version —
     * a source whose URL was edited must not inherit the old validators.
     */
    fun conditionalHeaders(state: SourceSyncState?, sourceUrl: String): Map<String, String> {
        if (state == null || state.url != sourceUrl) return emptyMap()
        if (state.cacheVersion != CACHE_VERSION) return emptyMap()
        val headers = mutableMapOf<String, String>()
        if (state.etag.isNotBlank()) headers["If-None-Match"] = state.etag
        if (state.lastModified.isNotBlank()) headers["If-Modified-Since"] = state.lastModified
        return headers
    }

    fun decide(state: SourceSyncState?, httpCode: Int, body: ByteArray?): Decision = when {
        httpCode == 304 -> Decision.NOT_MODIFIED
        httpCode !in 200..299 -> Decision.ERROR_KEEP_CACHE
        body == null || body.isEmpty() -> Decision.EMPTY_KEEP_CACHE
        body.size > MAX_BODY_BYTES -> Decision.ERROR_KEEP_CACHE
        state != null && state.cacheVersion == CACHE_VERSION &&
            isValidSha256(state.checksumSha256) &&
            state.checksumSha256 == sha256Hex(body) -> Decision.UNCHANGED_CHECKSUM
        else -> Decision.CHANGED
    }

    /** State after a 304 / identical-checksum response: fresh validators, same checksum. */
    fun afterUnchanged(
        state: SourceSyncState?, sourceId: Long, url: String,
        etag: String, lastModified: String, now: Long
    ): SourceSyncState = (state?.takeIf { it.url == url } ?: SourceSyncState(sourceId, url)).copy(
        sourceId = sourceId,
        url = url,
        etag = etag.ifBlank { state?.etag ?: "" },
        lastModified = lastModified.ifBlank { state?.lastModified ?: "" },
        cacheVersion = CACHE_VERSION,
        lastAttemptAt = now,
        lastSuccessAt = now,
        lastError = "",
        consecutiveFailures = 0
    )

    /** State after a changed body was parsed and merged. */
    fun afterChanged(
        state: SourceSyncState?, sourceId: Long, url: String,
        etag: String, lastModified: String, body: ByteArray, itemCount: Int, now: Long
    ): SourceSyncState = SourceSyncState(
        sourceId = sourceId,
        url = url,
        etag = etag,
        lastModified = lastModified,
        checksumSha256 = sha256Hex(body),
        cacheVersion = CACHE_VERSION,
        lastAttemptAt = now,
        lastSuccessAt = now,
        lastChangedAt = now,
        lastItemCount = itemCount,
        lastError = "",
        consecutiveFailures = 0
    ).let { fresh ->
        // Keep the previous change time if this is somehow the same body.
        if (state != null && state.checksumSha256 == fresh.checksumSha256 && state.lastChangedAt > 0) {
            fresh.copy(lastChangedAt = state.lastChangedAt)
        } else fresh
    }

    /** State after a failure: validators/checksum preserved so offline cache stays valid. */
    fun afterFailure(
        state: SourceSyncState?, sourceId: Long, url: String, error: String, now: Long
    ): SourceSyncState = (state?.takeIf { it.url == url } ?: SourceSyncState(sourceId, url)).copy(
        sourceId = sourceId,
        url = url,
        lastAttemptAt = now,
        lastError = error.take(200),
        consecutiveFailures = (state?.consecutiveFailures ?: 0) + 1
    )

    fun isStale(state: SourceSyncState?, now: Long, maxAgeMs: Long): Boolean {
        if (state == null || state.lastSuccessAt <= 0L) return true
        return now - state.lastSuccessAt > maxAgeMs
    }

    fun encode(states: List<SourceSyncState>): String {
        val arr = JSONArray()
        states.forEach { s ->
            arr.put(JSONObject().apply {
                put("sourceId", s.sourceId); put("url", s.url)
                put("etag", s.etag); put("lastModified", s.lastModified)
                put("checksumSha256", s.checksumSha256); put("cacheVersion", s.cacheVersion)
                put("lastAttemptAt", s.lastAttemptAt); put("lastSuccessAt", s.lastSuccessAt)
                put("lastChangedAt", s.lastChangedAt); put("lastItemCount", s.lastItemCount)
                put("lastError", s.lastError); put("consecutiveFailures", s.consecutiveFailures)
            })
        }
        return JSONObject().put("version", CACHE_VERSION).put("states", arr).toString()
    }

    /** Corrupt or future-version cache decodes to empty: a full re-sync, never a crash. */
    fun decode(text: String): List<SourceSyncState> = try {
        val root = JSONObject(text)
        if (root.optInt("version", CACHE_VERSION) > CACHE_VERSION) {
            emptyList()
        } else {
            val arr = root.optJSONArray("states") ?: JSONArray()
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val url = o.optString("url")
                if (url.isBlank()) return@mapNotNull null
                SourceSyncState(
                    sourceId = o.optLong("sourceId"),
                    url = url,
                    etag = o.optString("etag"),
                    lastModified = o.optString("lastModified"),
                    // A malformed checksum must never cause a false "unchanged".
                    checksumSha256 = o.optString("checksumSha256")
                        .takeIf { isValidSha256(it) } ?: "",
                    cacheVersion = o.optInt("cacheVersion", CACHE_VERSION),
                    lastAttemptAt = o.optLong("lastAttemptAt"),
                    lastSuccessAt = o.optLong("lastSuccessAt"),
                    lastChangedAt = o.optLong("lastChangedAt"),
                    lastItemCount = o.optInt("lastItemCount"),
                    lastError = o.optString("lastError"),
                    consecutiveFailures = o.optInt("consecutiveFailures")
                )
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

/** JSON file store for per-source sync state (app-private, offline). */
class SourceSyncStore(context: Context) {
    private val file = File(context.filesDir, FILE_NAME)
    private var cache: MutableMap<Long, SourceSyncState> = load()
    @Synchronized fun reloadFromDisk() { cache = load() }

    fun all(): List<SourceSyncState> = cache.values.sortedBy { it.sourceId }
    fun get(sourceId: Long): SourceSyncState? = cache[sourceId]

    @Synchronized
    fun put(state: SourceSyncState) {
        cache[state.sourceId] = state
        persist()
    }

    private fun persist() {
        try {
            val tmp = File(file.parentFile, "$FILE_NAME.tmp")
            tmp.writeText(SourceSyncLogic.encode(cache.values.toList()))
            if (!tmp.renameTo(file)) file.writeText(SourceSyncLogic.encode(cache.values.toList()))
        } catch (_: Exception) {
        }
    }

    private fun load(): MutableMap<Long, SourceSyncState> {
        if (!file.exists()) return mutableMapOf()
        return try {
            SourceSyncLogic.decode(file.readText()).associateBy { it.sourceId }.toMutableMap()
        } catch (_: Exception) {
            mutableMapOf()
        }
    }

    companion object { const val FILE_NAME = "source_sync.json" }
}
