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
import com.cyberos.app.ui.bugbounty.FindingClassificationFields
import com.cyberos.app.ui.lang.Lang
import com.cyberos.app.ui.theme.CyberTheme
import org.junit.Rule
import org.junit.Test

/** Pixel check of the UX-fix pass: classification fields under the Arabic locale + Rtl direction. */
class UxFixArabicPaparazziTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    @Test
    fun findingClassificationFields_arabicLocale_populated() {
        Lang.current = "ar"
        try {
            paparazzi.snapshot {
                CyberTheme {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Card(Modifier.fillMaxWidth().padding(16.dp)) {
                                Column(Modifier.padding(12.dp)) {
                                    FindingClassificationFields(
                                        cwe = "CWE-639", onCweChange = {},
                                        cvssScore = "7.5", onCvssScoreChange = {},
                                        cvssVector = "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:N/A:N", onCvssVectorChange = {},
                                        platformRating = "Bugcrowd P2", onPlatformRatingChange = {},
                                        attackChain = "ملاحظة IDOR | CONFIRMED\nمحاولة تصعيد | NOT EXECUTED",
                                        onAttackChainChange = {},
                                        scopeNote = "api.example.com داخل النطاق", onScopeNoteChange = {},
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            Lang.current = "en"
        }
    }
}
