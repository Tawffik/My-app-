package com.cyberos.app.ui.research

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyberos.app.data.DailyReadingPlan
import com.cyberos.app.data.IdeaChain
import com.cyberos.app.data.ReadingLighting
import com.cyberos.app.data.ReadingTextSize
import com.cyberos.app.ui.lang.Lang

/** Reading surface colors per lighting option (comfortable, low-glare). */
data class ReadingColors(val container: Color, val text: Color, val muted: Color, val accent: Color, val onAccent: Color)

fun readingColors(lighting: ReadingLighting): ReadingColors = when (lighting) {
    ReadingLighting.SOFT_DARK -> ReadingColors(
        container = Color(0xFF15181D), text = Color(0xFFE8E6E1), muted = Color(0xFFA8B0B8), accent = Color(0xFF34D399), onAccent = Color(0xFF04150F)
    )
    ReadingLighting.SEPIA -> ReadingColors(
        container = Color(0xFFF4ECD8), text = Color(0xFF3B2F1E), muted = Color(0xFF66563E), accent = Color(0xFF065F46), onAccent = Color(0xFFFFFFFF)
    )
    ReadingLighting.LIGHT -> ReadingColors(
        container = Color(0xFFFFFFFF), text = Color(0xFF16181D), muted = Color(0xFF475569), accent = Color(0xFF047857), onAccent = Color(0xFFFFFFFF)
    )
}

/**
 * Daily Reading — the primary study source, ranked like Space.
 * Technical terms stay English; explanations are Arabic.
 * Shows progress, resume where he left off, read-next, the ranked queue
 * with score breakdown + Arabic explanation, and typography/lighting
 * options. Used by Daily Brief and Research so both show the same queue.
 */
