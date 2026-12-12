package com.gasperpintar.smokingtracker.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.gasperpintar.smokingtracker.database.dao.AchievementDao
import com.gasperpintar.smokingtracker.database.dao.CostsDao
import com.gasperpintar.smokingtracker.database.dao.HistoryDao
import com.gasperpintar.smokingtracker.database.dao.NotesDao
import com.gasperpintar.smokingtracker.database.dao.NotificationsSettingsDao
import com.gasperpintar.smokingtracker.database.dao.SettingsDao
import com.gasperpintar.smokingtracker.database.dao.TriggerDao
import com.gasperpintar.smokingtracker.database.entity.AchievementEntity
import com.gasperpintar.smokingtracker.database.entity.CostEntity
import com.gasperpintar.smokingtracker.database.entity.History
import com.gasperpintar.smokingtracker.database.entity.NoteEntity
import com.gasperpintar.smokingtracker.database.entity.NotificationsEntity
import com.gasperpintar.smokingtracker.database.entity.SettingsEntity
import com.gasperpintar.smokingtracker.database.entity.TriggerEntity
import com.gasperpintar.smokingtracker.database.specifications.ColorScheme
import com.gasperpintar.smokingtracker.database.specifications.DeleteColumn

@Database(
    entities = [
        AchievementEntity::class,
        History.Entity::class,
        SettingsEntity::class,
        NotificationsEntity::class,
        CostEntity::class,
        NoteEntity::class,
        TriggerEntity::class
    ],
    version = AppDatabase.VERSION,
    autoMigrations = [
        AutoMigration(from = 1, to = 2, spec = DeleteColumn::class),
        // AutoMigration (from = 2, to = 3) MANUALLY HANDLED
        // AutoMigration (from = 3, to = 4) MANUALLY HANDLED
        // AutoMigration (from = 4, to = 5) MANUALLY HANDLED
        AutoMigration (from = 5, to = 6),
        // AutoMigration (from = 6, to = 7) MANUALLY HANDLED
        AutoMigration(from = 7, to = 8, spec = ColorScheme::class)
    ],
    exportSchema = true
)
@TypeConverters(value = [Converters::class])
abstract class AppDatabase : RoomDatabase() {

    companion object {
        const val VERSION = 8
    }

    abstract fun achievementDao(): AchievementDao
    abstract fun historyDao(): HistoryDao
    abstract fun settingsDao(): SettingsDao
    abstract fun notificationsSettingsDao(): NotificationsSettingsDao
    abstract fun costsDao(): CostsDao
    abstract fun notesDao(): NotesDao
    abstract fun triggerDao(): TriggerDao
}