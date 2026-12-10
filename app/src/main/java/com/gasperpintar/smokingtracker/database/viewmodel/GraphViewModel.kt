package com.gasperpintar.smokingtracker.database.viewmodel

import androidx.lifecycle.ViewModel
import com.gasperpintar.smokingtracker.database.repository.HistoryRepository
import com.gasperpintar.smokingtracker.database.repository.SettingsRepository
import com.gasperpintar.smokingtracker.database.viewmodel.state.GraphState
import com.gasperpintar.smokingtracker.type.Graph
import com.gasperpintar.smokingtracker.utils.TimeHelper
import java.time.LocalDate

class GraphViewModel(
    private val historyRepository: HistoryRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private var selectedDate: LocalDate? = null

    fun previous(
        unit: (LocalDate) -> LocalDate
    ) {
        selectedDate = unit(requireNotNull(selectedDate))
    }

    fun next(
        unit: (LocalDate) -> LocalDate
    ) {
        selectedDate = unit(requireNotNull(selectedDate))
    }

    fun selectDate(
        date: LocalDate
    ) {
        selectedDate = date
    }

    suspend fun getState(
        period: Graph.Period,
        isLent: Boolean = false
    ): GraphState {
        val settings = settingsRepository.get()!!
        val dayEndMinutes = settings.dayEndMinutes
        if (selectedDate == null) selectedDate = TimeHelper.dayDate(dayEndMinutes = dayEndMinutes)
        val date = requireNotNull(selectedDate)
        return GraphState(
            firstEntryDate = historyRepository.getFirst()?.createdAt?.toLocalDate(),
            selectedDate = date,
            dayEndMinutes = dayEndMinutes,
            type = settings.graphStyle,
            animate = settings.animateGraph,
            zeroValues = settings.zeroValuesGraph,
            data = getGraph(period, date, isLent)
        )
    }

    private suspend fun getGraph(
        period: Graph.Period,
        date: LocalDate,
        isLent: Boolean
    ) = when (period) {
        Graph.Period.DAILY -> historyRepository.getGraphDay(date = date, lent =  isLent, period = Graph.Period.DAILY)
        Graph.Period.WEEKLY -> historyRepository.getGraphWeek(date = date, lent = isLent, period = Graph.Period.WEEKLY)
        Graph.Period.MONTHLY -> historyRepository.getGraphMonth(date = date, lent = isLent, period = Graph.Period.MONTHLY)
        Graph.Period.YEARLY -> historyRepository.getGraphYear(date = date, lent = isLent, period = Graph.Period.YEARLY)
    }
}