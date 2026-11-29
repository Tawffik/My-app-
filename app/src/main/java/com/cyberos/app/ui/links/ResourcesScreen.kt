package com.cyberos.app.ui.links

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cyberos.app.data.*
import com.cyberos.app.ui.EmptyState
import com.cyberos.app.ui.lang.Lang

private fun sectionTitle(s: String) = when (s) {
    "Mine" -> Lang.t("My sites and repos", "مواقعي ومستودعاتي")
    "Labs" -> Lang.t("Labs and training", "المعامل والتدريب")
    "Learning" -> Lang.t("Learning paths", "مسارات التعلم")
    "Platforms" -> Lang.t("Platforms", "المنصات")
    "Programs" -> Lang.t("Program directories", "أدلة البرامج")
    "Research" -> Lang.t("Research and tools", "أبحاث وأدوات")
    else -> s
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResourcesScreen(snapshot: ResourcesSnapshot, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    val groups = remember(snapshot, query) {
        val q = query.trim().lowercase()
        val f = if (q.isEmpty()) snapshot.entries else snapshot.entries.filter {
            it.title.lowercase().contains(q) || it.note.lowercase().contains(q) || it.url.lowercase().contains(q)
        }
        ResourcesCodec.grouped(f)
    }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(Lang.t("Resources", "المصادر")) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } }
        )
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                label = { Text(Lang.t("Search resources", "بحث في المصادر")) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            )
            Text(
                Lang.t("Links checked with GET", "روابط تم فحصها") +
                    (if (snapshot.generatedAt.isNotBlank()) " · ${snapshot.generatedAt}" else "") +
                    " · " + Lang.t("A platform listing is not an active program: read scope first.", "وجود المنصة لا يعني برنامجا نشطا: اقرأ النطاق أولا."),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            if (groups.isEmpty()) {
                EmptyState(if (snapshot.entries.isEmpty()) Lang.t("No resources bundled.", "لا توجد مصادر.") else Lang.t("Nothing matches.", "لا نتائج."))
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    groups.forEach { (section, list) ->
                        item(key = "h-$section") {
                            Text("${sectionTitle(section)} (${list.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                        }
                        items(list.size, key = { "$section-${list[it].url}" }) { i ->
                            val e = list[i]
                            Card(Modifier.fillMaxWidth().clickable { BrowserLauncher.open(ctx, e.url) }) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(e.title, style = MaterialTheme.typography.titleSmall)
                                    Text(BlogsLinksFilter.host(e.url) + " · " + (if (ResourcesCodec.isVerified(e)) "HTTP ${e.status} ${e.checked}" else Lang.t("unverified", "غير مؤكد")),
                                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (e.note.isNotBlank()) Text(e.note, style = MaterialTheme.typography.bodySmall)
                                    Text(Lang.t("From: ", "المصدر: ") + e.source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
