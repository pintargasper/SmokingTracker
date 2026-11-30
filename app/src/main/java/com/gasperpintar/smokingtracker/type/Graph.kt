package com.gasperpintar.smokingtracker.type

object Graph {

    enum class Period {
        DAILY,
        WEEKLY,
        MONTHLY,
        YEARLY
    }

    enum class Type {
        NORMAL,
        BORROWED
    }

    enum class View {
        ADVANCED,
        DEFAULT
    }
}