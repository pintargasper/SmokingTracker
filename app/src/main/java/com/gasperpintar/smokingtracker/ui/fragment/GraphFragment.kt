package com.gasperpintar.smokingtracker.ui.fragment

import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.gasperpintar.smokingtracker.Application
import com.gasperpintar.smokingtracker.R
import com.gasperpintar.smokingtracker.database.viewmodel.GraphViewModel
import com.gasperpintar.smokingtracker.database.viewmodel.state.GraphState
import com.gasperpintar.smokingtracker.databinding.FragmentGraphAnalyticalBinding
import com.gasperpintar.smokingtracker.databinding.FragmentGraphBinding
import com.gasperpintar.smokingtracker.databinding.FragmentGraphComparisonBinding
import com.gasperpintar.smokingtracker.di.ModelFactory
import com.gasperpintar.smokingtracker.type.Graph
import com.gasperpintar.smokingtracker.ui.dialog.DialogManager
import com.gasperpintar.smokingtracker.ui.view.chart.Base as ChartBase
import com.gasperpintar.smokingtracker.utils.LocalizationHelper
import com.gasperpintar.smokingtracker.utils.TimeHelper
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters

class GraphFragment : Base<FragmentGraphBinding>(
    bindingInflater = FragmentGraphBinding::inflate
) {

    private val viewModel: GraphViewModel by viewModels {
        ModelFactory(container = (requireActivity().application as Application).container)
    }

    private val analytical get() = checkNotNull(analyticalBinding)
    private val comparison get() = checkNotNull(comparisonBinding)

    private var analyticalBinding: FragmentGraphAnalyticalBinding? = null
    private var comparisonBinding: FragmentGraphComparisonBinding? = null

    private var state: GraphState? = null
    private var selectedPeriod = Graph.Period.DAILY
    private var selectedType = Graph.Type.NORMAL

    private val periods = listOf(Graph.Period.DAILY, Graph.Period.WEEKLY, Graph.Period.MONTHLY, Graph.Period.YEARLY)

    @Override
    override fun initialize() {
        showContent()
    }

    @Override
    override fun onResume() {
        viewLifecycleOwner.lifecycleScope.launch {
            load()
        }
        super.onResume()
    }

    private fun setupView(
        state: GraphState
    ) {
        binding.graphContent.removeAllViews()
        analyticalBinding = null
        comparisonBinding = null

        when (state.type) {
            Graph.View.ADVANCED -> {
                analyticalBinding = FragmentGraphAnalyticalBinding.inflate(
                    layoutInflater,
                    binding.graphContent,
                    true
                )
                setupAnalytical()
            }
            Graph.View.DEFAULT -> {
                comparisonBinding = FragmentGraphComparisonBinding.inflate(
                    layoutInflater,
                    binding.graphContent,
                    true
                )
                setupComparison()
            }
        }
    }

    private fun setupAnalytical() {
        setupSelection()
        setupNavigation()
        updateStatsVisibility()
    }

    private fun setupComparison() {
        comparison.apply {
            listOf(currentDateDaily, currentDateWeekly, currentDateMonthly, currentDateYearly).forEach { view ->
                view.setOnClickListener {
                    viewLifecycleOwner.lifecycleScope.launch {
                        val date = state?.selectedDate
                        DialogManager.showDatePickerDialog(
                            context = requireActivity(),
                            initialDate = TimeHelper.fromLocalDate(date!!),
                            period = when (view) {
                                currentDateWeekly -> Graph.Period.WEEKLY
                                currentDateMonthly -> Graph.Period.MONTHLY
                                currentDateYearly -> Graph.Period.YEARLY
                                else -> Graph.Period.DAILY
                            }
                        ) { date ->
                            viewLifecycleOwner.lifecycleScope.launch {
                                viewModel.selectDate(TimeHelper.toLocalDate(calendar = date))
                                load()
                            }
                        }
                    }
                }
            }
            setupNavigation(period = Graph.Period.DAILY, previous = previousGraphDaily, next = nextGraphDaily)
            setupNavigation(period = Graph.Period.WEEKLY, previous = previousGraphWeekly, next = nextGraphWeekly)
            setupNavigation(period = Graph.Period.MONTHLY, previous = previousGraphMonthly, next = nextGraphMonthly)
            setupNavigation(period = Graph.Period.YEARLY, previous = previousGraphYearly, next = nextGraphYearly)
        }
    }

    private fun setupSelection() = analytical.apply {
        currentDateGraph.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                val date = state?.selectedDate
                DialogManager.showDatePickerDialog(
                    context = requireActivity(),
                    initialDate = TimeHelper.fromLocalDate(date!!),
                    period = selectedPeriod
                ) { date ->
                    viewLifecycleOwner.lifecycleScope.launch {
                        viewModel.selectDate(TimeHelper.toLocalDate(calendar = date))
                        load()
                    }
                }
            }
        }

        periodToggleGroup.check(when (selectedPeriod) {
            Graph.Period.DAILY -> R.id.period_daily
            Graph.Period.WEEKLY -> R.id.period_weekly
            Graph.Period.MONTHLY -> R.id.period_monthly
            Graph.Period.YEARLY -> R.id.period_yearly
        })

        typeToggleGroup.check(when (selectedType) {
            Graph.Type.NORMAL -> R.id.type_normal
            Graph.Type.BORROWED -> R.id.type_borrowed
        })

        periodToggleGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            selectedPeriod = when (checkedId) {
                R.id.period_daily -> Graph.Period.DAILY
                R.id.period_weekly -> Graph.Period.WEEKLY
                R.id.period_monthly -> Graph.Period.MONTHLY
                R.id.period_yearly -> Graph.Period.YEARLY
                else -> return@addOnButtonCheckedListener
            }

            updateStatsVisibility()
            viewLifecycleOwner.lifecycleScope.launch {
                load()
            }
        }

        typeToggleGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            selectedType = when (checkedId) {
                R.id.type_normal -> Graph.Type.NORMAL
                R.id.type_borrowed -> Graph.Type.BORROWED
                else -> return@addOnButtonCheckedListener
            }

            viewLifecycleOwner.lifecycleScope.launch {
                load()
            }
        }
    }

    private fun setupNavigation() = analytical.apply {
        previousGraph.setOnClickListener {
            navigate(period = selectedPeriod, forward = false)
        }

        nextGraph.setOnClickListener {
            navigate(period = selectedPeriod, forward = true)
        }
    }

    private fun setupNavigation(
        period: Graph.Period,
        previous: View,
        next: View
    ) {
        previous.setOnClickListener {
            navigate(period = period, forward = false)
        }

        next.setOnClickListener {
            navigate(period = period, forward = true)
        }
    }

    private fun navigate(
        period: Graph.Period,
        forward: Boolean
    ) {
        val changeDate: (LocalDate) -> LocalDate = { date ->
            val amount = if (forward) 1L else -1L
            when (period) {
                Graph.Period.DAILY -> date.plusDays(amount)
                Graph.Period.WEEKLY -> date.plusWeeks(amount)
                Graph.Period.MONTHLY -> date.plusMonths(amount)
                Graph.Period.YEARLY -> date.plusYears(amount)
            }
        }

        if (forward) viewModel.next(unit = changeDate)
        else viewModel.previous(unit = changeDate)

        viewLifecycleOwner.lifecycleScope.launch {
            load()
        }
    }

    private suspend fun load() {
        val currentState = viewModel.getState(period = selectedPeriod, isLent = selectedType == Graph.Type.BORROWED)

        state = currentState
        val needsSetup = when (currentState.type) {
            Graph.View.ADVANCED -> analyticalBinding == null
            Graph.View.DEFAULT -> comparisonBinding == null
        }

        if (needsSetup) setupView(state = currentState)
        when (currentState.type) {
            Graph.View.ADVANCED -> loadAnalytical(state = currentState)
            Graph.View.DEFAULT -> loadComparison()
        }
    }

    private fun loadAnalytical(
        state: GraphState
    ) {
        analytical.apply {
            updateDate(state = state, period = selectedPeriod, target = currentDateGraph)
            updateStatistics(state = state, period = selectedPeriod)
            updateChart(period = selectedPeriod, state = state, chart = graphView)
        }
    }

    private suspend fun loadComparison() {
        val states = periods.associateWith { period ->
            viewModel.getState(period = period, isLent = selectedType == Graph.Type.BORROWED)
        }

        comparison.apply {
            updateChart(period = Graph.Period.DAILY, state = states.getValue(key = Graph.Period.DAILY), chart = graphViewDaily)
            updateDate(state = states.getValue(key = Graph.Period.DAILY), period = Graph.Period.DAILY, target = currentDateDaily)
            updateChart(period = Graph.Period.WEEKLY, state = states.getValue(key = Graph.Period.WEEKLY), chart = graphViewWeekly)
            updateDate(state = states.getValue(key = Graph.Period.WEEKLY), period = Graph.Period.WEEKLY, target = currentDateWeekly)
            updateChart(period = Graph.Period.MONTHLY, state = states.getValue(key = Graph.Period.MONTHLY), chart = graphViewMonthly)
            updateDate(state = states.getValue(key = Graph.Period.MONTHLY), period = Graph.Period.MONTHLY, target = currentDateMonthly)
            updateChart(period = Graph.Period.YEARLY, state = states.getValue(key = Graph.Period.YEARLY), chart = graphViewYearly)
            updateDate(state = states.getValue(key = Graph.Period.YEARLY), period = Graph.Period.YEARLY, target = currentDateYearly)
        }
    }

    private fun updateStatsVisibility() = analytical.apply {
        dailyStats.isVisible = selectedPeriod == Graph.Period.DAILY
        weeklyStats.isVisible = selectedPeriod == Graph.Period.WEEKLY
        monthlyStats.isVisible = selectedPeriod == Graph.Period.MONTHLY
        yearlyStats.isVisible = selectedPeriod == Graph.Period.YEARLY
    }

    private fun updateStatistics(
        state: GraphState,
        period: Graph.Period
    ) = analytical.apply {
        val isEmpty = isPeriodEmpty(
            period = period,
            selectedDate = state.selectedDate,
            hasData = state.data.buckets.any { it.quantity > 0 },
            firstEntryDate = state.firstEntryDate
        )

        val statistics = state.data.statistics
        if (isEmpty) {
            when (period) {
                Graph.Period.DAILY -> {
                    consumptionPeak.text = "—"
                    consumptionChangeDaily.text = "—"
                }
                Graph.Period.WEEKLY -> {
                    average.text = "—"
                    consumptionChangeWeekly.text = "—"
                }
                Graph.Period.MONTHLY -> {
                    busiestWeek.text = "—"
                    consumptionChangeMonthly.text = "—"
                }
                Graph.Period.YEARLY -> {
                    busiestMonth.text = "—"
                    bestMonth.text = "—"
                }
            }
            return@apply
        }

        when (period) {
            Graph.Period.DAILY -> {
                consumptionPeak.text = statistics.first ?: "—"
                consumptionChangeDaily.text = formatPercentage(value = statistics.second?.toDoubleOrNull()?.takeIf {
                    statistics.first != null
                })
            }
            Graph.Period.WEEKLY -> {
                val averageValue = statistics.first?.toDoubleOrNull()
                average.text = averageValue?.let {
                    LocalizationHelper.formatNumber(value = it)
                } ?: "—"
                consumptionChangeWeekly.text = if (averageValue == null) "—"
                else formatPercentage(value = statistics.second?.toDoubleOrNull())
            }
            Graph.Period.MONTHLY -> {
                busiestWeek.text = statistics.first ?: "—"
                consumptionChangeMonthly.text = formatPercentage(value = statistics.second?.toDoubleOrNull())
            }
            Graph.Period.YEARLY -> {
                busiestMonth.text = statistics.first?.let {
                    LocalizationHelper.getMonthName(Month.of(it.toInt()))
                } ?: "—"
                bestMonth.text = statistics.second?.let {
                    LocalizationHelper.getMonthName(Month.of(it.toInt()))
                } ?: "—"
            }
        }
    }

    private fun formatPercentage(
        value: Double?
    ): String {
        if (value == null) return "—"
        val percentage = LocalizationHelper.formatPercentage(value)
        return if (value > 0) "+$percentage" else percentage
    }

    private fun updateChart(
        period: Graph.Period,
        state: GraphState,
        chart: ChartBase
    ) {
        chart.animated = state.animate
        chart.showZeroValues = state.zeroValues && period != Graph.Period.DAILY && selectedType == Graph.Type.NORMAL
        chart.setData(data = createChartData(period = period, state = state))
    }

    private fun createChartData(
        period: Graph.Period,
        state: GraphState
    ): ChartBase.Data {
        val graph = state.data
        val date = state.selectedDate

        val firstBucket = graph.buckets.firstOrNull { it.quantity > 0 }?.bucket
        val entries = graph.buckets.map { bucket ->
            val label = when (period) {
                Graph.Period.DAILY -> {
                    firstBucket?.let { first ->
                        LocalizationHelper.formatTime(state.selectedDate.atStartOfDay()
                            .plusMinutes(state.dayEndMinutes.toLong())
                            .plusHours(first.toLong())
                            .plusHours((bucket.bucket - first).toLong())
                            .toLocalTime()
                        )
                    } ?: ""
                }
                Graph.Period.WEEKLY -> {
                    LocalizationHelper.getDayOfWeekName(
                        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusDays(bucket.bucket.toLong()).dayOfWeek,
                        style = TextStyle.SHORT
                    )
                }
                Graph.Period.MONTHLY -> date.with(TemporalAdjusters.firstDayOfMonth()).plusDays(bucket.bucket.toLong()).dayOfMonth.toString()
                Graph.Period.YEARLY -> {
                    LocalizationHelper.formatDateRange(
                        start = date.with(TemporalAdjusters.firstDayOfYear()).plusMonths(bucket.bucket.toLong()),
                        skeleton = "MMM"
                    )
                }
            }
            ChartBase.Entry(label = label, value = bucket.quantity.toFloat())
        }

        val titleResource = when (period) {
            Graph.Period.DAILY -> R.string.graph_daily
            Graph.Period.WEEKLY -> R.string.graph_weekly
            Graph.Period.MONTHLY -> R.string.graph_monthly
            Graph.Period.YEARLY -> R.string.graph_yearly
        }

        val title = getString(titleResource, graph.buckets.sumOf { it.quantity })
        return ChartBase.Data(
            title = title,
            empty = isPeriodEmpty(period = period, selectedDate = date, hasData = entries.any { it.value > 0 }, firstEntryDate = state.firstEntryDate),
            entries = entries
        )
    }

    private fun updateDate(
        state: GraphState,
        period: Graph.Period,
        target: TextView
    ) {
        val date = state.selectedDate
        target.text = when (period) {
            Graph.Period.DAILY -> LocalizationHelper.formatDateRange(start = date, skeleton = "dMMMM")
            Graph.Period.WEEKLY -> {
                val weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                LocalizationHelper.formatDateRange(start = weekStart, end = weekStart.plusDays(6))
            }
            Graph.Period.MONTHLY -> LocalizationHelper.formatDateRange(start = date.with(TemporalAdjusters.firstDayOfMonth()), skeleton = "MMMM")
            Graph.Period.YEARLY -> LocalizationHelper.formatDateRange(start = date.with(TemporalAdjusters.firstDayOfYear()), skeleton = "y")
        }
    }

    private fun isPeriodEmpty(
        period: Graph.Period,
        selectedDate: LocalDate,
        hasData: Boolean,
        firstEntryDate: LocalDate?
    ): Boolean {
        if (period == Graph.Period.DAILY || selectedType == Graph.Type.BORROWED) return !hasData
        if (firstEntryDate == null) return true
        val (periodStart, periodEnd) = when (period) {
            Graph.Period.WEEKLY -> {
                val start = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                start to start.plusDays(6)
            }
            Graph.Period.MONTHLY -> {
                val start = selectedDate.with(TemporalAdjusters.firstDayOfMonth())
                start to start.with(TemporalAdjusters.lastDayOfMonth())
            }
            Graph.Period.YEARLY -> {
                val start = selectedDate.with(TemporalAdjusters.firstDayOfYear())
                start to start.with(TemporalAdjusters.lastDayOfYear())
            }
            else -> return true
        }
        return periodEnd.isBefore(firstEntryDate) || periodStart.isAfter(LocalDate.now())
    }
}