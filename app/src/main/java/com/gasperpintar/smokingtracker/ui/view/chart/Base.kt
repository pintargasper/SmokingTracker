package com.gasperpintar.smokingtracker.ui.view.chart

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import androidx.core.graphics.withClip
import androidx.core.graphics.withRotation
import com.gasperpintar.smokingtracker.R
import com.google.android.material.color.MaterialColors
import kotlin.math.abs
import kotlin.math.ceil

abstract class Base @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    open class Entry(
        val label: String,
        val value: Float
    )

    data class Data(
        val title: String = "",
        val empty: Boolean = false,
        val entries: List<Entry>
    )

    protected data class ChartPoint(
        val x: Float,
        val y: Float
    )

    var showGrid = true
    var showLabels = true
    var showValues = true
    var showZeroValues = false
    var animated = true

    var chartColor = MaterialColors.getColor(this, R.attr.appChartColor)
    var gridColor = MaterialColors.getColor(this, R.attr.appChartGridColor)
    var textColor = MaterialColors.getColor(this, R.attr.appChartTextColor)
    var forecastColor = MaterialColors.getColor(this, R.attr.appChartForecastColor)
    var uncertaintyColor = MaterialColors.getColor(this, R.attr.appChartUncertaintyColor)

    var lineWidth = 3f
    var pointRadius = 5f

    protected var chartData: Data? = null
    protected val chartArea = RectF()
    protected val density = resources.displayMetrics.density

    protected var scrollable = false
    protected var scrollOffset = 0f
    protected var maxScrollOffset = 0f

    protected var animationProgress = 1f
    private var animator: ValueAnimator? = null

    private var downX = 0f
    private var downY = 0f
    private var lastTouchX = 0f
    private var isDragging = false
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    protected val edgePadding = 15f * density
    protected val leftOffset = 45f * density
    protected val topOffset = 45f * density
    protected val rightOffset = 15f * density
    protected val bottomOffset = 65f * density

    protected val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        textSize = 11f * density
        textAlign = Paint.Align.RIGHT
    }

    protected val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        textSize = 16f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    protected val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gridColor
        strokeWidth = 1f * density
        style = Paint.Style.STROKE
    }

    protected val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    protected val pointPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    protected val pointBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    protected val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        textSize = 14f * density
        textAlign = Paint.Align.CENTER
    }

    @Override
    override fun onDraw(
        canvas: Canvas
    ) {
        super.onDraw(canvas)

        val data = chartData ?: return
        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()
        val entries = getVisibleEntries(data)
        val maxValue = getMaxValue(data)

        val viewportWidth = viewWidth - leftOffset - rightOffset
        if (viewportWidth <= 0f) return

        val contentWidth = if (scrollable && entries.size > 1) {
            maxOf(a = viewportWidth, b = (entries.size - 1) * 48f * density + edgePadding * 2f)
        } else viewportWidth

        chartArea.set(leftOffset, topOffset, leftOffset + contentWidth, viewHeight - bottomOffset)
        if (chartArea.width() <= 0f || chartArea.height() <= 0f) return

        maxScrollOffset = (contentWidth - viewportWidth).coerceAtLeast(minimumValue = 0f)
        scrollOffset = scrollOffset.coerceIn(minimumValue = 0f, maximumValue = maxScrollOffset)

        drawTitle(canvas, data.title)
        if (data.empty) {
            drawEmptyState(canvas)
            return
        }

        if (showValues) drawY(canvas, maxValue)
        canvas.withClip(leftOffset, topOffset, viewWidth - rightOffset, viewHeight) {
            if (scrollable) translate(-scrollOffset, 0f)
            if (showGrid) drawGrid(this, maxValue)
            if (showLabels) drawX(this, entries)
            drawChart(this, entries)
        }
    }

    @Override
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!scrollable) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                lastTouchX = event.x
                isDragging = false
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - downX
                val dy = event.y - downY

                if (!isDragging && abs(dx) > touchSlop && abs(dx) > abs(dy)) {
                    isDragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                }

                if (isDragging) {
                    scrollOffset = (scrollOffset + lastTouchX - event.x).coerceIn(minimumValue = 0f, maximumValue = maxScrollOffset)
                    lastTouchX = event.x
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (!isDragging) performClick()
                isDragging = false
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                isDragging = false
                return true
            }
        }
        return true
    }

    @Override
    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    @Override
    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    protected fun getPointX(
        index: Int,
        pointCount: Int,
        spacing: Float? = null
    ): Float {
        if (pointCount <= 1) return chartArea.centerX()
        val pointSpacing = spacing ?: ((chartArea.width() - edgePadding * 2f) / (pointCount - 1))
        return chartArea.left + edgePadding + index * pointSpacing
    }

    protected fun getPointY(
        value: Float,
        maxValue: Float
    ): Float {
        if (maxValue <= 0f) return chartArea.bottom
        val pointPadding = (pointRadius + lineWidth / 2f + 2f) * density
        val usableHeight = (chartArea.height() - pointPadding * 2f).coerceAtLeast(minimumValue = 0f)
        return chartArea.bottom - pointPadding - (value / maxValue).coerceIn(0f, 1f) * usableHeight
    }

    protected open fun drawTitle(
        canvas: Canvas,
        title: String
    ) {
        if (title.isBlank()) return
        canvas.drawText(title, width / 2f, 25f * density, titlePaint)
    }

    protected open fun drawGrid(
        canvas: Canvas,
        maxValue: Float
    ) {
        val maxDataValue = ceil(x = maxValue).toInt().coerceAtLeast(minimumValue = 1)
        val stepIncrement = ceil(x = (maxDataValue + 1) / 5f).toInt().coerceAtLeast(minimumValue = 1)
        val pointPadding = (pointRadius + lineWidth / 2f + 2f) * density
        val usableHeight = (chartArea.height() - pointPadding * 2f).coerceAtLeast(minimumValue = 0f)

        var value = maxDataValue
        while (value >= 0) {
            val fraction = value.toFloat() / maxDataValue
            val y = chartArea.bottom - pointPadding - fraction * usableHeight

            canvas.drawLine(chartArea.left, y, chartArea.right, y, gridPaint)
            value -= stepIncrement
        }
    }

    protected fun drawArea(
        canvas: Canvas,
        points: List<ChartPoint>,
        paint: Paint,
        color: Int
    ) {
        if (points.size < 2) return
        val fillPath = Path().apply {
            moveTo(points.first().x, chartArea.bottom)
            lineTo(points.first().x, points.first().y)

            for (i in 0 until points.lastIndex) {
                val current = points[i]
                val next = points[i + 1]
                val controlX = (current.x + next.x) / 2f
                cubicTo(controlX, current.y, controlX, next.y, next.x, next.y)
            }
            lineTo(points.last().x, chartArea.bottom)
            close()
        }

        paint.shader = LinearGradient(0f, chartArea.top, 0f,
            chartArea.bottom, color, color and 0x00FFFFFF,
            Shader.TileMode.CLAMP
        )

        canvas.drawPath(fillPath, paint)
        paint.shader = null
    }

    protected open fun drawY(
        canvas: Canvas,
        maxValue: Float
    ) {
        val maxDataValue = ceil(x = maxValue).toInt().coerceAtLeast(minimumValue = 1)

        textPaint.color = textColor
        textPaint.textAlign = Paint.Align.RIGHT

        val stepIncrement = ceil(x = (maxDataValue + 1) / 5f).toInt().coerceAtLeast(minimumValue = 1)
        val pointPadding = (pointRadius + lineWidth / 2f + 2f) * density
        val usableHeight = (chartArea.height() - pointPadding * 2f).coerceAtLeast(minimumValue = 0f)
        val textOffset = (textPaint.ascent() + textPaint.descent()) / 2f

        var value = maxDataValue
        while (value >= 0) {
            val fraction = value.toFloat() / maxDataValue
            val y = chartArea.bottom - pointPadding - fraction * usableHeight

            canvas.drawText(value.toString(), chartArea.left - 8f * density, y - textOffset, textPaint)
            value -= stepIncrement
        }
    }

    protected open fun drawX(
        canvas: Canvas,
        visibleEntries: List<Entry>
    ) {
        if (visibleEntries.isEmpty()) return

        textPaint.color = textColor
        textPaint.textAlign = Paint.Align.CENTER

        val labelStep = if (visibleEntries.size > 15) 2 else 1
        visibleEntries.forEachIndexed { index, entry ->
            if (index % labelStep != 0) return@forEachIndexed

            val x = getPointX(index = index, pointCount = visibleEntries.size)
            val labelY = chartArea.bottom + 22f * density
            canvas.withRotation(degrees = -45f, pivotX = x, pivotY = labelY) {
                drawText(entry.label, x, labelY, textPaint)
            }
        }
        textPaint.textAlign = Paint.Align.RIGHT
    }

    protected fun drawPoints(
        canvas: Canvas,
        points: List<ChartPoint>,
        color: Int = chartColor,
        showAll: Boolean = false
    ) {
        if (points.isEmpty()) return

        val step = ceil(x = points.size / 6f).toInt().coerceAtLeast(minimumValue = 1)
        val radius = pointRadius * density
        points.forEachIndexed { index, point ->
            if (showAll || index % step == 0 || index == points.lastIndex) {
                canvas.drawCircle(point.x, point.y, radius + 2f * density, pointBorderPaint)
                pointPaint.color = color
                canvas.drawCircle(point.x, point.y, radius, pointPaint)
            }
        }
    }

    protected fun drawLine(
        canvas: Canvas,
        points: List<ChartPoint>,
        paint: Paint = linePaint,
        color: Int = chartColor,
        dashed: Boolean = false
    ) {
        if (points.isEmpty()) return
        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.lastIndex) {
                val current = points[i]
                val next = points[i + 1]
                val controlX = (current.x + next.x) / 2f
                cubicTo(controlX, current.y, controlX, next.y, next.x, next.y)
            }
        }

        paint.color = color
        paint.strokeWidth = lineWidth * density
        paint.shader = null
        paint.pathEffect = if (dashed) DashPathEffect(floatArrayOf(10f * density, 7f * density), 0f)
        else null
        canvas.drawPath(path, paint)
    }

    protected fun animateChart(
        duration: Long = 400L
    ) {
        animator?.cancel()
        animationProgress = 0f
        invalidate()

        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            this.duration = duration
            interpolator = DecelerateInterpolator()
            repeatCount = 0
            addUpdateListener { animation ->
                animationProgress = animation.animatedValue as Float
                postInvalidateOnAnimation()
            }
            start()
        }
    }

    open fun setData(
        data: Data
    ) {
        chartData = data
        if (animated) animateChart()
        else {
            animator?.cancel()
            animator = null
            animationProgress = 1f
            invalidate()
        }
    }

    protected abstract fun drawChart(
        canvas: Canvas,
        entries: List<Entry>
    )

    protected open fun drawEmptyState(
        canvas: Canvas
    ) {
        canvas.drawText(
            context.getString(R.string.graph_view_info),
            width / 2f,
            chartArea.centerY() - (emptyPaint.ascent() + emptyPaint.descent()) / 2f,
            emptyPaint
        )
    }

    protected open fun getVisibleEntries(
        data: Data
    ): List<Entry> {
        return if (showZeroValues) data.entries else data.entries.filter { it.value > 0f }
    }

    protected open fun getMaxValue(
        data: Data
    ): Float {
        return data.entries.maxOfOrNull { it.value } ?: 0f
    }
}