package com.cyberos.app.ui.spaces

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cyberos.app.data.SpaceEntry
import com.cyberos.app.data.SpacesCodec
import com.cyberos.app.data.SpacesSnapshot
import com.cyberos.app.ui.EmptyState
import com.cyberos.app.ui.lang.Lang

/** Spaces hub: bundled inventory of the owner's Muse Spaces, grouped,
 *  with dated status per space. Detail is the same screen with [detail]
 *  set (Destination.SpaceDetail); counters are snapshot-dated, not live. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpacesScreen(
    snapshot: SpacesSnapshot,
    detail: SpaceEntry? = null,
    onOpen: (String) -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val groups = remember(snapshot, query) {
        val q = query.trim().lowercase()
        val f = if (q.isEmpty()) snapshot.spaces else snapshot.spaces.filter {
            it.name.lowercase().contains(q) || it.slug.contains(q) ||
                it.group.lowercase().contains(q) || it.status.lowercase().contains(q)
        }
        SpacesCodec.grouped(f)
    }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(detail?.name ?: Lang.t("Spaces", "المساحات")) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        )
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (detail != null) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(detail.slug, style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary)
                    Text(detail.group, style = MaterialTheme.typography.titleMedium)
                    if (detail.status.isNotBlank())
                        Text(detail.status, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        Lang.t("Snapshot ", "لقطة ") + snapshot.generatedAt + " · " + snapshot.source,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    label = { Text(Lang.t("Search spaces", "بحث في المساحات")) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                )
                Text(
                    Lang.t("Inventory snapshot ", "لقطة جرد ") + snapshot.generatedAt +
                        " · ${snapshot.spaces.size} " + Lang.t("spaces", "مساحة"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
                if (groups.isEmpty()) {
                    EmptyState(
                        if (snapshot.spaces.isEmpty()) Lang.t("No spaces bundled.", "لا توجد مساحات.")
                        else Lang.t("Nothing matches.", "لا نتائج.")
                    )
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        groups.forEach { (group, list) ->
                            item(key = "h-$group") {
                                Text("$group (${list.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(top = 8.dp))
                            }
                            items(list.size, key = { list[it].slug }) { i ->
                                val e = list[i]
                                Card(Modifier.fillMaxWidth().clickable { onOpen(e.slug) }) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text(e.name, style = MaterialTheme.typography.titleSmall)
                                        Text(e.slug, style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary)
                                        if (e.status.isNotBlank())
                                            Text(e.status, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
