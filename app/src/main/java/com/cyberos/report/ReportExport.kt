package com.cyberos.report

import com.cyberos.app.data.BugBountyFinding
import com.cyberos.app.data.BugBountyReportGenerator
import com.cyberos.app.data.Redactor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure export helpers on top of the existing BugBountyReportGenerator and Redactor.
 * Nothing here sends anything anywhere; the caller decides what to do with the text and the file name.
 */
object ReportExport {

    const val HYPOTHESIS_HEADING = "## Hypothesis (unverified)"
    const val MAX_SLUG = 80

    data class Export(val fileName: String, val markdown: String, val redactions: Int)

    /** Markdown for sharing: title escaped, AI-sourced text flagged unless the user verified it, secrets redacted. */
    fun build(
        finding: BugBountyFinding,
        programName: String = "",
        aiSourced: Boolean = false,
        userVerified: Boolean = false,
        now: Long = System.currentTimeMillis()
    ): Export {
        val safe = finding.copy(title = escapeMarkdown(finding.title))
        var md = BugBountyReportGenerator.toMarkdown(safe, programName)
        if (aiSourced && !userVerified) {
            md = HYPOTHESIS_HEADING + "\n_The text below was written with AI help and has not been marked verified by the owner. Treat it as a hypothesis._\n\n" + md
        }
        val red = Redactor.redact(md)
        return Export(fileName(finding.title, now), red.text, red.found)
    }

    /** slug(title)-yyyyMMdd.md. Letters and digits (including Arabic) are kept, everything else becomes a single dash. Slug max 80. */
    fun fileName(title: String, now: Long): String {
        val date = SimpleDateFormat("yyyyMMdd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(now))
        return slug(title) + "-" + date + ".md"
    }

    fun slug(title: String): String {
        val sb = StringBuilder()
        var dash = false
        for (ch in title.lowercase()) {
            if (ch.isLetterOrDigit()) { sb.append(ch); dash = false }
            else if (!dash && sb.isNotEmpty()) { sb.append('-'); dash = true }
        }
        var s = sb.toString().trim('-')
        if (s.length > MAX_SLUG) s = s.substring(0, MAX_SLUG).trim('-')
        return s.ifEmpty { "report" }
    }

    /** Backslash-escape characters that change Markdown meaning inside a heading line. */
    fun escapeMarkdown(s: String): String {
        val sb = StringBuilder()
        for (ch in s.replace('\n', ' ').trim()) {
            if (ch in "\\`*_[]<>|") sb.append('\\')
            sb.append(ch)
        }
        return sb.toString().replaceFirst(Regex("^#+"), "").trim()
    }
}
