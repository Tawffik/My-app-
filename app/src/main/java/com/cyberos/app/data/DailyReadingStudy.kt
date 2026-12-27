package com.cyberos.app.data

import android.content.Context

/**
 * Daily Reading as the owner's primary study source (like Space):
 * a queue frozen for the day, resume where he left off, read-next,
 * progress, and comfortable typography/lighting options.
 *
 * Lifecycle: ranked today list -> frozen daily queue (snapshot ids) ->
 * open (resume point + scroll saved) -> mark done -> read-next ->
 * progress x/y. Tomorrow a fresh queue is ranked; done/last-opened and
 * reading options survive restarts in SharedPreferences.
 */

/** Reading surface lighting. Technical term stays English in the UI. */
enum class ReadingLighting(val labelEn: String, val labelAr: String) {
    SOFT_DARK("Soft dark", "داكن مريح للعين"),
    SEPIA("Sepia", "بيج دافئ زي الورق"),
    LIGHT("Light", "فاتح");

    companion object {
        fun fromName(name: String?): ReadingLighting =
            values().firstOrNull { it.name == name } ?: SOFT_DARK
    }
}

/** Comfortable typography presets: font size / line height in sp. */
enum class ReadingTextSize(val labelEn: String, val fontSp: Float, val lineSp: Float) {
    COMFORTABLE("Comfortable", 17f, 28f),
    LARGE("Large", 19f, 31f),
    EXTRA_LARGE("Extra large", 21f, 34f);

    companion object {
        fun fromName(name: String?): ReadingTextSize =
            values().firstOrNull { it.name == name } ?: COMFORTABLE
    }
}

data class DailyReadingPlan(
    /** Today's queue in study order (frozen snapshot first), ranks 1..n. */
    val ordered: List<RankedDailyReading>,
    val doneIds: Set<Long>,
    /** Where to resume: last opened unfinished item, else first undone. */
    val resume: RankedDailyReading?,
    /** First undone item after [resume] (wraps to first undone). */
    val readNext: RankedDailyReading?
) {
    val total: Int get() = ordered.size
    val doneCount: Int get() = ordered.count { it.item.id in doneIds }
    val percent: Int get() = if (total == 0) 0 else doneCount * 100 / total
    fun isDone(id: Long): Boolean = id in doneIds
}

object DailyReadingQueue {

    /**
     * Freeze order for the day: items already in [snapshotIds] keep their
     * study position even if a later refresh re-scores them; new ranked
     * items only fill slots left by vanished snapshot items, so the queue
     * never reshuffles under the reader mid-day.
     */
    fun plan(
        ranked: List<RankedDailyReading>,
        snapshotIds: List<Long>,
        doneIds: Set<Long>,
        lastOpenedId: Long
    ): DailyReadingPlan {
        val byId = ranked.associateBy { it.item.id }
        val frozen = snapshotIds.mapNotNull { byId[it] }
        val fill = ranked.filter { it.item.id !in snapshotIds.toSet() }
            .take(maxOf(0, ranked.size - frozen.size))
        val ordered = (frozen + fill).mapIndexed { i, r -> r.copy(rank = i + 1) }

        val resume = ordered.firstOrNull {
            it.item.id == lastOpenedId && it.item.id !in doneIds
        } ?: ordered.firstOrNull { it.item.id !in doneIds }

        val resumeIdx = ordered.indexOfFirst { it.item.id == resume?.item?.id }
        val readNext = ordered.drop(resumeIdx + 1)
            .firstOrNull { it.item.id !in doneIds }
            ?: ordered.firstOrNull {
                it.item.id !in doneIds && it.item.id != resume?.item?.id
            }

        return DailyReadingPlan(ordered, doneIds, resume, readNext)
    }

    fun encodeIds(ids: Collection<Long>): String = ids.joinToString(",")

    fun decodeIds(raw: String?): List<Long> =
        raw.orEmpty().split(",").mapNotNull { it.trim().toLongOrNull() }
            .filter { it > 0L }.distinct()
}

/** Persisted study state: daily queue, done, resume point, options. */
class DailyReadingStore(context: Context) {
    private val prefs =
        context.getSharedPreferences("daily_reading", Context.MODE_PRIVATE)

    /** Frozen queue ids for [dayKey] (yyyy-MM-dd); empty on a new day. */
    fun queueIds(dayKey: String): List<Long> =
        if (prefs.getString("queue_day", "") == dayKey) {
            DailyReadingQueue.decodeIds(prefs.getString("queue_ids", ""))
        } else {
            emptyList()
        }

    fun saveQueue(dayKey: String, ids: List<Long>) {
        prefs.edit()
            .putString("queue_day", dayKey)
            .putString("queue_ids", DailyReadingQueue.encodeIds(ids))
            .apply()
    }

    fun doneIds(): Set<Long> =
        DailyReadingQueue.decodeIds(prefs.getString("done_ids", "")).toSet()

    fun setDone(id: Long, done: Boolean): Set<Long> {
        val next = doneIds().toMutableSet()
        if (done) next.add(id) else next.remove(id)
        prefs.edit()
            .putString("done_ids", DailyReadingQueue.encodeIds(next))
            .apply()
        return next
    }

    fun lastOpenedId(): Long = prefs.getLong("last_opened_id", 0L)

    /** Record resume point; a new item starts at the top, same item keeps scroll. */
    fun recordOpened(id: Long) {
        if (lastOpenedId() != id) {
            prefs.edit()
                .putLong("last_opened_id", id)
                .putInt("last_scroll_permille", 0)
                .apply()
        }
    }

    fun saveScroll(id: Long, permille: Int) {
        if (lastOpenedId() == id) {
            prefs.edit()
                .putInt("last_scroll_permille", permille.coerceIn(0, 1000))
                .apply()
        }
    }

    /** Saved scroll fraction (0..1000) for [id], 0 for any other item. */
    fun scrollPermille(id: Long): Int =
        if (lastOpenedId() == id) prefs.getInt("last_scroll_permille", 0) else 0

    fun textSize(): ReadingTextSize =
        ReadingTextSize.fromName(prefs.getString("text_size", null))

    fun setTextSize(size: ReadingTextSize) {
        prefs.edit().putString("text_size", size.name).apply()
    }

    fun lighting(): ReadingLighting =
        ReadingLighting.fromName(prefs.getString("lighting", null))

    fun setLighting(lighting: ReadingLighting) {
        prefs.edit().putString("lighting", lighting.name).apply()
    }
}
