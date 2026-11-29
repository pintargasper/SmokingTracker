package com.gasperpintar.smokingtracker.ui.fragment

import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.gasperpintar.smokingtracker.Application
import com.gasperpintar.smokingtracker.R
import com.gasperpintar.smokingtracker.database.viewmodel.GraphViewModel
import com.gasperpintar.smokingtracker.database.viewmodel.state.GraphState
import com.gasperpintar.smokingtracker.databinding.FragmentGraphBinding
import com.gasperpintar.smokingtracker.di.ModelFactory
import com.gasperpintar.smokingtracker.type.Graph
import com.gasperpintar.smokingtracker.ui.view.chart.Base as ChartBase
import com.gasperpintar.smokingtracker.utils.LocalizationHelper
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

    private lateinit var state: GraphState
    private var selectedPeriod = Graph.Period.DAILY
    private var selectedType = Graph.Type.NORMAL
    private var lastGraphData: ChartBase.Data? = null

    @Override
    override fun initialize() = binding.apply {
        setupSelection()
        setupNavigation()
        updateStatsVisibility()
        showContent()
    }

    @Override
    override fun onResume() {
        viewLifecycleOwner.lifecycleScope.launch {
            load()
        }
        super.onResume()
    }

    private fun setupSelection() = binding.apply {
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

    private fun setupNavigation() = binding.apply {
        previousGraph.setOnClickListener { navigate(forward = false) }
        nextGraph.setOnClickListener { navigate(forward = true) }
    }

    private fun navigate(forward: Boolean) {
        val changeDate: (LocalDate) -> LocalDate = { date ->
            val amount = if (forward) 1L else -1L
            when (selectedPeriod) {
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

    private fun updateStatsVisibility() = binding.apply {
        dailyStats.isVisible = selectedPeriod == Graph.Period.DAILY
        weeklyStats.isVisible = selectedPeriod == Graph.Period.WEEKLY
        monthlyStats.isVisible = selectedPeriod == Graph.Period.MONTHLY
        yearlyStats.isVisible = selectedPeriod == Graph.Period.YEARLY
    }

    private suspend fun load() = binding.apply {
        state = viewModel.getState(period = selectedPeriod, isLent = selectedType == Graph.Type.BORROWED)
        updateDate(state)

        val graph = state.graph
        val statistics = graph.statistics
        when (selectedPeriod) {
            Graph.Period.DAILY -> {
                consumptionPeak.text = statistics.first ?: "—"
                consumptionChangeDaily.text =
                    if (statistics.first == null) "—"
                    else {
                        statistics.second?.toDouble()?.let { value ->
                            val percentage = LocalizationHelper.formatPercentage(value)
                            if (value > 0) "+$percentage" else percentage
                        } ?: "—"
                    }
            }

            Graph.Period.WEEKLY -> {
                val averageValue = statistics.first?.toDoubleOrNull()
                average.text = averageValue?.takeIf { it > 0 }?.let { LocalizationHelper.formatNumber(value = it) } ?: "—"
                consumptionChangeWeekly.text = if (averageValue == null || averageValue == 0.0) "—"
                else {
                    statistics.second?.toDoubleOrNull()?.let { value ->
                        val percentage = LocalizationHelper.formatPercentage(value)
                        if (value > 0) "+$percentage" else percentage
                    } ?: "—"
                }
            }

            Graph.Period.MONTHLY -> {
                busiestWeek.text = statistics.first ?: "—"
                consumptionChangeMonthly.text =
                    if (statistics.first == null) "—"
                    else {
                        statistics.second?.toDouble()?.let { value ->
                            val percentage = LocalizationHelper.formatPercentage(value)
                            if (value > 0) "+$percentage" else percentage
                        } ?: "—"
                    }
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

        val date = state.selectedDate
        val entries = graph.buckets.map { bucket ->
            val label = when (selectedPeriod) {
                Graph.Period.DAILY -> {
                    graph.buckets.firstOrNull { it.quantity > 0 }?.bucket?.let { firstBucket ->
                        LocalizationHelper.formatTime(
                            state.selectedDate.atStartOfDay().plusMinutes(state.dayEndMinutes.toLong()).plusHours(firstBucket.toLong())
                                .plusHours((bucket.bucket - firstBucket).toLong()).toLocalTime()
                        )
                    } ?: ""
                }

                Graph.Period.WEEKLY -> LocalizationHelper.getDayOfWeekName(date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    .plusDays(bucket.bucket.toLong()).dayOfWeek, style = TextStyle.SHORT
                )

                Graph.Period.MONTHLY -> date.with(TemporalAdjusters.firstDayOfMonth())
                    .plusDays(bucket.bucket.toLong()).dayOfMonth.toString()

                Graph.Period.YEARLY -> LocalizationHelper.formatDateRange(
                    start = date.with(TemporalAdjusters.firstDayOfYear()).plusMonths(bucket.bucket.toLong()),
                    skeleton = "MMM"
                )
            }
            ChartBase.Entry(label = label, value = bucket.quantity.toFloat())
        }

        val title = when (selectedPeriod) {
            Graph.Period.DAILY -> R.string.graph_daily
            Graph.Period.WEEKLY -> R.string.graph_weekly
            Graph.Period.MONTHLY -> R.string.graph_monthly
            Graph.Period.YEARLY -> R.string.graph_yearly
        }.let { resourceId -> getString(resourceId, graph.buckets.sumOf { it.quantity }) }

        val data = ChartBase.Data(title = title, entries = entries)
        if (lastGraphData != data) {
            graphView.setData(data)
            lastGraphData = data
        }
    }

    private fun updateDate(state: GraphState) {
        val date = state.selectedDate
        binding.currentDateGraph.text = when (selectedPeriod) {
            Graph.Period.DAILY -> LocalizationHelper.formatDateRange(start = date, skeleton = "dMMMM")
            Graph.Period.WEEKLY -> {
                val weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                LocalizationHelper.formatDateRange(start = weekStart, end = weekStart.plusDays(6))
            }
            Graph.Period.MONTHLY -> LocalizationHelper.formatDateRange(start = date.with(TemporalAdjusters.firstDayOfMonth()), skeleton = "MMMM")
            Graph.Period.YEARLY -> LocalizationHelper.formatDateRange(start = date.with(TemporalAdjusters.firstDayOfYear()), skeleton = "y")
        }
    }
}