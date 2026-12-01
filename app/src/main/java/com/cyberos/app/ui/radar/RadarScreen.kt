package com.cyberos.app.ui.radar

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cyberos.app.data.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadarScreen(repo: RadarRepository, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var feed by remember { mutableStateOf(repo.cached()) }
    var status by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var hasToken by remember { mutableStateOf(repo.hasToken()) }
    var tokenInput by remember { mutableStateOf("") }

    fun refresh() {
        if (loading) return
        loading = true
        scope.launch {
            when (val r = repo.refresh()) {
                is RadarLoad.Ok -> { feed = r.feed; status = null }
                is RadarLoad.Error -> { if (r.cached != null) feed = r.cached; status = r.message }
            }
            loading = false
        }
    }
    LaunchedEffect(hasToken) { if (hasToken) refresh() }

    fun open(url: String) {
        if (url.startsWith("https://")) runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Radar") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
            actions = { if (hasToken) TextButton(onClick = { refresh() }, enabled = !loading) { Text(if (loading) "..." else "Refresh") } }
        )
    }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!hasToken) {
                Text("Paste the read-only token for the private radar-data repo. It is stored encrypted on this device.")
                OutlinedTextField(value = tokenInput, onValueChange = { tokenInput = it }, label = { Text("Token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(onClick = { repo.saveToken(tokenInput); tokenInput = ""; hasToken = repo.hasToken() }, enabled = tokenInput.isNotBlank()) { Text("Save") }
            }
            status?.let { Text("Update failed: $it" + if (feed != null) " (showing saved copy)" else "", color = MaterialTheme.colorScheme.error) }
            val f = feed
            if (f == null) {
                if (hasToken && !loading) Text("No data yet.")
            } else {
                Text("Last run: ${f.lastRun}", style = MaterialTheme.typography.labelMedium)
                Text(
                    "Sources ${f.sourcesTotal - f.sourcesFailed}/${f.sourcesTotal} ok" +
                        if (f.failedIds.isNotEmpty()) ", failed: ${f.failedIds.joinToString()}" else "",
                    color = if (f.sourcesFailed > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                if (f.changes.isNotEmpty()) {
                    Header("What changed")
                    f.changes.forEach { Text("${it.source}: +${it.added} / -${it.gone}  ${it.note}") }
                }
                Header("Programmes")
                f.queue.forEach { q ->
                    RadarCard("${q.id} ${q.title}", "${q.platform} | ${q.payout}", listOf(q.fit, q.dupCheck)) { open(q.sourceUrl) }
                }
                Header("Advisory queue")
                f.queueB.forEach { a ->
                    RadarCard("${a.id} ${a.entity}", "${a.cls} | ${a.payout}", listOf(a.why, a.dup)) { open(a.url) }
                }
                Header("WordPress candidates")
                f.wp.forEach { w ->
                    RadarCard(w.name, "${w.version} | ${w.installs} installs", listOf(w.dup)) { open(w.url) }
                }
                Header("Silent-fix hints")
                f.silentFix.forEach { s ->
                    RadarCard("${s.repo} ${s.tag}", s.date, listOf(s.hints)) { open(s.url) }
                }
                if (f.bench.isNotEmpty()) {
                    Header("Benchmark")
                    f.bench.forEach { Text("${it.first}: ${it.second}") }
                }
            }
            Spacer(Modifier.height(24.dp))
            if (hasToken) TextButton(onClick = { repo.clearToken(); hasToken = false; feed = repo.cached() }) { Text("Remove token") }
        }
    }
}

@Composable
private fun Header(t: String) {
    Spacer(Modifier.height(6.dp))
    Text(t, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun RadarCard(title: String, sub: String, lines: List<String>, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(sub, style = MaterialTheme.typography.labelMedium)
            lines.filter { it.isNotBlank() }.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
