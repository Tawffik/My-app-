package com.cyberos.app

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.cyberos.app.ui.notes.MarkdownPreview
import org.junit.Rule
import org.junit.Test

/** Pixel verification (layoutlib rendering, no emulator) for the Markdown preview renderer. */
class MarkdownPreviewPaparazziTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    @Test
    fun markdownPreview_renders_blocks_and_inline_styles() {
        paparazzi.snapshot {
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

    @Test
    fun markdownPreview_renders_arabic_rtl_mixed_content() {
        paparazzi.snapshot {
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
