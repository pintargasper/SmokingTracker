package com.gasperpintar.smokingtracker.database

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gasperpintar.smokingtracker.database.dao.HistoryDao
import com.gasperpintar.smokingtracker.database.entity.CostEntity
import com.gasperpintar.smokingtracker.database.entity.History
import com.gasperpintar.smokingtracker.database.entity.SettingsEntity
import com.gasperpintar.smokingtracker.model.TriggerJson
import com.gasperpintar.smokingtracker.type.Appearance
import com.gasperpintar.smokingtracker.type.Graph as GraphType
import com.gasperpintar.smokingtracker.database.model.data.Graph
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(AndroidJUnit4::class)
class HistoryDaoTest {

    private lateinit var historyDao: HistoryDao
    private lateinit var database: AppDatabase

    private val date = LocalDate.of(2026, 1, 14)

    @Before
    fun setup() {
        database = TestProvider.getInMemoryDatabase(context = ApplicationProvider.getApplicationContext())
        historyDao = database.historyDao()
    }

    @After
    fun teardown() {
        TestProvider.closeDatabase()
    }

    @Test
    fun getFirstReturnsOldestSmokedEntry() = runBlocking {
        insert(createdAt = date.atTime(15, 0))
        insert(createdAt = date.atTime(10, 0))
        insert(createdAt = date.atTime(12, 0), lent = true)

        assertEquals(date.atTime(10, 0), historyDao.get(ascending = true)?.createdAt)
    }

    @Test
    fun getFirstAndLastReturnNullWhenOnlyLentEntriesExist() = runBlocking {
        insert(createdAt = date.atTime(10, 0), lent = true)
        insert(createdAt = date.atTime(15, 0), lent = true)

        assertNull(historyDao.get(ascending = true))
        assertNull(historyDao.get(ascending = false))
    }

    @Test
    fun getFirstReturnsOldestEntryRegardlessOfInsertionOrder() = runBlocking {
        insert(createdAt = date.atTime(20, 0))
        insert(createdAt = date.atTime(8, 0))
        insert(createdAt = date.atTime(14, 0))

        assertEquals(date.atTime(8, 0), historyDao.get(ascending = true)?.createdAt)
    }

    @Test
    fun getLastReturnsNullWhenHistoryIsEmpty() = runBlocking {
        assertNull(historyDao.get(ascending = false))
    }

    @Test
    fun getLastIgnoresLentEntries() = runBlocking {
        insert(createdAt = date.atTime(10, 0))
        insert(createdAt = date.atTime(12, 0))
        insert(createdAt = date.atTime(13, 0), lent = true)

        assertEquals(date.atTime(12, 0), historyDao.get(ascending = false)?.createdAt)
    }

    @Test
    fun getLastReturnsNewestSmokedEntry() = runBlocking {
        insert(createdAt = date.atTime(10, 0))
        insert(createdAt = date.atTime(15, 0))
        insert(createdAt = date.atTime(12, 0))

        assertEquals(date.atTime(15, 0), historyDao.get(ascending = false)?.createdAt)
    }

    @Test
    fun getAllReturnsEntriesInDescendingOrderIncludingLentEntries() = runBlocking {
        insert(createdAt = date.atTime(10, 0))
        insert(createdAt = date.atTime(15, 0))
        insert(createdAt = date.atTime(12, 0), lent = true)

        val result = historyDao.all()

        assertEquals(3, result.size)
        assertEquals(
            listOf(
                date.atTime(15, 0),
                date.atTime(12, 0),
                date.atTime(10, 0)
            ),
            result.map { it.createdAt }
        )
    }

    @Test
    fun getPeriodReturnsZeroWhenHistoryIsEmpty() = runBlocking {
        val result = historyDao.period(date)

        assertEquals(0, result.daily)
        assertEquals(0, result.weekly)
        assertEquals(0, result.monthly)
    }

