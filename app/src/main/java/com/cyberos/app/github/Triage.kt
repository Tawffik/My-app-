package com.cyberos.app.github

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

enum class Severity(val weight: Int) { CRITICAL(100), HIGH(70), MEDIUM(40), LOW(15), INFO(3) }

data class TriagedFinding(
    val fingerprint: String,
    val severity: Severity,
    val title: String,
    val location: String,
    val ruleId: String,
    val source: String,
    val score: Int,
    val seenIn: Int
)

/**
 * Turns workflow artifacts (SARIF 2.1.0 or a plain JSON findings list) into a short ranked list.
 * Pure Kotlin, no Android types, so it is fully unit-testable.
 *
 * Importance score = severity weight, +10 when the rule claims high precision, +5 when it appears
 * in several artifacts (corroborated), -20 when under a test/vendor path. Duplicates collapse on a
 * stable fingerprint (SARIF partialFingerprints when present, else rule + file + normalized message).
 */
object FindingsTriage {

    const val DEFAULT_MIN_SCORE = 40

    fun parseArtifactZip(zip: ByteArray, name: String): List<RawFinding> {
        val out = ArrayList<RawFinding>()
        ZipInputStream(ByteArrayInputStream(zip)).use { z ->
            var e = z.nextEntry
            var budget = 20 * 1024 * 1024 // zip-bomb guard: total bytes read
            var files = 0
            while (e != null && files < 200) {
                files++
                val n = e.name
                // reject path traversal names outright; we never write entries to disk
                if (!n.contains("..") && (n.endsWith(".sarif") || n.endsWith(".json")) && !e.isDirectory) {
                    val buf = java.io.ByteArrayOutputStream()
                    val tmp = ByteArray(8192)
                    while (true) {
                        val r = z.read(tmp); if (r < 0) break
                        budget -= r; if (budget < 0) return out
                        buf.write(tmp, 0, r)
                    }
                    out.addAll(parseJson(buf.toString(Charsets.UTF_8.name()), "$name/$n"))
                }
                e = z.nextEntry
            }
        }
        return out
    }

    data class RawFinding(
        val ruleId: String, val title: String, val file: String, val line: Int,
        val severity: Severity, val highPrecision: Boolean, val fingerprint: String?, val source: String
    )

    fun parseJson(text: String, source: String): List<RawFinding> = try {
        val t = text.trim()
        if (t.startsWith("{") && JSONObject(t).has("runs")) parseSarif(JSONObject(t), source)
        else if (t.startsWith("[")) parseList(JSONArray(t), source)
        else if (t.startsWith("{")) JSONObject(t).optJSONArray("findings")?.let { parseList(it, source) } ?: emptyList()
        else emptyList()
    } catch (_: Exception) { emptyList() }

    private fun sev(s: String?): Severity = when ((s ?: "").lowercase()) {
        "critical" -> Severity.CRITICAL
        "high", "error" -> Severity.HIGH
        "medium", "moderate", "warning" -> Severity.MEDIUM
        "low" -> Severity.LOW
        else -> Severity.INFO
    }

    private fun parseSarif(root: JSONObject, source: String): List<RawFinding> {
        val out = ArrayList<RawFinding>()
        val runs = root.optJSONArray("runs") ?: return out
        for (i in 0 until runs.length()) {
            val run = runs.optJSONObject(i) ?: continue
            val rules = HashMap<String, JSONObject>()
            run.optJSONObject("tool")?.optJSONObject("driver")?.optJSONArray("rules")?.let { ra ->
                for (j in 0 until ra.length()) ra.optJSONObject(j)?.let { rules[it.optString("id")] = it }
            }
            val results = run.optJSONArray("results") ?: continue
            for (k in 0 until results.length()) {
                val r = results.optJSONObject(k) ?: continue
                val id = r.optString("ruleId", "unknown")
                val rule = rules[id]
                val props = rule?.optJSONObject("properties")
                // security-severity (CVSS-like 0-10) beats the coarse SARIF level when present
                val cvss = props?.optString("security-severity")?.toDoubleOrNull()
                val s = when {
                    cvss != null -> when { cvss >= 9.0 -> Severity.CRITICAL; cvss >= 7.0 -> Severity.HIGH; cvss >= 4.0 -> Severity.MEDIUM; cvss > 0 -> Severity.LOW; else -> Severity.INFO }
                    else -> sev(r.optString("level", rule?.optJSONObject("defaultConfiguration")?.optString("level") ?: "warning"))
                }
                val loc = r.optJSONArray("locations")?.optJSONObject(0)?.optJSONObject("physicalLocation")
                val file = loc?.optJSONObject("artifactLocation")?.optString("uri") ?: ""
                val line = loc?.optJSONObject("region")?.optInt("startLine", 0) ?: 0
                val fp = r.optJSONObject("partialFingerprints")?.let { pf -> pf.keys().asSequence().sorted().firstOrNull()?.let { pf.optString(it) } }
                val prec = props?.optString("precision", "")?.lowercase() in setOf("high", "very-high")
                out.add(RawFinding(id, r.optJSONObject("message")?.optString("text") ?: id, file, line, s, prec, fp, source))
            }
        }
        return out
    }

    private fun parseList(a: JSONArray, source: String): List<RawFinding> {
        val out = ArrayList<RawFinding>()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            out.add(RawFinding(
                o.optString("id", o.optString("rule", "unknown")), o.optString("title", o.optString("message", "")),
                o.optString("file", o.optString("path", "")), o.optInt("line", 0),
                sev(o.optString("severity", "info")), o.optBoolean("highPrecision", false), o.optString("fingerprint", "").ifBlank { null }, source
            ))
        }
        return out
    }

    private fun norm(s: String) = s.lowercase().replace(Regex("\\d+"), "#").replace(Regex("\\s+"), " ").trim()

    private fun fp(r: RawFinding): String {
        val base = r.fingerprint ?: "${r.ruleId}|${r.file.lowercase()}|${norm(r.title)}"
        return MessageDigest.getInstance("SHA-256").digest(base.toByteArray()).joinToString("") { "%02x".format(it) }.take(16)
    }

    private fun lowValuePath(f: String): Boolean {
        val p = f.lowercase()
        return listOf("/test/", "/tests/", "test/", "tests/", "node_modules/", "vendor/", "/fixtures/", "_test.", ".test.", "/mock").any { p.contains(it) }
    }

    /** Dedupe, score, drop already-known fingerprints, keep score >= minScore, best first. */
    fun triage(raw: List<RawFinding>, known: Set<String> = emptySet(), minScore: Int = DEFAULT_MIN_SCORE): List<TriagedFinding> {
        val groups = raw.groupBy { fp(it) }
        return groups.mapNotNull { (f, rs) ->
            if (f in known) return@mapNotNull null
            val top = rs.maxByOrNull { it.severity.weight }!!
            val sources = rs.map { it.source }.toSet().size
            var score = top.severity.weight
            if (rs.any { it.highPrecision }) score += 10
            if (sources > 1) score += 5
            if (lowValuePath(top.file)) score -= 20
            TriagedFinding(f, top.severity, top.title.take(200), if (top.line > 0) "${top.file}:${top.line}" else top.file, top.ruleId, top.source, score, rs.size)
        }.filter { it.score >= minScore }.sortedWith(compareByDescending<TriagedFinding> { it.score }.thenBy { it.fingerprint })
    }
}
