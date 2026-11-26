package com.cyberos.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.cyberos.app.data.BugBountyAssetStore
import com.cyberos.app.data.BugBountyFinding
import com.cyberos.app.data.BugBountyFindingStore
import com.cyberos.app.data.BugBountyProgramStore
import com.cyberos.app.data.BugBountyState
import com.cyberos.app.data.Task
import com.cyberos.app.flashcards.FlashcardStore
import com.cyberos.app.learning.ProgressState
import com.cyberos.app.learning.ProgressStore
import com.cyberos.app.ui.bugbounty.BugBountyScreen
import com.cyberos.app.ui.bugbounty.FindingEditScreen
import com.cyberos.app.ui.home.HomeScreen
import com.cyberos.app.ui.lang.Lang
import com.cyberos.app.ui.theme.CyberTheme
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Full-screen pixel checks of the UX-fix pass under the Arabic locale with RTL direction.
 * Stores are constructed on temp files (File-based constructors) so no Context is needed.
 */
class FullScreenArabicPaparazziTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    private fun tempDir(): File = Files.createTempDirectory("cyberos-pixel").toFile()

    @Test
    fun homeScreen_arabicRtl() {
        val dir = tempDir()
        val progress = ProgressState(ProgressStore(File(dir, "progress.json")))
        val cards = FlashcardStore(File(dir, "flashcards.json"))
        cards.addGenerated(listOf("ما هو IDOR؟" to "وصول غير مصرّح لكائن عبر معرفه"))
        val tasks = listOf(
            Task(id = 1L, title = "مراجعة تقرير IDOR", status = "Todo", createdAt = 1L, updatedAt = 1L),
            Task(id = 2L, title = "تحديث ملاحظات البرنامج", status = "Todo", createdAt = 2L, updatedAt = 2L),
        )
        Lang.current = "ar"
        try {
            paparazzi.snapshot {
                CyberTheme {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        HomeScreen(
                            progress = progress,
                            cardStore = cards,
                            tasks = tasks,
                            onOpenTopic = {}, onGoReview = {}, onGoNotes = {}, onGoTasks = {},
                            onOpenMethodologies = {}, onOpenSearch = {}, onOpenFocus = {},
                            onOpenSettings = {}, onOpenQuiz = {}, onOpenChallenge = {},
                            onOpenBugBounty = {}, onOpenBrief = {}, onStartToday = {},
                            onOpenAiTutor = {}, onOpenResearch = {},
                            openFindingsCount = 2, researchPulse = 3,
                            testHour = 9,
                        )
                    }
                }
            }
        } finally {
            Lang.current = "en"
        }
    }

    @Test
    fun bugBountyScreen_arabicRtl() {
        val dir = tempDir()
        // Deterministic fixture: explicit ids/timestamps so list order never ties on current time.
        val programs = BugBountyProgramStore(File(dir, "bb_programs.json"))
        val findings = BugBountyFindingStore(File(dir, "bb_findings.json"))
        val assets = BugBountyAssetStore(File(dir, "bb_assets.json"))
        programs.save(
            com.cyberos.app.data.BugBountyProgram(
                id = 1L, name = "Example.com", platform = "HackerOne",
                url = "https://hackerone.com/example", scopeSummary = "*.example.com",
                createdAt = 1_000L,
            )
        )
        findings.save(
            BugBountyFinding(
                id = 1L, programId = 1L,
                title = "IDOR على endpoint الطلبات",
                vulnerabilityType = "IDOR", severity = "High", status = "Draft",
                endpoint = "/api/v1/orders/{id}", cwe = "CWE-639",
                createdAt = 1_000L, updatedAt = 2_000L,
            )
        )
        findings.save(
            BugBountyFinding(
                id = 2L, programId = 1L,
                title = "Reflected XSS في صفحة البحث",
                vulnerabilityType = "XSS", severity = "Medium", status = "Submitted",
                endpoint = "/search?q=", cwe = "CWE-79",
                createdAt = 1_000L, updatedAt = 1_000L,
            )
        )
        val state = BugBountyState(programs, findings, assets)
        Lang.current = "ar"
        try {
            paparazzi.snapshot {
                CyberTheme {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        BugBountyScreen(
                            state = state,
                            onBack = {}, onOpenFinding = {}, onNewFinding = {},
                            onOpenProgram = {}, onNewProgram = {},
                        )
                    }
                }
            }
        } finally {
            Lang.current = "en"
        }
    }

    @Test
    fun findingEditScreen_newFinding_arabicRtl() {
        val dir = tempDir()
        val programs = BugBountyProgramStore(File(dir, "bb_programs.json"))
        programs.save(
            com.cyberos.app.data.BugBountyProgram(
                id = 1L, name = "Example.com", platform = "HackerOne",
                url = "https://hackerone.com/example", scopeSummary = "*.example.com",
                createdAt = 1_000L,
            )
        )
        val state = BugBountyState(
            programs,
            BugBountyFindingStore(File(dir, "bb_findings.json")),
            BugBountyAssetStore(File(dir, "bb_assets.json")),
        )
        Lang.current = "ar"
        try {
            paparazzi.snapshot {
                CyberTheme {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        FindingEditScreen(state = state, findingId = 0L, onBack = {})
                    }
                }
            }
        } finally {
            Lang.current = "en"
        }
    }

    @Test
    fun bugBountyScreen_longText_arabicRtl() {
        // Extreme-length content: clipping/overflow behavior under RTL, pinned timestamps.
        val dir = tempDir()
        val programs = BugBountyProgramStore(File(dir, "bb_programs.json"))
        val findings = BugBountyFindingStore(File(dir, "bb_findings.json"))
        val assets = BugBountyAssetStore(File(dir, "bb_assets.json"))
        programs.save(
            com.cyberos.app.data.BugBountyProgram(
                id = 1L, name = "Example.com Very Long Program Name That Keeps Going", platform = "HackerOne",
                url = "https://hackerone.com/example", scopeSummary = "*.example.com",
                createdAt = 1_000L,
            )
        )
        findings.save(
            BugBountyFinding(
                id = 1L, programId = 1L,
                title = "ثغرة IDOR خطيرة جداً في نقطة النهاية الخاصة بالطلبات تسمح بالوصول الكامل غير المصرّح به إلى بيانات جميع المستخدمين الآخرين",
                vulnerabilityType = "IDOR", severity = "Critical", status = "Draft",
                endpoint = "/api/v1/organizations/{org_id}/users/{user_id}/private/documents/{doc_id}/download",
                cwe = "CWE-639", createdAt = 1_000L, updatedAt = 2_000L,
            )
        )
        findings.save(
            BugBountyFinding(
                id = 2L, programId = 1L,
                title = "Reflected XSS في صفحة البحث",
                vulnerabilityType = "XSS", severity = "Medium", status = "Submitted",
                endpoint = "/search?q=", cwe = "CWE-79",
                createdAt = 1_000L, updatedAt = 1_000L,
            )
        )
        val state = BugBountyState(programs, findings, assets)
        Lang.current = "ar"
        try {
            paparazzi.snapshot {
                CyberTheme {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        BugBountyScreen(
                            state = state,
                            onBack = {}, onOpenFinding = {}, onNewFinding = {},
                            onOpenProgram = {}, onNewProgram = {},
                        )
                    }
                }
            }
        } finally {
            Lang.current = "en"
        }
    }
}
