package com.cyberos.app.data

import android.content.Context
import org.json.JSONObject

data class ResourceEntry(
    val id: String, val section: String, val title: String, val url: String,
    val note: String, val source: String, val status: String, val http: String, val checked: String
)

data class ResourceSection(val id: String, val label: String)

data class ResourcesSnapshot(val generatedAt: String, val entries: List<ResourceEntry>, val sections: List<ResourceSection> = emptyList()) {
    companion object { val EMPTY = ResourcesSnapshot("", emptyList()) }
}

/** Resources hub data. Every link was taken from the user's own data or is an official platform home,
 *  and was GET-checked by the build script (status and date stored per entry). */
object ResourcesCodec {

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
            out.add(ResourceEntry(o.optString("id"), o.optString("section").ifBlank { "other" }, title, url,
                o.optString("note"), o.optString("source"), o.optString("status"), o.optString("http"), o.optString("checked")))
        }
        val sa = root.optJSONArray("sections")
        val secs = ArrayList<ResourceSection>()
        if (sa != null) for (i in 0 until sa.length()) { val o = sa.optJSONObject(i) ?: continue; secs.add(ResourceSection(o.optString("id"), o.optString("label"))) }
        return ResourcesSnapshot(root.optString("generatedAt"), out, secs)
    }

    /** ok = GET returned 2xx (redirects followed). blocked/auth-wall = the server refused a bot, so it may need a browser. */
    fun isVerified(e: ResourceEntry) = e.status == "ok"
    fun needsBrowser(e: ResourceEntry) = e.status == "blocked" || e.status == "auth-wall"

    fun grouped(entries: List<ResourceEntry>, sections: List<ResourceSection>): List<Triple<String, String, List<ResourceEntry>>> {
        val by = entries.groupBy { it.section }
        val order = sections.map { it.id } + by.keys.filter { k -> sections.none { it.id == k } }.sorted()
        return order.mapNotNull { id ->
            by[id]?.let { Triple(id, sections.firstOrNull { it.id == id }?.label ?: id, it.sortedWith(compareBy({ !isVerified(it) }))) }
        }
    }
}

class ResourcesRepository(private val context: Context) {
    fun load(): ResourcesSnapshot = try {
        context.assets.open("resources.json").bufferedReader().use { ResourcesCodec.parse(it.readText()) }
    } catch (_: Exception) { ResourcesSnapshot.EMPTY }
}
