package com.cyberos.app.ui.links

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cyberos.app.data.*
import com.cyberos.app.ui.EmptyState
import com.cyberos.app.ui.lang.Lang

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlogsLinksScreen(snapshot: BlogsLinksSnapshot, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var tab by remember { mutableStateOf<BlogLinkKind?>(null) }
    var query by remember { mutableStateOf("") }
    var prio by remember { mutableStateOf("") }
    val ranked = remember(snapshot) { BlogsLinksRank.rank(snapshot.entries) }
    val shown = remember(ranked, tab, query, prio) {
        val keep = BlogsLinksFilter.apply(snapshot.entries, tab, query, prio).map { it.url }.toSet()
        ranked.filter { it.entry.url in keep }
    }
    val blogs = snapshot.entries.count { it.kind == BlogLinkKind.BLOG }
    val links = snapshot.entries.size - blogs

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(Lang.t("Blogs and Links", "المدونات والروابط")) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } }
        )
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                label = { Text(Lang.t("Search title, source, topic", "بحث بالعنوان أو المصدر")) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(tab == null, { tab = null }, label = { Text("${Lang.t("All", "الكل")} ${snapshot.entries.size}") })
                FilterChip(tab == BlogLinkKind.BLOG, { tab = BlogLinkKind.BLOG }, label = { Text("${Lang.t("Blogs", "مدونات")} $blogs") })
                FilterChip(tab == BlogLinkKind.LINK, { tab = BlogLinkKind.LINK }, label = { Text("${Lang.t("Links", "روابط")} $links") })
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("S", "A", "B").forEach { p ->
                    FilterChip(prio == p, { prio = if (prio == p) "" else p }, label = { Text(p) })
                }
            }
            if (snapshot.entries.isNotEmpty()) {
                Text(
                    Lang.t("Read-only copy of your Notion libraries", "نسخة للقراءة فقط من مكتباتك في Notion") +
                        (if (snapshot.generatedAt.isNotBlank()) " · ${snapshot.generatedAt}" else ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
            if (shown.isEmpty()) {
                EmptyState(
                    if (snapshot.entries.isEmpty()) Lang.t("No blogs or links bundled yet.", "لا توجد مدونات أو روابط بعد.")
                    else Lang.t("Nothing matches.", "لا نتائج.")
                )
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(shown, key = { it.entry.url }) { r ->
                        val e = r.entry
                        Card(Modifier.fillMaxWidth().clickable { BrowserLauncher.open(ctx, e.url) }) {
                            Column(Modifier.padding(12.dp)) {
                                Text("#${r.rank}  ${e.title}", style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                val meta = listOfNotNull(
                                    if (e.own) Lang.t("Mine", "لي") else null,
                                    e.priority.ifBlank { null },
                                    e.source.ifBlank { BlogsLinksFilter.host(e.url) },
                                    e.category.ifBlank { null }
                                ).joinToString(" · ")
                                Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(Lang.t("Why: ", "السبب: ") + r.reasons.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                if (e.summary.isNotBlank()) {
                                    Text(e.summary, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
