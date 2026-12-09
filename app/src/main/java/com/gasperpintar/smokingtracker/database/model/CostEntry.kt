package com.gasperpintar.smokingtracker.database.model

import com.gasperpintar.smokingtracker._interface.IIdentifiable
import com.gasperpintar.smokingtracker.database.entity.CostEntity
import com.google.gson.annotations.SerializedName
import java.time.LocalDateTime

data class CostEntry(
    @get:Override
    @SerializedName(value = "id")
    override val id: Long,

    @SerializedName(value = "startDate")
    val startDate: LocalDateTime,

    @SerializedName(value = "endDate")
    val endDate: LocalDateTime,

    @SerializedName(value = "price")
    val price: Double,
): IIdentifiable {
    companion object {
        fun fromEntity(
            entity: CostEntity
        ): CostEntry {
            return CostEntry(
                id = entity.id,
                startDate = entity.startDate,
                endDate = entity.endDate,
                price = entity.price
            )
        }
    }

    fun toEntity(): CostEntity {
        return CostEntity(
            id = id,
            startDate = startDate,
            endDate = endDate,
            price = price
        )
    }
}