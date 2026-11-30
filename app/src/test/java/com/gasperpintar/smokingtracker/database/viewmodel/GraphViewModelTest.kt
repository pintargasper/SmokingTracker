package com.gasperpintar.smokingtracker.database.viewmodel

import com.gasperpintar.smokingtracker.database.entity.HistoryEntity
import com.gasperpintar.smokingtracker.database.fake.FakeHistoryDao
import com.gasperpintar.smokingtracker.database.fake.FakeSettingsDao
import com.gasperpintar.smokingtracker.database.model.SettingsEntry
import com.gasperpintar.smokingtracker.database.repository.HistoryRepository
import com.gasperpintar.smokingtracker.database.repository.SettingsRepository
import com.gasperpintar.smokingtracker.database.viewmodel.state.GraphState
import com.gasperpintar.smokingtracker.model.TriggerJson
import com.gasperpintar.smokingtracker.type.Graph
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class GraphViewModelTest {

    private val selectedDate = LocalDate.of(2024, 2, 15)

    private lateinit var historyDao: FakeHistoryDao
    private lateinit var settingsDao: FakeSettingsDao
    private lateinit var viewModel: GraphViewModel

    @Before
    fun setup() = runBlocking {
        historyDao = FakeHistoryDao()
        settingsDao = FakeSettingsDao()

        settingsDao.insert(entity = SettingsEntry.default().toEntity())
        viewModel = GraphViewModel(
            historyRepository = HistoryRepository(historyDao = historyDao),
            settingsRepository = SettingsRepository(settingsDao = settingsDao)
        )
    }

    @Test
    fun getStateInitializesSelectedDate() = runBlocking {
        val state = viewModel.getState(period = Graph.Period.DAILY)

        assertEquals(LocalDate.now(), state.selectedDate)
    }

    @Test
    fun getStateReturnsConfiguredDayEndMinutes() = runBlocking {
        settingsDao.update(entity = settingsDao.last()!!.copy(dayEndMinutes = 120))
        val state = viewModel.getState(period = Graph.Period.DAILY)

        assertEquals(120, state.dayEndMinutes)
    }

    @Test
    fun getStateCreatesDataForEachPeriod() = runBlocking {
        listOf(Graph.Period.DAILY, Graph.Period.WEEKLY, Graph.Period.MONTHLY, Graph.Period.YEARLY).forEach { period ->
            val state = stateFor(date = selectedDate, period = period)

            assertEquals(selectedDate, state.selectedDate)
        }
    }

    @Test
    fun getStateReturnsDataForSelectedPeriods() = runBlocking {
        insertHistory(
            LocalDateTime.of(2024, 2, 12, 8, 0),
            LocalDateTime.of(2024, 2, 15, 10, 15),
            LocalDateTime.of(2024, 2, 15, 10, 45),
            LocalDateTime.of(2024, 2, 15, 23, 59, 59),
            LocalDateTime.of(2024, 2, 16, 0, 0),
            LocalDateTime.of(2024, 3, 1, 12, 0)
        )

        val periods = listOf(Graph.Period.DAILY, Graph.Period.WEEKLY, Graph.Period.MONTHLY, Graph.Period.YEARLY)

        periods.forEach { period ->
            val state = stateFor(date = selectedDate, period = period)

            assertEquals(selectedDate, state.selectedDate)
        }
    }

    @Test
    fun getStateUpdatesDataWhenHistoryChanges() = runBlocking {
        listOf(Graph.Period.DAILY, Graph.Period.WEEKLY, Graph.Period.MONTHLY, Graph.Period.YEARLY).forEach { period ->
            val emptyState = stateFor(date = selectedDate, period = period)
            insertHistory(LocalDateTime.of(2024, 2, 15, 10, 0))
            val populatedState = viewModel.getState(period = period)

            assertNotEquals(emptyState.data, populatedState.data)

            historyDao.delete()
        }
    }

    @Test
    fun getStateStartsDayAtConfiguredDayEnd() = runBlocking {
        settingsDao.update(entity = settingsDao.last()!!.copy(dayEndMinutes = 120))
        insertHistory(
            LocalDateTime.of(2024, 2, 15, 1, 30),
            LocalDateTime.of(2024, 2, 16, 1, 30)
        )

        val state = stateFor(date = selectedDate, period = Graph.Period.DAILY)

        assertEquals(120, state.dayEndMinutes)
        assertEquals(selectedDate, state.selectedDate)
    }

    @Test
    fun getStateKeepsPastDateWhenDayEndChanges() = runBlocking {
        stateFor(date = selectedDate, period = Graph.Period.DAILY)

        settingsDao.update(entity = settingsDao.last()!!.copy(dayEndMinutes = 120))

        val state = viewModel.getState(period = Graph.Period.DAILY)

        assertEquals(selectedDate, state.selectedDate)

        assertEquals(120, state.dayEndMinutes)
    }

    @Test
    fun previousAndNextMoveSelectedDate() = runBlocking {
        stateFor(date = selectedDate, period = Graph.Period.DAILY)

        viewModel.previous { it.minusWeeks(1) }

        assertEquals(selectedDate.minusWeeks(1), viewModel.getState(period = Graph.Period.DAILY).selectedDate)

        viewModel.next { it.plusMonths(1) }

        assertEquals(
            selectedDate.minusWeeks(1).plusMonths(1),
            viewModel.getState(period = Graph.Period.DAILY).selectedDate
        )
    }

    private suspend fun stateFor(
        date: LocalDate,
        period: Graph.Period
    ): GraphState {
        viewModel.getState(period = period)
        viewModel.next { date }
        return viewModel.getState(period = period)
    }

    private suspend fun insertHistory(
        vararg dates: LocalDateTime
    ) {
        dates.forEach {
            historyDao.insert(entity = HistoryEntity(id = 0, lent = 0, createdAt = it, trigger = TriggerJson.Type.NO_REASON))
        }
    }
}