package com.gasperpintar.smokingtracker.database.viewmodel

import androidx.lifecycle.ViewModel
import com.gasperpintar.smokingtracker.database.repository.HistoryRepository
import com.gasperpintar.smokingtracker.database.viewmodel.state.ForecastState

class ForecastViewModel(
    private val historyRepository: HistoryRepository
) : ViewModel() {

    suspend fun getState(): ForecastState {
        return ForecastState(data = historyRepository.getForecastHistory())
    }
}