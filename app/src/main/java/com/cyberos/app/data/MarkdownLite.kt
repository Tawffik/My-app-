package com.cyberos.app.data

/**
 * Minimal, dependency-free Markdown parser for note preview.
 * Supports: ATX headings (# to ######), fenced code blocks (```), unordered
 * lists (-, *, +), and inline **bold**, *italic*, `code`, and [[wiki links]].
 * Everything else renders as plain paragraph text. No network, no HTML.
 */
object MarkdownLite {

    enum class SpanStyle { PLAIN, BOLD, ITALIC, CODE, WIKI }

    data class InlineSpan(val text: String, val style: SpanStyle)

    sealed class Block {
        data class Heading(val level: Int, val spans: List<InlineSpan>) : Block()
        data class Paragraph(val spans: List<InlineSpan>) : Block()
        data class CodeBlock(val code: String) : Block()
        data class Bullet(val spans: List<InlineSpan>) : Block()
    }

    fun parse(markdown: String): List<Block> {
        val blocks = mutableListOf<Block>()
        val lines = markdown.replace("\r\n", "\n").split("\n")
        var i = 0
        val paragraph = StringBuilder()

        fun flushParagraph() {
            val text = paragraph.toString().trim()
            if (text.isNotEmpty()) {
                blocks.add(Block.Paragraph(parseInline(text)))
            }
            paragraph.setLength(0)
        }

        while (i < lines.size) {
            val line = lines[i]
            when {
                line.trimStart().startsWith("```") -> {
                    flushParagraph()
                    val code = StringBuilder()
                    i++
                    while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                        if (code.isNotEmpty()) code.append('\n')
                        code.append(lines[i])
                        i++
                    }
                    blocks.add(Block.CodeBlock(code.toString()))
                }
                line.startsWith("#") -> {
                    val level = line.takeWhile { it == '#' }.length
                    val rest = line.drop(level).trim()
                    if (level in 1..6 && rest.isNotEmpty() && (line.length > level && line[level] == ' ')) {
                        flushParagraph()
                        blocks.add(Block.Heading(level, parseInline(rest)))
                    } else {
                        if (paragraph.isNotEmpty()) paragraph.append(' ')
                        paragraph.append(line.trim())
                    }
                }
                line.trimStart().let { it.startsWith("- ") || it.startsWith("* ") || it.startsWith("+ ") } -> {
                    flushParagraph()
                    val content = line.trimStart().drop(2).trim()
                    blocks.add(Block.Bullet(parseInline(content)))
                }
                line.isBlank() -> flushParagraph()
                else -> {
                    if (paragraph.isNotEmpty()) paragraph.append(' ')
                    paragraph.append(line.trim())
                }
            }
            i++
        }
        flushParagraph()
        return blocks
    }

    fun parseInline(text: String): List<InlineSpan> {
        val spans = mutableListOf<InlineSpan>()
        var rest = text
        while (rest.isNotEmpty()) {
            val next = listOfNotNull(
                rest.indexOf("**").takeIf { it >= 0 }?.let { it to "**" },
                rest.indexOf('[', 0).takeIf { it >= 0 && rest.startsWith("[[", it) }?.let { it to "[[" },
                rest.indexOf('`').takeIf { it >= 0 }?.let { it to "`" },
                rest.indexOf('*').takeIf { it >= 0 && !rest.startsWith("**", it) }?.let { it to "*" },
            ).minByOrNull { it.first }

            if (next == null) {
                spans.add(InlineSpan(rest, SpanStyle.PLAIN))
                break
            }
            val (idx, marker) = next
            if (idx > 0) spans.add(InlineSpan(rest.substring(0, idx), SpanStyle.PLAIN))
            val closing = when (marker) {
                "**" -> "**"
                "[[" -> "]]"
                else -> marker
            }
            val end = rest.indexOf(closing, idx + marker.length)
            if (end < 0 || end == idx + marker.length) {
                // Unclosed or empty marker: treat the marker itself as plain text.
                spans.add(InlineSpan(marker, SpanStyle.PLAIN))
                rest = rest.substring(idx + marker.length)
                continue
            }
            val inner = rest.substring(idx + marker.length, end)
            val style = when (marker) {
                "**" -> SpanStyle.BOLD
                "*" -> SpanStyle.ITALIC
                "`" -> SpanStyle.CODE
                else -> SpanStyle.WIKI
            }
            spans.add(InlineSpan(inner, style))
            rest = rest.substring(end + closing.length)
        }
        return spans
    }
}
