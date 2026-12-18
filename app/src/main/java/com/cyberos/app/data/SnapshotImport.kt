package com.cyberos.app.data

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.time.Instant

/**
 * Copies a snapshot the owner picked on the phone into the app's own storage and pins its hash.
 * The file must parse as a JSON object before it replaces anything, so a wrong pick never destroys
 * a good snapshot. The pin proves the file has not changed since import; it does not prove who wrote it.
 */
object SnapshotImport {

    fun import(context: Context, uri: Uri, folder: String, fileName: String, manifestName: String): Boolean {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return false
            if (bytes.isEmpty() || bytes.size > SystemCodec.MAX_BYTES) return false
            JSONObject(String(bytes, Charsets.UTF_8))
            val dir = File(context.filesDir, folder).apply { mkdirs() }
            File(dir, fileName).writeBytes(bytes)
            File(dir, manifestName).writeText(
                JSONObject()
                    .put("sha256", SystemCodec.sha256Hex(bytes))
                    .put("imported_at", Instant.now().toString())
                    .put("source", "picked on device")
                    .toString()
            )
            true
        } catch (_: Exception) {
            false
        }
    }
}
