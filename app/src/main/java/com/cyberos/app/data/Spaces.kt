package com.cyberos.app.data

import android.content.Context
import org.json.JSONObject

data class SpaceEntry(
    val name: String, val slug: String, val group: String, val status: String
)

data class SpacesSnapshot(
    val generatedAt: String, val source: String, val spaces: List<SpaceEntry>
) {
    companion object { val EMPTY = SpacesSnapshot("", "", emptyList()) }
}

/** Bundled snapshot of the owner's Muse Spaces (inventory verified
 *  2026-12-29, mirrored in the Notion project hub). Read-only reference:
 *  counters are dated in each entry's status, never live claims. */
object SpacesCodec {
    fun parse(text: String): SpacesSnapshot {
        val root = JSONObject(text)
        val arr = root.optJSONArray("spaces") ?: return SpacesSnapshot.EMPTY
        val seen = HashSet<String>()
        val out = ArrayList<SpaceEntry>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val slug = o.optString("slug").trim()
            val name = o.optString("name").trim()
            if (slug.isEmpty() || name.isEmpty() || !seen.add(slug)) continue
            out.add(SpaceEntry(name, slug,
                o.optString("group").ifBlank { "Other" }, o.optString("status")))
        }
        return SpacesSnapshot(root.optString("generatedAt"), root.optString("source"), out)
    }

    fun grouped(spaces: List<SpaceEntry>): List<Pair<String, List<SpaceEntry>>> =
        spaces.groupBy { it.group }.entries.map { it.key to it.value }
}

class SpacesRepository(private val context: Context) {
    fun load(): SpacesSnapshot = try {
        context.assets.open("spaces.json").bufferedReader().use { SpacesCodec.parse(it.readText()) }
    } catch (_: Exception) { SpacesSnapshot.EMPTY }
}
