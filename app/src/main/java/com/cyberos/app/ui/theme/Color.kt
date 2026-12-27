package com.cyberos.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * CyberOS palette — dark near-black zinc surfaces, one emerald accent.
 * Semantic roles only: screens use MaterialTheme.colorScheme or these
 * named tokens, never raw hex. Every text/background pair is gated at
 * WCAG AA by DesignTokensTest (docs/DESIGN-SYSTEM.md). The ARGB longs
 * in [CyberPaletteArgb] mirror these colors for pure-logic tests;
 * keep the two in sync when a value changes.
 */

val CyberBackground = Color(0xFF09090B)
val CyberSurface = Color(0xFF101013)
val CyberSurfaceRaised = Color(0xFF18181B)
val CyberBorder = Color(0xFF27272A)
val CyberText = Color(0xFFFAFAFA)
val CyberTextMuted = Color(0xFFA1A1AA)
val CyberAccent = Color(0xFF10B981)
val CyberAccentText = Color(0xFF34D399)
val CyberAccentContainer = Color(0xFF0A3A2A)
val CyberAccentOn = Color(0xFF04150F)
val CyberDanger = Color(0xFFF87171)
val CyberDangerContainer = Color(0xFF2A1215)
val CyberDangerText = Color(0xFFFCA5A5)

// Warning — stale data, hypothesis/unverified, needs attention
val CyberWarning = Color(0xFFFBBF24)
val CyberWarningContainer = Color(0xFF2E2207)
val CyberWarningText = Color(0xFFFCD34D)

// Info — neutral highlights, links, graph edges
val CyberInfo = Color(0xFF60A5FA)
val CyberInfoContainer = Color(0xFF12233D)
val CyberInfoText = Color(0xFF93C5FD)
val CyberGraphEdge = Color(0xFF2E3B4E)

/** Packed ARGB mirrors for [CyberContrast] tests. */
object CyberPaletteArgb {
    const val BACKGROUND = 0xFF09090BL
    const val SURFACE = 0xFF101013L
    const val SURFACE_RAISED = 0xFF18181BL
    const val BORDER = 0xFF27272AL
    const val TEXT = 0xFFFAFAFAL
    const val TEXT_MUTED = 0xFFA1A1AAL
    const val ACCENT = 0xFF10B981L
    const val ACCENT_TEXT = 0xFF34D399L
    const val ACCENT_CONTAINER = 0xFF0A3A2AL
    const val ACCENT_ON = 0xFF04150FL
    const val DANGER = 0xFFF87171L
    const val DANGER_CONTAINER = 0xFF2A1215L
    const val DANGER_TEXT = 0xFFFCA5A5L
    const val WARNING = 0xFFFBBF24L
    const val WARNING_CONTAINER = 0xFF2E2207L
    const val WARNING_TEXT = 0xFFFCD34DL
    const val INFO = 0xFF60A5FAL
    const val INFO_CONTAINER = 0xFF12233DL
    const val INFO_TEXT = 0xFF93C5FDL
}
