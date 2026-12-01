package com.gasperpintar.smokingtracker.ui.fragment

import android.view.View
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.gasperpintar.smokingtracker.Application
import com.gasperpintar.smokingtracker.database.model.HistoryEntry
import com.gasperpintar.smokingtracker.database.viewmodel.HomeViewModel
import com.gasperpintar.smokingtracker.database.viewmodel.state.HomeState
import com.gasperpintar.smokingtracker.databinding.ContainerContentHistoryBinding
import com.gasperpintar.smokingtracker.databinding.FragmentHomeBinding
import com.gasperpintar.smokingtracker.di.ModelFactory
import com.gasperpintar.smokingtracker.ui.adapter.Adapter
import com.gasperpintar.smokingtracker.ui.container.ContainerManager
import com.gasperpintar.smokingtracker.ui.dialog.DialogManager
import com.gasperpintar.smokingtracker.utils.LocalizationHelper
import com.gasperpintar.smokingtracker.utils.TimeHelper
import com.gasperpintar.smokingtracker.utils.WidgetHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime

class HomeFragment : Base<FragmentHomeBinding>(
    bindingInflater = FragmentHomeBinding::inflate
) {

    private val viewModel: HomeViewModel by viewModels {
        ModelFactory(container = (requireActivity().application as Application).container)
    }

    private var timerJob: Job? = null
    private lateinit var state: HomeState
    private lateinit var adapter: Adapter<HistoryEntry, ContainerContentHistoryBinding>

    @Override
    override fun initialize() = binding.apply {
        buttonAddEntry.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                DialogManager.showInsertDialog(context = requireActivity(), defaultTrigger = state.defaultTrigger) { isLent, trigger ->
                    viewLifecycleOwner.lifecycleScope.launch {
                        viewModel.insert(isLent = isLent, trigger = trigger)
                        load(scrollToTop = true)
                    }
                }
            }
        }

        previousDay.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                viewModel.previousDay()
                load()
            }
        }

        nextDay.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                viewModel.nextDay()
                load()
            }
        }

        cardDatePicker.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                val date = state.selectedDate
                DialogManager.showDatePickerDialog(context = requireActivity(), initialDate = TimeHelper.fromLocalDate(date)) { date ->
                    viewLifecycleOwner.lifecycleScope.launch {
                        viewModel.selectDate(TimeHelper.toLocalDate(calendar = date))
                        load()
                    }
                }
            }
        }

        setupAdapter()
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

    private fun setupAdapter() = binding.apply {
        adapter = ContainerManager.createHistoryAdapter(
            context = requireActivity(),
            showIntervalLabels = { state.showIntervalLabel },
            onEdit = { entry ->
                DialogManager.showEditDialog(context = requireActivity(), entry = entry) { newDateTime, isLent, trigger ->
                    viewLifecycleOwner.lifecycleScope.launch {
                        viewModel.update(entry = entry, dateTime = newDateTime, isLent = isLent, trigger = trigger)
                        load()
                    }
                }
            },
            onDelete = { entry ->
                DialogManager.showDeleteDialog(context = requireActivity()) {
                    viewLifecycleOwner.lifecycleScope.launch {
                        viewModel.delete(entry)
                        load()
                    }
                }
            }
        )
        recyclerviewHistory.layoutManager = LinearLayoutManager(requireContext())
        recyclerviewHistory.adapter = adapter
    }

    private suspend fun load(
        updateWidgets: Boolean = true,
        scrollToTop: Boolean = false
    ) = binding.apply {

        state = viewModel.getState()

        currentDay.text = LocalizationHelper.getDayOfWeekName(dayOfWeek = state.selectedDate.dayOfWeek)
        currentDate.text = LocalizationHelper.formatDate(date = state.selectedDate)
        dailyValue.text = state.today.counts.daily.toString()
        weeklyValue.text = state.today.counts.weekly.toString()
        monthlyValue.text = state.today.counts.monthly.toString()

        updateTimerLabel()

        val history = state.today.history
        val isEmpty = history.isEmpty()
        recyclerviewHistory.visibility = if (isEmpty) View.GONE else View.VISIBLE
        layoutEmptyHistory.visibility = if (isEmpty) View.VISIBLE else View.GONE

        adapter.submitList(history) {
            adapter.notifyItemRangeChanged(0, adapter.itemCount)
            if (scrollToTop && history.isNotEmpty()) recyclerviewHistory.scrollToPosition(0)
        }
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
        timerLabel.text = TimeHelper.formatDuration(resources = resources, duration = duration)
    }
}