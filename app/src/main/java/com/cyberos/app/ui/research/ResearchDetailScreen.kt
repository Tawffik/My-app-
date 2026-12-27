package com.cyberos.app.ui.research

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyberos.app.data.BrowserLauncher
import com.cyberos.app.data.ReadingLighting
import com.cyberos.app.data.ReadingTextSize
import com.cyberos.app.data.ResearchState
import com.cyberos.app.ui.EmptyState
import com.cyberos.app.ui.lang.Lang
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Reading screen for the Daily Reading study queue: comfortable
 * typography (text size presets), lighting options, scroll position
 * saved/restored so he resumes where he left off, mark done, read-next.
 */
@Composable
fun ResearchDetailScreen(
    state: ResearchState,
    id: Long,
    onBack: () -> Unit,
    onAddFinding: ((title: String, vuln: String, researchId: Long) -> Unit)? = null,
    onOpenItem: ((Long) -> Unit)? = null
) {
    val item = state.items.firstOrNull { it.id == id }
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    LaunchedEffect(id) {
        state.markRead(id)
        // Resume scroll where he left off (saved as permille of max scroll).
        val permille = state.readingScrollPermille(id)
        if (permille > 0) {
            val max = withTimeoutOrNull(2000) {
                snapshotFlow { scrollState.maxValue }
                    .first { it in 1 until Int.MAX_VALUE }
            }
            if (max != null && max > 0) {
                scrollState.scrollTo(max * permille / 1000)
            }
        }
    }
    // Persist scroll (debounced) so leaving/killing the app keeps the place.
    LaunchedEffect(id) {
        snapshotFlow { scrollState.value to scrollState.maxValue }
            .collectLatest { (value, max) ->
                delay(500)
                if (max in 1 until Int.MAX_VALUE) {
                    state.saveReadingScroll(id, value * 1000 / max)
                }
            }
    }

    if (item == null) {
        Column(Modifier.fillMaxSize()) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) }
            EmptyState(Lang.t("Not found", "غير موجود"))
        }
        return
    }

    val colors = readingColors(state.readingLighting)
    val textSize = state.readingTextSize
    val plan = remember(state.items, state.dailyDoneIds, state.dailyLastOpenedId) {
        state.dailyPlan(10)
    }
    val done = plan.isDone(item.id)
    val idx = plan.ordered.indexOfFirst { it.item.id == item.id }
    val next = plan.ordered.drop(idx + 1).firstOrNull { !plan.isDone(it.item.id) }
        ?: plan.readNext?.takeIf { it.item.id != item.id }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) }
            Spacer(Modifier.width(8.dp))
            Text(
                item.title,
                fontSize = (textSize.fontSp + 3f).sp,
                lineHeight = (textSize.lineSp + 4f).sp,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { state.toggleBookmark(item.id) }) {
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
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = {}, enabled = false, label = { Text(item.category) })
            if (item.vulnerabilityType.isNotBlank()) {
                AssistChip(onClick = {}, enabled = false, label = { Text(item.vulnerabilityType) })
            }
            if (idx >= 0) {
                AssistChip(
                    onClick = {},
                    enabled = false,
                    label = { Text("Daily Reading #${idx + 1} · ${plan.doneCount}/${plan.total} done") }
                )
            }
        }

        // Comfortable reading options: text size + lighting (saved).
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                Lang.t("Text size", "حجم الخط"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ReadingTextSize.values().forEach { size ->
                FilterChip(
                    selected = textSize == size,
                    onClick = { state.updateReadingTextSize(size) },
                    label = { Text(size.labelEn) }
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                Lang.t("Lighting", "الإضاءة"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ReadingLighting.values().forEach { option ->
                FilterChip(
                    selected = state.readingLighting == option,
                    onClick = { state.updateReadingLighting(option) },
                    label = {
                        Text(
                            if (Lang.current == "ar") {
                                "${option.labelEn} — ${option.labelAr}"
                            } else {
                                option.labelEn
                            }
                        )
                    }
                )
            }
        }

        if (item.link.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                item.link,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 3
            )
        }
        if (item.author.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                item.author,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(12.dp))
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = colors.container)
        ) {
            Text(
                item.summary.ifBlank { Lang.t("No summary available.", "مفيش ملخص متاح.") },
                modifier = Modifier.padding(18.dp),
                fontSize = textSize.fontSp.sp,
                lineHeight = textSize.lineSp.sp,
                color = colors.text
            )
        }
        if (item.tags.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(Lang.t("Tags", "وسوم"), style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item.tags.forEach { tag ->
                    AssistChip(onClick = {}, enabled = false, label = { Text(tag) })
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // Study flow: mark done, then read next in today's queue.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { state.toggleDailyDone(item.id) },
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    if (done) Lang.t("Undo done", "رجوع — لسه مخلصش")
                    else Lang.t("Mark done ✓", "خلصته ✓")
                )
            }
            OutlinedButton(
                onClick = { next?.let { onOpenItem?.invoke(it.item.id) } },
                enabled = next != null && onOpenItem != null,
                modifier = Modifier.weight(1f)
            ) {
                Text(Lang.t("Read next", "اللي بعده"))
            }
        }
        next?.let { n ->
            Spacer(Modifier.height(6.dp))
            Text(
                Lang.t("Read next: ", "اللي بعده: ") + "#${n.rank} ${n.item.title}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
        Spacer(Modifier.height(8.dp))

        if (onAddFinding != null) {
            OutlinedButton(
                onClick = {
                    onAddFinding(
                        item.title,
                        item.vulnerabilityType.ifBlank { "Other" },
                        item.id
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(Lang.t("Add Finding", "Add Finding"))
            }
            Spacer(Modifier.height(8.dp))
        }
        if (item.link.isNotBlank()) {
            Button(
                onClick = { BrowserLauncher.open(context, item.link) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(Lang.t("Open in Browser", "افتح في المتصفح"))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                item.link,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}
