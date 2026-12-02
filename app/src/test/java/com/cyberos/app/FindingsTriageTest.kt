package com.cyberos.app

import com.cyberos.app.github.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FindingsTriageTest {

    private fun sarif(vararg results: String, rules: String = "[]") =
        """{"runs":[{"tool":{"driver":{"rules":$rules}},"results":[${results.joinToString(",")}]}]}"""

    private fun res(rule: String, level: String, file: String, line: Int, msg: String, fp: String? = null) =
        """{"ruleId":"$rule","level":"$level","message":{"text":"$msg"},"locations":[{"physicalLocation":{"artifactLocation":{"uri":"$file"},"region":{"startLine":$line}}}]${if (fp != null) ""","partialFingerprints":{"h":"$fp"}""" else ""}}"""

    private fun zip(vararg files: Pair<String, String>): ByteArray {
        val bo = ByteArrayOutputStream()
        ZipOutputStream(bo).use { z -> files.forEach { (n, c) -> z.putNextEntry(ZipEntry(n)); z.write(c.toByteArray()); z.closeEntry() } }
        return bo.toByteArray()
    }

    @Test fun `ranks critical above high above medium and drops low noise`() {
        val raw = FindingsTriage.parseJson(sarif(
            res("a", "error", "src/a.kt", 1, "sqli"),
            res("b", "warning", "src/b.kt", 2, "weak hash"),
            res("c", "note", "src/c.kt", 3, "style"),
            rules = """[{"id":"a","properties":{"security-severity":"9.8"}}]"""
        ), "run1")
        val t = FindingsTriage.triage(raw)
        assertEquals(listOf("a", "b"), t.map { it.ruleId })
        assertEquals(Severity.CRITICAL, t[0].severity)
    }

    @Test fun `duplicates across artifacts collapse and gain a corroboration bonus`() {
        val one = FindingsTriage.parseJson(sarif(res("r", "warning", "src/x.kt", 10, "bug at 10")), "a1")
        val two = FindingsTriage.parseJson(sarif(res("r", "warning", "src/x.kt", 55, "bug at 55")), "a2")
        val t = FindingsTriage.triage(one + two)
        assertEquals(1, t.size); assertEquals(2, t[0].seenIn); assertEquals(Severity.MEDIUM.weight + 5, t[0].score)
    }

    @Test fun `known fingerprints are suppressed so only new findings surface`() {
        val raw = FindingsTriage.parseJson(sarif(res("r", "error", "src/x.kt", 1, "bad")), "a")
        val first = FindingsTriage.triage(raw)
        assertEquals(1, first.size)
        assertTrue(FindingsTriage.triage(raw, known = first.map { it.fingerprint }.toSet()).isEmpty())
    }

    @Test fun `test and vendor paths are demoted below the threshold`() {
        val raw = FindingsTriage.parseJson(sarif(res("r", "warning", "node_modules/x/y.js", 1, "m")), "a")
        assertTrue(FindingsTriage.triage(raw).isEmpty())
        assertEquals(1, FindingsTriage.triage(raw, minScore = 0).size)
    }

    @Test fun `plain json list and findings object are understood`() {
        val list = """[{"id":"x1","title":"Hardcoded key","file":"a.py","line":4,"severity":"high"}]"""
        assertEquals(1, FindingsTriage.triage(FindingsTriage.parseJson(list, "s")).size)
        assertEquals(1, FindingsTriage.triage(FindingsTriage.parseJson("""{"findings":$list}""", "s")).size)
    }

    @Test fun `garbage input never throws`() {
        for (g in listOf("", "not json", "{", "[1,2,3]", """{"runs":"x"}""", """{"runs":[{"results":[5]}]}""")) {
            FindingsTriage.parseJson(g, "s")
        }
    }

    @Test fun `zip artifacts are parsed, traversal names skipped, other files ignored`() {
        val z = zip(
            "results.sarif" to sarif(res("r", "error", "a.kt", 1, "bad")),
            "../evil.json" to """[{"id":"z","title":"t","severity":"critical"}]""",
            "readme.txt" to "hello"
        )
        val t = FindingsTriage.triage(FindingsTriage.parseArtifactZip(z, "art"))
        assertEquals(1, t.size); assertEquals("r", t[0].ruleId)
    }

    @Test fun `ordering is deterministic`() {
        val raw = FindingsTriage.parseJson(sarif(res("a", "error", "a.kt", 1, "m1"), res("b", "error", "b.kt", 1, "m2")), "s")
        assertEquals(FindingsTriage.triage(raw), FindingsTriage.triage(raw.reversed()))
    }
}
