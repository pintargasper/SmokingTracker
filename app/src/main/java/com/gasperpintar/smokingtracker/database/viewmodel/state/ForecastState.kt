package com.gasperpintar.smokingtracker.database.viewmodel.state

import com.gasperpintar.smokingtracker.database.model.data.Graph
import com.gasperpintar.smokingtracker.type.GraphInterval

data class ForecastState(
    val data: List<Graph.Entry> = emptyList(),
    val forecast: List<Graph.Entry> = emptyList(),
    val interval: GraphInterval = GraphInterval.DAILY
)