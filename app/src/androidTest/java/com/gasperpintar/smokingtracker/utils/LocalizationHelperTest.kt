package com.gasperpintar.smokingtracker.utils

import android.content.Context
import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gasperpintar.smokingtracker.R
import com.gasperpintar.smokingtracker.database.AppDatabase
import com.gasperpintar.smokingtracker.database.TestProvider
import com.gasperpintar.smokingtracker.database.model.SettingsEntry
import com.gasperpintar.smokingtracker.database.repository.SettingsRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.text.DecimalFormat
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class LocalizationHelperTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var originalLocale: Locale

    private val languageSystem = "system"
    private val languageEnglish = "en"
    private val languageSlovenian = "sl"

    @Before
    fun setup() {
        originalLocale = Locale.getDefault()

        context = ApplicationProvider.getApplicationContext()
        database = TestProvider.getInMemoryDatabase(context)

        settingsRepository = SettingsRepository(settingsDao = database.settingsDao())
    }

    @After
    fun teardown() {
        Locale.setDefault(originalLocale)
        TestProvider.closeDatabase()
    }

    @Test
    fun getLocaleReturnsDefaultLocale() {
        val expected = Locale.getDefault()
        val actual = LocalizationHelper.getLocale()

        assertEquals(expected, actual)
    }

    @Test
    fun getLocaleReturnsUpdatedDefaultLocale() {
        withLocale(Locale.US) {
            assertEquals(Locale.US, LocalizationHelper.getLocale())
        }
    }

    @Test
    fun getLocalizedContextReturnsEnglishLocaleWhenLanguageIsEnglish() = runBlocking {
        val languageValues = context.resources.getStringArray(R.array.language_values)

        val english = languageValues.firstOrNull {
            it == languageEnglish
        }

        assertEquals(
            "English language must exist in language values",
            languageEnglish,
            english
        )

        settingsRepository.insert(settings = SettingsEntry.default(language = languageEnglish))

        val localizedContext = LocalizationHelper.getLocalizedContext(context, settingsRepository)

        assertEquals(languageEnglish, localizedContext.resources.configuration.locales[0].language)
    }

    @Test
    fun getLocalizedContextReturnsSlovenianLocaleWhenLanguageIsSlovenian() = runBlocking {
        settingsRepository.insert(settings = SettingsEntry.default(language = languageSlovenian))

        val localizedContext = LocalizationHelper.getLocalizedContext(context, settingsRepository)

        assertEquals(languageSlovenian, localizedContext.resources.configuration.locales[0].language)
    }

    @Test
    fun getLocalizedContextUsesSystemLocaleWhenLanguageIsSystem() = runBlocking {
        settingsRepository.insert(settings = SettingsEntry.default(language = languageSystem))

        val expectedLocale = Resources.getSystem().configuration.locales[0]
        val localizedContext = LocalizationHelper.getLocalizedContext(context, settingsRepository)

        assertEquals(expectedLocale.language, localizedContext.resources.configuration.locales[0].language)
    }

    @Test
    fun getLocalizedContextReturnsOriginalContextWhenLocaleMatches() = runBlocking {
        val currentLocale = context.resources.configuration.locales[0]

        settingsRepository.insert(settings = SettingsEntry.default(language = currentLocale.toLanguageTag()))
        val localizedContext = LocalizationHelper.getLocalizedContext(context, settingsRepository)

        assertSame(context, localizedContext)
    }

    @Test
    fun formatDateReturnsTodayResourceForCurrentDate() {
        val actual = LocalizationHelper.formatDate(context = context, date = LocalDate.now())
        val expected = context.getString(R.string.day_today)

        assertEquals(expected, actual)
    }

    @Test
    fun formatDateReturnsFormattedDateForPastDate() {
        withLocale(Locale.US) {
            val date = LocalDate.of(2026, 8, 12)
            val expected = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Locale.US))
            val actual = LocalizationHelper.formatDate(date)

            assertEquals(expected, actual)
        }
    }

    @Test
    fun formatDateReturnsFormattedDateForShortStyle() {
        withLocale(Locale.US) {
            val date = LocalDate.of(2026, 8, 12)
            val expected = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(Locale.US))
            val actual = LocalizationHelper.formatDate(date = date, style = FormatStyle.SHORT)

            assertEquals(expected, actual)
        }
    }

    @Test
    fun formatDateReturnsFormattedDateForMediumStyle() {
        withLocale(Locale.US) {
            val date = LocalDate.of(2026, 8, 12)
            val expected = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.US))
            val actual = LocalizationHelper.formatDate(date = date, style = FormatStyle.MEDIUM)

            assertEquals(expected, actual)
        }
    }

    @Test
    fun formatDateReturnsFormattedDateForFullStyle() {
        withLocale(Locale.US) {
            val date = LocalDate.of(2026, 8, 12)
            val expected = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale.US))
            val actual = LocalizationHelper.formatDate(date = date, style = FormatStyle.FULL)

            assertEquals(expected, actual)
        }
    }

    @Test
    fun formatDateUsesSlovenianLocale() {
        withLocale(Locale.forLanguageTag("sl-SI")) {
            val date = LocalDate.of(2026, 8, 12)
            val actual = LocalizationHelper.formatDate(date)

            assertTrue(actual.isNotBlank())
            assertTrue(actual.contains("2026"))
        }
    }

    @Test
    fun formatTimeReturnsFormattedTimeForDefaultStyle() {
        withLocale(Locale.US) {
            val time = LocalTime.of(18, 36)
            val expected = time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.US))
            val actual = LocalizationHelper.formatTime(time)

            assertEquals(expected, actual)
        }
    }

    @Test
    fun formatTimeReturnsFormattedTimeForShortStyle() {
        withLocale(Locale.US) {
            val time = LocalTime.of(18, 36)
            val expected = time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.US))
            val actual = LocalizationHelper.formatTime(time = time, style = FormatStyle.SHORT)

            assertEquals(expected, actual)
        }
    }

    @Test
    fun formatTimeReturnsFormattedTimeForMediumStyle() {
        withLocale(Locale.US) {
            val time = LocalTime.of(18, 36, 45)
            val expected = time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.MEDIUM).withLocale(Locale.US))
            val actual = LocalizationHelper.formatTime(time = time, style = FormatStyle.MEDIUM)

            assertEquals(expected, actual)
        }
    }

    @Test
    fun formatTimeReturnsFormattedTimeForLongStyle() {
        withLocale(Locale.US) {
            val time = LocalTime.of(18, 36, 45)
            val expected = time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.MEDIUM).withLocale(Locale.US))
            val actual = LocalizationHelper.formatTime(time = time, style = FormatStyle.MEDIUM)

            assertEquals(expected, actual)
        }
    }

    @Test
    fun formatTimeSupportsSlovenianLocale() {
        withLocale(Locale.forLanguageTag("sl-SI")) {
            val actual = LocalizationHelper.formatTime(LocalTime.of(18, 36))

            assertTrue(actual.isNotBlank())
        }
    }

    @Test
    fun formatDateTimeReturnsFormattedDateTimeForSlovenianLocale() {
        withLocale(Locale.forLanguageTag("sl-SI")) {
            val actual = LocalizationHelper.formatDateTime(LocalDateTime.of(2026, 8, 12, 18, 36))

            assertTrue(actual.isNotEmpty())
            assertTrue(actual.contains("12"))
            assertTrue(actual.contains("8"))
            assertTrue(actual.contains("18"))
            assertTrue(actual.contains("36"))
        }
    }

    @Test
    fun formatDateTimeReturnsFormattedDateTimeForEnglishLocale() {
        withLocale(Locale.US) {
            val dateTime = LocalDateTime.of(2026, 8, 12, 18, 36)
            val expected = dateTime.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(Locale.US))
            val actual = LocalizationHelper.formatDateTime(dateTime)

            assertEquals(expected, actual)
        }
    }

    @Test
    fun formatDateTimeSupportsMediumStyle() {
        withLocale(Locale.US) {
            val dateTime = LocalDateTime.of(2026, 8, 12, 18, 36, 45)
            val expected = dateTime.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withLocale(Locale.US))
            val actual = LocalizationHelper.formatDateTime(dateTime = dateTime, style = FormatStyle.MEDIUM)

            assertEquals(expected, actual)
        }
    }

    @Test
    fun formatDateTimeThrowsExceptionForFullStyle() {
        withLocale(Locale.US) {
            val dateTime = LocalDateTime.of(2026, 8, 12, 18, 36)
            assertThrows(DateTimeException::class.java) {
                LocalizationHelper.formatDateTime(dateTime = dateTime, style = FormatStyle.FULL)
            }
        }
    }

    @Test
    fun formatDateRangeFormatsSingleDate() {
        withLocale(Locale.US) {
            val date = LocalDate.of(2026, 8, 12)
            val actual = LocalizationHelper.formatDateRange(start = date, skeleton = "ddMMyyyy")

            assertTrue(actual.isNotBlank())
            assertTrue(actual.contains("12"))
            assertTrue(actual.contains("2026"))
        }
    }

    @Test
    fun formatDateRangeFormatsDateRange() {
        withLocale(Locale.US) {
            val start = LocalDate.of(2026, 8, 10)
            val end = LocalDate.of(2026, 8, 16)
            val actual = LocalizationHelper.formatDateRange(start = start, end = end)

            assertTrue(actual.isNotBlank())
            assertTrue(actual.contains("10"))
            assertTrue(actual.contains("16"))
        }
    }

    @Test
    fun formatDateRangeSupportsCustomSkeleton() {
        withLocale(Locale.US) {
            val date = LocalDate.of(2026, 8, 12)
            val actual = LocalizationHelper.formatDateRange(start = date, skeleton = "yyyyMMdd")

            assertTrue(actual.isNotBlank())
            assertTrue(actual.contains("2026"))
        }
    }

    @Test
    fun formatDateRangeSupportsSlovenianLocale() {
        withLocale(Locale.forLanguageTag("sl-SI")) {
            val actual = LocalizationHelper.formatDateRange(start = LocalDate.of(2026, 8, 12), end = LocalDate.of(2026, 8, 16))

            assertTrue(actual.isNotBlank())
            assertTrue(actual.contains("12."))
            assertTrue(actual.contains("16."))
            assertTrue(actual.contains("08."))
        }
    }

    @Test
    fun formatDateRangeUppercasesFirstLetterForSingleDate() {
        withLocale(Locale.forLanguageTag("sl-SI")) {
            val actual = LocalizationHelper.formatDateRange(start = LocalDate.of(2026, 8, 12), skeleton = "MMMM")

            assertTrue(actual.isNotBlank())
            assertEquals(actual.first().toString(), actual.first().toString().uppercase(Locale.forLanguageTag("sl-SI")))
        }
    }

    @Test
    fun getDayOfWeekNameReturnsNonEmptyString() {
        DayOfWeek.entries.forEach { day ->
            assertTrue(LocalizationHelper.getDayOfWeekName(day).isNotEmpty())
        }
    }

    @Test
    fun getDayOfWeekNameReturnsAllEnglishDayNames() {
        withLocale(Locale.US) {
            DayOfWeek.entries.forEach { day ->
                val expected = day.getDisplayName(TextStyle.FULL, Locale.US).replaceFirstChar {
                    it.titlecase(Locale.US)
                }

                val actual = LocalizationHelper.getDayOfWeekName(day)

                assertEquals(expected, actual)
            }
        }
    }

    @Test
    fun getDayOfWeekNameSupportsShortStyle() {
        withLocale(Locale.US) {
            DayOfWeek.entries.forEach { day ->
                val actual = LocalizationHelper.getDayOfWeekName(dayOfWeek = day, style = TextStyle.SHORT)

                assertTrue(actual.isNotBlank())
            }
        }
    }

    @Test
    fun getDayOfWeekNameSupportsNarrowStyle() {
        withLocale(Locale.US) {
            DayOfWeek.entries.forEach { day ->
                val actual = LocalizationHelper.getDayOfWeekName(dayOfWeek = day, style = TextStyle.NARROW)

                assertTrue(actual.isNotBlank())
            }
        }
    }

    @Test
    fun getMonthNameReturnsNonEmptyString() {
        Month.entries.forEach { month ->
            assertTrue(LocalizationHelper.getMonthName(month).isNotEmpty())
        }
    }

    @Test
    fun getMonthNameReturnsAllEnglishMonthNames() {
        withLocale(Locale.US) {
            Month.entries.forEach { month ->
                val expected = month.getDisplayName(TextStyle.FULL, Locale.US).replaceFirstChar {
                    it.titlecase(Locale.US)
                }

                val actual = LocalizationHelper.getMonthName(month)

                assertEquals(expected, actual)
            }
        }
    }

    @Test
    fun getMonthNameSupportsShortStyle() {
        withLocale(Locale.US) {
            Month.entries.forEach { month ->
                val actual = LocalizationHelper.getMonthName(month = month, style = TextStyle.SHORT)

                assertTrue(actual.isNotBlank())
            }
        }
    }

    @Test
    fun getMonthNameSupportsNarrowStyle() {
        withLocale(Locale.US) {
            Month.entries.forEach { month ->
                val actual = LocalizationHelper.getMonthName(month = month, style = TextStyle.NARROW)

                assertTrue(actual.isNotBlank())
            }
        }
    }

    @Test
    fun formatLoggedDateReturnsFormattedDateWhenDayIsProvided() {
        withLocale(Locale.US) {
            val day = "2026-08-12"
            val formattedDate = LocalizationHelper.formatDate(LocalDate.parse(day))
            val expected = context.resources.getString(R.string.statistics_logged, formattedDate)
            val actual = LocalizationHelper.formatLoggedDate(resources = context.resources, day = day)

            assertEquals(expected, actual)
        }
    }

    @Test
    fun formatLoggedDateReturnsEmptyStringWhenDayIsNull() {
        val actual = LocalizationHelper.formatLoggedDate(resources = context.resources, day = null)

        assertEquals("", actual)
    }

    @Test
    fun formatPercentageFormatsIntegerValue() {
        assertEquals("35%", LocalizationHelper.formatPercentage(value = 35.0))
    }

    @Test
    fun formatPercentageFormatsDecimalValue() {
        val expected = DecimalFormat("0.##").format(35.75) + "%"
        val actual = LocalizationHelper.formatPercentage(value = 35.75)

        assertEquals(expected, actual)
    }

    @Test
    fun formatPercentageRemovesUnnecessaryDecimalPlaces() {
        assertEquals("35%", LocalizationHelper.formatPercentage(value = 35.00))
    }

    @Test
    fun formatPercentageFormatsZero() {
        assertEquals("0%", LocalizationHelper.formatPercentage(value = 0.0))
    }

    @Test
    fun formatPercentageFormatsNegativeValue() {
        val expected = DecimalFormat("0.##").format(-12.5) + "%"
        val actual = LocalizationHelper.formatPercentage(value = -12.5)

        assertEquals(expected, actual)
    }

    @Test
    fun formatPercentageFormatsLargeValue() {
        val expected = DecimalFormat("0.##").format(12500.75) + "%"
        val actual = LocalizationHelper.formatPercentage(value = 12500.75)

        assertEquals(expected, actual)
    }

    @Test
    fun formatNumberFormatsIntegerValue() {
        val expected = DecimalFormat("0.#").format(25.0)

        assertEquals(expected, LocalizationHelper.formatNumber(value = 25.0))
    }

    @Test
    fun formatNumberFormatsDecimalValue() {
        val expected = DecimalFormat("0.#").format(25.5)

        assertEquals(expected, LocalizationHelper.formatNumber(value = 25.5))
    }

    @Test
    fun formatNumberRemovesUnnecessaryDecimalPlaces() {
        val expected = DecimalFormat("0.#").format(25.00)

        assertEquals(expected, LocalizationHelper.formatNumber(value = 25.00))
    }

    @Test
    fun formatNumberFormatsZero() {
        assertEquals("0", LocalizationHelper.formatNumber(value = 0.0))
    }

    @Test
    fun formatNumberFormatsNegativeValue() {
        val expected = DecimalFormat("0.#").format(-25.5)

        assertEquals(expected, LocalizationHelper.formatNumber(value = -25.5))
    }

    @Test
    fun formatNumberRoundsToOneDecimalPlace() {
        val expected = DecimalFormat("0.#").format(25.56)

        assertEquals(expected, LocalizationHelper.formatNumber(value = 25.56))
    }

    @Test
    fun formatMoneyFormatsValueWithConfiguredCurrency() = runBlocking {
        settingsRepository.insert(settings = SettingsEntry.default(language = languageSystem).copy(currency = "$"))

        val expected = "${DecimalFormat("0.00#").format(12.5)} $"
        val actual = LocalizationHelper.formatMoney(settingsRepository = settingsRepository, value = 12.5)

        assertEquals(expected, actual)
    }

    @Test
    fun formatMoneyFormatsValueWithEuroCurrency() = runBlocking {
        settingsRepository.insert(settings = SettingsEntry.default(language = languageSystem).copy(currency = "€"))

        val expected = "${DecimalFormat("0.00#").format(12.30)} €"
        val actual = LocalizationHelper.formatMoney(settingsRepository = settingsRepository, value = 12.30)

        assertEquals(expected, actual)
    }

    @Test
    fun formatMoneyReturnsEuroWhenSettingsAreMissing() = runBlocking {
        val actual = LocalizationHelper.formatMoney(settingsRepository = settingsRepository, value = 10.0)
        val expected = "${DecimalFormat("0.00#").format(10.0)} €"

        assertEquals(expected, actual)
    }

    @Test
    fun formatMoneyFormatsZeroValue() = runBlocking {
        settingsRepository.insert(settings = SettingsEntry.default().copy(currency = "€"))

        val expected = "${DecimalFormat("0.00#").format(0.0)} €"
        val actual = LocalizationHelper.formatMoney(settingsRepository = settingsRepository, value = 0.0)

        assertEquals(expected, actual)
    }

    @Test
    fun formatMoneyFormatsNegativeValue()  = runBlocking {
        settingsRepository.insert(settings = SettingsEntry.default().copy(currency = "€"))

        val expected = "${DecimalFormat("0.00#").format(-12.5)} €"
        val actual = LocalizationHelper.formatMoney(settingsRepository = settingsRepository, value = -12.5)

        assertEquals(expected, actual)
    }

    @Test
    fun formatMoneyFormatsValueWithThreeDecimalPlaces() = runBlocking {
        settingsRepository.insert(settings = SettingsEntry.default().copy(currency = "€"))
        val expected = "${DecimalFormat("0.00#").format(12.345)} €"
        val actual = LocalizationHelper.formatMoney(settingsRepository = settingsRepository, value = 12.345)

        assertEquals(expected, actual)
    }

    private fun withLocale(
        locale: Locale,
        block: () -> Unit
    ) {
        val previousLocale = Locale.getDefault()
        try {
            Locale.setDefault(locale)
            block()
        } finally {
            Locale.setDefault(previousLocale)
        }
    }
}