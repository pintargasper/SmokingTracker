package com.gasperpintar.smokingtracker.ui.fragment.forecast.algorithm

import com.gasperpintar.smokingtracker._interface.IAlgorithm
import com.gasperpintar.smokingtracker.database.model.data.Graph
import com.gasperpintar.smokingtracker.ui.fragment.forecast.Engine
import org.apache.commons.math3.distribution.TDistribution
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.math.roundToInt

class LinearRegression : IAlgorithm {

    @get:Override
    override val id = 1L

    @get:Override
    override val name = "Linear Regression - OLS"

    @Override
    override fun calculate(
        entries: List<Graph.Entry>,
        settings: Engine.Settings
    ): Engine.Result {
        if (entries.isEmpty()) return Engine.Result()
        val firstDate = entries.first().date.toLocalDate()
        val lastDate = entries.last().date.toLocalDate()

        val forecastStartDate = maxOf(a = lastDate, b = settings.today)
        val knownX = entries.map {
            it.date.toLocalDate().toEpochDay().toDouble() - firstDate.toEpochDay().toDouble()
        }

        val knownY = entries.map {
            it.quantity.toDouble()
        }

        val average = knownY.average()
        if (entries.size == 1) {
            return createResult(
                history = entries,
                predictions = createPredictionsWithoutInterval(startDate = forecastStartDate, average = average, settings = settings),
                reliability = Engine.Reliability.INITIAL,
                average = average,
                trend = 0.0
            )
        }

        val meanX = knownX.average()
        val meanY = knownY.average()
        val sxx = knownX.sumOf { x ->
            (x - meanX) * (x - meanX)
        }

        val sxy = knownX.zip(other = knownY).sumOf { (x, y) ->
            (x - meanX) * (y - meanY)
        }

        if (sxx <= 0.0) {
            return createResult(
                history = entries,
                predictions = createPredictionsWithoutInterval(startDate = forecastStartDate, average = average, settings = settings),
                reliability = Engine.Reliability.INITIAL,
                average = average,
                trend = 0.0
            )
        }

        val trend = sxy / sxx
        val intercept = meanY - trend * meanX
        if (entries.size < 3) {
            return createResult(
                history = entries,
                predictions = createPredictionsWithoutInterval(
                    startDate = forecastStartDate,
                    average = average,
                    trend = trend,
                    intercept = intercept,
                    firstDate = firstDate,
                    settings = settings
                ),
                reliability = Engine.Reliability.INITIAL,
                average = average,
                trend = trend
            )
        }

        val residualSumOfSquares = knownX.zip(other = knownY).sumOf { (x, y) ->
            val residual = y - (intercept + trend * x)
            residual * residual
        }

        val degreesOfFreedom = entries.size - 2
        val residualStandardError = sqrt(x = residualSumOfSquares / degreesOfFreedom)
        val tDistribution = TDistribution(degreesOfFreedom.toDouble())

        val criticalValue = tDistribution.inverseCumulativeProbability(1.0 - (1.0 - settings.confidenceLevel) / 2.0)
        val predictions = (1..settings.forecastDays).map { day ->
            val targetDate = forecastStartDate.plusDays(day.toLong())
            val targetX = targetDate.toEpochDay().toDouble() - firstDate.toEpochDay().toDouble()
            val predictedValue = max(a = 0.0, b = intercept + trend * targetX)

            val predictionStandardError = residualStandardError * sqrt(1.0 + 1.0 / entries.size + (targetX - meanX) * (targetX - meanX) / sxx)
            val margin = criticalValue * predictionStandardError
            val lowerBound = max(a = 0.0, b = predictedValue - margin)
            val upperBound = max(a = 0.0, b = predictedValue + margin)

            Engine.Prediction(
                date = targetDate,
                quantity = predictedValue.roundToInt(),
                lowerBound = floor(x = lowerBound).toInt(),
                upperBound = ceil(x = upperBound).toInt()
            )
        }
        return createResult(
            history = entries,
            predictions = predictions,
            reliability = Engine.getReliability(recordCount = entries.size, settings = settings),
            average = average,
            trend = trend
        )
    }

    private fun createPredictionsWithoutInterval(
        startDate: LocalDate,
        average: Double,
        settings: Engine.Settings,
        trend: Double = 0.0,
        intercept: Double = average,
        firstDate: LocalDate? = null,
    ): List<Engine.Prediction> {
        return (1..settings.forecastDays).map { day ->
            val targetDate = startDate.plusDays(day.toLong())
            val predictedValue = if (firstDate != null) {
                val targetX = targetDate.toEpochDay().toDouble() - firstDate.toEpochDay().toDouble()
                max(a = 0.0, b = intercept + trend * targetX)
            } else average
            Engine.Prediction(date = targetDate, quantity = predictedValue.roundToInt())
        }
    }

    private fun createResult(
        history: List<Graph.Entry>,
        predictions: List<Engine.Prediction>,
        reliability: Engine.Reliability,
        average: Double,
        trend: Double
    ): Engine.Result {
        return Engine.Result(
            history = history,
            predictions = predictions,
            reliability = reliability,
            average = average,
            trend = trend
        )
    }
}