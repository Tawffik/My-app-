package com.cyberos.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Local video / course library.
 *
 * Files are picked with the system document picker (SAF) and referenced by
 * their content:// URI with a persisted read permission — nothing is copied,
 * uploaded, or sent to any cloud (paid or otherwise). Only metadata and
 * playback progress live in app-private storage, so a 2 GB course video costs
 * the app a few hundred bytes and keeps working fully offline.
 */
enum class LocalMediaKind { VIDEO, AUDIO, DOCUMENT }

data class LocalMediaItem(
    val id: Long,
    val uri: String,
    val displayName: String,
    val title: String,
    val kind: LocalMediaKind,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long = 0L,
    val courseName: String = "",
    val addedAt: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val positionMs: Long = 0L,
    val completed: Boolean = false
)

sealed class ImportValidation {
    data class Ok(val kind: LocalMediaKind, val title: String) : ImportValidation()
    data class Rejected(val reason: String) : ImportValidation()
}

object LocalLibraryLogic {
    const val MAX_VIDEO_BYTES = 16L * 1024 * 1024 * 1024
    const val MAX_AUDIO_BYTES = 2L * 1024 * 1024 * 1024
    const val MAX_DOCUMENT_BYTES = 200L * 1024 * 1024
    const val MAX_ITEMS = 2000

    private val VIDEO_EXT = setOf("mp4", "mkv", "webm", "mov", "m4v", "3gp", "avi")
    private val AUDIO_EXT = setOf("mp3", "m4a", "aac", "ogg", "wav", "flac", "opus")
    private val DOC_EXT = setOf("pdf", "md", "markdown", "txt", "epub")

    fun extensionOf(displayName: String): String =
        displayName.substringAfterLast('.', "").lowercase().trim()

    fun kindForExtension(ext: String): LocalMediaKind? = when (ext) {
        in VIDEO_EXT -> LocalMediaKind.VIDEO
        in AUDIO_EXT -> LocalMediaKind.AUDIO
        in DOC_EXT -> LocalMediaKind.DOCUMENT
        else -> null
    }

    fun titleFromDisplayName(displayName: String): String {
        val base = displayName.substringBeforeLast('.', displayName)
        return base.replace('_', ' ').replace('-', ' ')
            .replace(Regex("\\s+"), " ").trim()
            .ifBlank { displayName }
            .take(160)
    }

    fun sanitizeCourseName(raw: String): String =
        raw.replace(Regex("[\\p{Cntrl}/\\\\]"), " ")
            .replace(Regex("\\s+"), " ").trim().take(80)

    /**
     * Validate one picked file before it enters the library.
     * [sizeBytes] <= 0 means "provider did not report a size" and is allowed;
     * a known size over the per-kind cap is rejected. Only content:// URIs
     * from the picker are accepted (no raw file paths, no http URLs), the
     * display name must be a plain file name (no path traversal), and the
     * extension allowlist must agree with the reported MIME type so a renamed
     * executable cannot sneak in as a "video".
     */
    fun validate(uri: String, displayName: String, mimeType: String, sizeBytes: Long): ImportValidation {
        if (!uri.startsWith("content://")) {
            return ImportValidation.Rejected("Only files picked from this device are accepted")
        }
        val name = displayName.trim()
        if (name.isBlank() || name.contains('/') || name.contains('\\') ||
            name == "." || name == ".." || name.any { it.isISOControl() }
        ) {
            return ImportValidation.Rejected("Invalid file name: $displayName")
        }
        val kind = kindForExtension(extensionOf(name))
            ?: return ImportValidation.Rejected("Unsupported type: ${extensionOf(name).ifBlank { name }}")
        val mime = mimeType.lowercase().substringBefore(';').trim()
        val mimeOk = when (kind) {
            LocalMediaKind.VIDEO -> mime.startsWith("video/") || mime == "application/octet-stream" || mime.isBlank()
            LocalMediaKind.AUDIO -> mime.startsWith("audio/") || mime == "application/octet-stream" || mime.isBlank()
            LocalMediaKind.DOCUMENT -> mime == "application/pdf" || mime.startsWith("text/") ||
                mime == "application/epub+zip" || mime == "application/octet-stream" || mime.isBlank()
        }
        if (!mimeOk) return ImportValidation.Rejected("Type mismatch: $name is $mimeType")
        val cap = when (kind) {
            LocalMediaKind.VIDEO -> MAX_VIDEO_BYTES
            LocalMediaKind.AUDIO -> MAX_AUDIO_BYTES
            LocalMediaKind.DOCUMENT -> MAX_DOCUMENT_BYTES
        }
        if (sizeBytes > cap) {
            return ImportValidation.Rejected("Too large: ${formatSize(sizeBytes)} (limit ${formatSize(cap)})")
        }
        return ImportValidation.Ok(kind, titleFromDisplayName(name))
    }

