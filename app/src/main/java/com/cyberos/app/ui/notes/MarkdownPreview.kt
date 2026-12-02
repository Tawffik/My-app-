package com.cyberos.app.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle as TextSpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.cyberos.app.data.MarkdownLite
import com.cyberos.app.data.MarkdownLite.Block

/**
 * Renders a note body using the dependency-free [MarkdownLite] parser.
 * Supports headings, fenced code blocks, bullets, bold/italic/inline code,
 * and [[wiki links]]. When [onOpenWikiTarget] is provided, wiki links are
 * tappable and resolve to their target note title.
 */
@Composable
fun MarkdownPreview(
    markdown: String,
    onOpenWikiTarget: ((String) -> Unit)? = null,
) {
    val blocks = MarkdownLite.parse(markdown)
    Column(Modifier.fillMaxWidth()) {
        blocks.forEachIndexed { index, block ->
            if (index > 0) Spacer(Modifier.height(6.dp))
            when (block) {
                is Block.Heading -> RenderSpans(
                    spans = block.spans,
                    style = when (block.level) {
                        1 -> MaterialTheme.typography.headlineSmall
                        2 -> MaterialTheme.typography.titleLarge
                        3 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    },
                    onOpenWikiTarget = onOpenWikiTarget,
                )
                is Block.Paragraph -> RenderSpans(
                    spans = block.spans,
                    style = MaterialTheme.typography.bodyMedium,
                    onOpenWikiTarget = onOpenWikiTarget,
                )
                is Block.Bullet -> RenderSpans(
                    spans = listOf(MarkdownLite.InlineSpan("• ", MarkdownLite.SpanStyle.PLAIN)) + block.spans,
                    style = MaterialTheme.typography.bodyMedium,
                    onOpenWikiTarget = onOpenWikiTarget,
                )
                is Block.CodeBlock -> Text(
                    text = block.code.ifBlank { " " },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(8.dp),
                        )
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp),
                )
            }
        }
    }
}

@Composable
private fun RenderSpans(
    spans: List<MarkdownLite.InlineSpan>,
    style: TextStyle,
    onOpenWikiTarget: ((String) -> Unit)?,
) {
    val text = styledText(spans)
    if (onOpenWikiTarget != null && spans.any { it.style == MarkdownLite.SpanStyle.WIKI }) {
        ClickableText(
            text = text,
            style = style.copy(color = MaterialTheme.colorScheme.onSurface),
        ) { offset ->
            text.getStringAnnotations("wiki", offset, offset)
                .firstOrNull()?.let { onOpenWikiTarget(it.item) }
        }
    } else {
        Text(text = text, style = style)
    }
}

@Composable
private fun styledText(spans: List<MarkdownLite.InlineSpan>): AnnotatedString {
    val codeBg = MaterialTheme.colorScheme.surfaceVariant
    val linkColor = MaterialTheme.colorScheme.primary
    return buildAnnotatedString {
        spans.forEach { span ->
            when (span.style) {
                MarkdownLite.SpanStyle.PLAIN -> append(span.text)
                MarkdownLite.SpanStyle.BOLD -> withStyle(TextSpanStyle(fontWeight = FontWeight.Bold)) {
                    append(span.text)
                }
                MarkdownLite.SpanStyle.ITALIC -> withStyle(TextSpanStyle(fontStyle = FontStyle.Italic)) {
                    append(span.text)
                }
                MarkdownLite.SpanStyle.CODE -> withStyle(
                    TextSpanStyle(fontFamily = FontFamily.Monospace, background = codeBg),
                ) {
                    append(span.text)
                }
                MarkdownLite.SpanStyle.WIKI -> {
                    pushStringAnnotation(tag = "wiki", annotation = span.text)
                    withStyle(
                        TextSpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                    ) {
                        append(span.text)
                    }
                    pop()
                }
            }
        }
    }
}
