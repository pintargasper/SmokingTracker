package com.gasperpintar.smokingtracker._interface

import com.gasperpintar.smokingtracker.database.model.data.Graph
import com.gasperpintar.smokingtracker.ui.fragment.forecast.Engine

interface IAlgorithm: IIdentifiable {

    @get:Override
    override val id: Long
    val name: String

    fun calculate(
        entries: List<Graph.Entry>,
        settings: Engine.Settings
    ): Engine.Result
}