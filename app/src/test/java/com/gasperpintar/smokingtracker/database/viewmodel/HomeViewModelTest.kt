package com.gasperpintar.smokingtracker.database.viewmodel

import com.gasperpintar.smokingtracker.database.entity.History
import com.gasperpintar.smokingtracker.database.fake.FakeAchievementDao
import com.gasperpintar.smokingtracker.database.fake.FakeHistoryDao
import com.gasperpintar.smokingtracker.database.fake.FakeSettingsDao
import com.gasperpintar.smokingtracker.database.model.HistoryEntry
import com.gasperpintar.smokingtracker.database.model.SettingsEntry
import com.gasperpintar.smokingtracker.database.repository.AchievementRepository
import com.gasperpintar.smokingtracker.database.repository.HistoryRepository
import com.gasperpintar.smokingtracker.database.repository.SettingsRepository
import com.gasperpintar.smokingtracker.model.TriggerJson
import com.gasperpintar.smokingtracker.utils.TimeHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime

class HomeViewModelTest {

    private val now = LocalDateTime.now()

    private lateinit var historyDao: FakeHistoryDao
    private lateinit var achievementDao: FakeAchievementDao
    private lateinit var settingsDao: FakeSettingsDao
    private lateinit var viewModel: HomeViewModel

    @Before
    fun setup() = runBlocking {
        historyDao = FakeHistoryDao()
        achievementDao = FakeAchievementDao()
        settingsDao = FakeSettingsDao()
        settingsDao.insert(entity = SettingsEntry.default().toEntity())

        viewModel = HomeViewModel(
            achievementRepository = AchievementRepository(achievementDao = achievementDao),
            historyRepository = HistoryRepository(historyDao = historyDao),
            settingsRepository = SettingsRepository(settingsDao = settingsDao)
        )
    }

    @Test
    fun insertSmokedEntryResetsAchievements() = runBlocking {
        viewModel.insert(isLent = false, trigger = TriggerJson.Type.NO_REASON)

        assertEquals(0, historyDao.items.single().lent)
        assertEquals(listOf(true), achievementDao.resetAllCalls)
    }

    @Test
    fun insertLentEntryDoesNotResetAchievements() = runBlocking {
        viewModel.insert(isLent = true, trigger = TriggerJson.Type.NO_REASON)

        assertEquals(1, historyDao.items.single().lent)
        assertTrue(achievementDao.resetAllCalls.isEmpty())
    }

    @Test
    fun insertUsesDefaultTrigger() = runBlocking {
        val defaultTrigger = settingsDao.last()!!.defaultTrigger

        viewModel.insert()

        assertEquals(defaultTrigger, historyDao.items.single().trigger)
        assertEquals(0, historyDao.items.single().lent)
        assertEquals(listOf(true), achievementDao.resetAllCalls)
    }

    @Test
    fun deleteLastSmokedEntryRestoresAchievements() = runBlocking {
        val (_, last, _) = insertHistory()

        viewModel.getState()
        viewModel.delete(entry = HistoryEntry.fromEntity(entity = last))

        assertEquals(listOf(false), achievementDao.resetAllCalls)
        assertTrue(historyDao.items.none { it.id == last.id })
    }

    @Test
    fun deleteOtherEntriesDoesNotRestoreAchievements() = runBlocking {
        val (first, _, lent) = insertHistory()

        viewModel.getState()
        viewModel.delete(entry = HistoryEntry.fromEntity(entity = first))
        viewModel.delete(entry = HistoryEntry.fromEntity(entity = lent))

        assertTrue(achievementDao.resetAllCalls.isEmpty())
    }

    @Test
    fun updateLastSmokedEntryRestoresAchievements() = runBlocking {
        val (_, last, _) = insertHistory()
        val dateTime = now.minusHours(5)

        viewModel.getState()
        viewModel.update(entry = HistoryEntry.fromEntity(entity = last), dateTime = dateTime, isLent = true, trigger = TriggerJson.Type.NO_REASON)

        assertEquals(listOf(false), achievementDao.resetAllCalls)
        assertEquals(last.copy(createdAt = dateTime, lent = 1), historyDao.items.single { it.id == last.id })
    }


