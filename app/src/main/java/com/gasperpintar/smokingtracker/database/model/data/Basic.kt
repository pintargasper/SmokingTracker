package com.gasperpintar.smokingtracker.database.model.data

import com.gasperpintar.smokingtracker.database.model.HistoryEntry
import com.gasperpintar.smokingtracker.model.TriggerJson
import java.time.LocalDateTime

object Basic {

    data class Counts(
        val daily: Int,
        val weekly: Int,
        val monthly: Int
    )

    data class Today(
        val counts: Counts,
        val history: List<HistoryEntry>
    )

    data class Basic(
        val maxCigarettes: Int,
        val maxCigarettesDate: String?,
        val minCigarettes: Int,
        val minCigarettesDate: String?,
        val averageCigarettes: Double,
        val totalCigarettes: Int,
        val firstRecordDate: LocalDateTime?,
        val longestPauseStart: LocalDateTime?,
        val longestPauseEnd: LocalDateTime?,
        val hasCosts: Boolean,
        val totalSpent: Double,
        val todaySpent: Double,
        val monthSpent: Double,
        val mostExpensiveDay: String?,
        val mostExpensiveDaySpent: Double
    )

    data class Trigger(
        val type: TriggerJson.Type,
        val value: Int,
        val percent: Double,
        val mostCommon: Boolean
    )
}