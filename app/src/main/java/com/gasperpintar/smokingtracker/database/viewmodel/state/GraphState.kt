package com.gasperpintar.smokingtracker.database.viewmodel.state

import com.gasperpintar.smokingtracker.database.repository.HistoryRepository
import java.time.LocalDate

data class GraphState(
    val selectedDate: LocalDate,
    val dayEndMinutes: Int,
    val graph: HistoryRepository.Graph
)