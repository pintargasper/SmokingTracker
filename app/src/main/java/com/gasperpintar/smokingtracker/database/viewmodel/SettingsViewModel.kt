package com.gasperpintar.smokingtracker.database.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.room.withTransaction
import com.gasperpintar.smokingtracker.Application
import com.gasperpintar.smokingtracker.database.AppDatabase
import com.gasperpintar.smokingtracker.database.Provider
import com.gasperpintar.smokingtracker.database.model.CostEntry
import com.gasperpintar.smokingtracker.database.model.NotificationsEntry
import com.gasperpintar.smokingtracker.database.model.SettingsEntry
import com.gasperpintar.smokingtracker.database.viewmodel.state.SettingsState
import com.gasperpintar.smokingtracker.database.repository.AchievementRepository
import com.gasperpintar.smokingtracker.database.repository.CostsRepository
import com.gasperpintar.smokingtracker.database.repository.HistoryRepository
import com.gasperpintar.smokingtracker.database.repository.NotesRepository
import com.gasperpintar.smokingtracker.database.repository.NotificationsRepository
import com.gasperpintar.smokingtracker.database.repository.SettingsRepository
import com.gasperpintar.smokingtracker.database.repository.TriggerRepository
import com.gasperpintar.smokingtracker.ui.fragment.achievements.AchievementEvaluator
import com.gasperpintar.smokingtracker.utils.BackupHelper
import java.time.LocalDateTime

class SettingsViewModel(
    private val achievementRepository: AchievementRepository,
    private val historyRepository: HistoryRepository,
    private val settingsRepository: SettingsRepository,
    private val notificationsRepository: NotificationsRepository,
    private val costsRepository: CostsRepository,
    private val notesRepository: NotesRepository,
    private val triggerRepository: TriggerRepository
): ViewModel() {

    suspend fun getState(): SettingsState {
        return SettingsState(
            settings = settingsRepository.get()!!,
            notificationsSettings = notificationsRepository.get()!!,
            costs = costsRepository.getAll()
        )
    }

    suspend fun updateSettings(
        settings: SettingsEntry
    ) {
        settingsRepository.update(settings = settings)
    }

    suspend fun updateNotificationSettings(
        settings: NotificationsEntry
    ) {
        notificationsRepository.update(settings = settings)
    }

    suspend fun addCost(
        cost: CostEntry
    ) {
        costsRepository.insert(entries = listOf(cost))
    }

    suspend fun deleteCost(
        cost: CostEntry
    ) {
        costsRepository.delete(entry = cost)
    }

    suspend fun restoreFile(
        context: Context,
        fileUri: Uri,
        onProgress: (Int) -> Unit,
        onFinished: () -> Unit = {},
        onError: () -> Unit = {}
    ) {
        try {
            val backup = BackupHelper().import(context = context, fileUri = fileUri, onProgress = onProgress)
            if (backup.version != AppDatabase.VERSION) throw IllegalStateException("Unsupported backup version.")

            onProgress(10)
            val database = Provider.getDatabase(context)
            database.withTransaction {
                achievementRepository.delete()
                historyRepository.delete()
                costsRepository.delete()
                notesRepository.delete()

                settingsRepository.get()?.let {
                    settingsRepository.delete(settings = it)
                }

                notificationsRepository.get()?.let {
                    notificationsRepository.delete(settings = it)
                }

                onProgress(30)

                achievementRepository.insert(entries = backup.achievements)
                historyRepository.insert(entries = backup.history)
                settingsRepository.insert(settings = backup.settings)
                notificationsRepository.insert(backup.notificationsSettings)
                costsRepository.insert(entries = backup.costs)
                notesRepository.insert(entries = backup.notes)

                onProgress(90)
            }

            (context.applicationContext as? Application)?.applyTheme(themeId = backup.settings.theme)
            val lastSmoke = historyRepository.getLast()
            if (lastSmoke != null) {
                AchievementEvaluator(
                    context = context,
                    historyRepository = historyRepository,
                    achievementRepository = achievementRepository,
                    notificationsRepository = notificationsRepository
                ).evaluate(lastSmokeTime = lastSmoke.createdAt, now = LocalDateTime.now())
            }
            onProgress(100)
            onFinished()
        } catch (_: Exception) {
            onError()
        }
    }

    suspend fun exportFile(
        context: Context,
        fileUri: Uri,
        onProgress: (Int) -> Unit,
        onFinished: () -> Unit = {},
        onError: () -> Unit = {}
    ) {
        try {
            val backup = BackupHelper.BackupData(
                version = AppDatabase.VERSION,
                exportedAt = LocalDateTime.now(),
                achievements = achievementRepository.getAll(),
                history = historyRepository.getAll(),
                settings = settingsRepository.get() ?: throw IllegalStateException("Settings not found."),
                notificationsSettings = notificationsRepository.get() ?: throw IllegalStateException("Notification settings not found."),
                costs = costsRepository.getAll(),
                notes = notesRepository.getAll(),
                triggers = triggerRepository.getAll()
            )

            BackupHelper().export(context = context, fileUri = fileUri, backup = backup, onProgress = onProgress)
            onFinished()
        } catch (_: Exception) {
            onError()
        }
    }
}