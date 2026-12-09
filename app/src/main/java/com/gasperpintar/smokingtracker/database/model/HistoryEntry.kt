package com.gasperpintar.smokingtracker.database.model

import com.gasperpintar.smokingtracker._interface.IIdentifiable
import com.gasperpintar.smokingtracker.database.entity.History
import com.gasperpintar.smokingtracker.model.TriggerJson
import com.gasperpintar.smokingtracker.utils.LocalizationHelper
import com.google.gson.annotations.SerializedName
import java.time.LocalDateTime

data class HistoryEntry(
    @get:Override
    @SerializedName(value = "id")
    override val id: Long,

    @SerializedName(value = "isLent")
    val isLent: Boolean,

    @SerializedName(value = "createdAt")
    val createdAt: LocalDateTime,

    @SerializedName(value = "timerLabel")
    val timerLabel: String = "",

    @SerializedName(value = "trigger")
    val trigger: TriggerJson.Type,

    @SerializedName(value = "interval")
    val interval: Long? = null
): IIdentifiable {
    companion object {
        fun default(
            isLent: Boolean,
            trigger: TriggerJson.Type
        ): HistoryEntry {
            return HistoryEntry(id = 0L, isLent = isLent, createdAt = LocalDateTime.now(), trigger = trigger)
        }

        fun fromEntity(
            entity: History.Entity,
            interval: Long? = null
        ): HistoryEntry {
            return HistoryEntry(
                id = entity.id,
                isLent = entity.lent > 0,
                createdAt = entity.createdAt,
                timerLabel = LocalizationHelper.formatTime(time = entity.createdAt.toLocalTime()),
                trigger = entity.trigger,
                interval = interval
            )
        }
    }

    fun toEntity(): History.Entity {
        return History.Entity(
            id = id,
            createdAt = createdAt,
            lent = if (isLent) 1 else 0,
            trigger = trigger
        )
    }
}