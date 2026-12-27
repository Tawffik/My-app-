package com.cyberos.app.ui.system

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cyberos.app.data.SnapshotImport
import com.cyberos.app.data.SystemEndpoint
import com.cyberos.app.data.SystemFileState
import com.cyberos.app.data.SystemRepository
import com.cyberos.app.data.SystemStage
import com.cyberos.app.ui.lang.Lang
import com.cyberos.app.ui.theme.CyberAccentText
import com.cyberos.app.ui.theme.CyberDangerText

/**
 * The system board: what every stage of the pipeline is doing, and where it points, exactly as the
 * harness wrote it into one snapshot file. Offline-first like the radar screen: the app does not
 * reach a sandbox, does not start or stop a stage, and shows nothing it cannot attribute to the file.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SystemScreen(loaded: SystemRepository.Loaded, onBack: () -> Unit, onImported: () -> Unit) {
    val ctx = LocalContext.current
    var importMessage by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val ok = SnapshotImport.import(
                ctx, uri, "system", "system_snapshot.json", "system_manifest.json"
            )
            importMessage = if (ok) Lang.t("Snapshot imported.", "اللقطة اتستوردت.") else Lang.t("That file was not a snapshot. Nothing was replaced.", "الملف ده مش لقطة. محصلش تغيير.")
            if (ok) onImported()
        }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(Lang.t("System", "System")) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
            actions = {
                IconButton(onClick = { picker.launch(arrayOf("application/json", "text/plain", "*/*")) }) {
                    Icon(Icons.Filled.Add, contentDescription = Lang.t("Import snapshot", "استيراد لقطة"))
                }
            }
        )
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            when (loaded.state) {
                SystemFileState.TAMPERED -> Banner(Lang.t("The file no longer matches its pinned hash. Nothing from it is shown.", "الملف اتغيّر عن بصمته. مش هيتعرض منه حاجة."), true)
                SystemFileState.EXPIRED -> Banner(Lang.t("Snapshot older than 72 h. Ask the harness for a new one.", "اللقطة أقدم من 72 ساعة. اطلب لقطة جديدة من الـ harness."), true)
                SystemFileState.STALE -> Banner(Lang.t("Snapshot older than 24 h.", "اللقطة أقدم من 24 ساعة."), false)
                else -> {}
            }
            importMessage?.let { Banner(it, false) }

            if (loaded.state == SystemFileState.EMPTY || loaded.state == SystemFileState.TAMPERED) {
                EmptyBoard(onPick = { picker.launch(arrayOf("application/json", "text/plain", "*/*")) })
            } else {
                val s = loaded.snapshot
                Text(
                    Lang.t(
                        "${s.running} running · ${s.stopped} stopped or failed · ${s.stages.size} stages\n${s.generatedAt}${if (s.mode.isBlank()) "" else " · ${s.mode}"}",
                        "${s.running} شغال · ${s.stopped} واقف أو فشل · ${s.stages.size} مرحلة\n${s.generatedAt}${if (s.mode.isBlank()) "" else " · ${s.mode}"}"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(16.dp, 8.dp)
                )
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(s.stages, key = { it.id }) { stage -> StageCard(stage) }
                    if (s.endpoints.isNotEmpty()) {
                        item { SectionTitle(Lang.t("Where it points", "مربوط على إيه")) }
                        items(s.endpoints, key = { "ep-" + it.name }) { ep -> EndpointRow(ep) }
                    }
                    if (s.notes.isNotBlank()) {
                        item { SectionTitle(Lang.t("Notes from the harness", "ملاحظات من الـ harness")) }
                        item { Text(s.notes, style = MaterialTheme.typography.bodySmall) }
                    }
                    item {
                        Text(
                            Lang.t(
                                "Read-only: this board reports the pipeline. Starting or stopping a stage needs a running endpoint and a token, and neither exists yet.",
                                "الشاشة دي بتقرا بس. تشغيل أو إيقاف أي مرحلة محتاج endpoint شغّال وtoken، والاتنين لسه مش موجودين."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 16.dp, bottom = 24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun StageCard(stage: SystemStage) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stageTitle(stage.id), style = MaterialTheme.typography.titleSmall)
                StateChip(stage.state)
            }
            if (stage.count >= 0) {
                Text(
                    "${stage.count} ${stage.unit}".trim(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (stage.summary.isNotBlank()) Text(stage.summary, style = MaterialTheme.typography.bodySmall)
            if (stage.detail.isNotBlank()) Text(stage.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (stage.lastRun.isNotBlank()) {
                Text(
                    Lang.t("Last run: ${stage.lastRun}", "آخر تشغيل: ${stage.lastRun}"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StateChip(state: String) {
    val (bg, fg) = when (state) {
        "running" -> MaterialTheme.colorScheme.primaryContainer to CyberAccentText
        "idle" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        "failed", "blocked" -> MaterialTheme.colorScheme.errorContainer to CyberDangerText
        "stopped" -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
        Text(stateLabel(state), Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = fg)
    }
}

@Composable
private fun EndpointRow(ep: SystemEndpoint) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(ep.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    if (ep.reachable) Lang.t("reachable", "متوصّل") else Lang.t("not reachable", "مش متوصّل"),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (ep.reachable) CyberAccentText else CyberDangerText
                )
            }
            Text(ep.url.ifBlank { "—" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (ep.note.isNotBlank()) Text(ep.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EmptyBoard(onPick: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            Lang.t(
                "No system snapshot. The harness writes system_snapshot.json; import it here.",
                "مفيش لقطة System. الـ harness بيكتب system_snapshot.json، استوردها من هنا."
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onPick) { Text(Lang.t("Import snapshot", "استيراد لقطة")) }
    }
}

@Composable
private fun Banner(text: String, danger: Boolean) {
    Surface(
        color = if (danger) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text,
            Modifier.padding(12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = if (danger) CyberDangerText else MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}

private fun stageTitle(id: String): String = when (id) {
    "radar" -> Lang.t("Radar", "Radar")
    "scope" -> Lang.t("Scope", "Scope")
    "recon" -> Lang.t("Recon", "Recon")
    "bugbounty" -> Lang.t("Bug Bounty CI", "Bug Bounty CI")
    "hunt" -> Lang.t("Hunt", "Hunt")
    "artex" -> Lang.t("ARTEX", "ARTEX")
    "report" -> Lang.t("Reports", "Reports")
    "skills" -> Lang.t("Skills", "Skills")
    "knowledge" -> Lang.t("Knowledge", "Knowledge")
    else -> id
}

private fun stateLabel(state: String): String = when (state) {
    "running" -> Lang.t("running", "شغال")
    "idle" -> Lang.t("idle", "مستني")
    "stopped" -> Lang.t("stopped", "واقف")
    "failed" -> Lang.t("failed", "فشل")
    "blocked" -> Lang.t("blocked", "متعطّل")
    else -> Lang.t("unknown", "مش معروف")
}
