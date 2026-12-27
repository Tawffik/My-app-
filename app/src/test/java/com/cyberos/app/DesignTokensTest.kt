package com.cyberos.app

import com.cyberos.app.ui.theme.CyberContrast
import com.cyberos.app.ui.theme.CyberPaletteArgb
import com.cyberos.app.ui.theme.CyberRadius
import com.cyberos.app.ui.theme.CyberReading
import com.cyberos.app.ui.theme.CyberSpacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic gate for the design system (docs/DESIGN-SYSTEM.md):
 * palette contrast, spacing scale, reading-comfort ratios.
 * A palette or token change that breaks AA or the reading band
 * fails here instead of shipping unnoticed.
 */
class DesignTokensTest {

    private val p = CyberPaletteArgb

    @Test
    fun contrastMathMatchesWcagAnchors() {
        // Black on white is the defined maximum, 21:1.
        assertEquals(21.0, CyberContrast.ratio(0xFF000000L, 0xFFFFFFFFL), 0.01)
        // A color against itself is 1:1.
        assertEquals(1.0, CyberContrast.ratio(p.BACKGROUND, p.BACKGROUND), 0.001)
        // Ratio is symmetric.
        assertEquals(
            CyberContrast.ratio(p.TEXT, p.BACKGROUND),
            CyberContrast.ratio(p.BACKGROUND, p.TEXT),
            0.001
        )
    }

    @Test
    fun everyTextPairPassesAaNormal() {
        val pairs = listOf(
            "text/background" to (p.TEXT to p.BACKGROUND),
            "text/surface" to (p.TEXT to p.SURFACE),
            "text/surfaceRaised" to (p.TEXT to p.SURFACE_RAISED),
            "muted/background" to (p.TEXT_MUTED to p.BACKGROUND),
            "muted/surface" to (p.TEXT_MUTED to p.SURFACE),
            "muted/surfaceRaised" to (p.TEXT_MUTED to p.SURFACE_RAISED),
            "accentText/background" to (p.ACCENT_TEXT to p.BACKGROUND),
            "accentText/accentContainer" to (p.ACCENT_TEXT to p.ACCENT_CONTAINER),
            "accentOn/accent" to (p.ACCENT_ON to p.ACCENT),
            "dangerText/dangerContainer" to (p.DANGER_TEXT to p.DANGER_CONTAINER),
            "danger/background" to (p.DANGER to p.BACKGROUND),
            "warningText/warningContainer" to (p.WARNING_TEXT to p.WARNING_CONTAINER),
            "warning/background" to (p.WARNING to p.BACKGROUND),
            "infoText/infoContainer" to (p.INFO_TEXT to p.INFO_CONTAINER),
            "info/background" to (p.INFO to p.BACKGROUND)
        )
        for ((name, pair) in pairs) {
            val ratio = CyberContrast.ratio(pair.first, pair.second)
            assertTrue("$name contrast $ratio must be >= ${CyberContrast.AA_NORMAL}",
                CyberContrast.passesAaNormal(pair.first, pair.second))
        }
    }

    @Test
    fun accentAsUiComponentPassesAaLarge() {
        // Accent used for icons/indicators needs >= 3:1 (WCAG 1.4.11).
        assertTrue(CyberContrast.passesAaLarge(p.ACCENT, p.BACKGROUND))
        assertTrue(CyberContrast.passesAaLarge(p.ACCENT, p.SURFACE))
    }

    @Test
    fun spacingScaleIsMonotonicOnFourDpGrid() {
        val scale = listOf(
            CyberSpacing.xxs, CyberSpacing.xs, CyberSpacing.sm, CyberSpacing.md,
            CyberSpacing.lg, CyberSpacing.xl, CyberSpacing.xxl
        )
        assertEquals(scale.sorted(), scale)
        assertEquals(scale.distinct().size, scale.size)
        // From xs up, every step is a multiple of the 4dp base grid.
        for (step in scale.drop(1)) {
            assertEquals(0f, step.value % 4f, 0.001f)
        }
        assertTrue("touch target must be >= 48dp", CyberSpacing.touchTarget.value >= 48f)
        assertEquals(CyberSpacing.lg, CyberSpacing.screenGutter)
    }

    @Test
    fun radiusScaleIsMonotonic() {
        val scale = listOf(CyberRadius.sm, CyberRadius.md, CyberRadius.card, CyberRadius.lg)
        assertEquals(scale.sorted(), scale)
    }

    @Test
    fun readingLeadingStaysInComfortBand() {
        // Arabic body text: 1.5x..1.8x leading; below collides, above drifts.
        val body = CyberReading.lineRatio(CyberReading.bodySp, CyberReading.bodyLineSp)
        val small = CyberReading.lineRatio(CyberReading.bodySmallSp, CyberReading.bodySmallLineSp)
        val caption = CyberReading.lineRatio(CyberReading.captionSp, CyberReading.captionLineSp)
        for ((name, ratio) in listOf("body" to body, "bodySmall" to small, "caption" to caption)) {
            assertTrue("$name leading $ratio outside 1.5..1.8", ratio in 1.5f..1.8f)
        }
        assertTrue("body size below 16sp hurts long reading", CyberReading.bodySp >= 16f)
        assertTrue("caption below 12sp is not content text", CyberReading.captionSp >= 12f)
        assertTrue("line length outside 45..75ch band", CyberReading.maxLineChars in 45..75)
    }
}
