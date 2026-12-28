package com.cyberos.app.ui.spaces

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cyberos.app.data.SpacesSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * SpacesScreen — generic renderer for Muse Space data synced via GitHub
 * (data/spaces/<slug>.json). English terms, Arabic explanation.
 * Offline: shows last synced summary passed in [cached]; fetch failure
 * keeps cached copy with stale badge instead of blank screen.
 */
@Composable
fun SpacesScreen(cached: SpacesSync.ResearchLabSummary? = null) {
    var summary by remember { mutableStateOf(cached) }
    var stale by remember { mutableStateOf(cached != null) }

    LaunchedEffect(Unit) {
        runCatching {
            withContext(Dispatchers.IO) { SpacesSync.fetchResearchLab() }
        }.onSuccess { summary = it; stale = false }
    }

    Column(Modifier.padding(16.dp)) {
        Text("Spaces — Research Lab", style = MaterialTheme.typography.titleLarge)
        val s = summary
        if (s == null) {
            Text("لا توجد نسخة متزامنة بعد — افتح مرة واحدة بالإنترنت.")
        } else {
            if (stale) Text("Stale — آخر نسخة متزامنة، التحديث فشل أو لم يكتمل.")
            Text("Exported: ${s.exportedAt}")
            Text("Opportunities: ${s.opportunities} · Signals: ${s.signals}")
            Text("Research items: ${s.researchItems} · Intersections: ${s.intersections}")
            s.topOpportunityTitles.forEach { Text("• $it") }
        }
    }
}
