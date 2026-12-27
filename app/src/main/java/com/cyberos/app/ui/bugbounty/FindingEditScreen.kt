package com.cyberos.app.ui.bugbounty

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import android.widget.Toast
import com.cyberos.app.data.BugBountyFilters
import com.cyberos.app.data.BugBountyFinding
import com.cyberos.app.data.BugBountyState
import com.cyberos.app.data.FindingSeverities
import com.cyberos.app.data.FindingStatuses
import com.cyberos.app.data.FindingNextAction
import com.cyberos.app.ui.lang.Lang
import com.cyberos.report.ReportExport

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FindingEditScreen(
    state: BugBountyState,
    findingId: Long,
    prefillTitle: String = "",
    prefillVuln: String = "",
    linkedResearchId: Long = 0L,
    onBack: () -> Unit,
    onAiReview: ((title: String, reportMarkdown: String) -> Unit)? = null
) {
    val existing = if (findingId > 0) state.getFinding(findingId) else null
    var title by remember { mutableStateOf(existing?.title ?: prefillTitle) }
    var programId by remember { mutableStateOf(existing?.programId ?: 0L) }
    var vuln by remember { mutableStateOf(existing?.vulnerabilityType ?: prefillVuln.ifBlank { "Other" }) }
    var severity by remember { mutableStateOf(existing?.severity ?: "None") }
    var status by remember { mutableStateOf(existing?.status ?: "Idea") }
    var asset by remember { mutableStateOf(existing?.asset ?: "") }
    var endpoint by remember { mutableStateOf(existing?.endpoint ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var steps by remember { mutableStateOf(existing?.stepsToReproduce ?: "") }
    var impact by remember { mutableStateOf(existing?.impact ?: "") }
    var rootCause by remember { mutableStateOf(existing?.rootCause ?: "") }
    var remediation by remember { mutableStateOf(existing?.remediation ?: "") }
    var evidence by remember { mutableStateOf(existing?.evidenceNotes ?: "") }
    var cwe by remember { mutableStateOf(existing?.cwe ?: "") }
    var cvssScore by remember { mutableStateOf(existing?.cvssScore ?: "") }
    var cvssVector by remember { mutableStateOf(existing?.cvssVector ?: "") }
    var platformRating by remember { mutableStateOf(existing?.platformRating ?: "") }
    var attackChain by remember { mutableStateOf(existing?.attackChain ?: "") }
    var scopeNote by remember { mutableStateOf(existing?.scopeNote ?: "") }
    var showDelete by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    var showExport by remember { mutableStateOf(false) }
    var exportExt by remember { mutableStateOf("md") }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val f = existing
        if (uri != null && f != null) {
            val built = ReportExport.build(
                f,
                programName = state.programs.firstOrNull { it.id == f.programId }?.name ?: "",
                userVerified = true
            )
            val payload = when (exportExt) {
                "html" -> ReportExport.toHtml(built.markdown, built.fileName)
                "txt" -> ReportExport.toText(built.markdown)
                else -> built.markdown
            }
            val ok = runCatching {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            }.isSuccess
            Toast.makeText(
                ctx,
                if (ok) Lang.t("Report saved", "الـ report اتحفظ") else Lang.t("Could not write the file", "مقدرتش أكتب الملف"),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    var programMenu by remember { mutableStateOf(false) }
    var statusMenu by remember { mutableStateOf(false) }
    var severityMenu by remember { mutableStateOf(false) }
    var vulnMenu by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) }
            Text(
                if (findingId > 0) Lang.t("Edit Finding", "Edit Finding")
                else Lang.t("New Finding", "New Finding"),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f)
            )
            if (findingId > 0) {
                IconButton(onClick = { showDelete = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(Lang.t("Title", "Title")) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))

        ExposedDropdownMenuBox(expanded = programMenu, onExpandedChange = { programMenu = it }) {
            OutlinedTextField(
                value = state.programName(programId).ifBlank { Lang.t("No program", "No program") },
                onValueChange = {},
                readOnly = true,
                label = { Text(Lang.t("Program", "Program")) },
                modifier = Modifier.menuAnchor().fillMaxWidth(),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(programMenu) }
            )
            ExposedDropdownMenu(expanded = programMenu, onDismissRequest = { programMenu = false }) {
                DropdownMenuItem(
                    text = { Text(Lang.t("No program", "No program")) },
                    onClick = { programId = 0L; programMenu = false }
                )
                state.programs.forEach { p ->
                    DropdownMenuItem(
                        text = { Text(p.name) },
                        onClick = { programId = p.id; programMenu = false }
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExposedDropdownMenuBox(expanded = statusMenu, onExpandedChange = { statusMenu = it }, modifier = Modifier.weight(1f)) {
                OutlinedTextField(
                    value = status, onValueChange = {}, readOnly = true,
                    label = { Text("Status") },
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(statusMenu) }
                )
                ExposedDropdownMenu(expanded = statusMenu, onDismissRequest = { statusMenu = false }) {
                    FindingStatuses.ALL.forEach { s ->
                        DropdownMenuItem(text = { Text(s) }, onClick = { status = s; statusMenu = false })
                    }
                }
            }
            ExposedDropdownMenuBox(expanded = severityMenu, onExpandedChange = { severityMenu = it }, modifier = Modifier.weight(1f)) {
                OutlinedTextField(
                    value = severity, onValueChange = {}, readOnly = true,
                    label = { Text("Severity") },
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(severityMenu) }
                )
                ExposedDropdownMenu(expanded = severityMenu, onDismissRequest = { severityMenu = false }) {
                    FindingSeverities.ALL.forEach { s ->
                        DropdownMenuItem(text = { Text(s) }, onClick = { severity = s; severityMenu = false })
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        ExposedDropdownMenuBox(expanded = vulnMenu, onExpandedChange = { vulnMenu = it }) {
            OutlinedTextField(
                value = vuln, onValueChange = {}, readOnly = true,
                label = { Text(Lang.t("Vulnerability type", "Vulnerability type")) },
                modifier = Modifier.menuAnchor().fillMaxWidth(),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(vulnMenu) }
            )
            ExposedDropdownMenu(expanded = vulnMenu, onDismissRequest = { vulnMenu = false }) {
                BugBountyFilters.VULN_TYPES.filter { it != "All" }.forEach { v ->
                    DropdownMenuItem(text = { Text(v) }, onClick = { vuln = v; vulnMenu = false })
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.padding(12.dp)) {
                Text(Lang.t("Next action", "الخطوة الجاية"), style = MaterialTheme.typography.titleSmall)
                Text(
                    FindingNextAction.forStatus(status),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    Lang.t(
                        "Only log findings on programs you are authorized to test.",
                        "سجّل findings فقط على برامج مصرّح باختبارها."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = asset, onValueChange = { asset = it }, label = { Text("Asset") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("Endpoint") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = steps, onValueChange = { steps = it }, label = { Text("Steps to reproduce") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = impact, onValueChange = { impact = it }, label = { Text("Impact") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = rootCause, onValueChange = { rootCause = it }, label = { Text("Root cause") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = remediation, onValueChange = { remediation = it }, label = { Text("Remediation") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = evidence, onValueChange = { evidence = it }, label = { Text("Evidence notes") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = cwe, onValueChange = { cwe = it }, label = { Text("CWE") }, placeholder = { Text("CWE-639") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = cvssScore, onValueChange = { cvssScore = it }, label = { Text("CVSS 3.1") }, placeholder = { Text("7.5") }, modifier = Modifier.weight(1f), singleLine = true)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = cvssVector, onValueChange = { cvssVector = it }, label = { Text("CVSS vector") }, placeholder = { Text("CVSS:3.1/AV:N/...") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = platformRating, onValueChange = { platformRating = it }, label = { Text("Platform rating (e.g. Bugcrowd P2)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = attackChain,
            onValueChange = { attackChain = it },
            label = { Text(Lang.t("Attack chain (one step per line)", "سلسلة الهجوم (خطوة في كل سطر)")) },
            placeholder = { Text("step description | CONFIRMED\nstep not run | NOT EXECUTED") },
            supportingText = { Text(Lang.t("Steps without a CONFIRMED marker render as NOT EXECUTED.", "أي خطوة بدون علامة CONFIRMED بتظهر NOT EXECUTED.")) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = scopeNote, onValueChange = { scopeNote = it }, label = { Text(Lang.t("Scope note", "ملاحظة النطاق")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        Spacer(Modifier.height(16.dp))

        val clipboard = LocalClipboardManager.current
        Button(
            onClick = {
                if (title.isBlank()) return@Button
                val linked = (existing?.linkedResearchIds ?: emptyList()).toMutableList()
                if (linkedResearchId > 0L && linkedResearchId !in linked) linked.add(linkedResearchId)
                state.upsertFinding(
                    BugBountyFinding(
                        id = if (findingId > 0) findingId else 0L,
                        programId = programId,
                        title = title.trim(),
                        vulnerabilityType = vuln,
                        severity = severity,
                        status = status,
                        asset = asset.trim(),
                        endpoint = endpoint.trim(),
                        description = description.trim(),
                        stepsToReproduce = steps.trim(),
                        impact = impact.trim(),
                        rootCause = rootCause.trim(),
                        remediation = remediation.trim(),
                        evidenceNotes = evidence.trim(),
                        cwe = cwe.trim(),
                        cvssScore = cvssScore.trim(),
                        cvssVector = cvssVector.trim(),
                        platformRating = platformRating.trim(),
                        attackChain = attackChain.trim(),
                        scopeNote = scopeNote.trim(),
                        linkedResearchIds = linked
                    )
                )
                onBack()
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = title.isNotBlank()
        ) {
            Text(Lang.t("Save Finding", "Save Finding"))
        }
        if (findingId > 0) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val md = state.reportMarkdown(findingId)
                    if (md.isNotBlank()) {
                        clipboard.setText(AnnotatedString(md))
                        Toast.makeText(ctx, Lang.t("Report copied as Markdown", "Report copied as Markdown"), Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(Lang.t("Copy Markdown Report", "Copy Markdown Report"))
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showExport = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(Lang.t("Export report file", "صدّر الـ report كملف"))
            }
            if (onAiReview != null) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val md = state.reportMarkdown(findingId)
                        onAiReview(title.ifBlank { "Finding" }, md)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = title.isNotBlank()
                ) {
                    Text(Lang.t("AI Report Review", "AI Report Review"))
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showExport) {
        AlertDialog(
            onDismissRequest = { showExport = false },
            title = { Text(Lang.t("Export report", "صدّر الـ report")) },
            text = {
                Column {
                    Text(
                        Lang.t("The same report the app already builds, redacted and written as a file you can send.", "نفس الـ report اللي التطبيق بيبنيه، متشال منه أي سر، ويتكتب ملف تقدر تبعته."),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(12.dp))
                    listOf(
                        "md" to Lang.t("Markdown (.md)", "Markdown (.md)"),
                        "html" to Lang.t("HTML page (.html)", "صفحة HTML (.html)"),
                        "txt" to Lang.t("Plain text (.txt)", "نص عادي (.txt)")
                    ).forEach { (ext, label) ->
                        TextButton(onClick = {
                            exportExt = ext
                            val f = existing
                            if (f != null) {
                                val name = ReportExport.withExtension(
                                    ReportExport.fileName(f.title, System.currentTimeMillis()), ext
                                )
                                exportLauncher.launch(name)
                            }
                            showExport = false
                        }, modifier = Modifier.fillMaxWidth()) { Text(label) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showExport = false }) { Text(Lang.t("Cancel", "إلغاء")) } }
        )
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text(Lang.t("Delete finding?", "Delete finding?")) },
            text = { Text(Lang.t("This cannot be undone.", "This cannot be undone.")) },
            confirmButton = {
                TextButton(onClick = {
                    state.deleteFinding(findingId)
                    showDelete = false
                    onBack()
                }) { Text(Lang.t("Delete", "Delete")) }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text(Lang.t("Cancel", "Cancel")) }
            }
        )
    }
}
