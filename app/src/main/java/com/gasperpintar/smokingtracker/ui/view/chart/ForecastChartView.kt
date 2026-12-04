package com.gasperpintar.smokingtracker.ui.view.chart

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import androidx.core.graphics.withClip
import androidx.core.graphics.withRotation
import com.gasperpintar.smokingtracker.ui.view.chart.Base.Data as BaseData
import kotlin.math.max

class ForecastChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : Base(context, attrs) {

    class Point(
        label: String,
        value: Float,
        val lowerBound: Float? = null,
        val upperBound: Float? = null
    ) : Entry(label = label, value = value)

    data class Data(
        val title: String = "",
        val history: List<Point>,
        val forecast: List<Point>
    )

    private val maxHistory = 12
    private val maxForecast = 25
    private val pointSpacingDp = 48f

    private var forecastData: Data? = null
    private var pointSpacing = pointSpacingDp * density
    private var positionAtForecast = true

    private val uncertaintyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        pathEffect = DashPathEffect(floatArrayOf(6f * density, 4f * density), 0f)
    }

    init {
        scrollable = true
    }

    fun setData(
        data: Data
    ) {
        val visibleData = data.copy(history = data.history.takeLast(n = maxHistory), forecast = data.forecast.take(n = maxForecast))

        forecastData = visibleData
        positionAtForecast = true

        val entries = visibleData.history + visibleData.forecast
        setData(BaseData(
            title = visibleData.title,
            entries = entries.map {
                Entry(it.label, it.value)
            }
        ))
    }

    @Override
    override fun onDraw(
        canvas: Canvas
    ) {
        val data = chartData ?: return
        val forecast = forecastData ?: return

        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()
        val viewportWidth = (viewWidth - leftOffset - rightOffset).coerceAtLeast(minimumValue = 0f)

        if (viewportWidth <= 0f) return
        val entries = getVisibleEntries(data)
        val maxValue = getMaxValue(data)

        if (entries.isEmpty() || maxValue <= 0f) {
            chartArea.set(leftOffset, topOffset, viewWidth - rightOffset, viewHeight - bottomOffset)
            drawTitle(canvas, data.title)
            drawEmptyState(canvas)
            return
        }

        val totalCount = entries.size
        val historyCount = forecast.history.size
        val availableWidth = (viewportWidth - edgePadding * 2f).coerceAtLeast(minimumValue = 0f)

        pointSpacing = if (totalCount > 1) max(a = pointSpacingDp * density, b = availableWidth / (totalCount - 1)) else viewportWidth

        val contentWidth = if (totalCount > 1) {
            max(a = viewportWidth, b = (totalCount - 1) * pointSpacing + edgePadding * 2f)
        } else viewportWidth

        chartArea.set(leftOffset, topOffset, leftOffset + contentWidth, viewHeight - bottomOffset)
        maxScrollOffset = (contentWidth - viewportWidth).coerceAtLeast(minimumValue = 0f)
        if (positionAtForecast) {
            val dividerX = getPointX(index = historyCount, pointCount = totalCount, spacing = pointSpacing) - pointSpacing / 2f
            scrollOffset = (dividerX - (leftOffset + viewportWidth / 2f)).coerceIn(minimumValue = 0f, maximumValue = maxScrollOffset)
            positionAtForecast = false
        }
        scrollOffset = scrollOffset.coerceIn(minimumValue = 0f, maximumValue = maxScrollOffset)

        drawTitle(canvas, data.title)

        if (showValues) drawY(canvas, maxValue)
        canvas.withClip(leftOffset, topOffset, viewWidth - rightOffset, viewHeight) {
            translate(-scrollOffset, 0f)

            if (showGrid) drawGrid(this, maxValue)
            if (showLabels) drawX(this, entries)

            drawChart(this, entries)
        }
    }

    @Override
    override fun drawChart(
        canvas: Canvas,
        entries: List<Entry>
    ) {
        val data = forecastData ?: return
        val historyCount = data.history.size
        val totalCount = entries.size

        if (totalCount == 0) return

        val maxValue = getMaxValue(chartData ?: return)
        if (maxValue <= 0f) return

        fun getPoint(
            index: Int,
            value: Float
        ): ChartPoint {
            val x = getPointX(index = index, pointCount = totalCount, spacing = pointSpacing)
            val y = getPointY(value = value, maxValue = maxValue)
            return ChartPoint(x, y)
        }

        val historyPoints = data.history.mapIndexed { index, point ->
            getPoint(index, point.value)
        }

        val forecastPoints = data.forecast.mapIndexed { index, point ->
            getPoint(historyCount + index, point.value)
        }

        val revealTop = chartArea.bottom - chartArea.height() * animationProgress
        canvas.withClip(chartArea.left, revealTop, chartArea.right, chartArea.bottom) {

            drawUncertainty(canvas = this, data = data, startIndex = historyCount, getPoint = ::getPoint)
            drawLine(canvas = this, points = historyPoints, color = chartColor)
            drawPoints(canvas = this, points = historyPoints, color = chartColor, showAll = true)

            val forecastLinePoints = buildList {
                historyPoints.lastOrNull()?.let(block = ::add)
                addAll(elements = forecastPoints)
            }

            drawLine(canvas = this, points = forecastLinePoints, color = forecastColor, dashed = true)
            drawPoints(canvas = this, points = forecastPoints, color = forecastColor, showAll = true)

            if (historyPoints.isNotEmpty() && forecastPoints.isNotEmpty()) {
                val dividerX = (historyPoints.last().x + forecastPoints.first().x) / 2f
                dividerPaint.color = textColor
                drawLine(dividerX, chartArea.top, dividerX, chartArea.bottom, dividerPaint)
            }
        }
    }

    @Override
    override fun drawX(
        canvas: Canvas,
        visibleEntries: List<Entry>
    ) {
        if (visibleEntries.isEmpty()) return

        textPaint.color = textColor
        textPaint.textAlign = Paint.Align.CENTER

        visibleEntries.forEachIndexed { index, entry ->
            val x = getPointX(index = index, pointCount = visibleEntries.size, spacing = pointSpacing)
            val labelY = chartArea.bottom + 22f * density
            canvas.withRotation(degrees = -45f, pivotX = x, pivotY = labelY) {
                drawText(entry.label, x, labelY, textPaint)
            }
        }
        textPaint.textAlign = Paint.Align.RIGHT
    }

    @Override
    override fun getVisibleEntries(
        data: BaseData
    ): List<Entry> {
        return data.entries
    }

    @Override
    override fun getMaxValue(
        data: BaseData
    ): Float {
        val forecast = forecastData ?: return super.getMaxValue(data)
        return max(a = data.entries.maxOfOrNull { it.value } ?: 0f, b = forecast.forecast.maxOfOrNull { it.upperBound ?: it.value } ?: 0f)
    }

    private fun drawUncertainty(
        canvas: Canvas,
        data: Data,
        startIndex: Int,
        getPoint: (Int, Float) -> ChartPoint
    ) {
        val boundedPoints = data.forecast.mapIndexedNotNull { index, point ->
            val lower = point.lowerBound
            val upper = point.upperBound

            if (lower == null || upper == null) null
            else Pair(
                getPoint(startIndex + index, lower.coerceAtLeast(minimumValue = 0f)),
                getPoint(startIndex + index, upper.coerceAtLeast(minimumValue = 0f))
            )
        }

        if (boundedPoints.size < 2) return
        val path = Path().apply {
            moveTo(boundedPoints.first().first.x, boundedPoints.first().first.y)

            boundedPoints.forEach { (lower, _) ->
                lineTo(lower.x, lower.y)
            }

            boundedPoints.asReversed().forEach { (_, upper) ->
                lineTo(upper.x, upper.y)
            }
            close()
        }

        uncertaintyPaint.color = uncertaintyColor
        uncertaintyPaint.alpha = 65
        canvas.drawPath(path, uncertaintyPaint)
    }
}