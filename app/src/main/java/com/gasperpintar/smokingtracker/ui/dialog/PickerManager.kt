package com.gasperpintar.smokingtracker.ui.dialog

import android.R as AR
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.gasperpintar.smokingtracker.R
import com.gasperpintar.smokingtracker.utils.TimeHelper
import com.gasperpintar.smokingtracker.utils.ViewHelper.dp
import java.time.DayOfWeek
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Calendar
import java.util.Locale

object PickerManager {

    fun showMonthPicker(
        container: LinearLayout,
        selectedDate: Calendar
    ) {
        var displayedYear = selectedDate.get(Calendar.YEAR)

        fun render() {
            container.removeAllViews()
            addHeader(
                container = container,
                title = displayedYear.toString(),
                onPrevious = {
                    displayedYear--
                    render()
                },
                onNext = {
                    displayedYear++
                    render()
                }
            )
            addGrid(
                container = container,
                items = Month.entries.map {
                    it.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                },
                selectedIndex = selectedDate.get(Calendar.MONTH).takeIf {
                    selectedDate.get(Calendar.YEAR) == displayedYear
                },
                onSelect = { index ->
                    selectedDate.set(displayedYear, index, 1, 0, 0, 0)
                    selectedDate.set(Calendar.MILLISECOND, 0)
                    render()
                }
            )
        }
        render()
    }

    fun showYearPicker(
        container: LinearLayout,
        selectedDate: Calendar
    ) {
        var firstYear = (selectedDate.get(Calendar.YEAR) / 10) * 10 - 1

        fun render() {
            container.removeAllViews()
            addHeader(
                container = container,
                title = "$firstYear – ${firstYear + 11}",
                onPrevious = {
                    firstYear -= 12
                    render()
                },
                onNext = {
                    firstYear += 12
                    render()
                }
            )
            addGrid(
                container = container,
                items = (firstYear..firstYear + 11).map {
                    it.toString()
                },
                selectedIndex = (selectedDate.get(Calendar.YEAR) - firstYear).takeIf {
                    selectedDate.get(Calendar.YEAR) in firstYear..firstYear + 11
                },
                onSelect = { index ->
                    selectedDate.set(firstYear + index, Calendar.JANUARY, 1, 0, 0, 0)
                    selectedDate.set(Calendar.MILLISECOND, 0)
                    render()
                }
            )
        }
        render()
    }

