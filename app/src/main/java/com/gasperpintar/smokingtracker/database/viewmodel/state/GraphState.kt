package com.gasperpintar.smokingtracker.database.viewmodel.state

import com.gasperpintar.smokingtracker.type.Graph as GraphType
import com.gasperpintar.smokingtracker.database.model.data.Graph
import java.time.LocalDate

data class GraphState(
    val firstEntryDate: LocalDate?,
    val selectedDate: LocalDate,
    val dayEndMinutes: Int,
    val type: GraphType.View,
    val animate: Boolean,
    val zeroValues: Boolean,
    val data: Graph.Data
)