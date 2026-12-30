package com.cyberos.app.data

import android.content.Context
import com.cyberos.app.flashcards.FlashcardStore
import com.cyberos.app.learning.CustomPathStore
import com.cyberos.app.methodology.MethodologyStore

/**
 * AppContainer — manual DI root (Hilt rejected: codegen weight for a
 * single-module app). Owns file-backed stores and registers every one in
 * [registry] at creation, so backup import reload can never forget a store.
 *
 * Migration: CyberOSApp replaces remember{ Store(appCtx) } blocks with
 * container fields one feature at a time; behavior unchanged.
 */
class AppContainer(context: Context) {
    private val appCtx = context.applicationContext
    val registry = StoreRegistry()

    val noteStore = NoteStore(appCtx).also { registry.register("notes") { it.reloadFromDisk() } }
    val cardStore = FlashcardStore(appCtx).also {
        it.ensureSeeded(); registry.register("flashcards") { it.reloadFromDisk() }
    }
    val methStore = MethodologyStore(appCtx).also {
        it.ensureSeeded(); registry.register("methodologies") { it.reloadFromDisk() }
    }
    val taskStore = TaskStore(appCtx).also { registry.register("tasks") { it.reloadFromDisk() } }
    val projectStore = ProjectStore(appCtx).also { registry.register("projects") { it.reloadFromDisk() } }
    val customPathStore = CustomPathStore(appCtx).also {
        registry.register("customPaths") { it.reloadFromDisk() }
    }
    val researchItemStore = ResearchItemStore(appCtx).also {
        registry.register("researchItems") { it.reloadFromDisk() }
    }
    val researchSourceStore = ResearchSourceStore(appCtx).also {
        it.ensureSeeded(); registry.register("researchSources") { it.reloadFromDisk() }
    }
    val sourceSyncStore = SourceSyncStore(appCtx).also {
        registry.register("sourceSync") { it.reloadFromDisk() }
    }
    val localLibraryStore = LocalLibraryStore(appCtx).also {
        registry.register("localLibrary") { it.reloadFromDisk() }
    }
    val bbProgramStore = BugBountyProgramStore(appCtx).also {
        registry.register("bbPrograms") { it.reloadFromDisk() }
    }
    val bbFindingStore = BugBountyFindingStore(appCtx).also {
        registry.register("bbFindings") { it.reloadFromDisk() }
    }
    val bbAssetStore = BugBountyAssetStore(appCtx).also {
        registry.register("bbAssets") { it.reloadFromDisk() }
    }
    val chatArchiveStore = ChatArchiveStore(appCtx).also {
        registry.register("chatArchive") { it.reloadFromDisk() }
    }
    val councilStore = CouncilStore(appCtx).also {
        registry.register("council") { it.reloadFromDisk() }
    }

    /** Backup-import reload: every registered store, failures named. */
    fun reloadAllStores(): List<String> = registry.reloadAll()
}
