package com.cyberos.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.cyberos.app.ui.notes.MarkdownPreview
import com.cyberos.app.ui.theme.CyberTheme
import org.junit.Rule
import org.junit.Test

/**
 * Pixel verification (layoutlib rendering, no emulator) for the Markdown preview renderer.
 * Wraps content exactly as production does: CyberTheme + background Surface + Card with
 * 12.dp content padding, mirroring the preview branch of NoteEditScreen.
 * The app never forces LayoutDirection, so the Arabic sample is rendered under
 * LayoutDirection.Rtl to match an Arabic-locale device (the user's context).
 */
class MarkdownPreviewPaparazziTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    @Composable
    private fun ProductionPreviewContainer(
        layoutDirection: LayoutDirection? = null,
        content: @Composable () -> Unit,
    ) {
        CyberTheme {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                val card: @Composable () -> Unit = {
                    Card(Modifier.fillMaxWidth().padding(16.dp)) {
                        Column(Modifier.padding(12.dp)) { content() }
                    }
                }
                if (layoutDirection != null) {
                    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) { card() }
                } else {
                    card()
                }
            }
        }
    }

    @Test
    fun markdownPreview_renders_blocks_and_inline_styles() {
        paparazzi.snapshot {
            ProductionPreviewContainer {
                MarkdownPreview(
                    markdown = """
# Recon notes

## HTTP surface
Baseline every live host: status, redirects, headers.

- Treat **401/403/404** as *states requiring explanation*
- See [[Attack Surface Inventory]] for the object map

```kotlin
val signal = observe(response) // code fence stays verbatim
```

Plain paragraph with `inline code`, **bold**, *italic*, and a [[Missing Note]] link.
                    """.trimIndent()
                )
            }
        }
    }

    @Test
    fun markdownPreview_renders_arabic_rtl_mixed_content() {
        paparazzi.snapshot {
            ProductionPreviewContainer(layoutDirection = LayoutDirection.Rtl) {
                MarkdownPreview(
                    markdown = """
# ملاحظات الاستطلاع

- خطوة **مهمة**: راجع [[خطة الاختبار]]
- نص عربي مع `code` وإنجليزي mixed
                    """.trimIndent()
                )
            }
        }
    }
}
