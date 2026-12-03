package com.gasperpintar.smokingtracker.ui.view.chart

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import com.gasperpintar.smokingtracker.ui.view.chart.Base.Data as BaseData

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

    private var forecastData: Data? = null

    @Override
    override fun setData(data: BaseData) {
        super.setData(data)
        if (animated) animateChart()
        else {
            animationProgress = 1f
            invalidate()
        }
    }

    fun setData(data: Data) {
        forecastData = data
        val entries = data.history + data.forecast
        setData(BaseData(
            title = data.title,
            entries = entries.map { point ->
                Entry(label = point.label, value = point.value)
            })
        )
    }

    @Override
    override fun drawChart(
        canvas: Canvas,
        entries: List<Entry>
    ) {

    }
}