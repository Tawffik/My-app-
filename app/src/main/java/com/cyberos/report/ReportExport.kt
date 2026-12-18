package com.cyberos.report

import com.cyberos.app.data.BugBountyFinding
import com.cyberos.app.data.BugBountyReportGenerator
import com.cyberos.app.data.MarkdownLite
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

    /**
     * Same report as a standalone HTML page: the app's own MarkdownLite blocks, escaped, with a
     * stylesheet that reads on a phone and in a browser. No external assets, so the file works offline.
     */
    fun toHtml(markdown: String, title: String = ""): String {
        val body = StringBuilder()
        for (block in MarkdownLite.parse(markdown)) {
            when (block) {
                is MarkdownLite.Block.Heading -> {
                    val tag = "h" + block.level.coerceIn(1, 6)
                    body.append("<$tag>").append(inlineHtml(block.spans)).append("</$tag>\n")
                }
                is MarkdownLite.Block.Paragraph -> body.append("<p>").append(inlineHtml(block.spans)).append("</p>\n")
                is MarkdownLite.Block.CodeBlock -> body.append("<pre><code>").append(esc(block.code)).append("</code></pre>\n")
                is MarkdownLite.Block.Bullet -> body.append("<li>").append(inlineHtml(block.spans)).append("</li>\n")
            }
        }
        val heading = title.ifBlank { "CyberOS report" }
        return """
<!doctype html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${esc(heading)}</title>
<style>
body{font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif;line-height:1.55;margin:0 auto;padding:24px;max-width:820px;background:#0d0d10;color:#e8e8ea}
h1,h2,h3{color:#34d399;line-height:1.25}pre{background:#16161a;padding:12px;overflow:auto;border-radius:8px}
code{font-family:ui-monospace,SFMono-Regular,Menlo,monospace;font-size:13px}li{margin:2px 0}
a{color:#34d399}hr{border:0;border-top:1px solid #2a2a30}
</style></head><body>
${body.toString().trim()}
</body></html>
""".trimIndent()
    }

    /** The same report as plain text: headings and bullets kept, markup dropped. */
    fun toText(markdown: String): String {
        val out = StringBuilder()
        for (block in MarkdownLite.parse(markdown)) {
            when (block) {
                is MarkdownLite.Block.Heading -> out.append(plain(block.spans)).append("\n\n")
                is MarkdownLite.Block.Paragraph -> out.append(plain(block.spans)).append("\n\n")
                is MarkdownLite.Block.CodeBlock -> out.append(block.code).append("\n\n")
                is MarkdownLite.Block.Bullet -> out.append("- ").append(plain(block.spans)).append("\n")
            }
        }
        return out.toString().trim() + "\n"
    }

    /** File name with a different extension, keeping the slug and date the markdown export chose. */
    fun withExtension(mdFileName: String, ext: String): String =
        mdFileName.substringBeforeLast('.') + "." + ext

    private fun plain(spans: List<MarkdownLite.InlineSpan>): String = spans.joinToString("") { it.text }

    private fun inlineHtml(spans: List<MarkdownLite.InlineSpan>): String = spans.joinToString("") { s ->
        when (s.style) {
            MarkdownLite.SpanStyle.BOLD -> "<strong>${esc(s.text)}</strong>"
            MarkdownLite.SpanStyle.ITALIC -> "<em>${esc(s.text)}</em>"
            MarkdownLite.SpanStyle.CODE -> "<code>${esc(s.text)}</code>"
            else -> esc(s.text)
        }
    }

    private fun esc(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
