package com.cyberos.app.ui.radar

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cyberos.app.data.*
import com.cyberos.app.ui.EmptyState
import com.cyberos.app.ui.lang.Lang
import com.cyberos.app.ui.theme.CyberDangerText

/**
 * Target Radar. Renders a pinned, offline snapshot produced by the harness. The app never fetches
 * bounty platforms, never picks a target, and "Start hunt" only records a local stamp (not built yet:
 * the button is shown disabled with its reason until the session stamp slice lands).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadarScreen(loaded: RadarRepository.Loaded, onBack: () -> Unit, onImported: () -> Unit = {}) {
    var gate by remember { mutableStateOf("ready") }
    var open by remember { mutableStateOf<RadarTarget?>(null) }
    val ctx = LocalContext.current
    var importFailed by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val ok = SnapshotImport.import(ctx, uri, "radar", "radar_snapshot.json", "radar_manifest.json")
            importFailed = !ok
            if (ok) onImported()
        }
    }
    val shown = remember(loaded, gate) { loaded.snapshot.targets.filter { gate == "all" || it.gate == gate } }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(Lang.t("Target Radar", "Target Radar")) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } }
        )
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            when (loaded.state) {
                RadarState.TAMPERED -> Banner(Lang.t("Snapshot hash does not match the pinned manifest. Rejected.", "الملف متغيّر عن البصمة المثبّتة. تم رفضه."), true)
                RadarState.EXPIRED -> Banner(Lang.t("Snapshot is older than 72 h. Start is disabled.", "اللقطة أقدم من 72 ساعة. البدء معطّل."), true)
                RadarState.STALE -> Banner(Lang.t("Snapshot is older than 24 h.", "اللقطة أقدم من 24 ساعة."), false)
                else -> {}
            }
            if (loaded.state == RadarState.EMPTY || loaded.state == RadarState.TAMPERED) {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        if (loaded.state == RadarState.TAMPERED) Lang.t("Nothing is shown from a file that fails its pinned hash. Import a fresh snapshot.", "مش هنعرض ملف بصمته غلط. استورد لقطة جديدة.") else Lang.t("No radar snapshot yet. Import radar_snapshot.json from the harness.", "مفيش لقطة radar. استورد radar_snapshot.json من الـ harness."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { picker.launch(arrayOf("application/json", "text/plain", "*/*")) }) {
                        Text(Lang.t("Import snapshot", "استيراد لقطة"))
                    }
                    if (importFailed) {
                        Text(
                            Lang.t("That file was not a radar snapshot. Nothing was replaced.", "الملف ده مش لقطة radar. محصلش تغيير."),
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberDangerText,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            } else {
            val c = loaded.snapshot.counts
            Text(
                "${c["ready"] ?: 0} ready · ${c["conflict"] ?: 0} conflict · ${c["policy_platform_only"] ?: 0} platform-only · ${c["no_policy"] ?: 0} no policy\n${loaded.snapshot.generatedAt}",
                style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(16.dp, 8.dp)
            )
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ready" to "Ready", "policy_unreadable" to "Unreadable", "conflict" to "Conflict", "all" to "All").forEach { (k, v) ->
                    FilterChip(gate == k, { gate = k }, label = { Text(v) })
                }
            }
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shown, key = { it.key }) { t ->
                    Card(Modifier.fillMaxWidth().clickable { open = t }) {
                        Column(Modifier.padding(12.dp)) {
                            Text("${t.name}  ·  ${"%.1f".format(t.priority)}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${t.platform.uppercase()} · ${t.inScope} in / ${t.outScope} out · ${t.carveOuts} carve-outs · policy ${t.policyTextChars} chars · ${t.safeHarbor.ifBlank { "no safe-harbor info" }}",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "authz ${"%.2f".format(t.authz)} · dupe ${"%.2f".format(t.dupe)} · fit ${"%.2f".format(t.fit)}",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            }
        }
    }
    open?.let { t -> TargetSheet(t, loaded.state) { open = null } }
}

@Composable
private fun Banner(text: String, danger: Boolean) {
    Surface(color = if (danger) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Text(text, Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = if (danger) CyberDangerText else MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TargetSheet(t: RadarTarget, state: RadarState, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val checks = remember(t.key) { mutableStateListOf(false, false, false, false) }
    val labels = listOf("Read the policy", "Scope matches", "Rate limit known", "Scope file exported")
    val block = RadarCodec.huntBlock(t, state, checks.count { it })
    ModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t.name, style = MaterialTheme.typography.titleMedium)
            Text("gate: ${t.gate} · policy: ${t.policyStatus} · sha ${t.policySha.take(8)}", style = MaterialTheme.typography.labelSmall)
            if (t.gate == "conflict") {
                Text(Lang.t("Same asset is listed in and out of scope. A human decides on the platform.", "نفس الأصل داخل وخارج النطاق. القرار للإنسان على المنصة."), color = CyberDangerText)
                t.conflictExamples.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            if (t.url.isNotBlank()) OutlinedButton(onClick = { BrowserLauncher.open(ctx, t.url) }) { Text(Lang.t("Open program", "افتح البرنامج")) }
            if (t.policyUrl.isNotBlank()) OutlinedButton(onClick = { BrowserLauncher.open(ctx, t.policyUrl) }) { Text(Lang.t("Open policy", "افتح السياسة")) }
            labels.forEachIndexed { i, l ->
                Row(Modifier.fillMaxWidth().clickable { checks[i] = !checks[i] }) {
                    Checkbox(checks[i], { checks[i] = it }); Text(l, Modifier.padding(top = 12.dp))
                }
            }
            Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                Text(if (block == HuntBlock.NONE) "Start hunt (session stamp not built yet)" else "Blocked: ${block.name.lowercase().replace('_', ' ')}")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
