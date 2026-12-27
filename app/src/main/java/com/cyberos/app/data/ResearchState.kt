package com.cyberos.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cyberos.app.ui.lang.Lang

class ResearchState(
    private val itemStore: ResearchItemStore,
    private val sourceStore: ResearchSourceStore,
    private val fetcher: ResearchFetcher,
    context: Context
) {
    private val syncPrefs = ResearchSyncPrefs(context.applicationContext)
    private val dailyStore = DailyReadingStore(context.applicationContext)
    private val ideaChainStore = IdeaChainStore(context.applicationContext)

    /** Daily Reading study state (persisted; see [DailyReadingStore]). */
    var dailyDoneIds by mutableStateOf(dailyStore.doneIds())
        private set
    var dailyLastOpenedId by mutableStateOf(dailyStore.lastOpenedId())
        private set
    var readingTextSize by mutableStateOf(dailyStore.textSize())
        private set
    var readingLighting by mutableStateOf(dailyStore.lighting())
        private set

    var items by mutableStateOf(itemStore.all())
        private set
    var category by mutableStateOf("Writeups")
    /** Secondary filter for vulnerability class when viewing Bug Bounty / Writeups. */
    var vulnType by mutableStateOf("All")
    var refreshing by mutableStateOf(false)
        private set
    var lastError by mutableStateOf<String?>(null)
    var lastSyncAt by mutableStateOf(syncPrefs.lastSuccessAt())
        private set
    /** Last incremental-sync outcome (changed/unchanged/failed per source). */
    var lastSyncReport by mutableStateOf<SyncReport?>(null)
        private set

    init {
        try { itemStore.seedCuratedIfNeeded() } catch (_: Exception) {}
        items = itemStore.all()
    }

    fun reloadFromStore() {
        try { itemStore.seedCuratedIfNeeded() } catch (_: Exception) {}
        items = itemStore.all()
    }

    /** Force re-merge curated writeups (safe; never deletes user items). */
    fun ensureCuratedLibrary() {
        try { itemStore.seedCuratedIfNeeded() } catch (_: Exception) {}
        items = itemStore.all()
    }

    fun curatedCount(): Int =
        items.count { it.tags.contains("curated") || it.author.contains("Curated", ignoreCase = true) }

    fun refresh() {
        items = itemStore.all()
        lastSyncAt = syncPrefs.lastSuccessAt()
    }

    suspend fun fetchLatest() {
        if (refreshing) return
        refreshing = true
        lastError = null
        try {
            val report = fetcher.refreshAllReport()
            lastSyncReport = report
            // Only a sync where at least one source answered counts as success;
            // an all-failed (offline) run must not reset the stale clock.
            if (report.anySuccess) syncPrefs.markSuccess(report.added)
            refresh()
        } catch (_: Exception) {
            lastError = Lang.t(
                "Could not refresh research — check connection.",
                "تعذر تحديث Research — تحقق من الاتصال."
            )
        } finally {
            refreshing = false
        }
    }

    /** Pull if never synced or last success older than [maxAgeMs]. */
    suspend fun fetchIfStale(maxAgeMs: Long = ResearchSyncPrefs.DEFAULT_STALE_MS) {
        if (syncPrefs.isStale(maxAgeMs) || items.isEmpty()) {
            fetchLatest()
        } else {
            refresh()
        }
    }

    fun toggleBookmark(id: Long) {
        itemStore.toggleBookmark(id)
        refresh()
    }

    fun markRead(id: Long) {
        itemStore.markRead(id)
        // Opening an item sets the Daily Reading resume point.
        dailyStore.recordOpened(id)
        dailyLastOpenedId = id
        refresh()
    }

    fun filtered(): List<ResearchItem> {
        var base = when (category) {
            "All" -> items
            "Writeups" -> items.filter {
                it.tags.contains("writeup") ||
                    it.category == "Bug Bounty" ||
                    BugBountyFilters.looksLikeWriteup(it.title, it.summary)
            }
            "Bookmarks" -> items.filter { it.bookmarked }
            "Curated" -> items.filter {
                it.tags.contains("curated") || it.author.contains("Curated", ignoreCase = true)
            }
            else -> items.filter { it.category == category }
        }
        if (vulnType != "All") {
            base = BugBountyFilters.filterByVulnType(base, vulnType)
        }
        return base.sortedByDescending { it.publishedAt }
    }

    /**
     * Ranked Daily Reading list (like Space): importance + source strength
     * + applicability + agentic + recency. See [DailyReadingRank].
     */
    fun dailyReading(limit: Int = 10): List<RankedDailyReading> =
        DailyReadingRank.rankToday(items, sourceStore.all(), limit = limit)

    /**
     * Today's study plan: ranked list frozen into a daily queue so order
     * never reshuffles mid-study, with resume / read-next / progress.
     * Idempotent — safe to call from composition; writes only on change.
     */
    fun dailyPlan(limit: Int = 10): DailyReadingPlan {
        val dayKey = java.time.LocalDate.now().toString()
        val snapshot = dailyStore.queueIds(dayKey)
        val plan = DailyReadingQueue.plan(
            ranked = dailyReading(limit),
            snapshotIds = snapshot,
            doneIds = dailyDoneIds,
            lastOpenedId = dailyLastOpenedId
        )
        val ids = plan.ordered.map { it.item.id }
        if (ids.isNotEmpty() && ids != snapshot) dailyStore.saveQueue(dayKey, ids)
        return plan
    }

    /**
     * Today's Idea Chains, auto-refreshed daily and whenever a sync changes
     * the item pool (fingerprint), otherwise the stored chains are returned
     * unchanged. Idempotent — safe to call from composition.
     */
    fun ideaChains(limit: Int = 5): List<IdeaChain> {
        val dayKey = java.time.LocalDate.now().toString()
        if (!IdeaChaining.shouldRefresh(
                ideaChainStore.storedDayKey(), ideaChainStore.storedFingerprint(),
                dayKey, items
            )
        ) {
            return ideaChainStore.today()
        }
        val previous = ideaChainStore.history().filter { it.dayKey != dayKey }
        val chains = IdeaChaining.generate(
            items, sourceStore.all(), dayKey = dayKey,
            limit = limit, previous = previous
        )
        ideaChainStore.save(dayKey, IdeaChaining.fingerprint(items), chains)
        return chains
    }

    fun toggleDailyDone(id: Long) {
        dailyDoneIds = dailyStore.setDone(id, id !in dailyDoneIds)
    }

    fun updateReadingTextSize(size: ReadingTextSize) {
        readingTextSize = size
        dailyStore.setTextSize(size)
    }

    fun updateReadingLighting(lighting: ReadingLighting) {
        readingLighting = lighting
        dailyStore.setLighting(lighting)
    }

    fun saveReadingScroll(id: Long, permille: Int) =
        dailyStore.saveScroll(id, permille)

    fun readingScrollPermille(id: Long): Int = dailyStore.scrollPermille(id)

    fun showVulnFilters(): Boolean =
        category == "Bug Bounty" || category == "Writeups"

    companion object {
        val CATEGORIES = listOf(
            "Writeups",
            "Bookmarks",
            "Curated",
            "Tips",
            "Bug Bounty",
            "AI Security",
            "Web Security",
            "Authentication",
            "Vulnerabilities",
            "All"
        )
    }
}
