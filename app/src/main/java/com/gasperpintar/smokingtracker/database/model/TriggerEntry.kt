package com.gasperpintar.smokingtracker.database.model

import com.gasperpintar.smokingtracker._interface.IIdentifiable
import com.gasperpintar.smokingtracker.database.entity.TriggerEntity
import com.gasperpintar.smokingtracker.model.TriggerJson
import com.google.gson.annotations.SerializedName

data class TriggerEntry(
    @get:Override
    @SerializedName(value = "id")
    override val id: Long,

    @SerializedName(value = "type")
    val type: TriggerJson.Type,

    @SerializedName(value = "value")
    val value: Int = 0,

    @SerializedName(value = "percent")
    val percent: Double = 0.0
): IIdentifiable {
    companion object {
        fun fromEntity(
            entity: TriggerEntity
        ): TriggerEntry {
            return TriggerEntry(id = entity.id, type = entity.type)
        }
    }

    fun toEntity(): TriggerEntity {
        return TriggerEntity(id = id, type = type)
    }
}