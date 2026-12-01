package com.gasperpintar.smokingtracker.database.viewmodel

import androidx.lifecycle.ViewModel
import com.gasperpintar.smokingtracker.database.model.TriggerEntry
import com.gasperpintar.smokingtracker.database.repository.HistoryRepository
import com.gasperpintar.smokingtracker.database.repository.TriggerRepository
import com.gasperpintar.smokingtracker.database.viewmodel.state.TriggerState
import com.gasperpintar.smokingtracker.model.TriggerJson

class TriggerViewModel(
    private val triggerRepository: TriggerRepository,
    private val historyRepository: HistoryRepository
) : ViewModel() {

    suspend fun getState(): TriggerState {
        val counts = historyRepository.getTriggers()
        val triggers = triggerRepository.getAll().map { trigger ->
            counts.firstOrNull { it.type == trigger.type }?.let {
                trigger.copy(value = it.value, percent = it.percent)
            } ?: trigger
        }.let { list ->
            if (list.any { it.type == TriggerJson.Type.NO_REASON }) list
            else list + TriggerEntry(id = -1L, type = TriggerJson.Type.NO_REASON)
        }

        return TriggerState(
            mostCommon = triggers.firstOrNull {
                it.type == counts.firstOrNull { count -> count.mostCommon }?.type
            },
            triggers = triggers
        )
    }
}