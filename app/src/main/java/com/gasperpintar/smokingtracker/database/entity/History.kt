package com.gasperpintar.smokingtracker.database.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Entity as REntity
import com.gasperpintar.smokingtracker.model.TriggerJson
import java.time.LocalDateTime

object History {

    @REntity(
        tableName = "history",
        indices = [
            Index(value = ["lent", "createdAt"])
        ]
    )
    data class Entity(

        @PrimaryKey(autoGenerate = true)
        val id: Long,
        val lent: Int,
        val createdAt: LocalDateTime,

        @ColumnInfo(defaultValue = "NO_REASON")
        val trigger: TriggerJson.Type
    )

    data class Entry(

        @Embedded
        val entry: Entity,

        @ColumnInfo(name = "interval")
        val interval: Long?
    )
}