    @Test
    fun getPeriodCountsDailyWeeklyAndMonthlyEntries() = runBlocking {
        insert(createdAt = date.atTime(8, 0))
        insert(createdAt = date.atTime(12, 0))
        insert(createdAt = date.atTime(20, 0))
        insert(createdAt = date.minusDays(2).atTime(10, 0))
        insert(createdAt = date.minusDays(5).atTime(10, 0))
        insert(createdAt = date.minusDays(10).atTime(10, 0))

        val result = historyDao.period(date)

        assertEquals(3, result.daily)
        assertEquals(4, result.weekly)
        assertEquals(6, result.monthly)
    }

    @Test
    fun getPeriodIncludesLentEntries() = runBlocking {
        insert(createdAt = date.atTime(10, 0))
        insert(createdAt = date.atTime(11, 0), lent = true)

        val result = historyDao.period(date)

        assertEquals(2, result.daily)
        assertEquals(2, result.weekly)
        assertEquals(2, result.monthly)
    }

    @Test
    fun getPeriodUsesConfiguredDayEndMinutes() = runBlocking {
        insertSettings(dayEndMinutes = 240)
        insert(createdAt = date.atTime(3, 59))
        insert(createdAt = date.atTime(4, 0))
        insert(createdAt = date.atTime(23, 59))
        insert(createdAt = date.plusDays(1).atTime(3, 59))

        val result = historyDao.period(date)

        assertEquals(3, result.daily)
        assertEquals(4, result.weekly)
        assertEquals(4, result.monthly)
    }

    @Test
    fun getPeriodHandlesWeekAndMonthBoundaries() = runBlocking {
        val selectedDate = LocalDate.of(2026, 2, 1)

        insert(createdAt = LocalDateTime.of(2026, 1, 31, 23, 59))
        insert(createdAt = LocalDateTime.of(2026, 2, 1, 0, 0))
        insert(createdAt = LocalDateTime.of(2026, 2, 2, 0, 0))

        val result = historyDao.period(selectedDate)

        assertEquals(1, result.daily)
        assertEquals(2, result.weekly)
        assertEquals(2, result.monthly)
    }

    @Test
    fun getDayReturnsEmptyListWhenHistoryIsEmpty() = runBlocking {
        assertTrue(historyDao.day(date).isEmpty())
    }

    @Test
    fun getDayReturnsEntriesInDescendingOrder() = runBlocking {
        insert(createdAt = date.atTime(8, 0))
        insert(createdAt = date.atTime(12, 0))
        insert(createdAt = date.atTime(20, 0))

        val result = historyDao.day(date)

        assertEquals(3, result.size)
        assertEquals(listOf(
            date.atTime(20, 0),
            date.atTime(12, 0),
            date.atTime(8, 0)
        ), result.map { it.entry.createdAt })
    }

    @Test
    fun getDayIncludesLentEntries() = runBlocking {
        insert(createdAt = date.atTime(10, 0))
        insert(createdAt = date.atTime(11, 0), lent = true)

        assertEquals(2, historyDao.day(date).size)
    }

    @Test
    fun getDayCalculatesIntervalsInSeconds() = runBlocking {
        insert(createdAt = date.atTime(8, 0))
        insert(createdAt = date.atTime(12, 0))
        insert(createdAt = date.atTime(12, 30))
        insert(createdAt = date.atTime(20, 0))

        val result = historyDao.day(date)

        assertEquals(
            listOf(date.atTime(20, 0), date.atTime(12, 30), date.atTime(12, 0), date.atTime(8, 0)),
            result.map { it.entry.createdAt }
        )
        assertEquals(listOf(27_000L, 1_800L, 14_400L, null), result.map { it.interval })
    }

    @Test
    fun getDayReturnsNullIntervalForFirstEntry() = runBlocking {
        insert(createdAt = date.atTime(10, 0))

        val result = historyDao.day(date)

        assertEquals(1, result.size)
        assertNull(result.first().interval)
    }

    @Test
    fun getDayCalculatesIntervalsUsingLentEntries() = runBlocking {
        insert(createdAt = date.atTime(10, 0))
        insert(createdAt = date.atTime(11, 0), lent = true)
        insert(createdAt = date.atTime(12, 0))

        val result = historyDao.day(date)

        assertEquals(listOf(3_600L, 3_600L, null), result.map { it.interval })
    }

