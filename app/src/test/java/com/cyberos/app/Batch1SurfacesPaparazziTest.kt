package com.cyberos.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.cyberos.app.ui.bugbounty.FindingClassificationFields
import com.cyberos.app.ui.methodology.TemplatePickerList
import com.cyberos.app.ui.theme.CyberTheme
import org.junit.Rule
import org.junit.Test

/**
 * Pixel verification for the two Compose surfaces actually changed by batch 1,
 * via the narrow presentational extractions (state stays in the screens).
 * Wrapped in CyberTheme + Surface + Card as production does.
 */
class Batch1SurfacesPaparazziTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    @Composable
    private fun ProductionContainer(content: @Composable () -> Unit) {
        CyberTheme {
            Surface(color = MaterialTheme.colorScheme.background) {
                Card(Modifier.fillMaxWidth().padding(16.dp)) {
                    Column(Modifier.padding(12.dp)) { content() }
                }
            }
        }
    }

    @Test
    fun findingEdit_classification_fields_populated() {
        paparazzi.snapshot {
            ProductionContainer {
                FindingClassificationFields(
                    cwe = "CWE-639", onCweChange = {},
                    cvssScore = "7.5", onCvssScoreChange = {},
                    cvssVector = "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:N/A:N", onCvssVectorChange = {},
                    platformRating = "Bugcrowd P2", onPlatformRatingChange = {},
                    attackChain = "Observed IDOR on /api/orders | CONFIRMED\nVertical privesc attempt | NOT EXECUTED",
                    onAttackChainChange = {},
                    scopeNote = "api.example.com in scope per program brief v3", onScopeNoteChange = {},
                )
            }
        }
    }

    @Test
    fun findingEdit_classification_fields_empty_placeholders() {
        paparazzi.snapshot {
            ProductionContainer {
                FindingClassificationFields(
                    cwe = "", onCweChange = {},
                    cvssScore = "", onCvssScoreChange = {},
                    cvssVector = "", onCvssVectorChange = {},
                    platformRating = "", onPlatformRatingChange = {},
                    attackChain = "", onAttackChainChange = {},
                    scopeNote = "", onScopeNoteChange = {},
                )
            }
        }
    }

    @Test
    fun methodology_template_picker_lists_templates() {
        paparazzi.snapshot {
            ProductionContainer {
                TemplatePickerList(onUse = {})
            }
        }
    }
}
