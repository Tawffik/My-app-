package com.cyberos.app

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.cyberos.app.data.Backup
import com.cyberos.app.data.Note
import com.cyberos.app.data.NoteStore
import com.cyberos.app.data.ProjectStore
import com.cyberos.app.data.TaskStore
import com.cyberos.app.flashcards.FlashcardStore
import com.cyberos.app.learning.ProgressStore
import com.cyberos.app.methodology.MethodologyStore
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Backup import edge cases beyond the happy-path roundtrip:
 * older backup versions, malformed payloads, empty files, unsupported versions.
 * Documents actual behavior - import is all-or-nothing only for parse failures.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupEdgeCaseTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    private fun stores() = BackupStores(
        notes = NoteStore(ctx),
        cards = FlashcardStore(ctx),
        meths = MethodologyStore(ctx),
        progress = ProgressStore(ctx),
        tasks = TaskStore(ctx),
        projects = ProjectStore(ctx),
    )

    private data class BackupStores(
        val notes: NoteStore, val cards: FlashcardStore, val meths: MethodologyStore,
        val progress: ProgressStore, val tasks: TaskStore, val projects: ProjectStore,
    )

    private fun import(s: BackupStores, file: File) =
        Backup.import(ctx, Uri.fromFile(file), s.notes, s.cards, s.meths, s.progress, s.tasks, s.projects)

    private fun export(s: BackupStores, file: File) =
        Backup.export(ctx, Uri.fromFile(file), s.notes, s.cards, s.meths, s.progress, s.tasks, s.projects)

    @Test
    fun import_v2Backup_withoutV3FilesOrPrefs_restores() {
        val s = stores()
        s.notes.save(Note(id = 1L, title = "IDOR notes", body = "check object ids", createdAt = 1L, updatedAt = 1L))
        val exported = File(ctx.cacheDir, "backup-full.json")
        assertTrue(export(s, exported))

        // Downgrade to a v2-shaped payload: drop the v3-only keys.
        val root = JSONObject(exported.readText())
        root.put("version", 2)
        root.remove("files")
        root.remove("prefs_bb_checklists")
        val v2File = File(ctx.cacheDir, "backup-v2.json")
        v2File.writeText(root.toString())

        val s2 = stores()
        s2.notes.replaceAll("[]")
        assertEquals(0, s2.notes.all().size)

        assertTrue(import(s2, v2File))
        val restored = s2.notes.all()
        assertEquals(1, restored.size)
        assertEquals("IDOR notes", restored[0].title)
    }

    @Test
    fun import_malformedJson_returnsFalse_preservesExistingData() {
        val s = stores()
        s.notes.save(Note(id = 1L, title = "keep me", body = "x", createdAt = 1L, updatedAt = 1L))
        val bad = File(ctx.cacheDir, "backup-bad.json")
        bad.writeText("{ not json at all ,")
        assertFalse(import(s, bad))
        assertEquals("existing data must survive a failed import", 1, s.notes.all().size)
    }

    @Test
    fun import_emptyFile_returnsFalse() {
        val s = stores()
        val empty = File(ctx.cacheDir, "backup-empty.json")
        empty.writeText("")
        assertFalse(import(s, empty))
    }

    @Test
    fun import_unsupportedVersion_rejected() {
        val s = stores()
        val future = File(ctx.cacheDir, "backup-v99.json")
        future.writeText(JSONObject().put("app", "CyberOS").put("version", 99).toString())
        assertFalse(import(s, future))
    }

    @Test
    fun import_v3FilesBlock_writesStoreFiles() {
        val s = stores()
        val payload = JSONObject()
            .put("app", "CyberOS")
            .put("version", 3)
            .put("notes", "[]").put("flashcards", "[]").put("methodologies", "[]")
            .put("files", JSONObject().put("bb_findings.json", "[{\"id\":7,\"title\":\"imported\"}]"))
        val f = File(ctx.cacheDir, "backup-v3.json")
        f.writeText(payload.toString())
        assertTrue(import(s, f))
        val written = File(ctx.filesDir, "bb_findings.json")
        assertTrue(written.exists())
        assertTrue(written.readText().contains("imported"))
    }
}
