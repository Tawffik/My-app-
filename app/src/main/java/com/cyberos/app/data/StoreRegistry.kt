package com.cyberos.app.data

/**
 * StoreRegistry — single list of every file-backed store that must reload
 * after backup import. Before this, CyberOSApp.refreshAll hand-maintained
 * the list; a forgotten store meant its next persist overwrote the import.
 *
 * Register each store once at creation in AppContainer; refreshAll and
 * backup code iterate [reloaders] instead of naming stores again.
 */
class StoreRegistry {
    private val reloaders = mutableListOf<Pair<String, () -> Unit>>()

    fun register(name: String, reload: () -> Unit) {
        require(reloaders.none { it.first == name }) { "duplicate store: $name" }
        reloaders += name to reload
    }

    /** Names in registration order — used by backup/diagnostics. */
    fun names(): List<String> = reloaders.map { it.first }

    /** Reload all; one failing store never blocks the rest. Returns failures. */
    fun reloadAll(): List<String> = reloaders.mapNotNull { (name, reload) ->
        runCatching { reload() }.exceptionOrNull()?.let { name }
    }
}
