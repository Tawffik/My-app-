package com.cyberos.app.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Markdown report generator following the owner's "Bug Bounty Report Template —
 * Living Standard" (HackerOne quality-reports / Intigriti Hackademy / Bugcrowd
 * VRT aligned): factual title, metadata block, confirmed-vs-not-executed attack
 * chain, scope + disclosure integrity note, and a pre-submission checklist.
 *
 * Hard rules:
 *  - CWE / CVSS are user-filled fields only; empty renders as "Not recorded",
 *    never an invented score.
 *  - Attack-chain steps default to NOT EXECUTED; only an explicit "CONFIRMED"
 *    marker (written by the user) renders as CONFIRMED.
 */
object BugBountyReportGenerator {

    private val DATE_FMT = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    data class ChainStep(val description: String, val confirmed: Boolean)

    /** Parse one-step-per-line user input: "description | CONFIRMED" / "| NOT EXECUTED". Unknown or missing status = NOT EXECUTED. */
    fun parseChain(raw: String): List<ChainStep> =
        raw.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { line ->
            val parts = line.split("|")
            val desc = parts[0].trim()
            val status = parts.getOrNull(1)?.trim()?.uppercase(Locale.US) ?: ""
            ChainStep(desc, status == "CONFIRMED")
        }

    fun toMarkdown(finding: BugBountyFinding, programName: String = ""): String {
        val sb = StringBuilder()
        sb.appendLine("# ${finding.title}")
        sb.appendLine()
        if (programName.isNotBlank()) sb.appendLine("**Program:** $programName")
        sb.appendLine()
        sb.appendLine("## Metadata")
        sb.appendLine("| Field | Value |")
        sb.appendLine("|---|---|")
        sb.appendLine("| Asset | ${finding.asset.ifBlank { "—" }} |")
        if (finding.endpoint.isNotBlank()) sb.appendLine("| Endpoint | `${finding.endpoint}` |")
        val sev = if (finding.platformRating.isNotBlank())
            "${finding.severity} — ${finding.platformRating}" else finding.severity
        sb.appendLine("| Severity | $sev |")
        sb.appendLine("| Type | ${finding.vulnerabilityType} |")
        sb.appendLine("| CWE | ${finding.cwe.ifBlank { "Not recorded" }} |")
        val cvss = if (finding.cvssScore.isNotBlank())
            finding.cvssScore + (if (finding.cvssVector.isNotBlank()) " (${finding.cvssVector})" else "")
        else "Not recorded"
        sb.appendLine("| CVSS 3.1 | $cvss |")
        sb.appendLine("| Date | ${DATE_FMT.format(Date(finding.updatedAt))} |")
        sb.appendLine("| Status | ${finding.status} |")
        sb.appendLine()
        sb.appendLine("## Summary")
        sb.appendLine(finding.description.ifBlank { "_No description yet._" })
        sb.appendLine()
        if (finding.rootCause.isNotBlank()) {
            sb.appendLine("## Vulnerability Details")
            sb.appendLine(finding.rootCause)
            sb.appendLine()
        }
        sb.appendLine("## Steps to Reproduce")
        sb.appendLine(finding.stepsToReproduce.ifBlank { "_Not provided._" })
        sb.appendLine()
        val chain = parseChain(finding.attackChain)
        if (chain.isNotEmpty()) {
            sb.appendLine("## Attack Chain")
            sb.appendLine("Confirmed steps are distinguished from steps deliberately not executed; nothing below is claimed beyond its label.")
            sb.appendLine()
            sb.appendLine("| Step | Description | Status |")
            sb.appendLine("|---|---|---|")
            chain.forEachIndexed { i, step ->
                sb.appendLine("| ${i + 1} | ${step.description} | ${if (step.confirmed) "CONFIRMED" else "NOT EXECUTED"} |")
            }
            sb.appendLine()
        }
        sb.appendLine("## Impact")
        sb.appendLine(finding.impact.ifBlank { "_Not provided._" })
        sb.appendLine()
        sb.appendLine("## Remediation")
        sb.appendLine(finding.remediation.ifBlank { "_Not provided._" })
        sb.appendLine()
        if (finding.scopeNote.isNotBlank()) {
            sb.appendLine("## Scope Note")
            sb.appendLine(finding.scopeNote)
            sb.appendLine()
        }
        sb.appendLine("## Disclosure Integrity")
        sb.appendLine(
            "This report distinguishes confirmed evidence from the unproven remainder of any attack chain. " +
                "No unauthorized access to real accounts, sessions, or data was attempted or performed."
        )
        sb.appendLine()
        sb.appendLine("## Evidence")
        sb.appendLine(finding.evidenceNotes.ifBlank { "_No evidence notes._" })
        if (finding.linkedResearchIds.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("## Linked Research IDs")
            sb.appendLine(finding.linkedResearchIds.joinToString(", "))
        }
        sb.appendLine()
        sb.appendLine("## Pre-submission Checklist")
        listOf(
            "Asset confirmed in-scope on the current target list",
            "Finding not previously reported (check program rules on duplicates)",
            "Every chain step labeled CONFIRMED or NOT EXECUTED — no blurred language",
            "PoC is copy-pasteable and was re-run before submission",
            "Severity matches what is actually proven, not the theoretical ceiling",
            "Title is factual, not emotional",
            "Impact names a concrete consequence",
            "Remediation is specific enough to act on"
        ).forEach { sb.appendLine("- [ ] $it") }
        sb.appendLine()
        sb.appendLine("---")
        sb.appendLine("_Generated by CyberOS — review before submission._")
        return sb.toString().trim() + "\n"
    }
}
