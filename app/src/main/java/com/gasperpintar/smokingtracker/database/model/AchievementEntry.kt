package com.gasperpintar.smokingtracker.database.model

import android.content.Context
import com.gasperpintar.smokingtracker.R
import com.gasperpintar.smokingtracker._interface.IIdentifiable
import com.gasperpintar.smokingtracker.database.entity.AchievementEntity
import com.gasperpintar.smokingtracker.model.AchievementJson
import com.google.gson.annotations.SerializedName
import java.time.LocalDateTime

data class AchievementEntry(
    @get:Override
    @SerializedName(value = "id")
    override val id: Long,

    @SerializedName(value = "image")
    val image: String,

    @SerializedName(value = "value")
    val value: Int,

    @SerializedName(value = "title")
    val title: String,

    @SerializedName(value = "message")
    val message: String,

    @SerializedName(value = "times")
    val times: Long,

    @SerializedName(value = "lastAchieved")
    val lastAchieved: LocalDateTime?,

    @SerializedName(value = "reset")
    val reset: Boolean,

    @SerializedName(value = "notify")
    val notify: Boolean,

    @SerializedName(value = "category")
    val category: AchievementJson.Category,

    @SerializedName(value = "unit")
    val unit: AchievementJson.Unit
): IIdentifiable {
    companion object {
        fun fromEntity(
            entity: AchievementEntity
        ): AchievementEntry {
            return AchievementEntry(
                id = entity.id,
                image = entity.image,
                value = entity.value,
                title = entity.title,
                message = entity.message,
                times = entity.times,
                lastAchieved = entity.lastAchieved,
                reset = entity.reset,
                notify = entity.notify,
                category = entity.category,
                unit = entity.unit
            )
        }
    }

    fun toEntity(): AchievementEntity {
        return AchievementEntity(
            id = id,
            image = image,
            value = value,
            title = title,
            message = message,
            times = times,
            lastAchieved = lastAchieved,
            reset = reset,
            notify = notify,
            category = category,
            unit = unit
        )
    }

    fun getDisplayText(
        context: Context
    ): String {
        val resource = when (unit) {
            AchievementJson.Unit.HOURS -> R.plurals.time_hours
            AchievementJson.Unit.DAYS -> R.plurals.time_days
            AchievementJson.Unit.WEEKS -> R.plurals.time_weeks
            AchievementJson.Unit.MONTHS -> R.plurals.time_months
            AchievementJson.Unit.YEARS -> R.plurals.time_years
            AchievementJson.Unit.CIGARETTES -> R.plurals.cigarettes_count
        }
        return context.resources.getQuantityString(resource, value, value)
    }
}