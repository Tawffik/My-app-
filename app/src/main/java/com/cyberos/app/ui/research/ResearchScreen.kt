package com.cyberos.app.ui.research

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cyberos.app.data.BugBountyFilters
import com.cyberos.app.data.ResearchItem
import com.cyberos.app.data.ResearchState
import com.cyberos.app.data.BrowserLauncher
import com.cyberos.app.ui.EmptyState
import com.cyberos.app.ui.lang.Lang
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ResearchScreen(state: ResearchState, onOpenItem: (Long) -> Unit) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { state.reloadFromStore(); state.fetchIfStale() }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                Lang.t("Research", "Research"),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { scope.launch { state.fetchLatest() } },
                enabled = !state.refreshing
            ) {
                if (state.refreshing) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                }
            }
        }
        Text(
            Lang.t(
                "Writeups library + live feeds. Open · bookmark · Add Finding.",
                "مكتبة writeups + feeds. افتح · احفظ · أضف Finding."
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssistChip(
                onClick = { state.ensureCuratedLibrary() },
                label = {
                    Text(
                        Lang.t(
                            "Reload curated (${state.curatedCount()})",
                            "إعادة المكتبة (${state.curatedCount()})"
                        ),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            )
            Text(
                Lang.t("Offline library merges by URL", "المكتبة تندمج بالرابط"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (state.lastSyncAt > 0L) {
            val ago = remember(state.lastSyncAt) {
                val mins = ((System.currentTimeMillis() - state.lastSyncAt) / 60000L).toInt()
                when {
                    mins < 1 -> Lang.t("Updated just now", "تم التحديث الآن")
                    mins < 60 -> Lang.t("Updated $mins min ago", "تم التحديث منذ $mins د")
                    else -> {
                        val h = mins / 60
                        Lang.t("Updated ${h}h ago", "تم التحديث منذ $h س")
                    }
                }
            }
            Text(ago, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))

        // Primary category chips
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ResearchState.CATEGORIES.forEach { c ->
                FilterChip(
                    selected = state.category == c,
                    onClick = {
                        state.category = c
                        if (c != "Bug Bounty" && c != "Writeups") state.vulnType = "All"
                    },
                    label = { Text(c) }
                )
            }
        }

        // Secondary vulnerability-type chips (Bug Bounty / Writeups)
        if (state.showVulnFilters()) {
            Spacer(Modifier.height(6.dp))
            Text(
                Lang.t("Vulnerability type", "نوع الثغرة"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BugBountyFilters.VULN_TYPES.forEach { v ->
                    FilterChip(
                        selected = state.vulnType == v,
                        onClick = { state.vulnType = v },
                        label = { Text(v) }
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        state.lastError?.let { err ->
            Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
        }

        val list = state.filtered()
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            // Daily Reading first: ranked study queue, resume, progress.
            item(key = "daily-reading") {
                DailyReadingSection(
                    plan = remember(state.items, state.dailyDoneIds, state.dailyLastOpenedId) {
                        state.dailyPlan(10)
                    },
                    textSize = state.readingTextSize,
                    lighting = state.readingLighting,
                    onOpenItem = onOpenItem,
                    onToggleDone = { state.toggleDailyDone(it) },
                    onTextSize = { state.updateReadingTextSize(it) },
                    onLighting = { state.updateReadingLighting(it) },
                    ideaChains = remember(state.items) { state.ideaChains() }
                )
            }
            item(key = "feed-heading") {
                Text(
                    Lang.t(
                        "All research (newest first)",
                        "كل Research (الأحدث الأول)"
                    ),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            if (list.isEmpty() && !state.refreshing) {
                item(key = "empty") {
                    EmptyState(
                        Lang.t(
                            "No research items yet — tap refresh to pull daily writeups.",
                            "مفيش عناصر Research لسه — اضغط تحديث لجلب الـ writeups اليومية."
                        )
                    )
                }
            } else {
                items(list, key = { it.id }) { item ->
                    ResearchCard(
                        item = item,
                        onOpen = { onOpenItem(item.id) },
                        onBookmark = { state.toggleBookmark(item.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ResearchCard(item: ResearchItem, onOpen: () -> Unit, onBookmark: () -> Unit) {
    val context = LocalContext.current
    val dateText = remember(item.publishedAt) {
        if (item.publishedAt <= 0L) ""
        else SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(item.publishedAt))
    }
    val host = remember(item.link) {
        try {
            if (item.link.startsWith("http")) {
                val u = item.link.removePrefix("https://").removePrefix("http://")
                u.substringBefore("/").substringBefore("?")
            } else ""
        } catch (_: Exception) { "" }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.title.ifBlank { "Untitled" },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpen)
                )
                IconButton(onClick = onBookmark) {
                    Icon(
                        Icons.Filled.Star,
                        contentDescription = null,
                        tint = if (item.bookmarked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                item.summary.ifBlank {
                    Lang.t(
                        "No summary stored — open the article for full details.",
                        "مفيش ملخص محفوظ — افتح المقال للتفاصيل الكاملة."
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(onClick = onOpen)
            )
            if (item.link.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    host.ifBlank { item.link },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    item.link,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Spacer(Modifier.height(4.dp))
                Text(
                    Lang.t("Missing link", "الـ link ناقص"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (item.category.isNotBlank()) {
                    AssistChip(
                        onClick = {},
                        enabled = false,
                        label = { Text(item.category, style = MaterialTheme.typography.labelSmall) }
                    )
                }
                if (item.vulnerabilityType.isNotBlank() && item.vulnerabilityType != "Other") {
                    AssistChip(
                        onClick = {},
                        enabled = false,
                        label = {
                            Text(item.vulnerabilityType, style = MaterialTheme.typography.labelSmall)
                        }
                    )
                }
                Spacer(Modifier.weight(1f))
                if (dateText.isNotBlank()) {
                    Text(
                        dateText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpen, modifier = Modifier.weight(1f)) {
                    Text(Lang.t("Details", "تفاصيل"))
                }
                Button(
                    onClick = {
                        if (item.link.isNotBlank()) BrowserLauncher.open(context, item.link)
                        else onOpen()
                    },
                    modifier = Modifier.weight(1f),
                    enabled = item.link.isNotBlank()
                ) {
                    Text(Lang.t("Open link", "افتح الـ link"))
                }
            }
        }
    }
}