@Composable
fun DailyReadingSection(
    plan: DailyReadingPlan,
    textSize: ReadingTextSize,
    lighting: ReadingLighting,
    onOpenItem: (Long) -> Unit,
    onToggleDone: (Long) -> Unit,
    onTextSize: (ReadingTextSize) -> Unit,
    onLighting: (ReadingLighting) -> Unit,
    showOptions: Boolean = true,
    /** Today's ranked Idea Chains; empty hides the chaining block. */
    ideaChains: List<IdeaChain> = emptyList()
) {
    val colors = readingColors(lighting)
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.container)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                Lang.t(
                    "Daily Reading — your primary study source",
                    "Daily Reading — مصدر مذاكرتك الأساسي"
                ),
                style = MaterialTheme.typography.titleLarge,
                color = colors.text
            )
            Text(
                Lang.t(
                    "Ranked by importance + source strength + applicability + agentic + recency. " +
                        "الترتيب ثابت طول اليوم عشان تكمل من مكان ما وقفت.",
                    "مرتبة بـ importance + source strength + applicability + agentic + recency، " +
                        "والترتيب ثابت طول اليوم عشان تكمل من مكان ما وقفت."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
            Spacer(Modifier.height(10.dp))

            if (plan.total == 0) {
                Text(
                    Lang.t(
                        "No reading yet — refresh Research to pull today's feeds.",
                        "مفيش قراءة لسه — حدّث Research عشان تجيب feeds النهاردة."
                    ),
                    color = colors.muted,
                    style = MaterialTheme.typography.bodyMedium
                )
                IdeaChainsBlock(ideaChains, colors, onOpenItem)
                return@Column
            }

            // Progress
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    Lang.t(
                        "Progress ${plan.doneCount}/${plan.total} done (${plan.percent}%)",
                        "Progress: خلصت ${plan.doneCount} من ${plan.total} (${plan.percent}%)"
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.text,
                    modifier = Modifier.weight(1f)
                )
                if (plan.doneCount == plan.total) {
                    Text(
                        Lang.t("Today complete ✓", "قراءة النهاردة خلصت ✓"),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.text
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { plan.percent / 100f },
                modifier = Modifier.fillMaxWidth(),
                color = colors.accent,
                trackColor = colors.muted.copy(alpha = 0.3f)
            )
            Spacer(Modifier.height(10.dp))

            // Resume / read-next
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { plan.resume?.let { onOpenItem(it.item.id) } },
                    enabled = plan.resume != null,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent, contentColor = colors.onAccent
                    )
                ) {
                    Text(Lang.t("Resume reading", "كمّل من مكان ما وقفت"))
                }
                OutlinedButton(
                    onClick = { plan.readNext?.let { onOpenItem(it.item.id) } },
                    enabled = plan.readNext != null,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent)
                ) {
                    Text(Lang.t("Read next", "اللي بعده"))
                }
            }
            plan.resume?.let { r ->
                Spacer(Modifier.height(6.dp))
                Text(
                    Lang.t("Resume: ", "هتكمل من: ") + "#${r.rank} ${r.item.title}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            plan.readNext?.let { r ->
                Text(
                    Lang.t("Read next: ", "اللي بعده: ") + "#${r.rank} ${r.item.title}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (showOptions) {
                Spacer(Modifier.height(12.dp))
                Text(
                    Lang.t("Text size", "حجم الخط (text size)"),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.muted
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReadingTextSize.values().forEach { size ->
                        FilterChip(
                            selected = textSize == size,
                            onClick = { onTextSize(size) },
                            label = { Text(size.labelEn) },
                            colors = FilterChipDefaults.filterChipColors(
                                labelColor = colors.text,
                                selectedContainerColor = colors.accent,
                                selectedLabelColor = colors.onAccent
                            )
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    Lang.t("Lighting", "الإضاءة (lighting)"),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.muted
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReadingLighting.values().forEach { option ->
                        FilterChip(
                            selected = lighting == option,
                            onClick = { onLighting(option) },
                            label = {
                                Text(
                                    if (Lang.current == "ar") {
                                        "${option.labelEn} — ${option.labelAr}"
                                    } else {
                                        option.labelEn
                                    }
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                labelColor = colors.text,
                                selectedContainerColor = colors.accent,
                                selectedLabelColor = colors.onAccent
                            )
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Ranked queue
            plan.ordered.forEach { ranked ->
                val done = plan.isDone(ranked.item.id)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpenItem(ranked.item.id) }
                        .padding(vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "#${ranked.rank} · ${ranked.score.total}/100",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.text
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (done) "✓ Done" else ranked.item.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.muted
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { onToggleDone(ranked.item.id) }, colors = ButtonDefaults.textButtonColors(contentColor = colors.accent)) {
                            Text(
                                if (done) Lang.t("Undo", "رجوع")
                                else Lang.t("Mark done", "خلصته ✓")
                            )
                        }
                    }
                    Text(
                        ranked.item.title.ifBlank { "Untitled" },
                        fontSize = textSize.fontSp.sp,
                        lineHeight = textSize.lineSp.sp,
                        color = colors.text,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        ranked.score.breakdown(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.muted
                    )
                    Text(
                        ranked.explanationAr,
                        fontSize = (textSize.fontSp - 2f).sp,
                        lineHeight = (textSize.lineSp - 4f).sp,
                        color = colors.muted
                    )
                }
                HorizontalDivider(color = colors.muted.copy(alpha = 0.25f))
            }

            IdeaChainsBlock(ideaChains, colors, onOpenItem)
        }
    }
}

/**
 * Idea Chaining block inside Daily Reading: today's ranked 2–3 item chains
 * (auto-refreshed daily / on sync, stored). Each chain is a testable hunt
 * hypothesis with consumer cell, falsifier, smallest test, duplicate note.
 */
@Composable
private fun IdeaChainsBlock(
    chains: List<IdeaChain>,
    colors: ReadingColors,
    onOpenItem: (Long) -> Unit
) {
    if (chains.isEmpty()) return
    Spacer(Modifier.height(16.dp))
    HorizontalDivider(color = colors.muted.copy(alpha = 0.4f))
    Spacer(Modifier.height(12.dp))
    Text(
        Lang.t(
            "Idea Chaining — today's hunt hypotheses",
            "Idea Chaining — فرضيات hunt النهاردة"
        ),
        style = MaterialTheme.typography.titleMedium,
        color = colors.text
    )
    Text(
        Lang.t(
            "2–3 synced writeups/tips chained by mechanism × surface, ranked, " +
                "refreshed daily. Each chain names its consumer cell, falsifier " +
                "and smallest test — kill it cheap or hunt it.",
            "كل chain بتربط ٢–٣ writeups/tips بـ mechanism × surface، مرتبة " +
                "وبتتجدد يوميًا، ومعاها consumer cell و falsifier وأصغر اختبار."
        ),
        style = MaterialTheme.typography.bodySmall,
        color = colors.muted
    )
    chains.forEach { chain ->
        Spacer(Modifier.height(12.dp))
        Text(
            "#${chain.rank} · ${chain.score}/100 · ${chain.mechanism} × ${chain.surface}",
            style = MaterialTheme.typography.labelLarge,
            color = colors.text
        )
        chain.itemIds.zip(chain.itemTitles).forEach { (id, title) ->
            Text(
                "→ $title",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenItem(id) }
                    .padding(vertical = 2.dp)
            )
        }
        Text(
            if (Lang.current == "ar") chain.hypothesisAr else chain.hypothesis,
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted
        )
        Text(
            Lang.t("Consumer cell: ", "Consumer cell (الخلية المستهلكة): ") +
                chain.consumerCell,
            style = MaterialTheme.typography.labelSmall,
            color = colors.muted
        )
        Text(
            Lang.t("Falsifier: ", "Falsifier (إمتى تتنفي): ") + chain.falsifier,
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted
        )
        Text(
            Lang.t("Smallest test: ", "أصغر اختبار: ") + chain.smallestTest,
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted
        )
        Text(
            chain.duplicateNote,
            style = MaterialTheme.typography.labelSmall,
            color = colors.muted
        )
        if (chain.reasons.isNotEmpty()) {
            Text(
                chain.reasons.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted
            )
        }
    }
}