    @Test
    fun getDayUsesConfiguredDayEndMinutes() = runBlocking {
        insertSettings(dayEndMinutes = 240)
        insert(createdAt = date.atTime(3, 59))
        insert(createdAt = date.atTime(4, 0))
        insert(createdAt = date.atTime(23, 59))
        insert(createdAt = date.plusDays(1).atTime(3, 59))

        val result = historyDao.day(date)

        assertEquals(3, result.size)
        assertEquals(listOf(date.plusDays(1).atTime(3, 59), date.atTime(23, 59), date.atTime(4, 0)), result.map { it.entry.createdAt })
        assertEquals(listOf(14_400L, 71_940L, null), result.map { it.interval })
    }

    @Test
    fun getTodayReturnsCountsAndHistory() = runBlocking {
        insert(createdAt = date.atTime(8, 0))
        insert(createdAt = date.atTime(12, 0))
        insert(createdAt = date.atTime(13, 0), lent = true)

        val (counts, entries) = historyDao.getToday(date)

        assertEquals(3, counts.daily)
        assertEquals(3, counts.weekly)
        assertEquals(3, counts.monthly)

        assertEquals(3, entries.size)
    }

    @Test
    fun getTodayReturnsEmptyResultsWhenHistoryIsEmpty() = runBlocking {
        val (counts, entries) = historyDao.getToday(date)

        assertEquals(0, counts.daily)
        assertEquals(0, counts.weekly)
        assertEquals(0, counts.monthly)

        assertTrue(entries.isEmpty())
    }

    @Test
    fun getTodayReturnsZeroWhenHistoryIsEmpty() = runBlocking {
        assertEquals(0, historyDao.today(date))
    }

    @Test
    fun getTodayCountsOnlySmokedEntries() = runBlocking {
        insert(createdAt = date.atTime(8, 0))
        insert(createdAt = date.atTime(10, 0))
        insert(createdAt = date.atTime(12, 0), lent = true)

        assertEquals(2, historyDao.today(date))
    }

    @Test
    fun getTodayUsesConfiguredDayEndMinutes() = runBlocking {
        insertSettings(dayEndMinutes = 240)

        insert(createdAt = date.atTime(3, 59))
        insert(createdAt = date.atTime(4, 0))
        insert(createdAt = date.atTime(23, 59))
        insert(createdAt = date.plusDays(1).atTime(3, 59))

        assertEquals(3, historyDao.today(date))
    }

    @Test
    fun getBasicReturnsEmptyStatisticsWhenHistoryIsEmpty() = runBlocking {
        val result = historyDao.basic()

        assertEquals(0, result.maxCigarettes)
        assertNull(result.maxCigarettesDate)
        assertEquals(0, result.minCigarettes)
        assertNull(result.minCigarettesDate)
        assertEquals(0.0, result.averageCigarettes, 0.0001)
        assertEquals(0, result.totalCigarettes)
        assertNull(result.firstRecordDate)
        assertNull(result.longestPauseStart)
        assertNull(result.longestPauseEnd)
        assertFalse(result.hasCosts)
        assertEquals(0.0, result.totalSpent, 0.0001)
        assertEquals(0.0, result.todaySpent, 0.0001)
        assertEquals(0.0, result.monthSpent, 0.0001)
        assertNull(result.mostExpensiveDay)
        assertEquals(0.0, result.mostExpensiveDaySpent, 0.0001)
    }

    @Test
    fun getBasicIgnoresLentEntries() = runBlocking {
        insert(createdAt = date.atTime(8, 0))
        insert(createdAt = date.atTime(9, 0))
        insert(createdAt = date.atTime(10, 0), lent = true)

        val result = historyDao.basic()

        assertEquals(2, result.totalCigarettes)
        assertEquals(2, result.maxCigarettes)
        assertEquals(2.0, result.averageCigarettes, 0.0001)
    }

