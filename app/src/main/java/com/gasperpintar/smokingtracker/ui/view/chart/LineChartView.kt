package com.gasperpintar.smokingtracker.ui.view.chart

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import androidx.core.graphics.withClip

class LineChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : Base(context, attrs) {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    @Override
    override fun drawChart(
        canvas: Canvas,
        entries: List<Entry>
    ) {
        val maxValue = entries.maxOfOrNull { it.value } ?: 0f
        if (maxValue <= 0f) return

        val visibleEntries = entries.filter { it.value > 0f }
        if (visibleEntries.isEmpty()) return

        val points = visibleEntries.mapIndexed { index, entry ->
            ChartPoint(
                x = getPointX(index = index, pointCount = visibleEntries.size),
                y = getPointY(value = entry.value, maxValue = maxValue)
            )
        }

        val revealTop = chartArea.bottom - chartArea.height() * animationProgress
        canvas.withClip(left = chartArea.left, top = revealTop, right = chartArea.right, bottom = chartArea.bottom) {
            drawArea(canvas = this, points = points, paint = fillPaint, color = chartColor)
            drawLine(canvas = this, points = points)
            drawPoints(canvas = this, points = points, showAll = true)
        }
    }
}