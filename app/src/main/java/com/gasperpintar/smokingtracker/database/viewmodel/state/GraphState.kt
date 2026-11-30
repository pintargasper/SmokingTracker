package com.gasperpintar.smokingtracker.database.viewmodel.state

import com.gasperpintar.smokingtracker.database.model.data.Graph
import java.time.LocalDate

data class GraphState(
    val selectedDate: LocalDate,
    val dayEndMinutes: Int,
    val data: Graph.Data
)