    @Test
    fun getBasicCalculatesMaximumAndMinimumPerDay() = runBlocking {
        insert(createdAt = LocalDate.now().minusDays(3).atTime(10, 0))
        insert(createdAt = LocalDate.now().minusDays(3).atTime(11, 0))
        insert(createdAt = LocalDate.now().minusDays(3).atTime(12, 0))
        insert(createdAt = LocalDate.now().minusDays(2).atTime(10, 0))
        insert(createdAt = LocalDate.now().minusDays(1).atTime(10, 0))
        insert(createdAt = LocalDate.now().minusDays(1).atTime(11, 0))

        val result = historyDao.basic()

        assertEquals(3, result.maxCigarettes)
        assertEquals(1, result.minCigarettes)
        assertEquals(LocalDate.now().minusDays(3).toString(), result.maxCigarettesDate)
        assertEquals(LocalDate.now().minusDays(2).toString(), result.minCigarettesDate)
        assertEquals(2.0, result.averageCigarettes, 0.0001)
    }

    @Test
    fun getBasicReturnsOldestRecordDate() = runBlocking {
        val oldest = date.minusDays(3).atTime(10, 0)

        insert(createdAt = date.atTime(10, 0))
        insert(createdAt = oldest)
        insert(createdAt = date.minusDays(1).atTime(10, 0), lent = true)

        assertEquals(oldest, historyDao.basic().firstRecordDate)
    }

    @Test
    fun getBasicCalculatesTotalCigarettes() = runBlocking {
        repeat(times = 3) {
            insert(createdAt = date.atTime(10, it))
        }

        repeat(times = 2) {
            insert(createdAt = date.minusDays(1).atTime(10, it))
        }

        insert(createdAt = date.atTime(11, 0), lent = true)

        assertEquals(5, historyDao.basic().totalCigarettes)
    }

    @Test
    fun getBasicReturnsCostInformationWhenCostsExist() = runBlocking {
        val today = LocalDate.now()

        insert(createdAt = today.atTime(10, 0))
        insert(createdAt = today.atTime(11, 0))
        insert(createdAt = today.atTime(12, 0))
        insertCost(startDate = today.atStartOfDay(), endDate = today.plusDays(1).atStartOfDay(), price = 0.5)

        val result = historyDao.basic()

        assertTrue(result.hasCosts)
        assertEquals(1.5, result.totalSpent, 0.0001)
        assertEquals(1.5, result.todaySpent, 0.0001)
        assertEquals(1.5, result.monthSpent, 0.0001)
        assertEquals(today.toString(), result.mostExpensiveDay)
        assertEquals(1.5, result.mostExpensiveDaySpent, 0.0001)
    }

    @Test
    fun getBasicCalculatesCostsAcrossDifferentPeriods() = runBlocking {
        val today = LocalDate.now()

        insert(createdAt = today.atTime(10, 0))
        insert(createdAt = today.minusDays(1).atTime(10, 0))
        insert(createdAt = today.minusMonths(1).atTime(10, 0))

        insertCost(startDate = today.minusMonths(2).atStartOfDay(), endDate = today.plusDays(1).atStartOfDay(), price = 1.0)

        val result = historyDao.basic()

        assertEquals(3.0, result.totalSpent, 0.0001)
        assertEquals(1.0, result.todaySpent, 0.0001)
        assertEquals(if (today.dayOfMonth == 1) 1.0 else 2.0, result.monthSpent, 0.0001)
    }

    @Test
    fun getBasicIgnoresLentEntriesWhenCalculatingCosts() = runBlocking {
        insert(createdAt = date.atTime(10, 0))
        insert(createdAt = date.atTime(11, 0), lent = true)

        insertCost(startDate = date.atStartOfDay(), endDate = date.plusDays(1).atStartOfDay(), price = 1.0)

        assertEquals(1.0, historyDao.basic().totalSpent, 0.0001)
    }

    @Test
    fun getTriggersReturnsEmptyListWhenHistoryIsEmpty() = runBlocking {
        assertTrue(historyDao.triggers().isEmpty())
    }

