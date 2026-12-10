package com.gasperpintar.smokingtracker.database.repository

import com.gasperpintar.smokingtracker.database.dao.HistoryDao
import com.gasperpintar.smokingtracker.database.model.data.Graph
import com.gasperpintar.smokingtracker.database.model.HistoryEntry
import com.gasperpintar.smokingtracker.database.model.data.Basic
import com.gasperpintar.smokingtracker.type.Graph.Period as Period
import java.time.LocalDate

class HistoryRepository(
    private val historyDao: HistoryDao
) {

    suspend fun getAll(): List<HistoryEntry> {
        return historyDao.all().map { HistoryEntry.fromEntity(it) }
    }

    suspend fun getFirst(): HistoryEntry? {
        return historyDao.get(ascending = true)?.let(block = HistoryEntry::fromEntity)
    }

    suspend fun getLast(): HistoryEntry? {
        return historyDao.get(ascending = false)?.let(block = HistoryEntry::fromEntity)
    }

    suspend fun getToday(
        date: LocalDate
    ): Basic.Today {
        val (counts, entries) = historyDao.getToday(date)
        return Basic.Today(counts = counts, history = entries.map {
            HistoryEntry.fromEntity(entity = it.entry, interval = it.interval)
        })
    }

    suspend fun getPeriod(
        date: LocalDate
    ): Basic.Counts {
        return historyDao.period(date)
    }

    suspend fun getDay(date: LocalDate): Int {
        return historyDao.today(date)
    }

    suspend fun getBasic(): Basic.Basic {
        return historyDao.basic()
    }

    suspend fun getTriggers(): List<Basic.Trigger> {
        return historyDao.triggers()
    }

    suspend fun getAveragePerDay(): Double {
        return historyDao.getAveragePerDay()
    }

    suspend fun getGraphDay(
        date: LocalDate,
        lent: Boolean,
        period: Period
    ): Graph.Data {
        return Graph.Data(
            statistics = historyDao.graphStatistics(date = date.toString(), lent = lent, period = period.name),
            buckets = historyDao.graphDay(date = date, lent = lent)
        )
    }

    suspend fun getGraphWeek(
        date: LocalDate,
        lent: Boolean,
        period: Period
    ): Graph.Data {
        return Graph.Data (
            statistics = historyDao.graphStatistics(date = date.toString(), lent = lent, period = period.name),
            buckets = historyDao.graphWeek(date = date, lent = lent)
        )
    }

    suspend fun getGraphMonth(
        date: LocalDate,
        lent: Boolean,
        period: Period
    ): Graph.Data {
        return Graph.Data (
            statistics = historyDao.graphStatistics(date = date.toString(), lent = lent, period = period.name),
            buckets = historyDao.graphMonth(date = date, lent = lent)
        )
    }

    suspend fun getGraphYear(
        date: LocalDate,
        lent: Boolean,
        period: Period
    ): Graph.Data {
        return Graph.Data (
            statistics = historyDao.graphStatistics(date = date.toString(), lent = lent, period = period.name),
            buckets = historyDao.graphYear(date = date, lent = lent)
        )
    }

    suspend fun getForecastHistory(): List<Graph.Entry> {
        return historyDao.forecast()
    }

    suspend fun insert(
        entries: List<HistoryEntry>
    ) {
        historyDao.insertAll(entities = entries.map(transform = HistoryEntry::toEntity))
    }

    suspend fun update(
        entry: HistoryEntry
    ) {
        historyDao.update(entity = entry.toEntity())
    }

    suspend fun delete(
        entry: HistoryEntry? = null
    ) {
        entry?.let {
            historyDao.delete(entity = it.toEntity())
        } ?: historyDao.deleteAll()
    }
}