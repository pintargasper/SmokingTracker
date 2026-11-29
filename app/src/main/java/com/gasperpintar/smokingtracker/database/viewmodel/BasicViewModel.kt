package com.gasperpintar.smokingtracker.database.viewmodel

import androidx.lifecycle.ViewModel
import com.gasperpintar.smokingtracker.database.repository.HistoryRepository
import com.gasperpintar.smokingtracker.database.viewmodel.state.BasicState

class BasicViewModel(
    private val historyRepository: HistoryRepository
) : ViewModel() {

    suspend fun getState(): BasicState {
        val basic = historyRepository.getBasic()
        val longestStreak = if (basic.longestPauseStart != null && basic.longestPauseEnd != null) {
            basic.longestPauseStart to basic.longestPauseEnd
        } else null

        return BasicState(
            maxCigarettes = basic.maxCigarettes,
            maxCigarettesDate = basic.maxCigarettesDate,
            minCigarettes = basic.minCigarettes,
            minCigarettesDate = basic.minCigarettesDate,
            averageCigarettes = basic.averageCigarettes,
            totalCigarettes = basic.totalCigarettes,
            firstRecordDate = basic.firstRecordDate,
            longestStreak = longestStreak,
            hasCosts = basic.hasCosts,
            totalSpent = basic.totalSpent,
            todaySpent = basic.todaySpent,
            monthSpent = basic.monthSpent,
            mostExpensiveDay = basic.mostExpensiveDay,
            mostExpensiveDaySpent = basic.mostExpensiveDaySpent
        )
    }
}