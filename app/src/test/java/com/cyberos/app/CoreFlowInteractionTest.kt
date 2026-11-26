package com.cyberos.app

import android.content.Context
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ApplicationProvider
import com.cyberos.app.data.Backup
import com.cyberos.app.data.BugBountyAssetStore
import com.cyberos.app.data.BugBountyFinding
import com.cyberos.app.data.BugBountyFindingStore
import com.cyberos.app.data.BugBountyProgramStore
import com.cyberos.app.data.BugBountyState
import com.cyberos.app.data.Note
import com.cyberos.app.data.NoteStore
import com.cyberos.app.data.ProjectStore
import com.cyberos.app.data.TaskStore
import com.cyberos.app.flashcards.Flashcard
import com.cyberos.app.flashcards.FlashcardStore
import com.cyberos.app.flashcards.ReviewState
import com.cyberos.app.learning.ProgressState
import com.cyberos.app.learning.ProgressStore
import com.cyberos.app.methodology.MethodologyStore
import com.cyberos.app.ui.bugbounty.FindingEditScreen
import com.cyberos.app.ui.review.ReviewScreen
import com.cyberos.app.ui.theme.CyberTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Runtime interaction coverage for the remaining offline core flows:
 * backup export/import roundtrip, flashcard review session, and report
 * generation from a saved finding (button -> clipboard path).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CoreFlowInteractionTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun backup_exportThenImport_restoresAllStores() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val notes = NoteStore(ctx)
        val cards = FlashcardStore(ctx)
        val meths = MethodologyStore(ctx)
        val progress = ProgressStore(ctx)
        val tasks = TaskStore(ctx)
        val projects = ProjectStore(ctx)

        notes.save(Note(id = 9501L, title = "roundtrip note", body = "body with [[link]]", tags = listOf("t1"), folder = "inbox"))
        cards.save(Flashcard(id = 9001L, topicId = null, question = "q?", answer = "a!", dueAt = 0L))

        val out = File(ctx.cacheDir, "roundtrip-backup.json")
        if (out.exists()) out.delete()
        val authority = "test.backup"
        val provider = object : android.content.ContentProvider() {
                override fun onCreate() = true
                override fun openFile(uri: android.net.Uri, mode: String): android.os.ParcelFileDescriptor =
                    if (mode == "r")
                        android.os.ParcelFileDescriptor.open(out, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
                    else
                        android.os.ParcelFileDescriptor.open(out, android.os.ParcelFileDescriptor.MODE_CREATE or android.os.ParcelFileDescriptor.MODE_WRITE_ONLY or android.os.ParcelFileDescriptor.MODE_TRUNCATE)
                override fun query(p0: android.net.Uri, p1: Array<out String>?, p2: String?, p3: Array<out String>?, p4: String?) = null
                override fun getType(p0: android.net.Uri) = "application/json"
                override fun insert(p0: android.net.Uri, p1: android.content.ContentValues?) = null
                override fun delete(p0: android.net.Uri, p1: String?, p2: Array<out String>?) = 0
                override fun update(p0: android.net.Uri, p1: android.content.ContentValues?, p2: String?, p3: Array<out String>?) = 0
            }
        provider.attachInfo(ctx, android.content.pm.ProviderInfo().apply {
            this.authority = "test.backup"
            this.packageName = ctx.packageName
            this.grantUriPermissions = true
            this.exported = true
        })
        org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(authority, provider)
        val uri = Uri.parse("content://$authority/backup.json")
        val exported = Backup.export(ctx, uri, notes, cards, meths, progress, tasks, projects)
        assertTrue("export should succeed", exported)
        // Robolectric stores content:// stream bytes internally; verify through the resolver
        val written = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        assertTrue("exported bytes should be non-empty", written != null && written.isNotEmpty())

        // Wipe, then import from the file just written
        notes.replaceAll("[]")
        cards.replaceAll("[]")
        assertTrue(notes.all().isEmpty())
        val imported = Backup.import(ctx, uri, notes, cards, meths, progress, tasks, projects)
        assertTrue("import should succeed", imported)

        val note = notes.all().single { it.title == "roundtrip note" }
        assertEquals("body with [[link]]", note.body)
        val card = cards.all().single { it.id == 9001L }
        assertEquals("q?", card.question)
        assertEquals("a!", card.answer)
    }

    @Test
    fun review_showAnswerThenGrade_updatesCardInRealStore() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val cardStore = FlashcardStore(ctx)
        cardStore.replaceAll("[]")
        cardStore.save(Flashcard(id = 9101L, topicId = null, question = "What is IDOR?", answer = "Broken object level authorization", dueAt = 0L))
        val review = ReviewState(cardStore)
        val progress = ProgressState(ProgressStore(ctx))

        compose.setContent { CyberTheme { ReviewScreen(review = review, progress = progress) } }
        compose.waitForIdle() // LaunchedEffect triggers review.start()

        compose.onNodeWithText("Show answer").performClick()
        compose.onNodeWithText("Good").performClick()
        compose.waitForIdle()

        val updated = cardStore.all().single { it.id == 9101L }
        assertTrue("graded card should be scheduled into the future", updated.dueAt > System.currentTimeMillis() - 60_000)
        assertEquals(1, updated.reps)
        assertEquals(1, review.reviewedCount)
        assertTrue("session should complete after the only card", review.done)
    }

    @Test
    fun findingReport_copyButtonPutsGeneratedMarkdownOnClipboard() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val findingStore = BugBountyFindingStore(ctx)
        val state = BugBountyState(BugBountyProgramStore(ctx), findingStore, BugBountyAssetStore(ctx))
        val id = state.upsertFinding(
            BugBountyFinding(
                id = 0L, programId = 0L, title = "Clipboard report check",
                vulnerabilityType = "IDOR", severity = "High", status = "Confirmed",
                asset = "api.example.com", cwe = "CWE-639", cvssScore = "7.5",
                attackChain = "Observed IDOR | CONFIRMED\nPrivesc | NOT EXECUTED"
            )
        )
        var clipboardText: String? = null
        val fakeClipboard = object : androidx.compose.ui.platform.ClipboardManager {
            override fun getText(): androidx.compose.ui.text.AnnotatedString? = null
            override fun setText(annotatedString: androidx.compose.ui.text.AnnotatedString) {
                clipboardText = annotatedString.text
            }
        }
        compose.setContent {
            CompositionLocalProvider(LocalClipboardManager provides fakeClipboard) {
                CyberTheme {
                    FindingEditScreen(state = state, findingId = id, onBack = {})
                }
            }
        }
        compose.onNodeWithText("Copy Markdown Report").performScrollTo().performClick()
        compose.waitForIdle()

        val md = clipboardText
        assertTrue("clipboard should receive the report", !md.isNullOrBlank())
        checkNotNull(md)
        assertTrue(md.contains("Clipboard report check"))
        assertTrue(md.contains("CWE-639"))
        assertTrue(md.contains("CONFIRMED"))
        assertTrue(md.contains("NOT EXECUTED"))
    }
}