    @Test
    fun getTriggersGroupsEntriesByTrigger() = runBlocking {
        insert(createdAt = date.atTime(10, 0), trigger = TriggerJson.Type.COFFEE)
        insert(createdAt = date.atTime(11, 0), trigger = TriggerJson.Type.COFFEE)
        insert(createdAt = date.atTime(12, 0), trigger = TriggerJson.Type.STRESS)

        val result = historyDao.triggers()

        assertEquals(2, result.size)
        assertEquals(2, result.first { it.type == TriggerJson.Type.COFFEE }.value)
        assertEquals(1, result.first { it.type == TriggerJson.Type.STRESS }.value)
    }

    @Test
    fun getTriggersCalculatesPercentages() = runBlocking {
        repeat(times = 3) {
            insert(createdAt = date.atTime(10, it), trigger = TriggerJson.Type.COFFEE)
        }

        insert(createdAt = date.atTime(11, 0), trigger = TriggerJson.Type.STRESS)
        val result = historyDao.triggers()

        assertEquals(75.0, result.first { it.type == TriggerJson.Type.COFFEE }.percent, 0.0001)
        assertEquals(25.0, result.first { it.type == TriggerJson.Type.STRESS }.percent, 0.0001)
    }

    @Test
    fun getTriggersIgnoresLentEntries() = runBlocking {
        insert(createdAt = date.atTime(10, 0), trigger = TriggerJson.Type.COFFEE)
        insert(createdAt = date.atTime(11, 0), trigger = TriggerJson.Type.STRESS, lent = true)

        val result = historyDao.triggers()

        assertEquals(1, result.size)
        assertEquals(TriggerJson.Type.COFFEE, result.first().type)
        assertEquals(1, result.first().value)
    }

    @Test
    fun getTriggersMarksMostCommonTrigger() = runBlocking {
        repeat(times = 3) {
            insert(createdAt = date.atTime(10, it), trigger = TriggerJson.Type.COFFEE)
        }

        insert(createdAt = date.atTime(11, 0), trigger = TriggerJson.Type.STRESS)
        val result = historyDao.triggers()

        assertTrue(result.first { it.type == TriggerJson.Type.COFFEE }.mostCommon)
        assertFalse(result.first { it.type == TriggerJson.Type.STRESS }.mostCommon)
    }

    @Test
    fun getTriggersAssignsZeroPercentToNoReason() = runBlocking {
        insert(createdAt = date.atTime(10, 0), trigger = TriggerJson.Type.NO_REASON)
        insert(createdAt = date.atTime(11, 0), trigger = TriggerJson.Type.COFFEE)

        val result = historyDao.triggers()

        assertEquals(0.0, result.first { it.type == TriggerJson.Type.NO_REASON }.percent, 0.0001)
    }

    @Test
    fun getGraphDayReturnsEmptyListWhenHistoryIsEmpty() = runBlocking {
        assertTrue(historyDao.graphDay(date, lent = false).isEmpty())
    }

    @Test
    fun getGraphDayGroupsEntriesByHour() = runBlocking {
        insert(createdAt = date.atTime(8, 0))
        insert(createdAt = date.atTime(8, 30))
        insert(createdAt = date.atTime(10, 0))

        val result = historyDao.graphDay(date, lent = false)

        assertEquals(2, result.size)
        assertEquals(8, result[0].bucket)
        assertEquals(2, result[0].quantity)
        assertEquals(10, result[1].bucket)
        assertEquals(1, result[1].quantity)
    }

    @Test
    fun getGraphDayFiltersLentEntries() = runBlocking {
        insert(createdAt = date.atTime(8, 0))
        insert(createdAt = date.atTime(8, 30), lent = true)

        val smoked = historyDao.graphDay(date, lent = false)
        val lent = historyDao.graphDay(date, lent = true)

        assertEquals(1, smoked.size)
        assertEquals(1, smoked.first().quantity)
        assertEquals(1, lent.size)
        assertEquals(1, lent.first().quantity)
    }

    @Test
    fun getGraphDayUsesConfiguredDayEndMinutes() = runBlocking {
        insertSettings(dayEndMinutes = 240)

        insert(createdAt = date.atTime(4, 0))
        insert(createdAt = date.atTime(5, 0))

        val result = historyDao.graphDay(date, lent = false)

        assertEquals(2, result.size)
        assertEquals(0, result[0].bucket)
        assertEquals(1, result[0].quantity)
        assertEquals(1, result[1].bucket)
        assertEquals(1, result[1].quantity)
    }

