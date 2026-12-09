package com.gasperpintar.smokingtracker.utils

import android.content.Context
import android.net.Uri
import com.gasperpintar.smokingtracker.database.model.AchievementEntry
import com.gasperpintar.smokingtracker.database.model.CostEntry
import com.gasperpintar.smokingtracker.database.model.HistoryEntry
import com.gasperpintar.smokingtracker.database.model.NoteEntry
import com.gasperpintar.smokingtracker.database.model.NotificationsEntry
import com.gasperpintar.smokingtracker.database.model.SettingsEntry
import com.gasperpintar.smokingtracker.database.model.TriggerEntry
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializer
import com.google.gson.JsonPrimitive
import com.google.gson.JsonSerializer
import com.google.gson.annotations.SerializedName
import java.io.File
import java.time.LocalDateTime

class BackupHelper {

    private val gson: Gson = GsonBuilder()
        .registerTypeAdapter(LocalDateTime::class.java, JsonSerializer<LocalDateTime> { value, _, _ ->
            JsonPrimitive(value.toString())
        }).registerTypeAdapter(LocalDateTime::class.java, JsonDeserializer { json, _, _ ->
            LocalDateTime.parse(json.asString)
        })
        .setPrettyPrinting()
        .create()

    data class BackupData(
        @SerializedName(value = "version")
        val version: Int,

        @SerializedName(value = "exportedAt")
        val exportedAt: LocalDateTime,

        @SerializedName(value = "achievements")
        val achievements: List<AchievementEntry>,

        @SerializedName(value = "history")
        val history: List<HistoryEntry>,

        @SerializedName(value = "settings")
        val settings: SettingsEntry,

        @SerializedName(value = "notifications")
        val notificationsSettings: NotificationsEntry,

        @SerializedName(value = "costs")
        val costs: List<CostEntry>,

        @SerializedName(value = "notes")
        val notes: List<NoteEntry>,

        @SerializedName(value = "triggers")
        val triggers: List<TriggerEntry>
    )

    fun import(
        context: Context,
        fileUri: Uri,
        onProgress: (Int) -> Unit = {}
    ): BackupData {

        onProgress(5)

        val inputStream = if (fileUri.scheme == "file") File(fileUri.path!!).inputStream()
        else context.contentResolver.openInputStream(fileUri) ?: throw IllegalStateException("Unable to open backup file")

        onProgress(30)

        val backup = inputStream.bufferedReader().use { reader ->
            gson.fromJson(reader, BackupData::class.java)
        } ?: throw IllegalStateException("Invalid backup file")

        onProgress(100)
        return backup
    }

    fun export(
        context: Context,
        fileUri: Uri,
        backup: BackupData
    ) {
        val outputStream = if (fileUri.scheme == "file") File(fileUri.path!!).outputStream()
        else context.contentResolver.openOutputStream(fileUri, "wt") ?: throw IllegalStateException("Unable to open backup file")

        outputStream.bufferedWriter().use { writer ->
            gson.toJson(backup, writer)
        }
    }
}