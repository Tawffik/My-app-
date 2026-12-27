package com.cyberos.app.ui.theme

import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * CyberOS design tokens — the single source for spacing, shape, reading
 * comfort and contrast rules. See docs/DESIGN-SYSTEM.md.
 *
 * Values are deliberately plain (dp / sp numbers / ARGB longs) so the
 * rules are unit-testable as pure logic in DesignTokensTest without a
 * device. Screens should consume these instead of inventing literals;
 * migration of existing literals is incremental (see the design doc).
 */

/** 4dp base grid. Every padding/gap in the app should land on this scale. */
object CyberSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp

    /** Horizontal screen gutter (phone, portrait). */
    val screenGutter = lg

    /** Minimum touch target (Material / WCAG 2.5.8 guidance). */
    val touchTarget = 48.dp
}

/** Corner radii. Cards are [card]; chips/pills are fully rounded. */
object CyberRadius {
    val sm = 8.dp
    val md = 12.dp
    val card = 16.dp
    val lg = 24.dp
}

/**
 * Reading-comfort tokens for long-form text (research detail, notes,
 * topics). Arabic script needs more line height than Latin: ascenders,
 * descenders and diacritics collide at Latin-tight leading, so body
 * leading sits at ~1.6x instead of the Material default ~1.43x.
 * Letter-spacing stays 0 — tracking breaks Arabic letter joining.
 */
object CyberReading {
    /** Body font size for long-form reading, sp. */
    const val bodySp = 16f

    /** Line height paired with [bodySp], sp (ratio 1.625). */
    const val bodyLineSp = 26f

    /** Secondary body (lists, summaries), sp. */
    const val bodySmallSp = 14f

    /** Line height paired with [bodySmallSp], sp (ratio ~1.64). */
    const val bodySmallLineSp = 23f

    /** Caption/meta text, sp. Never below this for content. */
    const val captionSp = 12f

    /** Line height paired with [captionSp], sp (ratio 1.5). */
    const val captionLineSp = 18f

    /** Max comfortable line length, characters (45–75ch band). */
    const val maxLineChars = 68

    /** Paragraph gap = half a body line, so rhythm survives scrolling. */
    val paragraphGap = 13.dp

    fun lineRatio(fontSp: Float, lineSp: Float): Float = lineSp / fontSp
}

/**
 * WCAG 2.2 contrast math on packed ARGB longs (0xAARRGGBB), pure Kotlin
 * so palette changes are gated by unit tests, not by eye.
 * AA: >= 4.5:1 normal text, >= 3:1 large text / UI components.
 * Ratios are never rounded up: 4.499 fails 4.5.
 */
object CyberContrast {
    const val AA_NORMAL = 4.5
    const val AA_LARGE = 3.0

    private fun linear(channel8: Int): Double {
        val c = channel8 / 255.0
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    /** Relative luminance of an opaque ARGB color, 0.0 (black) .. 1.0. */
    fun luminance(argb: Long): Double {
        val r = linear(((argb shr 16) and 0xFF).toInt())
        val g = linear(((argb shr 8) and 0xFF).toInt())
        val b = linear((argb and 0xFF).toInt())
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    /** Contrast ratio between two opaque ARGB colors, 1.0 .. 21.0. */
    fun ratio(foreground: Long, background: Long): Double {
        val l1 = luminance(foreground)
        val l2 = luminance(background)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    fun passesAaNormal(foreground: Long, background: Long): Boolean =
        ratio(foreground, background) >= AA_NORMAL

    fun passesAaLarge(foreground: Long, background: Long): Boolean =
        ratio(foreground, background) >= AA_LARGE
}
