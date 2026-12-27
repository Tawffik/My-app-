package com.cyberos.app.data

import android.content.Context
import android.net.Uri
import com.cyberos.app.flashcards.FlashcardStore
import com.cyberos.app.learning.ProgressStore
import com.cyberos.app.methodology.MethodologyStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Full-device backup of CyberOS local stores.
 * v1–v2: notes, cards, methodologies, progress, tasks, projects
 * v3: + research items, bug bounty programs/findings/assets, custom learning paths, checklist progress
 */
object Backup {

    const val VERSION = 3

    // Every JSON store file in filesDir except the dedicated-API stores above.
    // chats/council/research_sources were missing: "full" backup silently
    // dropped chat archive, council state and research sources.
    // API-key vault / AI settings prefs are deliberately NOT exported (secrets).
    private val EXTRA_FILES = listOf(
        "research_items.json",
        "research_sources.json",
        "bb_programs.json",
        "bb_findings.json",
        "bb_assets.json",
        "custom_learning_paths.json",
        "chats.json",
        "council.json",
        "notes.json",
        // Sync validators/checksums + local library metadata/progress.
        // Library URIs are device-scoped: after a restore on another device
        // the entries remain as a record but files must be re-picked.
        "source_sync.json",
        "local_library.json"
    )

    fun export(
        context: Context,
        uri: Uri,
        notes: NoteStore,
        cards: FlashcardStore,
        meths: MethodologyStore,
        progress: ProgressStore,
        tasks: TaskStore,
        projects: ProjectStore
    ): Boolean = try {
        val json = JSONObject().apply {
            put("app", "CyberOS")
            put("version", VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("notes", JSONArray(notes.toJson()))
            put("flashcards", JSONArray(cards.toJson()))
            put("methodologies", JSONArray(meths.toJson()))
            put("progress", progress.toJson())
            put("tasks", JSONArray(tasks.toJson()))
            put("projects", JSONArray(projects.toJson()))
            // Raw file snapshots for stores without dedicated replace APIs
            val files = JSONObject()
            EXTRA_FILES.forEach { name ->
                val f = File(context.filesDir, name)
                if (f.exists()) {
                    try {
                        files.put(name, f.readText())
                    } catch (_: Exception) {
                    }
                }
            }
            put("files", files)
            // Checklist progress lives in SharedPreferences
            try {
                val prefs = context.getSharedPreferences("bb_checklists", Context.MODE_PRIVATE)
                val prefObj = JSONObject()
                prefs.all.forEach { (k, v) -> prefObj.put(k, v.toString()) }
                put("prefs_bb_checklists", prefObj)
            } catch (_: Exception) {}
        }
        context.contentResolver.openOutputStream(uri)?.use {
            it.write(json.toString().toByteArray(Charsets.UTF_8))
        } != null
    } catch (_: Exception) {
        false
    }

    /**
     * Pure pre-flight check, run before import mutates anything.
     * Every section export() always writes must be present and parse with the
     * same strict JsonCodec parsers the stores use; a corrupt section must
     * reject the whole backup instead of emptying that store (replaceAll
     * swallows parse errors into an empty list and persists it).
     */
    fun validate(root: JSONObject): Boolean {
        val v = root.optInt("version", 1)
        if (v !in 1..3) return false
        fun section(name: String): String? = when (val s = root.opt(name)) {
            is JSONArray -> s.toString()
            is String -> s
            else -> null
        }
        return try {
            JsonCodec.parseNotes(section("notes") ?: return false)
            JsonCodec.parseFlashcards(section("flashcards") ?: return false)
            JsonCodec.parseMethodologies(section("methodologies") ?: return false)
            if (v >= 2) {
                JsonCodec.parseTasks(section("tasks") ?: return false)
                JsonCodec.parseProjects(section("projects") ?: return false)
            }
            if (root.has("progress") && root.optJSONObject("progress") == null) return false
            if (v >= 3) {
                if (root.has("prefs_bb_checklists") &&
                    root.optJSONObject("prefs_bb_checklists") == null
                ) return false
                val files = root.optJSONObject("files")
                if (root.has("files") && files == null) return false
                if (files != null) {
                    EXTRA_FILES.forEach { name ->
                        if (files.has(name)) {
                            val raw = files.opt(name) as? String ?: return false
                            // extra stores are JSON files; reject unparseable payloads
                            try { JSONObject(raw) } catch (_: Exception) { JSONArray(raw) }
                        }
                    }
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun import(
        context: Context,
        uri: Uri,
        notes: NoteStore,
        cards: FlashcardStore,
        meths: MethodologyStore,
        progress: ProgressStore,
        tasks: TaskStore,
        projects: ProjectStore
    ): Boolean {
        val text = try {
            context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() }
                ?: return false
        } catch (_: Exception) {
            return false
        }
        val root = try { JSONObject(text) } catch (_: Exception) { return false }
        // Reject corrupt backups before touching any store.
        if (!validate(root)) return false
        val v = root.optInt("version", 1)

        // Snapshot current state so a mid-apply failure rolls back instead of
        // leaving a half-imported device.
        val snapNotes = notes.toJson(); val snapCards = cards.toJson()
        val snapMeths = meths.toJson(); val snapProgress = progress.toJson()
        val snapTasks = tasks.toJson(); val snapProjects = projects.toJson()
        val snapFiles = EXTRA_FILES.associateWith { name ->
            val f = File(context.filesDir, name)
            if (f.exists()) f.readText() else null
        }
        return try {
            notes.replaceAll(root.optString("notes", "[]"))
            cards.replaceAll(root.optString("flashcards", "[]"))
            meths.replaceAll(root.optString("methodologies", "[]"))
            root.optJSONObject("progress")?.let { progress.restore(it) }
            if (v >= 2) {
                tasks.replaceAll(root.optString("tasks", "[]"))
                projects.replaceAll(root.optString("projects", "[]"))
            }
            if (v >= 3) {
                root.optJSONObject("prefs_bb_checklists")?.let { prefObj ->
                    val prefs = context.getSharedPreferences("bb_checklists", Context.MODE_PRIVATE).edit()
                    prefObj.keys().forEach { k -> prefs.putString(k, prefObj.optString(k)) }
                    prefs.apply()
                }
                val files = root.optJSONObject("files")
                if (files != null) {
                    EXTRA_FILES.forEach { name ->
                        if (files.has(name)) {
                            File(context.filesDir, name).writeText(files.getString(name))
                        }
                    }
                }
            }
            true
        } catch (_: Exception) {
            try {
                notes.replaceAll(snapNotes); cards.replaceAll(snapCards)
                meths.replaceAll(snapMeths); progress.restore(snapProgress)
                tasks.replaceAll(snapTasks); projects.replaceAll(snapProjects)
                snapFiles.forEach { (name, content) ->
                    val f = File(context.filesDir, name)
                    if (content == null) f.delete() else f.writeText(content)
                }
            } catch (_: Exception) {
            }
            false
        }
    }
}
