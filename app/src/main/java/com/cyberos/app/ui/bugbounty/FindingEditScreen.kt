package com.cyberos.app.ui.bugbounty

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import android.widget.Toast
import com.cyberos.app.data.BugBountyFilters
import com.cyberos.app.data.BugBountyFinding
import com.cyberos.app.data.BugBountyState
import com.cyberos.app.data.FindingSeverities
import com.cyberos.app.data.FindingStatuses
import com.cyberos.app.data.FindingNextAction
import com.cyberos.app.ui.lang.Lang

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
            label = { Text(Lang.t("Title", "العنوان")) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))

        ExposedDropdownMenuBox(expanded = programMenu, onExpandedChange = { programMenu = it }) {
            OutlinedTextField(
                value = state.programName(programId).ifBlank { Lang.t("No program", "بدون برنامج") },
                onValueChange = {},
                readOnly = true,
                label = { Text(Lang.t("Program", "البرنامج")) },
                modifier = Modifier.menuAnchor().fillMaxWidth(),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(programMenu) }
            )
            ExposedDropdownMenu(expanded = programMenu, onDismissRequest = { programMenu = false }) {
                DropdownMenuItem(
                    text = { Text(Lang.t("No program", "بدون برنامج")) },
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
                    label = { Text(Lang.t("Status", "الحالة")) },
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
                    label = { Text(Lang.t("Severity", "الخطورة")) },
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
                label = { Text(Lang.t("Vulnerability type", "نوع الثغرة")) },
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
        OutlinedTextField(value = asset, onValueChange = { asset = it }, textStyle = ltrStyle(), label = { Text(Lang.t("Asset", "الأصل")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, textStyle = ltrStyle(), label = { Text(Lang.t("Endpoint", "نقطة النهاية")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text(Lang.t("Description", "الوصف")) }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = steps, onValueChange = { steps = it }, label = { Text(Lang.t("Steps to reproduce", "خطوات إعادة الإنتاج")) }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = impact, onValueChange = { impact = it }, label = { Text(Lang.t("Impact", "التأثير")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = rootCause, onValueChange = { rootCause = it }, label = { Text(Lang.t("Root cause", "السبب الجذري")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = remediation, onValueChange = { remediation = it }, label = { Text(Lang.t("Remediation", "الإصلاح")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = evidence, onValueChange = { evidence = it }, label = { Text(Lang.t("Evidence notes", "ملاحظات الدليل")) }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        Spacer(Modifier.height(8.dp))
        FindingClassificationFields(
            cwe = cwe, onCweChange = { cwe = it },
            cvssScore = cvssScore, onCvssScoreChange = { cvssScore = it },
            cvssVector = cvssVector, onCvssVectorChange = { cvssVector = it },
            platformRating = platformRating, onPlatformRatingChange = { platformRating = it },
            attackChain = attackChain, onAttackChainChange = { attackChain = it },
            scopeNote = scopeNote, onScopeNoteChange = { scopeNote = it },
        )
        Spacer(Modifier.height(16.dp))

        val clipboard = LocalClipboardManager.current
        val ctx = LocalContext.current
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
            Text(Lang.t("Save Finding", "حفظ الثغرة"))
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
                Text(Lang.t("Copy Markdown Report", "نسخ تقرير Markdown"))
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
                    Text(Lang.t("AI Report Review", "مراجعة التقرير بالذكاء الاصطناعي"))
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text(Lang.t("Delete finding?", "حذف الثغرة؟")) },
            text = { Text(Lang.t("This cannot be undone.", "لا يمكن التراجع عن هذا.")) },
            confirmButton = {
                TextButton(onClick = {
                    state.deleteFinding(findingId)
                    showDelete = false
                    onBack()
                }) { Text(Lang.t("Delete", "حذف")) }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text(Lang.t("Cancel", "إلغاء")) }
            }
        )
    }
}



/** Technical values (CVSS vectors, CWE ids, endpoints) must read left-to-right even inside an RTL locale. */
@Composable
private fun ltrStyle() = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr)

/** Presentational extraction of the classification fields, for pixel testing. */
@Composable
fun FindingClassificationFields(
    cwe: String, onCweChange: (String) -> Unit,
    cvssScore: String, onCvssScoreChange: (String) -> Unit,
    cvssVector: String, onCvssVectorChange: (String) -> Unit,
    platformRating: String, onPlatformRatingChange: (String) -> Unit,
    attackChain: String, onAttackChainChange: (String) -> Unit,
    scopeNote: String, onScopeNoteChange: (String) -> Unit,
) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = cwe, onValueChange = onCweChange, textStyle = ltrStyle(), label = { Text("CWE") }, placeholder = { Text("CWE-639") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = cvssScore, onValueChange = onCvssScoreChange, textStyle = ltrStyle(), label = { Text("CVSS 3.1") }, placeholder = { Text("7.5") }, modifier = Modifier.weight(1f), singleLine = true)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = cvssVector, onValueChange = onCvssVectorChange, textStyle = ltrStyle(), label = { Text(Lang.t("CVSS vector", "متجه CVSS")) }, placeholder = { Text("CVSS:3.1/AV:N/...") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = platformRating, onValueChange = onPlatformRatingChange, textStyle = ltrStyle(), label = { Text(Lang.t("Platform rating (e.g. Bugcrowd P2)", "تقييم المنصة (مثل Bugcrowd P2)")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = attackChain,
            onValueChange = onAttackChainChange,
            label = { Text(Lang.t("Attack chain (one step per line)", "سلسلة الهجوم (خطوة في كل سطر)")) },
            placeholder = { Text("step description | CONFIRMED\nstep not run | NOT EXECUTED") },
            supportingText = { Text(Lang.t("Steps without a CONFIRMED marker render as NOT EXECUTED.", "أي خطوة بدون علامة \u2066CONFIRMED\u2069 بتظهر \u2066NOT EXECUTED\u2069.")) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = scopeNote, onValueChange = onScopeNoteChange, label = { Text(Lang.t("Scope note", "ملاحظة النطاق")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
}
