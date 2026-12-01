package com.cyberos.app.data

import org.json.JSONArray
import org.json.JSONObject

data class RadarQueueItem(
    val id: String, val title: String, val platform: String, val sourceUrl: String,
    val repoUrls: List<String>, val fit: String, val safeHarbour: String,
    val payout: String, val dupCheck: String, val score: Double
)

data class RadarAdvisory(
    val id: String, val entity: String, val cls: String, val score: Double,
    val payout: String, val dup: String, val url: String, val why: String
)

data class RadarSilentFix(val repo: String, val tag: String, val date: String, val hints: String, val url: String)

data class RadarWp(val slug: String, val name: String, val version: String, val installs: Int, val dup: String, val url: String)

data class RadarChange(val source: String, val added: Int, val gone: Int, val note: String)

data class RadarFeed(
    val schemaVersion: Int,
    val generatedAt: String,
    val lastRun: String,
    val sourcesTotal: Int,
    val sourcesFailed: Int,
    val failedIds: List<String>,
    val queue: List<RadarQueueItem>,
    val queueB: List<RadarAdvisory>,
    val silentFix: List<RadarSilentFix>,
    val wp: List<RadarWp>,
    val changes: List<RadarChange>,
    val bench: List<Pair<String, String>>,
    val boardUrl: String
)

/** Parses out/board.json (schema_version 1). Unknown fields are ignored; a newer schema is rejected. */
object RadarParser {
    const val SUPPORTED_SCHEMA = 1

    fun parse(text: String): RadarFeed {
        val o = JSONObject(text)
        val v = o.optInt("schema_version", 0)
        require(v in 1..SUPPORTED_SCHEMA) { "Unsupported radar schema_version $v" }
        val health = o.optJSONObject("health") ?: JSONObject()
        return RadarFeed(
            schemaVersion = v,
            generatedAt = o.optString("generated_at"),
            lastRun = o.optString("last_run"),
            sourcesTotal = health.optInt("sources"),
            sourcesFailed = health.optInt("failed"),
            failedIds = strings(health.optJSONArray("failed_ids")),
            queue = objs(o.optJSONArray("queue")).map {
                RadarQueueItem(
                    it.optString("id"), it.optString("title"), it.optString("platform"),
                    it.optString("source_url"), strings(it.optJSONArray("repo_urls")),
                    it.optString("fit"), it.optString("safe_harbour"), it.optString("payout"),
                    it.optString("dup_check"), it.optDouble("score", 0.0)
                )
            },
            queueB = objs(o.optJSONArray("queue_b")).map {
                RadarAdvisory(
                    it.optString("id"), it.optString("entity"), it.optString("cls"),
                    it.optDouble("score", 0.0), it.optString("payout"), it.optString("dup"),
                    it.optString("url"), it.optString("why")
                )
            },
            silentFix = objs(o.optJSONArray("silent_fix")).map {
                RadarSilentFix(it.optString("repo"), it.optString("tag"), it.optString("date"), it.optString("hints"), it.optString("url"))
            },
            wp = objs(o.optJSONArray("wp_candidates")).map {
                RadarWp(it.optString("slug"), it.optString("name"), it.optString("version"), it.optInt("installs"), it.optString("dup"), it.optString("url"))
            },
            changes = objs(o.optJSONArray("changes")).map {
                RadarChange(it.optString("source"), it.optInt("new"), it.optInt("gone"), it.optString("note"))
            },
            bench = objs(o.optJSONArray("bench")).map { it.optString("k") to it.optString("v") },
            boardUrl = o.optString("board_url")
        )
    }

    private fun objs(a: JSONArray?): List<JSONObject> {
        if (a == null) return emptyList()
        val out = ArrayList<JSONObject>(a.length())
        for (i in 0 until a.length()) a.optJSONObject(i)?.let { out.add(it) }
        return out
    }

    private fun strings(a: JSONArray?): List<String> {
        if (a == null) return emptyList()
        val out = ArrayList<String>(a.length())
        for (i in 0 until a.length()) out.add(a.optString(i))
        return out
    }
}