    @Test
    fun getStateReturnsEntriesOfSelectedDay() = runBlocking {
        val today = TimeHelper.dayDate(dayEndMinutes = 0)
        listOf(
            History.Entity(id = 0, lent = 0, createdAt = today.atTime(12, 0), trigger = TriggerJson.Type.NO_REASON),
            History.Entity(id = 0, lent = 1, createdAt = today.atTime(13, 0), trigger = TriggerJson.Type.NO_REASON),
            History.Entity(id = 0, lent = 0, createdAt = today.minusDays(1).atTime(12, 0), trigger = TriggerJson.Type.NO_REASON)
        ).forEach {
            historyDao.insert(entity = it)
        }

        val state = viewModel.getState()

        assertEquals(today, state.selectedDate)
        assertEquals(2, state.today.counts.daily)
        assertEquals(listOf(true, false), state.today.history.map { it.isLent })

        viewModel.previousDay()
        val previousState = viewModel.getState()

        assertEquals(today.minusDays(1), previousState.selectedDate)
        assertEquals(1, previousState.today.counts.daily)
    }

    @Test
    fun minimalStateUsesSmokedOnlyCurrentAppDayAndLatestSmokedEntry() = runBlocking {
        val dayEndMinutes = 120
        val dayStart = TimeHelper.dayDate(dateTime = now, dayEndMinutes = dayEndMinutes).atTime(2, 0)

        settingsDao.update(entity = settingsDao.last()!!.copy(dayEndMinutes = dayEndMinutes, elapsedTimeWarningMinutes = 90))

        listOf(
            History.Entity(id = 0, lent = 0, createdAt = dayStart.minusDays(1), trigger = TriggerJson.Type.NO_REASON),
            History.Entity(id = 0, lent = 0, createdAt = dayStart.plusMinutes(1), trigger = TriggerJson.Type.NO_REASON),
            History.Entity(id = 0, lent = 1, createdAt = dayStart.plusMinutes(2), trigger = TriggerJson.Type.NO_REASON),
            History.Entity(id = 0, lent = 0, createdAt = now.minusMinutes(30), trigger = TriggerJson.Type.NO_REASON),
            History.Entity(id = 0, lent = 1, createdAt = now.minusMinutes(15), trigger = TriggerJson.Type.NO_REASON)
        ).forEach { historyDao.insert(entity = it) }

        val state = viewModel.getMinimalState()

        assertEquals(2, state.smokedToday)
        assertEquals(now.minusMinutes(15), state.lastEntry?.createdAt)
        assertTrue(state.lastEntry?.isLent == true)
        assertEquals(dayEndMinutes, state.dayEndMinutes)
        assertEquals(90, state.elapsedTimeWarningMinutes)
    }

    @Test
    fun minimalStateHandlesEmptyAndLentOnlyHistory() = runBlocking {
        val emptyState = viewModel.getMinimalState()

        assertNull(emptyState.lastEntry)
        assertEquals(0, emptyState.smokedToday)

        historyDao.insert(entity = History.Entity(id = 0, lent = 1, createdAt = now.minusHours(1), trigger = TriggerJson.Type.NO_REASON))

        val lentOnlyState = viewModel.getMinimalState()

        assertNotNull(lentOnlyState.lastEntry)
        assertTrue(lentOnlyState.lastEntry!!.isLent)
        assertEquals(0, lentOnlyState.smokedToday)
    }

    private suspend fun insertHistory(): Triple<History.Entity, History.Entity, History.Entity> {
        listOf(
            History.Entity(id = 0, lent = 0, createdAt = now.minusHours(3), trigger = TriggerJson.Type.NO_REASON),
            History.Entity(id = 0, lent = 1, createdAt = now.minusHours(2), trigger = TriggerJson.Type.NO_REASON),
            History.Entity(id = 0, lent = 0, createdAt = now.minusHours(1), trigger = TriggerJson.Type.NO_REASON)
        ).forEach {
            historyDao.insert(entity = it)
        }

        val (first, lent, last) = historyDao.items
        return Triple(first, last, lent)
    }
}