package com.cyberos.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Offline search UI. Drives SearchController; all logic stays in the controller.
 * Not compiled yet: check Material3 imports against the app's existing Compose deps.
 * onOpen receives Doc.id ("note:<id>" for notes), the caller routes to the right screen.
 */
@Composable
fun SearchScreen(controller: SearchController, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    var state by remember { mutableStateOf(controller.state) }

    // Drive debounce: tick every 50 ms while the screen is shown.
    LaunchedEffect(controller) {
        while (true) {
            if (controller.tick(System.currentTimeMillis())) state = controller.state
            delay(50)
        }
    }

    Column(modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it; controller.onQueryChanged(it, System.currentTimeMillis()) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Search notes and library (tag:xss folder:recon)") }
        )
        Spacer(Modifier.height(12.dp))
        when (val s = state) {
            is SearchState.Recent -> {
                Text("Recent", style = MaterialTheme.typography.labelLarge)
                DocList(s.items, onOpen)
            }
            is SearchState.Results -> DocList(s.hits.map { it.doc }, onOpen)
            is SearchState.NoResults -> Text("No results for \"${s.query}\"")
        }
    }
}

@Composable
private fun DocList(docs: List<Doc>, onOpen: (String) -> Unit) {
    LazyColumn {
        items(docs, key = { it.id }) { d ->
            Column(Modifier.fillMaxWidth().clickable { onOpen(d.id) }.padding(vertical = 8.dp)) {
                Text(d.title, style = MaterialTheme.typography.titleMedium)
                if (d.folder.isNotEmpty()) Text(d.folder, style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider()
        }
    }
}
