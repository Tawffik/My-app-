package com.cyberos.app.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure JSON codec for BugBountyFinding. Extracted from BugBountyFindingStore so
 * backward/forward compatibility is unit-testable without Android:
 *  - old JSON (without Living Standard fields) loads with safe defaults
 *  - new JSON round-trips every field without loss
 * Unknown extra keys are ignored on read; missing keys fall back to defaults.
 */
object BugBountyFindingCodec {

    fun toJson(f: BugBountyFinding): JSONObject = JSONObject().apply {
        put("id", f.id); put("programId", f.programId); put("title", f.title)
        put("vulnerabilityType", f.vulnerabilityType); put("severity", f.severity)
        put("status", f.status); put("asset", f.asset); put("endpoint", f.endpoint)
        put("description", f.description); put("stepsToReproduce", f.stepsToReproduce)
        put("impact", f.impact); put("rootCause", f.rootCause)
        put("remediation", f.remediation); put("evidenceNotes", f.evidenceNotes)
        put("cwe", f.cwe); put("cvssScore", f.cvssScore); put("cvssVector", f.cvssVector)
        put("platformRating", f.platformRating); put("attackChain", f.attackChain)
        put("scopeNote", f.scopeNote)
        put("linkedResearchIds", JSONArray(f.linkedResearchIds))
        put("createdAt", f.createdAt); put("updatedAt", f.updatedAt)
    }

    fun fromJson(o: JSONObject): BugBountyFinding {
        val linked = mutableListOf<Long>()
        o.optJSONArray("linkedResearchIds")?.let { arr ->
            for (j in 0 until arr.length()) linked.add(arr.optLong(j))
        }
        return BugBountyFinding(
            o.getLong("id"),
            o.optLong("programId"),
            o.optString("title"),
            o.optString("vulnerabilityType", "Other"),
            o.optString("severity", "None"),
            o.optString("status", "Idea"),
            o.optString("asset"),
            o.optString("endpoint"),
            o.optString("description"),
            o.optString("stepsToReproduce"),
            o.optString("impact"),
            o.optString("rootCause"),
            o.optString("remediation"),
            o.optString("evidenceNotes"),
            o.optString("cwe", ""),
            o.optString("cvssScore", ""),
            o.optString("cvssVector", ""),
            o.optString("platformRating", ""),
            o.optString("attackChain", ""),
            o.optString("scopeNote", ""),
            linked,
            o.optLong("createdAt"),
            o.optLong("updatedAt")
        )
    }

    fun listToJson(findings: List<BugBountyFinding>): String {
        val a = JSONArray()
        findings.forEach { a.put(toJson(it)) }
        return a.toString()
    }

    fun parseList(text: String): List<BugBountyFinding> {
        val a = JSONArray(text)
        val out = mutableListOf<BugBountyFinding>()
        for (i in 0 until a.length()) out.add(fromJson(a.getJSONObject(i)))
        return out
    }
}
