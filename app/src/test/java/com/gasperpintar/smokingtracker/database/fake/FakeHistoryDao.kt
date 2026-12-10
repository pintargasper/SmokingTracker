package com.gasperpintar.smokingtracker.database.fake

import com.gasperpintar.smokingtracker.database.dao.HistoryDao
import com.gasperpintar.smokingtracker.database.entity.CostEntity
import com.gasperpintar.smokingtracker.database.entity.History
import com.gasperpintar.smokingtracker.database.model.data.Basic
import com.gasperpintar.smokingtracker.database.model.data.Graph
import com.gasperpintar.smokingtracker.model.TriggerJson
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

class FakeHistoryDao(
    private val settingsDao: FakeSettingsDao? = null,
    private val costsDao: FakeCostsDao? = null,
    private val nowProvider: () -> LocalDateTime = { LocalDateTime.now() }
) : FakeDao<History.Entity>(
    idOf = { it.id },
    withId = { entity, id -> entity.copy(id = id) }
), HistoryDao {

    var insertFailure: Throwable? = null
    var insertHook: suspend () -> Unit = {}

    var averagePerDay = 0.0
        set(value) {
            field = value
            averagePerDayWasSet = true
        }

    private var averagePerDayWasSet = false

    @Override
    override suspend fun insert(
        entity: History.Entity
    ) {
        insertHook()
        insertFailure?.let { throw it }
        super.insert(entity)
    }

    @Override
    override suspend fun delete() {
        items.clear()
    }

    @Override
    override suspend fun deleteAll() {
        delete()
        resetAutoIncrement()
    }

    @Override
    override suspend fun resetAutoIncrement() {
        resetId()
    }

    @Override
    override suspend fun all(): List<History.Entity> {
        return items.toList()
    }

    @Override
    override suspend fun get(
        ascending: Boolean
    ): History.Entity? {
        return if (ascending) items.firstOrNull() else items.lastOrNull()
    }

    @Override
    override suspend fun getToday(
        date: LocalDate
    ): Pair<Basic.Counts, List<History.Entry>> {
        return period(date) to day(date)
    }

    @Override
    override suspend fun period(
        date: LocalDate
    ): Basic.Counts {
        val offset = dayEndMinutes()
        return Basic.Counts(
            daily = countBetween(range(date, "DAILY", offset)),
            weekly = countBetween(range(date, "WEEKLY", offset)),
            monthly = countBetween(range(date, "MONTHLY", offset))
        )
    }

    @Override
    override suspend fun day(
        date: LocalDate
    ): List<History.Entry> {
        val (start, end) = range(date = date, period = "DAILY", offset = dayEndMinutes())
        val entries = items.filter { it.createdAt in start..<end }.sortedByDescending { it.createdAt }
        return entries.mapIndexed { index, entry ->
            val previousEntry = entries.getOrNull(index + 1)
            History.Entry(entry = entry, interval = previousEntry?.let {
                Duration.between(it.createdAt, entry.createdAt).seconds
            })
        }
    }

    @Override
    override suspend fun today(
        date: LocalDate
    ): Int {
        val (start, end) = range(date = date, period = "DAILY", offset = dayEndMinutes())
        return smokedItems().count { it.createdAt in start..<end }
    }

    @Override
    override suspend fun basic(): Basic.Basic {
        val offset = dayEndMinutes()
        val smoked = smokedItems()
        val costs = getCosts()
        val currentDay = nowProvider().minusMinutes(offset.toLong()).toLocalDate()

        val daily = smoked.groupBy {
            it.createdAt.minusMinutes(offset.toLong()).toLocalDate()
        }

        val spent = daily.mapValues { (_, entries) ->
            entries.sumOf { findCost(date = it.createdAt, costs)?.price ?: 0.0 }
        }

        val maxDay = daily.entries.maxWithOrNull(comparator = compareBy<Map.Entry<LocalDate, List<History.Entity>>> { it.value.size }.thenBy { it.key })

        val minDay = daily.entries.filter { it.key < currentDay }
            .minWithOrNull(comparator = compareBy<Map.Entry<LocalDate, List<History.Entity>>> { it.value.size }.thenBy { it.key })

        val expensiveDay = if (costs.isEmpty()) null else {
            spent.entries.maxWithOrNull(comparator = compareBy<Map.Entry<LocalDate, Double>> { it.value }.thenBy { it.key })
        }

        val pause = findLongestPause(smoked, nowProvider())

        return Basic.Basic(
            maxCigarettes = maxDay?.value?.size ?: 0,
            maxCigarettesDate = maxDay?.key?.toString(),
            minCigarettes = minDay?.value?.size ?: 0,
            minCigarettesDate = minDay?.key?.toString(),
            averageCigarettes = daily.values.sumOf { it.size }.toDouble() / daily.size.coerceAtLeast(minimumValue = 1),
            totalCigarettes = smoked.size,
            firstRecordDate = smoked.minOfOrNull { it.createdAt },
            longestPauseStart = pause?.first,
            longestPauseEnd = pause?.second,
            hasCosts = costs.isNotEmpty(),
            totalSpent = spent.values.sum(),
            todaySpent = spent[currentDay] ?: 0.0,
            monthSpent = spent.filterKeys {
                it.year == currentDay.year && it.month == currentDay.month
            }.values.sum(),
            mostExpensiveDay = expensiveDay?.key?.toString(),
            mostExpensiveDaySpent = expensiveDay?.value ?: 0.0
        )
    }

    @Override
    override suspend fun triggers(): List<Basic.Trigger> {
        val grouped = smokedItems().groupBy { it.trigger }
        val total = grouped.filterKeys {
            it != TriggerJson.Type.NO_REASON
        }.values.sumOf { it.size }

        val mostCommon = grouped.filterKeys { it != TriggerJson.Type.NO_REASON }.maxByOrNull { it.value.size }?.key
        return grouped.map { (type, entries) ->
            Basic.Trigger(
                type = type,
                value = entries.size,
                percent = if (type == TriggerJson.Type.NO_REASON || total == 0) 0.0
                else entries.size * 100.0 / total,
                mostCommon = type == mostCommon
            )
        }
    }

    @Override
    override suspend fun graphDay(
        date: LocalDate,
        lent: Boolean
    ): List<Graph.Bucket> {
        return graph(date = date, lent = lent, period = "DAILY")
    }

    @Override
    override suspend fun graphWeek(
        date: LocalDate,
        lent: Boolean
    ): List<Graph.Bucket> {
        return graph(date = date, lent = lent, period = "WEEKLY")
    }

    @Override
    override suspend fun graphMonth(
        date: LocalDate,
        lent: Boolean
    ): List<Graph.Bucket> {
        return graph(date = date, lent = lent, period = "MONTHLY")
    }

    @Override
    override suspend fun graphYear(
        date: LocalDate,
        lent: Boolean
    ): List<Graph.Bucket> {
        return graph(date = date, lent = lent, period = "YEARLY")
    }

    @Override
    override suspend fun graphStatistics(
        date: String,
        lent: Boolean,
        period: String
    ): Graph.Statistics {
        val offset = dayEndMinutes()
        val selected = LocalDate.parse(date)
        val startDate = periodStart(selected, period)
        val (start, end) = range(startDate, period, offset)
        val previousStart = dayStart(periodPrevious(startDate, period), offset)

        val filtered = items.filter {
            it.lent == lent.toInt() && it.createdAt in start..<end
        }

        val grouped = filtered.groupBy { entry ->
            val shifted = entry.createdAt.minusMinutes(offset.toLong())
            when (period) {
                "DAILY" -> shifted.hour.toString().padStart(2, '0')
                "WEEKLY" -> shifted.toLocalDate().toString()
                "MONTHLY" -> shifted.toLocalDate()
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    .toString()
                "YEARLY" -> shifted.monthValue.toString().padStart(2, '0')
                else -> ""
            }
        }.mapValues { it.value.size }

        val peak = grouped.entries.maxWithOrNull(comparator = compareBy<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        val least = grouped.entries.minWithOrNull(comparator = compareBy<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        val previousTotal = items.count {
            it.lent == lent.toInt() && it.createdAt in previousStart..<start
        }

        val first = when (period) {
            "DAILY" -> peak?.key?.let { "$it:00" }
            "WEEKLY" -> roundOneDecimal(filtered.size / 7.0)
            "MONTHLY" -> peak?.key?.let {
                val monday = LocalDate.parse(it)
                val format = DateTimeFormatter.ofPattern("dd.MM")
                "${monday.format(format)} - ${monday.plusDays(6).format(format)}"
            }
            "YEARLY" -> peak?.key
            else -> null
        }

        val second = when {
            period == "YEARLY" -> least?.key
            previousTotal == 0 -> null
            else -> {
                val change = (filtered.size - previousTotal) * 100.0 / previousTotal
                (if (filtered.size > previousTotal) "+" else "") + roundOneDecimal(change)
            }
        }
        return Graph.Statistics(first, second)
    }

    @Override
    override suspend fun getAveragePerDay(): Double {
        if (averagePerDayWasSet) return averagePerDay
        val daily = smokedItems().groupBy { it.createdAt.toLocalDate() }
        return daily.values.sumOf { it.size }.toDouble() / daily.size.coerceAtLeast(minimumValue = 1)
    }

    @Override
    override suspend fun forecast(): List<Graph.Entry> {
        val offset = dayEndMinutes()
        val currentDay = nowProvider().minusMinutes(offset.toLong()).toLocalDate()
        val firstDay = currentDay.minusDays(89)

        val start = dayStart(date = firstDay, offset = offset)
        val end = dayStart(date = currentDay.plusDays(1), offset = offset)

        return smokedItems().asSequence().filter { it.createdAt in start..<end }.groupBy {
            it.createdAt.minusMinutes(offset.toLong()).toLocalDate()
            }.map { (date, entries) ->
                Graph.Entry(quantity = entries.size, date = date.atStartOfDay())
            }.sortedBy { it.date }.toList()
    }

    private suspend fun graph(
        date: LocalDate,
        lent: Boolean,
        period: String
    ): List<Graph.Bucket> {
        val (start, end) = range(date, period, dayEndMinutes())
        return items.filter {
            it.lent == lent.toInt() && it.createdAt in start..<end
        }.groupBy { entry ->
            when (period) {
                "DAILY" -> Duration.between(start, entry.createdAt).toHours().toInt()
                "WEEKLY", "MONTHLY" -> ChronoUnit.DAYS.between(start, entry.createdAt).toInt()
                else -> (entry.createdAt.year - start.year) * 12 + entry.createdAt.monthValue - start.monthValue
            }
        }.map { (bucket, entries) ->
            Graph.Bucket(bucket, quantity = entries.size)
        }.sortedBy { it.bucket }
    }

    private suspend fun dayEndMinutes(): Int {
        return settingsDao?.last()?.dayEndMinutes ?: 0
    }

    private fun range(
        date: LocalDate,
        period: String,
        offset: Int
    ): Pair<LocalDateTime, LocalDateTime> {
        val start = periodStart(date, period)
        return dayStart(date = start, offset) to dayStart(date = periodNext(date = start, period), offset)
    }

    private fun periodStart(
        date: LocalDate,
        period: String
    ): LocalDate =
        when (period) {
            "WEEKLY" -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            "MONTHLY" -> date.withDayOfMonth(1)
            "YEARLY" -> date.withDayOfYear(1)
            else -> date
        }

    private fun periodNext(
        date: LocalDate,
        period: String
    ): LocalDate =
        when (period) {
            "WEEKLY" -> date.plusWeeks(1)
            "MONTHLY" -> date.plusMonths(1)
            "YEARLY" -> date.plusYears(1)
            else -> date.plusDays(1)
        }

    private fun periodPrevious(
        date: LocalDate,
        period: String
    ): LocalDate =
        when (period) {
            "WEEKLY" -> date.minusWeeks(1)
            "MONTHLY" -> date.minusMonths(1)
            "YEARLY" -> date.minusYears(1)
            else -> date.minusDays(1)
        }

    private fun dayStart(
        date: LocalDate,
        offset: Int
    ): LocalDateTime  {
        return date.atStartOfDay().plusMinutes(offset.toLong())
    }

    private fun countBetween(
        range: Pair<LocalDateTime, LocalDateTime>
    ): Int {
        return items.count { it.createdAt in range.first..<range.second }
    }

    private fun smokedItems(): List<History.Entity> {
        return items.filter { it.lent == 0 }
    }

    private fun getCosts(): List<CostEntity> {
        return costsDao?.items?.toList() ?: emptyList()
    }

    private fun findCost(
        date: LocalDateTime,
        costs: List<CostEntity>
    ): CostEntity? {
        return costs.filter {
            date >= it.startDate && date < it.endDate
        }.maxWithOrNull(comparator = compareBy<CostEntity> { it.startDate }.thenBy { it.endDate })
    }

    private fun findLongestPause(
        smoked: List<History.Entity>,
        now: LocalDateTime
    ): Pair<LocalDateTime, LocalDateTime>? {
        val sorted = smoked.sortedBy { it.createdAt }
        if (sorted.isEmpty()) return null
        return (sorted.zipWithNext().map {
            it.first.createdAt to it.second.createdAt
        } + (sorted.last().createdAt to now)).maxByOrNull { Duration.between(it.first, it.second) }
    }

    private fun roundOneDecimal(
        value: Double
    ): String {
        return BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).toPlainString()
    }

    private fun Boolean.toInt(): Int {
        return if (this) 1 else 0
    }
}