package com.cyberos.app

import com.cyberos.app.data.Backup
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupValidateTest {

    private fun validV3(): JSONObject = JSONObject().apply {
        put("app", "CyberOS")
        put("version", 3)
        put("notes", JSONArray("""[{"id":1,"title":"t","body":"b","tags":[]}]"""))
        put("flashcards", JSONArray("[]"))
        put("methodologies", JSONArray("[]"))
        put("progress", JSONObject("""{"xp":10}"""))
        put("tasks", JSONArray("[]"))
        put("projects", JSONArray("[]"))
        put("files", JSONObject().apply { put("bb_programs.json", "[]") })
        put("prefs_bb_checklists", JSONObject())
    }

    @Test fun validBackupPasses() {
        assertTrue(Backup.validate(validV3()))
    }

    @Test fun corruptNotesSectionRejected() {
        // replaceAll would swallow this into an empty, persisted notes store;
        // validate must reject the whole backup before any mutation.
        val root = validV3().apply { put("notes", JSONArray("""[{"title":"no id"}]""")) }
        assertFalse(Backup.validate(root))
    }

    @Test fun missingSectionRejected() {
        val root = validV3().apply { remove("flashcards") }
        assertFalse(Backup.validate(root))
    }

    @Test fun unknownVersionRejected() {
        val root = validV3().apply { put("version", 99) }
        assertFalse(Backup.validate(root))
    }

    @Test fun corruptExtraFileRejected() {
        val root = validV3().apply {
            put("files", JSONObject().apply { put("bb_findings.json", "{not json") })
        }
        assertFalse(Backup.validate(root))
    }

    @Test fun v1WithoutTasksPasses() {
        val root = validV3().apply {
            put("version", 1)
            remove("tasks"); remove("projects"); remove("files")
            remove("prefs_bb_checklists")
        }
        assertTrue(Backup.validate(root))
    }
}
