package com.gasperpintar.smokingtracker.database.model.data

import java.time.LocalDateTime

object Graph {

    data class Entry(
        val quantity: Int,
        val date: LocalDateTime
    )

    data class Bucket(
        val bucket: Int,
        val quantity: Int
    )

    data class Statistics(
        val first: String?,
        val second: String?
    )

    data class Data(
        val statistics: Statistics,
        val buckets: List<Bucket>
    )
}