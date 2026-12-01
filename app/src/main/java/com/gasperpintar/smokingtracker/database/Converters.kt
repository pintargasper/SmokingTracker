package com.gasperpintar.smokingtracker.database

import androidx.room.ProvidedTypeConverter
import androidx.room.TypeConverter
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@ProvidedTypeConverter
class Converters {

    private val formatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    @TypeConverter
    fun fromLocalDate(
        date: LocalDate
    ): String {
        return date.toString()
    }

    @TypeConverter
    fun fromLocalDateTime(
        date: LocalDateTime
    ): String {
        return date.format(formatter)
    }

    @TypeConverter
    fun toLocalDateTime(
        dateString: String
    ): LocalDateTime {
        return LocalDateTime.parse(dateString, formatter)
    }
}