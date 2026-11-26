package com.cyberos.app

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.cyberos.app.data.BugBountyAssetStore
import com.cyberos.app.data.BugBountyFinding
import com.cyberos.app.data.BugBountyFindingStore
import com.cyberos.app.data.BugBountyProgram
import com.cyberos.app.data.BugBountyProgramStore
import com.cyberos.app.data.BugBountyState
import com.cyberos.app.data.Task
import com.cyberos.app.data.TaskFields
import com.cyberos.app.flashcards.FlashcardStore
import com.cyberos.app.learning.ProgressState
import com.cyberos.app.learning.ProgressStore
import com.cyberos.app.ui.bugbounty.BugBountyScreen
import com.cyberos.app.ui.home.HomeScreen
import com.cyberos.app.ui.theme.CyberTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Real-screen pixel capture under Robolectric Native Graphics: actual screens,
 * real stores with seeded data, production theme. For UX/design review.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenCaptureTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun savePng(name: String) {
        val bmp = compose.onRoot().captureToImage().let {
            androidx.compose.ui.graphics.asAndroidBitmap(it)
        }
        val f = File("/downloads/ux-$name.png")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        check(f.exists() && f.length() > 0) { "capture failed for $name" }
    }

    @Test
    fun capture_home_withData() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val cardStore = FlashcardStore(ctx)
        val progress = ProgressState(ProgressStore(ctx))
        val tasks = listOf(
            Task(id = 1L, title = "Write up IDOR finding", status = TaskFields.IN_PROGRESS, priority = TaskFields.HIGH),
            Task(id = 2L, title = "Review recon notes", status = TaskFields.TODO, priority = TaskFields.MEDIUM),
        )
        compose.setContent {
            CyberTheme {
                HomeScreen(
                    progress = progress, cardStore = cardStore, tasks = tasks,
                    onOpenTopic = {}, onGoReview = {}, onGoNotes = {},
                    onOpenMethodologies = {}, onOpenSearch = {}, onOpenFocus = {},
                    onOpenSettings = {}, onOpenQuiz = {}, onOpenChallenge = {},
                    openFindingsCount = 3, researchPulse = 5
                )
            }
        }
        compose.waitForIdle()
        savePng("home")
    }

    @Test
    fun capture_bugbounty_list_withData() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val programs = BugBountyProgramStore(ctx)
        val findings = BugBountyFindingStore(ctx)
        programs.save(BugBountyProgram(id = 1L, name = "Acme Web", platform = "HackerOne", scopeSummary = "*.acme.example"))
        findings.save(BugBountyFinding(id = 1L, programId = 1L, title = "IDOR on orders endpoint", vulnerabilityType = "IDOR", severity = "High", status = "Validated", cwe = "CWE-639", cvssScore = "7.5"))
        findings.save(BugBountyFinding(id = 2L, programId = 1L, title = "Reflected XSS in search", vulnerabilityType = "XSS", severity = "Medium", status = "Draft"))
        findings.save(BugBountyFinding(id = 3L, programId = 0L, title = "Open redirect idea", vulnerabilityType = "Open Redirect", severity = "Low", status = "Idea"))
        val state = BugBountyState(programs, findings, BugBountyAssetStore(ctx))
        compose.setContent {
            CyberTheme {
                BugBountyScreen(
                    state = state, onBack = {}, onOpenFinding = {}, onNewFinding = {},
                    onOpenProgram = {}, onNewProgram = {}
                )
            }
        }
        compose.waitForIdle()
        savePng("bugbounty")
    }
}