    fun showWeekPicker(
        container: LinearLayout,
        selectedDate: Calendar
    ) {
        var displayedMonth = YearMonth.from(TimeHelper.toLocalDate(calendar = selectedDate))
        val context = container.context
        val locale = Locale.getDefault()

        fun render() {
            container.removeAllViews()
            addHeader(
                container = container,
                title = "${displayedMonth.month.getDisplayName(TextStyle.FULL, locale)} ${displayedMonth.year}",
                onPrevious = {
                    displayedMonth = displayedMonth.minusMonths(1)
                    render()
                },
                onNext = {
                    displayedMonth = displayedMonth.plusMonths(1)
                    render()
                }
            )

            val weekdayRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }

            DayOfWeek.entries.forEach { day ->
                weekdayRow.addView(
                    TextView(context).apply {
                        text = day.getDisplayName(TextStyle.SHORT, locale).take(n = 2)
                        gravity = Gravity.CENTER
                        setTextAppearance(getThemeStyle(context, R.attr.appCaptionStyle))
                    },
                    LinearLayout.LayoutParams(0, 36.dp(context), 1f)
                )
            }
            container.addView(weekdayRow)

            val firstDay = displayedMonth.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val selectedMonday = TimeHelper.toLocalDate(calendar = selectedDate).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

            repeat(times = 6) { weekIndex ->
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                }

                repeat(times = 7) { dayIndex ->
                    val date = firstDay.plusDays((weekIndex * 7 + dayIndex).toLong())
                    val isSelectedWeek = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) == selectedMonday
                    val cell = createWeekPickerCell(context = context, text = date.dayOfMonth.toString(), selected = isSelectedWeek, position = dayIndex).apply {
                        alpha = if (YearMonth.from(date) == displayedMonth) 1f else 0.4f
                        setOnClickListener {
                            val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                            selectedDate.set(monday.year, monday.monthValue - 1, monday.dayOfMonth, 0, 0, 0)
                            selectedDate.set(Calendar.MILLISECOND, 0)
                            render()
                        }
                    }
                    row.addView(cell, LinearLayout.LayoutParams(0, 44.dp(context), 1f))
                }
                container.addView(row)
            }
        }
        render()
    }

    fun addHeader(
        container: LinearLayout,
        title: String,
        onPrevious: () -> Unit,
        onNext: () -> Unit
    ) {
        val context = container.context
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        fun navigationButton(
            text: String,
            action: () -> Unit
        ) = TextView(context).apply {
            this.text = text
            gravity = Gravity.CENTER

            setPadding(16, 12, 16, 12)
            setTextAppearance(getThemeStyle(context, R.attr.appBodyStyle))
            background = getSelectableBackground(context)

            setOnClickListener {
                action()
            }
        }

        header.addView(
            navigationButton("<", onPrevious),
            LinearLayout.LayoutParams(48.dp(context), 48.dp(context))
        )

        header.addView(
            TextView(context).apply {
                this.text = title
                gravity = Gravity.CENTER
                setTextAppearance(getThemeStyle(context, R.attr.appTitleStyle))
            },
            LinearLayout.LayoutParams(0, 48.dp(context), 1f)
        )

        header.addView(navigationButton(">", onNext), LinearLayout.LayoutParams(48.dp(context), 48.dp(context)))
        container.addView(header)
    }

    fun addGrid(
        container: LinearLayout,
        items: List<String>,
        selectedIndex: Int?,
        onSelect: (Int) -> Unit
    ) {
        val context = container.context
        items.chunked(size = 3).forEachIndexed { rowIndex, rowItems ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }

            rowItems.forEachIndexed { columnIndex, item ->
                val index = rowIndex * 3 + columnIndex
                val cell = createCircularPickerCell(context = context, text = item, selected = index == selectedIndex).apply {
                    setOnClickListener {
                        onSelect(index)
                    }
                }
                row.addView(cell, LinearLayout.LayoutParams(0, 52.dp(context), 1f))
            }

            repeat(times = 3 - rowItems.size) {
                row.addView(View(context), LinearLayout.LayoutParams(0, 52.dp(context), 1f))
            }
            container.addView(row)
        }
    }

    private fun createCircularPickerCell(
        context: Context,
        text: String,
        selected: Boolean
    ): FrameLayout {
        val size = 40.dp(context)
        val textView = TextView(context).apply {
            this.text = text
            gravity = Gravity.CENTER

            setTextAppearance(getThemeStyle(context, R.attr.appBodyStyle))
            if (selected) {
                setTextColor(getThemeColor(context, R.attr.appDatePickerInverseColor))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(getThemeColor(context, R.attr.appDatePickerActivatedColor))
                }
                setTypeface(typeface, Typeface.BOLD)
            } else background = getSelectableBackground(context)
        }

        return FrameLayout(context).apply {
            addView(textView, FrameLayout.LayoutParams(size, size, Gravity.CENTER))
        }
    }

    private fun createWeekPickerCell(
        context: Context,
        text: String,
        selected: Boolean,
        position: Int,
    ): TextView {
        return TextView(context).apply {
            this.text = text
            gravity = Gravity.CENTER
            setTextAppearance(getThemeStyle(context, R.attr.appBodyStyle))

            if (selected) {
                setTextColor(getThemeColor(context, R.attr.appDatePickerInverseColor))
                val radius = 22.dp(context).toFloat()
                val cornerRadii = when (position) {
                    0 -> floatArrayOf(radius, radius, 0f, 0f, 0f, 0f, radius, radius)
                    6 -> floatArrayOf(0f, 0f, radius, radius, radius, radius, 0f, 0f)
                    else -> floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
                }

                background = GradientDrawable().apply {
                    setColor(getThemeColor(context, R.attr.appDatePickerActivatedColor))
                    setCornerRadii(cornerRadii)
                }
                setTypeface(typeface, Typeface.BOLD)
            } else {
                background = getSelectableBackground(context)
            }
        }
    }

    private fun getThemeColor(
        context: Context,
        attribute: Int
    ): Int {
        val attributes = context.obtainStyledAttributes(intArrayOf(attribute))
        return try {
            attributes.getColor(0, Color.TRANSPARENT)
        } finally {
            attributes.recycle()
        }
    }

    private fun getThemeStyle(
        context: Context,
        attribute: Int
    ): Int {
        val value = TypedValue()
        context.theme.resolveAttribute(attribute, value, true)
        return value.resourceId
    }

    private fun getSelectableBackground(
        context: Context
    ): Drawable {
        val attributes = context.obtainStyledAttributes(intArrayOf(AR.attr.selectableItemBackground))
        return try {
            requireNotNull(attributes.getDrawable(0))
        } finally {
            attributes.recycle()
        }
    }
}