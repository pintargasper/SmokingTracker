package com.gasperpintar.smokingtracker.database.model

import com.gasperpintar.smokingtracker._interface.IIdentifiable
import com.gasperpintar.smokingtracker.database.entity.SettingsEntity
import com.gasperpintar.smokingtracker.model.TriggerJson
import com.gasperpintar.smokingtracker.type.Appearance
import com.gasperpintar.smokingtracker.type.Graph
import com.gasperpintar.smokingtracker.utils.ElapsedTimeWarning
import com.google.gson.annotations.SerializedName

data class SettingsEntry(
    @get:Override
    @SerializedName(value = "id")
    override val id: Long,

    @SerializedName(value = "theme")
    val theme: Int,

    @SerializedName(value = "language")
    val language: String,

    @SerializedName(value = "frequency")
    val frequency: Int,

    @SerializedName(value = "currency")
    val currency: String,

    @SerializedName(value = "customCurrency")
    val customCurrency: String,

    @SerializedName(value = "dayEndMinutes")
    val dayEndMinutes: Int,

    @SerializedName(value = "elapsedTimeWarningMinutes")
    val elapsedTimeWarningMinutes: Int,

    @SerializedName(value = "colorScheme")
    val colorScheme: Appearance.ColorScheme,

    @SerializedName(value = "startPage")
    val startPage: Appearance.StartPage,

    @SerializedName(value = "defaultTrigger")
    val defaultTrigger: TriggerJson.Type,

    @SerializedName(value = "showIntervalLabel")
    val showIntervalLabel: Boolean,

    @SerializedName(value = "graphStyle")
    val graphStyle: Graph.View,

    @SerializedName(value = "animateGraph")
    val animateGraph: Boolean,

    @SerializedName(value = "zeroValuesGraph")
    val zeroValuesGraph: Boolean
) : IIdentifiable {
    companion object {
        fun default(
            language: String = "system",
            currency: String = "€"
        ): SettingsEntry {
            return SettingsEntry(
                id = 0L,
                theme = 0,
                language = language,
                frequency = 0,
                currency = currency,
                customCurrency = "",
                dayEndMinutes = 0,
                elapsedTimeWarningMinutes = ElapsedTimeWarning.DEFAULT_MINUTES,
                colorScheme = Appearance.ColorScheme.SYSTEM,
                startPage = Appearance.StartPage.HOME,
                defaultTrigger = TriggerJson.Type.NO_REASON,
                showIntervalLabel = true,
                graphStyle = Graph.View.ADVANCED,
                animateGraph = true,
                zeroValuesGraph = true
            )
        }

        fun fromEntity(entity: SettingsEntity): SettingsEntry {
            return SettingsEntry(
                id = entity.id,
                theme = entity.theme,
                language = entity.language,
                frequency = entity.frequency,
                currency = entity.currency,
                customCurrency = entity.customCurrency,
                dayEndMinutes = entity.dayEndMinutes,
                elapsedTimeWarningMinutes = entity.elapsedTimeWarningMinutes,
                colorScheme = entity.colorScheme,
                startPage = entity.startPage,
                defaultTrigger = entity.defaultTrigger,
                showIntervalLabel = entity.showIntervalLabel,
                graphStyle = entity.graphStyle,
                animateGraph = entity.animateGraph,
                zeroValuesGraph = entity.zeroValuesGraph
            )
        }
    }

    fun toEntity(): SettingsEntity {
        return SettingsEntity(
            id = id,
            theme = theme,
            language = language,
            frequency = frequency,
            currency = currency,
            customCurrency = customCurrency,
            dayEndMinutes = dayEndMinutes,
            elapsedTimeWarningMinutes = elapsedTimeWarningMinutes,
            colorScheme = colorScheme,
            startPage = startPage,
            defaultTrigger = defaultTrigger,
            showIntervalLabel = showIntervalLabel,
            graphStyle = graphStyle,
            animateGraph = animateGraph,
            zeroValuesGraph = zeroValuesGraph
        )
    }
}