    fun formatSize(bytes: Long): String = when {
        bytes <= 0L -> "unknown size"
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
        bytes < 1024L * 1024 * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024))
        else -> "%.2f GB".format(bytes / (1024.0 * 1024 * 1024))
    }

    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return ""
        val totalSec = ms / 1000
        val h = totalSec / 3600; val m = (totalSec % 3600) / 60; val s = totalSec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    fun progressPercent(item: LocalMediaItem): Int = when {
        item.completed -> 100
        item.durationMs <= 0L || item.positionMs <= 0L -> 0
        else -> ((item.positionMs * 100) / item.durationMs).toInt().coerceIn(0, 100)
    }

    fun isFinished(positionMs: Long, durationMs: Long): Boolean =
        durationMs > 0 && (positionMs >= durationMs - 10_000L || positionMs * 100 >= durationMs * 95)

    /** Where playback should start: 0 when finished/just started, else 2s before the saved spot. */
    fun resumePositionMs(item: LocalMediaItem): Long = when {
        item.completed || item.positionMs < 5_000L -> 0L
        item.durationMs > 0 && isFinished(item.positionMs, item.durationMs) -> 0L
        else -> (item.positionMs - 2_000L).coerceAtLeast(0L)
    }

    fun withProgress(item: LocalMediaItem, positionMs: Long, durationMs: Long, now: Long): LocalMediaItem {
        val dur = if (durationMs > 0) durationMs else item.durationMs
        val pos = positionMs.coerceAtLeast(0L).let { if (dur > 0) it.coerceAtMost(dur) else it }
        return item.copy(
            positionMs = pos,
            durationMs = dur,
            lastPlayedAt = now,
            completed = item.completed || isFinished(pos, dur)
        )
    }

    /** In-progress first (most recent), then untouched, completed last. */
    fun sortLibrary(items: List<LocalMediaItem>): List<LocalMediaItem> =
        items.sortedWith(
            compareBy<LocalMediaItem> { if (it.completed) 2 else if (it.positionMs > 0) 0 else 1 }
                .thenByDescending { maxOf(it.lastPlayedAt, it.addedAt) }
        )

    fun encode(items: List<LocalMediaItem>): String {
        val arr = JSONArray()
        items.forEach { it ->
            arr.put(JSONObject().apply {
                put("id", it.id); put("uri", it.uri); put("displayName", it.displayName)
                put("title", it.title); put("kind", it.kind.name); put("mimeType", it.mimeType)
                put("sizeBytes", it.sizeBytes); put("durationMs", it.durationMs)
                put("courseName", it.courseName); put("addedAt", it.addedAt)
                put("lastPlayedAt", it.lastPlayedAt); put("positionMs", it.positionMs)
                put("completed", it.completed)
            })
        }
        return JSONObject().put("version", 1).put("items", arr).toString()
    }

    /** Corrupt entries are dropped individually; a corrupt file decodes to empty. */
    fun decode(text: String): List<LocalMediaItem> = try {
        val arr = JSONObject(text).optJSONArray("items") ?: JSONArray()
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val uri = o.optString("uri")
            if (!uri.startsWith("content://")) return@mapNotNull null
            val kind = runCatching { LocalMediaKind.valueOf(o.optString("kind")) }.getOrNull()
                ?: return@mapNotNull null
            LocalMediaItem(
                id = o.optLong("id"),
                uri = uri,
                displayName = o.optString("displayName"),
                title = o.optString("title").ifBlank { titleFromDisplayName(o.optString("displayName")) },
                kind = kind,
                mimeType = o.optString("mimeType"),
                sizeBytes = o.optLong("sizeBytes"),
                durationMs = o.optLong("durationMs"),
                courseName = o.optString("courseName"),
                addedAt = o.optLong("addedAt"),
                lastPlayedAt = o.optLong("lastPlayedAt"),
                positionMs = o.optLong("positionMs").coerceAtLeast(0L),
                completed = o.optBoolean("completed", false)
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

class LocalLibraryStore(context: Context) {
    private val file = File(context.filesDir, FILE_NAME)
    private var cache: MutableList<LocalMediaItem> = load()
    @Synchronized fun reloadFromDisk() { cache = load() }

    fun all(): List<LocalMediaItem> = LocalLibraryLogic.sortLibrary(cache)
    fun get(id: Long): LocalMediaItem? = cache.firstOrNull { it.id == id }

    /**
     * Insert a validated item. Re-importing the same URI refreshes metadata
     * but keeps the saved progress/course instead of duplicating the entry.
     * Returns the stored item, or null when the library is full.
     */
    @Synchronized
    fun addOrUpdate(item: LocalMediaItem): LocalMediaItem? {
        val idx = cache.indexOfFirst { it.uri == item.uri }
        val stored = if (idx >= 0) {
            val old = cache[idx]
            old.copy(
                displayName = item.displayName,
                title = item.title,
                kind = item.kind,
                mimeType = item.mimeType,
                sizeBytes = if (item.sizeBytes > 0) item.sizeBytes else old.sizeBytes,
                durationMs = if (item.durationMs > 0) item.durationMs else old.durationMs,
                courseName = item.courseName.ifBlank { old.courseName }
            ).also { cache[idx] = it }
        } else {
            if (cache.size >= LocalLibraryLogic.MAX_ITEMS) return null
            val nextId = (cache.maxOfOrNull { it.id } ?: 0L) + 1L
            item.copy(id = nextId).also { cache.add(it) }
        }
        persist()
        return stored
    }

    @Synchronized
    fun updateProgress(id: Long, positionMs: Long, durationMs: Long) {
        val idx = cache.indexOfFirst { it.id == id }
        if (idx < 0) return
        cache[idx] = LocalLibraryLogic.withProgress(
            cache[idx], positionMs, durationMs, System.currentTimeMillis()
        )
        persist()
    }

    @Synchronized
    fun setCompleted(id: Long, completed: Boolean) {
        val idx = cache.indexOfFirst { it.id == id }
        if (idx < 0) return
        cache[idx] = cache[idx].copy(
            completed = completed,
            positionMs = if (completed) cache[idx].positionMs else 0L
        )
        persist()
    }

    /** Removes the library entry only — the user's file itself is never touched. */
    @Synchronized
    fun remove(id: Long) {
        if (cache.removeAll { it.id == id }) persist()
    }

    private fun persist() {
        try {
            val tmp = File(file.parentFile, "$FILE_NAME.tmp")
            tmp.writeText(LocalLibraryLogic.encode(cache))
            if (!tmp.renameTo(file)) file.writeText(LocalLibraryLogic.encode(cache))
        } catch (_: Exception) {
        }
    }

    private fun load(): MutableList<LocalMediaItem> {
        if (!file.exists()) return mutableListOf()
        return try {
            LocalLibraryLogic.decode(file.readText()).toMutableList()
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    companion object { const val FILE_NAME = "local_library.json" }
}

/** Reads picker metadata (name/size/type/duration) for one picked document. */
object LocalMediaImporter {

    data class PickedMeta(
        val displayName: String,
        val mimeType: String,
        val sizeBytes: Long,
        val durationMs: Long
    )

    fun readMeta(context: Context, uri: Uri): PickedMeta {
        var name = ""
        var size = -1L
        try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: ""
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                }
            }
        } catch (_: Exception) {
        }
        if (name.isBlank()) name = uri.lastPathSegment?.substringAfterLast('/') ?: "untitled"
        val mime = try {
            context.contentResolver.getType(uri) ?: ""
        } catch (_: Exception) {
            ""
        }
        return PickedMeta(name, mime, size, readDurationMs(context, uri))
    }

    private fun readDurationMs(context: Context, uri: Uri): Long {
        val retriever = android.media.MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(
                android.media.MediaMetadataRetriever.METADATA_KEY_DURATION
            )?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            try { retriever.release() } catch (_: Exception) {
            }
        }
    }
}
