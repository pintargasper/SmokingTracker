package com.gasperpintar.smokingtracker.database.viewmodel.state

import com.gasperpintar.smokingtracker.database.model.data.Graph

data class ForecastState(
    val data: List<Graph.Entry> = emptyList()
)