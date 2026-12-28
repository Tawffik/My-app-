package com.cyberos.app.data

import org.json.JSONObject
import java.net.URL

/**
 * SpacesSync — reads Muse Space data exported to GitHub (data/spaces/&lt;slug&gt;.json).
 * Offline-first: caller caches last good JSON; if Muse is down, last synced
 * copy in the repo remains readable. No new dependencies (org.json built-in).
 */
object SpacesSync {
    const val RESEARCH_LAB_URL =
        "https://raw.githubusercontent.com/Tawffik/My-app-/spaces-sync-20261228/data/spaces/research-lab.json"

    data class ResearchLabSummary(
        val exportedAt: String,
        val opportunities: Int,
        val signals: Int,
        val researchItems: Int,
        val intersections: Int,
        val topOpportunityTitles: List<String>,
    )

    fun parseResearchLab(json: String): ResearchLabSummary {
        val root = JSONObject(json)
        val counts = root.getJSONObject("counts")
        val opps = root.getJSONObject("board").getJSONArray("opportunities")
        val titles = (0 until minOf(5, opps.length())).map {
            opps.getJSONObject(it).optString("title")
        }
        return ResearchLabSummary(
            exportedAt = root.optString("exported_at"),
            opportunities = counts.optInt("opportunities"),
            signals = counts.optInt("signals"),
            researchItems = counts.optInt("research_items"),
            intersections = counts.optInt("intersections"),
            topOpportunityTitles = titles,
        )
    }

    /** Blocking network read — call from IO dispatcher; cache result locally. */
    fun fetchResearchLab(url: String = RESEARCH_LAB_URL): ResearchLabSummary =
        parseResearchLab(URL(url).readText(Charsets.UTF_8))
}
