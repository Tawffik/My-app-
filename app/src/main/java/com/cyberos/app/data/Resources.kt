package com.cyberos.app.data

import android.content.Context
import org.json.JSONObject

data class ResourceEntry(
    val id: String, val section: String, val title: String, val url: String,
    val note: String, val source: String, val status: Int, val checked: String
)

data class ResourcesSnapshot(val generatedAt: String, val entries: List<ResourceEntry>) {
    companion object { val EMPTY = ResourcesSnapshot("", emptyList()) }
}

/** Resources hub data. Every link was taken from the user's own data or is an official platform home,
 *  and was GET-checked by the build script (status and date stored per entry). */
object ResourcesCodec {
    /** Display order of sections. Unknown sections go last. */
    val SECTION_ORDER = listOf("Mine", "Labs", "Learning", "Platforms", "Programs", "Research")

    fun parse(text: String): ResourcesSnapshot {
        val root = JSONObject(text)
        val arr = root.optJSONArray("entries") ?: return ResourcesSnapshot.EMPTY
        val seen = HashSet<String>()
        val out = ArrayList<ResourceEntry>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val url = o.optString("url").trim()
            val title = o.optString("title").trim()
            if (title.isEmpty() || !BlogsLinksCodec.isSafeUrl(url) || !seen.add(url)) continue
            out.add(ResourceEntry(o.optString("id"), o.optString("section").ifBlank { "Other" }, title, url,
                o.optString("note"), o.optString("source"), o.optInt("status", 0), o.optString("checked")))
        }
        return ResourcesSnapshot(root.optString("generatedAt"), out)
    }

    /** Only entries whose last GET returned 2xx are shown as verified; others are kept but flagged. */
    fun isVerified(e: ResourceEntry) = e.status in 200..299

    fun grouped(entries: List<ResourceEntry>): List<Pair<String, List<ResourceEntry>>> {
        val by = entries.groupBy { it.section }
        val order = SECTION_ORDER + by.keys.filter { it !in SECTION_ORDER }.sorted()
        return order.mapNotNull { s -> by[s]?.let { s to it.sortedWith(compareBy({ !isVerified(it) }, { it.title.lowercase() })) } }
    }
}

class ResourcesRepository(private val context: Context) {
    fun load(): ResourcesSnapshot = try {
        context.assets.open("resources.json").bufferedReader().use { ResourcesCodec.parse(it.readText()) }
    } catch (_: Exception) { ResourcesSnapshot.EMPTY }
}
