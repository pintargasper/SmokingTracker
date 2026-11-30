package com.gasperpintar.smokingtracker.database.viewmodel.state

import com.gasperpintar.smokingtracker.database.model.HistoryEntry
import com.gasperpintar.smokingtracker.database.model.data.Basic
import com.gasperpintar.smokingtracker.model.TriggerJson
import java.time.LocalDate

data class HomeState(
    val today: Basic.Today,
    val lastEntry: HistoryEntry? = null,
    val selectedDate: LocalDate = LocalDate.now(),
    val defaultTrigger: TriggerJson.Type,
    val showIntervalLabel: Boolean
)