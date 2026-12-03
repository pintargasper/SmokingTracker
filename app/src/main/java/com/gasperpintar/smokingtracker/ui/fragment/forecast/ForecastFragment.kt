package com.gasperpintar.smokingtracker.ui.fragment.forecast

import android.content.res.ColorStateList
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.gasperpintar.smokingtracker.Application
import com.gasperpintar.smokingtracker.R
import com.gasperpintar.smokingtracker.database.viewmodel.ForecastViewModel
import com.gasperpintar.smokingtracker.databinding.FragmentForecastBinding
import com.gasperpintar.smokingtracker.di.ModelFactory
import com.gasperpintar.smokingtracker.ui.fragment.Base
import com.gasperpintar.smokingtracker.ui.view.chart.ForecastChartView
import com.gasperpintar.smokingtracker.utils.LocalizationHelper
import kotlinx.coroutines.launch

class ForecastFragment : Base<FragmentForecastBinding>(
    bindingInflater = FragmentForecastBinding::inflate
) {

    private val viewModel: ForecastViewModel by viewModels {
        ModelFactory(container = (requireActivity().application as Application).container)
    }

    @Override
    override fun initialize() {
        binding.buttonBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        setupLegend()
        viewLifecycleOwner.lifecycleScope.launch {
            loadForecast()
            showContent()
        }
    }

    private fun setupLegend() {
        val chart = binding.forecastGraphView
        binding.legendHistory.backgroundTintList = ColorStateList.valueOf(chart.chartColor)
        binding.legendForecast.backgroundTintList = ColorStateList.valueOf(chart.forecastColor)
        binding.legendUncertainty.backgroundTintList = ColorStateList.valueOf(chart.uncertaintyColor)
    }

    private suspend fun loadForecast() {
        val state = viewModel.getState()
        val result = Engine.calculate(entries = state.data, algorithmId = 1L)
        displayForecast(result)
    }

    private fun displayForecast(result: Engine.Result) {
        val history = result.history.map { entry ->
            ForecastChartView.Point(
                label = LocalizationHelper.formatDateRange(start = entry.date.toLocalDate(), skeleton = "dM"),
                value = entry.quantity.toFloat()
            )
        }

        val forecast = result.predictions.map { prediction ->
            ForecastChartView.Point(
                label = LocalizationHelper.formatDateRange(start = prediction.date, skeleton = "dM"),
                value = prediction.quantity.toFloat(),
                lowerBound = prediction.lowerBound?.toFloat(),
                upperBound = prediction.upperBound?.toFloat()
            )
        }

        binding.forecastGraphView.setData(
            ForecastChartView.Data(
                title = getString(R.string.statistics_forecast),
                history = history,
                forecast = forecast
            )
        )
    }
}