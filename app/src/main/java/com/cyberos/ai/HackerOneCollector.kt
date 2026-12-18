package com.cyberos.ai

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class HackerOneCollector {

    fun parseHacktivity(json: String): List<BugBountyReport> {
        val out = mutableListOf<BugBountyReport>()
        // Malformed JSON or a non-object root gives an empty list instead of throwing.
        val root = try { JSONObject(json) } catch (e: JSONException) { return emptyList() }
        val nodes: JSONArray = root.optJSONArray("reports")
            ?: root.optJSONArray("data") ?: JSONArray()
        val seen = HashSet<String>()
        var i = 0
        while (i < nodes.length()) {
            // A bad node (not an object) is skipped; the others are kept.
            val n = nodes.optJSONObject(i)
            if (n == null) { i++; continue }
            val id = n.optString("id", "h1-" + i)
            if (!seen.add(id)) { i++; continue }   // duplicate id: keep the first occurrence
            val reward = if (n.has("reward")) n.optInt("reward", 0) else null
            out.add(
                BugBountyReport(
                    id = id,
                    title = n.optString("title", "Untitled report"),
                    url = n.optString("url", ""),
                    source = ReportSource.HACKERONE,
                    vulnerabilityType = n.optString("weakness", "OTHER"),
                    severity = parseSeverity(n.optString("severity", "")),
                    reward = reward,
                    programName = n.optString("program", "unknown"),
                    excerpt = n.optString("excerpt", ""),
                    publishedAt = n.optString("published_at", ""),
                    techniquesUsed = splitTags(n.optString("tags", ""))
                )
            )
            i++
        }
        return out.sortedWith(compareByDescending<BugBountyReport> { it.reward ?: 0 })
    }

    /** CRITICAL > HIGH > MEDIUM > LOW > NONE, then reward descending. Does not change parseHacktivity's default sort. */
    fun bySeverityThenReward(reports: List<BugBountyReport>): List<BugBountyReport> =
        reports.sortedWith(
            compareBy<BugBountyReport> { severityRank(it.severity) }.thenByDescending { it.reward ?: 0 }
        )

    private fun severityRank(s: Severity): Int = when (s) {
        Severity.CRITICAL -> 0
        Severity.HIGH -> 1
        Severity.MEDIUM -> 2
        Severity.LOW -> 3
        Severity.NONE -> 4
    }

    fun highValue(reports: List<BugBountyReport>, threshold: Int): List<BugBountyReport> =
        reports.filter { (it.reward ?: 0) >= threshold }

    fun trending(reports: List<BugBountyReport>, take: Int): List<BugBountyReport> =
        reports.sortedWith(compareByDescending<BugBountyReport> { it.publishedAt }).take(take)

    private fun splitTags(raw: String): List<String> =
        if (raw.isBlank()) emptyList()
        else raw.split(",").map { s -> s.trim() }.filter { s -> s.isNotEmpty() }

    private fun parseSeverity(raw: String): Severity = when (raw.lowercase()) {
        "critical" -> Severity.CRITICAL
        "high" -> Severity.HIGH
        "medium" -> Severity.MEDIUM
        "low" -> Severity.LOW
        else -> Severity.NONE
    }
}