    @Test
    fun getGraphWeekReturnsEmptyListWhenHistoryIsEmpty() = runBlocking {
        assertTrue(historyDao.graphWeek(date, lent = false).isEmpty())
    }

    @Test
    fun getGraphWeekGroupsEntriesByDay() = runBlocking {
        val monday = LocalDate.of(2026, 1, 12)

        insert(createdAt = monday.atTime(10, 0))
        insert(createdAt = monday.atTime(11, 0))
        insert(createdAt = monday.plusDays(2).atTime(10, 0))

        val result = historyDao.graphWeek(date, lent = false)

        assertEquals(7, result.size)
        assertEquals(0, result[0].bucket)
        assertEquals(2, result[0].quantity)
        assertEquals(2, result[2].bucket)
        assertEquals(1, result[2].quantity)
    }

    @Test
    fun getGraphWeekFiltersLentEntries() = runBlocking {
        insert(createdAt = date.atTime(10, 0))
        insert(createdAt = date.atTime(11, 0), lent = true)

        assertEquals(1, historyDao.graphWeek(date, lent = false).sumOf { it.quantity })
        assertEquals(1, historyDao.graphWeek(date, lent = true).sumOf { it.quantity })
    }

    @Test
    fun getGraphMonthReturnsEmptyListWhenHistoryIsEmpty() = runBlocking {
        assertTrue(historyDao.graphMonth(date, lent = false).isEmpty())
    }

    @Test
    fun getGraphMonthGroupsEntriesByDay() = runBlocking {
        insert(createdAt = LocalDate.of(2026, 1, 1).atTime(10, 0))
        insert(createdAt = LocalDate.of(2026, 1, 1).atTime(11, 0))
        insert(createdAt = LocalDate.of(2026, 1, 5).atTime(10, 0))

        val result = historyDao.graphMonth(date, lent = false)

        assertEquals(31, result.size)
        assertEquals(0, result[0].bucket)
        assertEquals(2, result[0].quantity)
        assertEquals(4, result[4].bucket)
        assertEquals(1, result[4].quantity)
    }

    @Test
    fun getGraphMonthFiltersLentEntries() = runBlocking {
        insert(createdAt = date.atTime(10, 0))
        insert(createdAt = date.atTime(11, 0), lent = true)

        assertEquals(1, historyDao.graphMonth(date, lent = false).sumOf { it.quantity })
        assertEquals(1, historyDao.graphMonth(date, lent = true).sumOf { it.quantity })
    }

    @Test
    fun getGraphYearReturnsEmptyListWhenHistoryIsEmpty() = runBlocking {
        assertTrue(historyDao.graphYear(date, lent = false).isEmpty())
    }

    @Test
    fun getGraphYearGroupsEntriesByMonth() = runBlocking {
        insert(createdAt = LocalDate.of(2026, 1, 1).atTime(10, 0))
        insert(createdAt = LocalDate.of(2026, 1, 15).atTime(10, 0))
        insert(createdAt = LocalDate.of(2026, 3, 1).atTime(10, 0))

        val result = historyDao.graphYear(date, lent = false)

        assertEquals(12, result.size)
        assertEquals(0, result[0].bucket)
        assertEquals(2, result[0].quantity)
        assertEquals(1, result[1].bucket)
        assertEquals(0, result[1].quantity)
        assertEquals(2, result[2].bucket)
        assertEquals(1, result[2].quantity)
        assertTrue(result.drop(3).all { it.quantity == 0 })
    }

    @Test
    fun getGraphYearFiltersLentEntries() = runBlocking {
        insert(createdAt = date.atTime(10, 0))
        insert(createdAt = date.atTime(11, 0), lent = true)

        assertEquals(1, historyDao.graphYear(date, lent = false).sumOf { it.quantity })
        assertEquals(1, historyDao.graphYear(date, lent = true).sumOf { it.quantity })
    }

