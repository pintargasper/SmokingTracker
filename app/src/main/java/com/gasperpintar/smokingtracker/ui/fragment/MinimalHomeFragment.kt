package com.gasperpintar.smokingtracker.ui.fragment

import android.content.res.ColorStateList
import android.os.SystemClock
import android.view.View
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.gasperpintar.smokingtracker.Application
import com.gasperpintar.smokingtracker.R
import com.gasperpintar.smokingtracker.database.viewmodel.HomeViewModel
import com.gasperpintar.smokingtracker.database.viewmodel.state.MinimalHomeState
import com.gasperpintar.smokingtracker.databinding.FragmentMinimalHomeBinding
import com.gasperpintar.smokingtracker.di.ModelFactory
import com.gasperpintar.smokingtracker.utils.ElapsedTimeWarning
import com.gasperpintar.smokingtracker.utils.TimeHelper
import com.gasperpintar.smokingtracker.utils.WidgetHelper
import com.google.android.material.color.MaterialColors
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime

class MinimalHomeFragment : Base<FragmentMinimalHomeBinding>(
    bindingInflater = FragmentMinimalHomeBinding::inflate
) {

    private val viewModel: HomeViewModel by viewModels {
        ModelFactory(container = (requireActivity().application as Application).container)
    }

    private lateinit var state: MinimalHomeState
    private lateinit var textColors: ColorStateList

    private var timerJob: Job? = null
    private var lastInsertClickTime = 0L

    @Override
    override fun initialize() = binding.apply {
        textColors = timerLabel.textColors
        insert.setOnClickListener {
            val currentTime = SystemClock.elapsedRealtime()
            if (currentTime - lastInsertClickTime < 1000L) return@setOnClickListener
            lastInsertClickTime = currentTime

            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    viewModel.insert()
                    load()
                    feedback(resourceId = R.string.home_add_success, duration = Snackbar.LENGTH_SHORT)
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    feedback(resourceId = R.string.home_add_error, duration = Snackbar.LENGTH_LONG)
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            load()
            showContent()
        }
    }

    @Override
    override fun onResume() {
        viewLifecycleOwner.lifecycleScope.launch {
            load(updateWidgets = false)
            startTimer()
        }
        super.onResume()
    }

    @Override
    override fun onPause() {
        stopTimer()
        super.onPause()
    }

    @Override
    override fun onDestroyView() {
        stopTimer()
        super.onDestroyView()
    }

    private suspend fun load(
        updateWidgets: Boolean = true
    ) {
        state = viewModel.getMinimalState()
        binding.todayCount.text = state.smokedToday.toString()
        updateTimerLabel()
        if (updateWidgets) WidgetHelper.updateAllWidgets(context = requireContext())
    }

    private fun startTimer() {
        timerJob = TimeHelper.startTimer(
            scope = viewLifecycleOwner.lifecycleScope,
            job = timerJob,
            updateTimerLabel = ::updateTimerLabel
        )
    }

    private fun stopTimer() {
        timerJob = TimeHelper.stopTimer(timerJob)
    }

    private fun updateTimerLabel() = binding.apply {
        val duration = state.lastEntry?.createdAt?.let {
            Duration.between(it, LocalDateTime.now())
        }

        val hasEntries = duration != null
        timerLabel.visibility = if (hasEntries) View.VISIBLE else View.GONE
        timerEmptyMessage.visibility = if (hasEntries) View.GONE else View.VISIBLE

        timerLabel.text = duration?.let {
            TimeHelper.formatDuration(resources = resources, duration = it)
        }

        val showWarning = duration?.let {
            ElapsedTimeWarning.shouldHighlight(duration = it, state.elapsedTimeWarningMinutes)
        } == true

        if (showWarning) timerLabel.setTextColor(MaterialColors.getColor(timerLabel, R.attr.appError))
        else timerLabel.setTextColor(textColors)
    }

    private fun feedback(
        resourceId: Int,
        duration: Int
    ) {
        Snackbar.make(binding.root, resourceId, duration).show()
    }
}