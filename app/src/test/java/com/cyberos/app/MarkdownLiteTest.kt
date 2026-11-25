package com.cyberos.app

import com.cyberos.app.data.MarkdownLite
import com.cyberos.app.data.MarkdownLite.Block
import com.cyberos.app.data.MarkdownLite.InlineSpan
import com.cyberos.app.data.MarkdownLite.SpanStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownLiteTest {

    @Test
    fun `plain text becomes one paragraph`() {
        val blocks = MarkdownLite.parse("hello world")
        assertEquals(listOf(Block.Paragraph(listOf(InlineSpan("hello world", SpanStyle.PLAIN)))), blocks)
    }

    @Test
    fun `atx headings parse with level`() {
        val blocks = MarkdownLite.parse("# Title\n\n### Sub")
        assertEquals(Block.Heading(1, listOf(InlineSpan("Title", SpanStyle.PLAIN))), blocks[0])
        assertEquals(Block.Heading(3, listOf(InlineSpan("Sub", SpanStyle.PLAIN))), blocks[1])
    }

    @Test
    fun `hash without space is not a heading`() {
        val blocks = MarkdownLite.parse("#notaheading")
        assertEquals(listOf(Block.Paragraph(listOf(InlineSpan("#notaheading", SpanStyle.PLAIN)))), blocks)
    }

    @Test
    fun `fenced code block keeps content verbatim`() {
        val md = "before\n```\nval x = **not bold**\nline2\n```\nafter"
        val blocks = MarkdownLite.parse(md)
        assertEquals(Block.Paragraph(listOf(InlineSpan("before", SpanStyle.PLAIN))), blocks[0])
        assertEquals(Block.CodeBlock("val x = **not bold**\nline2"), blocks[1])
        assertEquals(Block.Paragraph(listOf(InlineSpan("after", SpanStyle.PLAIN))), blocks[2])
    }

    @Test
    fun `unclosed fence consumes to end`() {
        val blocks = MarkdownLite.parse("```\ncode only")
        assertEquals(listOf(Block.CodeBlock("code only")), blocks)
    }

    @Test
    fun `bullets become bullet blocks`() {
        val blocks = MarkdownLite.parse("- one\n* two\n+ three")
        assertEquals(3, blocks.size)
        assert(blocks.all { it is Block.Bullet })
        assertEquals("one", (blocks[0] as Block.Bullet).spans[0].text)
    }

    @Test
    fun `inline bold italic code and wiki`() {
        val spans = MarkdownLite.parseInline("a **b** c *i* d `x` e [[Note Title]] f")
        assertEquals(
            listOf(
                InlineSpan("a ", SpanStyle.PLAIN),
                InlineSpan("b", SpanStyle.BOLD),
                InlineSpan(" c ", SpanStyle.PLAIN),
                InlineSpan("i", SpanStyle.ITALIC),
                InlineSpan(" d ", SpanStyle.PLAIN),
                InlineSpan("x", SpanStyle.CODE),
                InlineSpan(" e ", SpanStyle.PLAIN),
                InlineSpan("Note Title", SpanStyle.WIKI),
                InlineSpan(" f", SpanStyle.PLAIN),
            ),
            spans,
        )
    }

    @Test
    fun `unclosed bold marker stays plain`() {
        val spans = MarkdownLite.parseInline("a **b")
        assertEquals(
            listOf(
                InlineSpan("a ", SpanStyle.PLAIN),
                InlineSpan("**", SpanStyle.PLAIN),
                InlineSpan("b", SpanStyle.PLAIN),
            ),
            spans,
        )
    }

    @Test
    fun `empty bold marker stays plain`() {
        val spans = MarkdownLite.parseInline("a **** b")
        // Empty marker content: first ** treated as literal, second ** unclosed.
        assert(spans.none { it.style == SpanStyle.BOLD })
        assertEquals("a **** b", spans.joinToString("") { it.text })
    }

    @Test
    fun `multi-line paragraph joins with space`() {
        val blocks = MarkdownLite.parse("line one\nline two")
        assertEquals(listOf(Block.Paragraph(listOf(InlineSpan("line one line two", SpanStyle.PLAIN)))), blocks)
    }

    @Test
    fun `mixed document structure`() {
        val md = "# Plan\n\n- do **recon**\n- write [[Findings]]\n\n```\nnuclei -l targets.txt\n```\n\ndone"
        val blocks = MarkdownLite.parse(md)
        assertEquals(5, blocks.size)
        assert(blocks[0] is Block.Heading)
        assert(blocks[1] is Block.Bullet)
        assert(blocks[2] is Block.Bullet)
        assert(blocks[3] is Block.CodeBlock)
        assert(blocks[4] is Block.Paragraph)
        val bullet2 = blocks[2] as Block.Bullet
        assertEquals(SpanStyle.WIKI, bullet2.spans.last { it.style != SpanStyle.PLAIN }.style)
    }
}