    @Test
    fun getGraphStatisticsReturnsNullValuesWhenHistoryIsEmpty() = runBlocking {
        val result = historyDao.graphStatistics(date = date.toString(), lent = false, period = "DAILY")

        assertNull(result.first)
        assertEquals("0", result.second)
    }

    @Test
    fun getGraphStatisticsReturnsDailyPeakHour() = runBlocking {
        insert(createdAt = date.atTime(8, 0))
        insert(createdAt = date.atTime(8, 30))
        insert(createdAt = date.atTime(8, 45))
        insert(createdAt = date.atTime(10, 0))

        val result = historyDao.graphStatistics(date = date.toString(), lent = false, period = "DAILY")

        assertEquals("08:00", result.first)
        assertEquals("+100", result.second)
    }

    @Test
    fun getGraphStatisticsCalculatesWeeklyAverage() = runBlocking {
        val monday = LocalDate.of(2026, 1, 12)

        repeat(times = 7) {
            insert(createdAt = monday.atTime(10, it))
        }

        val result = historyDao.graphStatistics(date = date.toString(), lent = false, period = "WEEKLY")

        assertEquals("1.0", result.first)
        assertEquals("+100", result.second)
    }

    @Test
    fun getGraphStatisticsCalculatesMonthlyPeakWeek() = runBlocking {
        val monday = LocalDate.of(2026, 1, 5)

        repeat(times = 4) {
            insert(createdAt = monday.atTime(10, it))
        }

        insert(createdAt = LocalDate.of(2026, 1, 20).atTime(10, 0))
        val result = historyDao.graphStatistics(date = date.toString(), lent = false, period = "MONTHLY")

        assertEquals("05.01 - 11.01", result.first)
    }

    @Test
    fun getGraphStatisticsReturnsYearlyLeastActiveMonth() = runBlocking {
        insert(createdAt = LocalDate.of(2026, 1, 1).atTime(10, 0))
        insert(createdAt = LocalDate.of(2026, 3, 1).atTime(10, 0))
        insert(createdAt = LocalDate.of(2026, 3, 2).atTime(10, 0))

        val result = historyDao.graphStatistics(date = date.toString(), lent = false, period = "YEARLY")

        assertEquals("03", result.first)
        assertEquals("02", result.second)
    }

    @Test
    fun getGraphStatisticsComparesCurrentAndPreviousPeriod() = runBlocking {
        val selectedDate = LocalDate.of(2026, 1, 14)

        repeat(times = 4) {
            insert(createdAt = selectedDate.atTime(10, it))
        }

        repeat(times = 2) {
            insert(createdAt = selectedDate.minusWeeks(1).atTime(10, it))
        }

        val result = historyDao.graphStatistics(date = selectedDate.toString(), lent = false, period = "WEEKLY")

        assertEquals("0.6", result.first)
        assertEquals("+100.0", result.second)
    }

    @Test
    fun getForecastReturnsEmptyListWhenHistoryIsEmpty() = runBlocking {
        assertTrue(historyDao.forecast().isEmpty())
    }

    @Test
    fun getForecastIgnoresLentEntries() = runBlocking {
        val today = LocalDate.now()

        insert(createdAt = today.atTime(8, 0))
        insert(createdAt = today.atTime(9, 0))
        insert(createdAt = today.atTime(10, 0), lent = true)

        val result = historyDao.forecast()

        assertEquals(1, result.size)
        assertEquals(2, result.first().quantity)
    }

    @Test
    fun getForecastUsesConfiguredDayEndMinutes() = runBlocking {
        val dayEndMinutes = 240
        val currentDay = LocalDateTime.now().minusMinutes(dayEndMinutes.toLong()).toLocalDate()

        insertSettings(dayEndMinutes = dayEndMinutes)
        insert(createdAt = currentDay.atTime(3, 59))
        insert(createdAt = currentDay.atTime(4, 0))
        insert(createdAt = currentDay.atTime(23, 59))
        insert(createdAt = currentDay.plusDays(1).atTime(3, 59))

        val result = historyDao.forecast()

        assertEquals(2, result.size)
        assertEquals(
            listOf(
                Graph.Entry(quantity = 1, date = currentDay.minusDays(1).atStartOfDay()),
                Graph.Entry(quantity = 3, date = currentDay.atStartOfDay())
            ),
            result
        )
    }

