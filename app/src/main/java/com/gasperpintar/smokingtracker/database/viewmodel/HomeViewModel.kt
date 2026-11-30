package com.gasperpintar.smokingtracker.database.viewmodel

import androidx.lifecycle.ViewModel
import com.gasperpintar.smokingtracker.database.model.HistoryEntry
import com.gasperpintar.smokingtracker.database.repository.AchievementRepository
import com.gasperpintar.smokingtracker.database.repository.HistoryRepository
import com.gasperpintar.smokingtracker.database.repository.SettingsRepository
import com.gasperpintar.smokingtracker.database.viewmodel.state.HomeState
import com.gasperpintar.smokingtracker.database.viewmodel.state.MinimalHomeState
import com.gasperpintar.smokingtracker.model.TriggerJson
import com.gasperpintar.smokingtracker.utils.TimeHelper
import java.time.LocalDate
import java.time.LocalDateTime

class HomeViewModel(
    private val achievementRepository: AchievementRepository,
    private val historyRepository: HistoryRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private var selectedDate: LocalDate? = null
    private var endMinutes: Int? = null
    private var lastEntry: HistoryEntry? = null

    fun previousDay() {
        selectedDate = (selectedDate ?: TimeHelper.dayDate(endMinutes ?: 0)).minusDays(1)
    }

    fun nextDay() {
        selectedDate = (selectedDate ?: TimeHelper.dayDate(endMinutes ?: 0)).plusDays(1)
    }

    fun selectDate(
        date: LocalDate
    ) {
        selectedDate = date
    }

    suspend fun getState(): HomeState {
        val settings = settingsRepository.get()!!
        val dayEndMinutes = settings.dayEndMinutes

        selectedDate = when {
            selectedDate == null -> {
                TimeHelper.dayDate(dayEndMinutes)
            }
            endMinutes != dayEndMinutes -> {
                TimeHelper.updateDayDate(selectedDate = selectedDate!!, oldDayEndMinutes = endMinutes ?: dayEndMinutes, newDayEndMinutes = dayEndMinutes)
            }
            else -> selectedDate
        }

        endMinutes = dayEndMinutes

        val currentLastEntry = historyRepository.getLast()
        lastEntry = currentLastEntry

        return HomeState(
            today = historyRepository.getToday(date = selectedDate!!),
            lastEntry = currentLastEntry,
            selectedDate = selectedDate!!,
            defaultTrigger = settings.defaultTrigger,
            showIntervalLabel = settings.showIntervalLabel
        )
    }

    suspend fun getMinimalState(): MinimalHomeState {
        val settings = settingsRepository.get()!!
        val dayEndMinutes = settings.dayEndMinutes

        val today = TimeHelper.dayDate(dateTime = LocalDateTime.now(), dayEndMinutes = dayEndMinutes)
        return MinimalHomeState(
            lastEntry = historyRepository.getLast(),
            smokedToday = historyRepository.getDay(date = today),
            dayEndMinutes = dayEndMinutes,
            elapsedTimeWarningMinutes = settings.elapsedTimeWarningMinutes
        )
    }

    suspend fun insert() {
        insert(isLent = false, trigger = settingsRepository.get()!!.defaultTrigger)
    }

    suspend fun insert(
        isLent: Boolean,
        trigger: TriggerJson.Type
    ) {
        if (!isLent) achievementRepository.reset(state = true)
        historyRepository.insert(entries = listOf(HistoryEntry.default(isLent = isLent, trigger = trigger)))
        lastEntry = historyRepository.getLast()
    }

    suspend fun update(
        entry: HistoryEntry,
        dateTime: LocalDateTime,
        isLent: Boolean,
        trigger: TriggerJson.Type
    ) {
        val currentLastEntry = historyRepository.getLast()

        if (entry.id == currentLastEntry?.id && entry.createdAt != dateTime) achievementRepository.reset(state = false)
        val updatedEntry = entry.copy(createdAt = dateTime, isLent = isLent, trigger = trigger)

        historyRepository.update(entry = updatedEntry)
        lastEntry = historyRepository.getLast()
    }

    suspend fun delete(
        entry: HistoryEntry
    ) {
        val currentLastEntry = historyRepository.getLast()
        if (entry.id == currentLastEntry?.id) achievementRepository.reset(state = false)
        historyRepository.delete(entry = entry)
        lastEntry = historyRepository.getLast()
    }
}