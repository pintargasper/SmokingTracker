package com.gasperpintar.smokingtracker.ui.fragment.forecast

import com.gasperpintar.smokingtracker._interface.IAlgorithm
import com.gasperpintar.smokingtracker.database.model.data.Graph
import com.gasperpintar.smokingtracker.ui.fragment.forecast.algorithm.LinearRegression
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object Engine {

    private const val DEFAULT_FORECAST_DAYS = 90
    private const val DEFAULT_CONFIDENCE_LEVEL = 0.75
    private const val DEFAULT_MINIMUM_RECORDS = 14

    enum class Reliability {
        INITIAL,
        LOW,
        MEDIUM,
        HIGH
    }

    data class Prediction(
        val date: LocalDate,
        val quantity: Int,
        val lowerBound: Int? = null,
        val upperBound: Int? = null
    )

    data class Result(
        val history: List<Graph.Entry> = emptyList(),
        val predictions: List<Prediction> = emptyList(),
        val reliability: Reliability = Reliability.INITIAL,
        val average: Double = 0.0,
        val trend: Double = 0.0,
        val algorithmId: Long = 0L,
        val algorithmName: String = ""
    )

    data class Settings(
        val forecastDays: Int = DEFAULT_FORECAST_DAYS,
        val confidenceLevel: Double = DEFAULT_CONFIDENCE_LEVEL,
        val minimumForReliableForecast: Int = DEFAULT_MINIMUM_RECORDS,
        val today: LocalDate = LocalDate.now()
    )

    private val algorithms: List<IAlgorithm> = listOf(
        LinearRegression()
    )

    fun calculate(
        entries: List<Graph.Entry>,
        settings: Settings = Settings(),
        algorithmId: Long = algorithms.first().id
    ): Result {
        require(value = settings.forecastDays > 0) {
            "Forecast days must be greater than zero"
        }

        require(value = settings.confidenceLevel > 0.0 && settings.confidenceLevel < 1.0) {
            "Confidence level must be between zero and one"
        }

        require(value = settings.minimumForReliableForecast > 0) {
            "Minimum records must be greater than zero"
        }

        val algorithm = algorithms.firstOrNull {
            it.id == algorithmId
        } ?: throw IllegalArgumentException(
            "Unknown forecast algorithm: $algorithmId"
        )

        val history = entries.filter { it.quantity > 0 }.groupBy { it.date.toLocalDate() }.map { (date, dailyEntries) ->
            Graph.Entry(quantity = dailyEntries.sumOf { it.quantity }, date = date.atStartOfDay())
        }.sortedBy { it.date }

        if (history.isEmpty()) return Result(algorithmId = algorithm.id, algorithmName = algorithm.name)
        val effectiveSettings = settings.copy(forecastDays = getDays(history))
        return algorithm.calculate(entries = history, settings = effectiveSettings).copy(
            history = history,
            reliability = getReliability(recordCount = history.size, settings = settings),
            algorithmId = algorithm.id,
            algorithmName = algorithm.name
        )
    }

    private fun getDays(
        history: List<Graph.Entry>
    ): Int {
        if (history.isEmpty()) return 7
        val firstDate = history.first().date.toLocalDate()
        val lastDate = history.last().date.toLocalDate()

        val historyDays = ChronoUnit.DAYS.between(firstDate, lastDate).toInt() + 1
        return when {
            historyDays < 14 -> 7
            historyDays < 30 -> 14
            historyDays < 60 -> 30
            historyDays < 90 -> 45
            historyDays < 180 -> 60
            else -> DEFAULT_FORECAST_DAYS
        }
    }

    internal fun getReliability(
        recordCount: Int,
        settings: Settings
    ): Reliability = when {
        recordCount < 3 -> Reliability.INITIAL
        recordCount < settings.minimumForReliableForecast -> Reliability.LOW
        recordCount < 30 -> Reliability.MEDIUM
        else -> Reliability.HIGH
    }
}