    @Test
    fun getAveragePerDayReturnsZeroWhenHistoryIsEmpty() = runBlocking {
        assertEquals(0.0, historyDao.getAveragePerDay(), 0.0001)
    }

    @Test
    fun getAveragePerDayCalculatesAverage() = runBlocking {
        insert(createdAt = LocalDateTime.of(2026, 1, 1, 10, 0))
        insert(createdAt = LocalDateTime.of(2026, 1, 1, 11, 0))
        insert(createdAt = LocalDateTime.of(2026, 1, 2, 10, 0))
        insert(createdAt = LocalDateTime.of(2026, 1, 2, 11, 0))
        insert(createdAt = LocalDateTime.of(2026, 1, 2, 12, 0))
        insert(createdAt = LocalDateTime.of(2026, 1, 2, 13, 0))

        assertEquals(3.0, historyDao.getAveragePerDay(), 0.0001)
    }

    @Test
    fun getAveragePerDayIgnoresLentEntries() = runBlocking {
        insert(createdAt = LocalDateTime.of(2026, 1, 1, 10, 0))
        insert(createdAt = LocalDateTime.of(2026, 1, 1, 11, 0))
        insert(createdAt = LocalDateTime.of(2026, 1, 2, 10, 0), lent = true)

        assertEquals(2.0, historyDao.getAveragePerDay(), 0.0001)
    }

    @Test
    fun deleteRemovesAllHistoryEntries() = runBlocking {
        insert(createdAt = date.atTime(10, 0))
        insert(createdAt = date.atTime(11, 0))
        insert(createdAt = date.atTime(12, 0))

        historyDao.delete()

        assertTrue(historyDao.day(date).isEmpty())
        assertNull(historyDao.get(ascending = false))
    }

    @Test
    fun deleteAllRemovesEntriesAndResetsAutoIncrement() = runBlocking {
        insert(createdAt = date.atTime(10, 0))
        insert(createdAt = date.atTime(11, 0))

        historyDao.deleteAll()
        insert(createdAt = date.atTime(12, 0))

        val result = historyDao.day(date)

        assertEquals(1, result.size)
        assertEquals(1L, result.first().entry.id)
    }

    @Test
    fun resetAutoIncrementResetsSequence() = runBlocking {
        insert(createdAt = date.atTime(10, 0))
        insert(createdAt = date.atTime(11, 0))

        historyDao.delete()
        historyDao.resetAutoIncrement()

        insert(createdAt = date.atTime(12, 0))

        assertEquals(1L, historyDao.day(date).first().entry.id)
    }

    private suspend fun insert(
        createdAt: LocalDateTime,
        lent: Boolean = false,
        trigger: TriggerJson.Type = TriggerJson.Type.NO_REASON
    ) {
        historyDao.insert(
            entity = History.Entity(id = 0, lent = if (lent) 1 else 0, createdAt = createdAt, trigger = trigger)
        )
    }

    private suspend fun insertSettings(
        dayEndMinutes: Int = 0
    ) {
        database.settingsDao().insert(
            entity = SettingsEntity(
                id = 0,
                theme = 0,
                language = "en",
                frequency = 20,
                currency = "€",
                customCurrency = "",
                dayEndMinutes = dayEndMinutes,
                elapsedTimeWarningMinutes = 60,
                colorScheme = Appearance.ColorScheme.SYSTEM,
                startPage = Appearance.StartPage.HOME,
                defaultTrigger = TriggerJson.Type.NO_REASON,
                showIntervalLabel = true,
                graphStyle = GraphType.View.ADVANCED,
                animateGraph = true,
                zeroValuesGraph = true
            )
        )
    }

    private suspend fun insertCost(
        startDate: LocalDateTime,
        endDate: LocalDateTime,
        price: Double
    ) {
        database.costsDao().insert(entity = CostEntity(id = 0, startDate = startDate, endDate = endDate, price = price))
    }
}