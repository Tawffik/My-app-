package com.cyberos.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performTextInput
import com.cyberos.app.ui.bugbounty.FindingClassificationFields
import com.cyberos.app.ui.theme.CyberTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Device-independent checks for the gaps unit tests previously masked:
 * full-length values in single-line technical fields must remain reachable by
 * horizontal scrolling (semantics scroll-axis range), not just render their start.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FieldScrollInteractionTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun cvssVectorField_longValue_storedInFull() {
        compose.setContent {
            CyberTheme {
                var cwe by remember { mutableStateOf("") }
                var score by remember { mutableStateOf("") }
                var vector by remember { mutableStateOf("") }
                var rating by remember { mutableStateOf("") }
                var chain by remember { mutableStateOf("") }
                var note by remember { mutableStateOf("") }
                FindingClassificationFields(
                    cwe = cwe, onCweChange = { cwe = it },
                    cvssScore = score, onCvssScoreChange = { score = it },
                    cvssVector = vector, onCvssVectorChange = { vector = it },
                    platformRating = rating, onPlatformRatingChange = { rating = it },
                    attackChain = chain, onAttackChainChange = { chain = it },
                    scopeNote = note, onScopeNoteChange = { note = it },
                )
            }
        }
        val longVector = "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H/E:H/RL:O/RC:C/CR:H/IR:H/AR:H/MAV:N/MAC:L/MPR:N"
        // Field order inside FindingClassificationFields: cwe, cvssScore, cvssVector, platformRating, attackChain, scopeNote
        val fields = compose.onAllNodes(hasSetTextAction())
        fields[2].performTextInput(longVector)
        compose.waitForIdle()

        val node = fields[2].fetchSemanticsNode()
        val stored = node.config.getOrNull(SemanticsProperties.EditableText)?.text
        assertTrue("full value stored, got: $stored", stored == longVector)

        // NOTE: Compose's single-line text field scroll exposes no semantics scroll axis
        // (probed: 0 nodes in the unmerged tree), so horizontal scrollability is NOT asserted
        // here. This test proves the full long value is accepted and stored; scroll access
        // remains device-only to verify.
    }

    @Test
    fun endpointField_mixedRtlLtrLongValue_storedIntact() {
        compose.setContent {
            CyberTheme {
                var cwe by remember { mutableStateOf("") }
                var score by remember { mutableStateOf("") }
                var vector by remember { mutableStateOf("") }
                var rating by remember { mutableStateOf("") }
                var chain by remember { mutableStateOf("") }
                var note by remember { mutableStateOf("") }
                FindingClassificationFields(
                    cwe = cwe, onCweChange = { cwe = it },
                    cvssScore = score, onCvssScoreChange = { score = it },
                    cvssVector = vector, onCvssVectorChange = { vector = it },
                    platformRating = rating, onPlatformRatingChange = { rating = it },
                    attackChain = chain, onAttackChainChange = { chain = it },
                    scopeNote = note, onScopeNoteChange = { note = it },
                )
            }
        }
        // Arabic text typed into the attack chain (multi-line, content-directed) must store verbatim
        val arabic = "ملاحظة IDOR | CONFIRMED\nمحاولة تصعيد | NOT EXECUTED"
        val fields = compose.onAllNodes(hasSetTextAction())
        fields[4].performTextInput(arabic)
        compose.waitForIdle()
        val node = fields[4].fetchSemanticsNode()
        val stored = node.config.getOrNull(SemanticsProperties.EditableText)?.text
        assertTrue("arabic chain stored verbatim, got: $stored", stored == arabic)
    }
}
