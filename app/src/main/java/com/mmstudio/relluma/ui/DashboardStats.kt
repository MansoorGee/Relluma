package com.mmstudio.relluma.ui

import com.mmstudio.relluma.data.Item
import com.mmstudio.relluma.data.Source
import com.mmstudio.relluma.data.Status
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** One source and how many items came from it. */
data class SourceStat(val source: Source, val count: Int)

/** One bar of the "Saved per month" chart. [from]..[to] are epoch millis, inclusive. */
data class MonthStat(val month: YearMonth, val count: Int, val from: Long, val to: Long)

data class DashboardStats(
    /** Items in the chosen period. */
    val total: Int,
    /** Null for "All time", otherwise the chosen year. */
    val year: Int?,
    /** Start and end of the chosen period (epoch millis), or null for "All time". */
    val from: Long?,
    val to: Long?,
    /** Years that have items, newest first. */
    val years: List<Int>,
    val thisMonth: Int,
    val lastMonth: Int,
    /** Percent change of this month against last month, or null when last month had none. */
    val monthChange: Int?,
    val watchLater: Int,
    /** Items marked Watched or Done. */
    val finished: Int,
    val tagsUsed: Int,
    val collections: Int,
    val sources: List<SourceStat>,
    val months: List<MonthStat>,
    val busiest: MonthStat?,
    val currentMonth: YearMonth,
    val topTags: List<TagInfo>,
    /** Share of the watch list that is finished: finished / (finished + watch later), 0..100. */
    val listDonePercent: Int,
    val streak: Int,
    val bestStreak: Int,
    val busiestDay: DayOfWeek?,
    val busiestHour: Int?,
    /** Saved time of the oldest item still in Watch later. */
    val oldestWatchLater: Long?,
)

object Dashboard {

    /** Below this many items the "when you save" line says nothing useful. */
    private const val MIN_FOR_HABITS = 10

    fun compute(
        all: List<Item>,
        tagInfos: List<TagInfo>,
        collectionCount: Int,
        year: Int?,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): DashboardStats {
        fun date(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        fun startOf(d: LocalDate): Long = d.atStartOfDay(zone).toInstant().toEpochMilli()

        val today = date(now)
        val currentMonth = YearMonth.from(today)
        val years = all.map { date(it.savedAt).year }.distinct().sortedDescending()

        val from = year?.let { startOf(LocalDate.of(it, 1, 1)) }
        val to = year?.let { startOf(LocalDate.of(it + 1, 1, 1)) - 1 }
        val items = if (from == null || to == null) all else all.filter { it.savedAt in from..to }

        // This month against last month (always the real calendar months).
        val monthOf = all.groupingBy { YearMonth.from(date(it.savedAt)) }.eachCount()
        val thisMonth = monthOf[currentMonth] ?: 0
        val lastMonth = monthOf[currentMonth.minusMonths(1)] ?: 0
        val change = if (lastMonth > 0) Math.round((thisMonth - lastMonth) * 100f / lastMonth) else null

        // Bars: January to December of the chosen year, or the last 12 months for "All time".
        val first = if (year != null) YearMonth.of(year, 1) else currentMonth.minusMonths(11)
        val months = (0L until 12L).map { i ->
            val m = first.plusMonths(i)
            val f = startOf(m.atDay(1))
            val t = startOf(m.plusMonths(1).atDay(1)) - 1
            MonthStat(m, monthOf[m] ?: 0, f, t)
        }
        val busiest = months.filter { it.count > 0 }.maxByOrNull { it.count }

        val sources = items.groupingBy { it.source }.eachCount()
            .map { SourceStat(it.key, it.value) }
            .sortedByDescending { it.count }

        // Tags counted inside the period, keeping each tag's own colour and spelling.
        val tagCount = items.flatMap { it.tags.map { t -> t.lowercase() } }.groupingBy { it }.eachCount()
        val topTags = tagInfos
            .mapNotNull { t -> tagCount[t.name.lowercase()]?.let { t.copy(count = it) } }
            .sortedWith(compareByDescending<TagInfo> { it.count }.thenBy { it.name.lowercase() })

        val watchLater = items.count { it.status == Status.WATCH_LATER }
        val finished = items.count { it.status == Status.WATCHED || it.status == Status.DONE }
        val listDone = if (watchLater + finished == 0) 0 else Math.round(finished * 100f / (watchLater + finished))

        // Streaks look at every item, whatever period is chosen.
        val days = all.map { date(it.savedAt) }.toSortedSet()
        var streak = 0
        var d = if (today in days) today else today.minusDays(1)
        while (d in days) { streak++; d = d.minusDays(1) }
        var best = 0
        var run = 0
        var prev: LocalDate? = null
        for (day in days) {
            run = if (prev != null && prev.plusDays(1) == day) run + 1 else 1
            if (run > best) best = run
            prev = day
        }

        var busiestDay: DayOfWeek? = null
        var busiestHour: Int? = null
        if (items.size >= MIN_FOR_HABITS) {
            val zoned = items.map { Instant.ofEpochMilli(it.savedAt).atZone(zone) }
            busiestDay = zoned.groupingBy { it.dayOfWeek }.eachCount().maxByOrNull { it.value }?.key
            busiestHour = zoned.groupingBy { it.hour }.eachCount().maxByOrNull { it.value }?.key
        }

        return DashboardStats(
            total = items.size,
            year = year,
            from = from,
            to = to,
            years = years,
            thisMonth = thisMonth,
            lastMonth = lastMonth,
            monthChange = change,
            watchLater = watchLater,
            finished = finished,
            tagsUsed = topTags.size,
            collections = collectionCount,
            sources = sources,
            months = months,
            busiest = busiest,
            currentMonth = currentMonth,
            topTags = topTags,
            listDonePercent = listDone,
            streak = streak,
            bestStreak = best,
            busiestDay = busiestDay,
            busiestHour = busiestHour,
            oldestWatchLater = items.filter { it.status == Status.WATCH_LATER }.minOfOrNull { it.savedAt },
        )
    }
}
