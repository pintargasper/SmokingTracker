package com.gasperpintar.smokingtracker.utils

import android.content.Context
import android.widget.DatePicker
import android.widget.TimePicker
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gasperpintar.smokingtracker.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Calendar
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.milliseconds

@RunWith(value = AndroidJUnit4::class)
class TimeHelperTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun getDayReturnsStartAndEndOfDay() {
        val date = LocalDate.of(2026, 1, 14)
        val result = TimeHelper.getDay(date = date)

        assertEquals(date.atStartOfDay(), result.first)
        assertEquals(date.plusDays(1).atStartOfDay(), result.second)
    }

    @Test
    fun getDayUsesConfiguredDayEndMinutes() {
        val date = LocalDate.of(2026, 1, 14)
        val result = TimeHelper.getDay(date = date, dayEndMinutes = 240)

        assertEquals(date.atTime(4, 0), result.first)
        assertEquals(date.plusDays(1).atTime(4, 0), result.second)
    }

    @Test
    fun getWeekReturnsMondayToFollowingMonday() {
        val date = LocalDate.of(2026, 1, 14)
        val result = TimeHelper.getWeek(date = date)

        assertEquals(LocalDate.of(2026, 1, 12).atStartOfDay(), result.first)
        assertEquals(LocalDate.of(2026, 1, 19).atStartOfDay(), result.second)
    }

    @Test
    fun getWeekUsesConfiguredDayEndMinutes() {
        val date = LocalDate.of(2026, 1, 14)
        val result = TimeHelper.getWeek(date = date, dayEndMinutes = 270)

        assertEquals(LocalDate.of(2026, 1, 12).atTime(4, 30), result.first)
        assertEquals(LocalDate.of(2026, 1, 19).atTime(4, 30), result.second)
    }

    @Test
    fun getMonthReturnsFirstDayToFirstDayOfNextMonth() {
        val date = LocalDate.of(2026, 1, 14)
        val result = TimeHelper.getMonth(date = date)

        assertEquals(LocalDate.of(2026, 1, 1).atStartOfDay(), result.first)
        assertEquals(LocalDate.of(2026, 2, 1).atStartOfDay(), result.second)
    }

    @Test
    fun getMonthHandlesDecemberYearBoundary() {
        val date = LocalDate.of(2026, 12, 15)
        val result = TimeHelper.getMonth(date = date)

        assertEquals(LocalDate.of(2026, 12, 1).atStartOfDay(), result.first)
        assertEquals(LocalDate.of(2027, 1, 1).atStartOfDay(), result.second)
    }

    @Test
    fun getMonthUsesConfiguredDayEndMinutes() {
        val date = LocalDate.of(2026, 1, 14)
        val result = TimeHelper.getMonth(date = date, dayEndMinutes = 300)

        assertEquals(LocalDate.of(2026, 1, 1).atTime(5, 0), result.first)
        assertEquals(LocalDate.of(2026, 2, 1).atTime(5, 0), result.second)
    }

    @Test
    fun getYearReturnsFirstDayToFirstDayOfNextYear() {
        val date = LocalDate.of(2026, 6, 15)
        val result = TimeHelper.getYear(date = date)

        assertEquals(LocalDate.of(2026, 1, 1).atStartOfDay(), result.first)
        assertEquals(LocalDate.of(2027, 1, 1).atStartOfDay(), result.second)
    }

    @Test
    fun getYearUsesConfiguredDayEndMinutes() {
        val date = LocalDate.of(2026, 6, 15)
        val result = TimeHelper.getYear(date = date, dayEndMinutes = 360)

        assertEquals(LocalDate.of(2026, 1, 1).atTime(6, 0), result.first)
        assertEquals(LocalDate.of(2027, 1, 1).atTime(6, 0), result.second)
    }

    @Test
    fun dayDateReturnsPreviousDateBeforeDayEnd() {
        val dateTime = LocalDateTime.of(2026, 1, 14, 3, 59)

        assertEquals(LocalDate.of(2026, 1, 13), TimeHelper.dayDate(dateTime = dateTime, dayEndMinutes = 240))
    }

    @Test
    fun dayDateReturnsSameDateAtDayEnd() {
        val dateTime = LocalDateTime.of(2026, 1, 14, 4, 0)

        assertEquals(LocalDate.of(2026, 1, 14), TimeHelper.dayDate(dateTime = dateTime, dayEndMinutes = 240))
    }

    @Test
    fun dayDateReturnsSameDateAfterDayEnd() {
        val dateTime = LocalDateTime.of(2026, 1, 14, 12, 0)

        assertEquals(LocalDate.of(2026, 1, 14), TimeHelper.dayDate(dateTime = dateTime, dayEndMinutes = 240))
    }

    @Test
    fun dayDateWithoutDateTimeReturnsAValidLogicalDate() {
        val before = LocalDateTime.now()
        val actual = TimeHelper.dayDate(dayEndMinutes = 240)
        val after = LocalDateTime.now()

        val expectedBefore = if (before.toLocalTime() < LocalTime.of(4, 0)) before.toLocalDate().minusDays(1)
        else before.toLocalDate()

        val expectedAfter = if (after.toLocalTime() < LocalTime.of(4, 0)) after.toLocalDate().minusDays(1)
        else after.toLocalDate()

        assertTrue(actual == expectedBefore || actual == expectedAfter)
    }

    @Test
    fun getEndOfDayReturnsLastRepresentableTime() {
        val date = LocalDate.of(2026, 1, 14)

        assertEquals(TimeHelper.getEndOfDay(date = date), date.atTime(LocalTime.MAX))
    }

    @Test
    fun updateDayDateUpdatesSelectionWhenItRepresentedToday() {
        val oldDayEndMinutes = 240
        val newDayEndMinutes = 300
        val selectedDate = TimeHelper.dayDate(dayEndMinutes = oldDayEndMinutes)
        val result = TimeHelper.updateDayDate(selectedDate = selectedDate, oldDayEndMinutes = oldDayEndMinutes, newDayEndMinutes = newDayEndMinutes)

        assertEquals(TimeHelper.dayDate(dayEndMinutes = newDayEndMinutes), result)
    }

    @Test
    fun updateDayDateKeepsSelectionWhenItWasNotToday() {
        val selectedDate = LocalDate.of(2020, 5, 10)
        val result = TimeHelper.updateDayDate(selectedDate = selectedDate, oldDayEndMinutes = 240, newDayEndMinutes = 300)

        assertEquals(selectedDate, result)
    }

    @Test
    fun getNextMidnightMillisReturnsNextConfiguredDayBoundary() {
        val dayEndMinutes = 12 * 60
        val now = LocalDateTime.now()
        val endTime = LocalTime.of(12, 0)

        val expectedDate = if (now.toLocalTime() < endTime) now.toLocalDate() else now.toLocalDate().plusDays(1)
        val expected = expectedDate.atTime(endTime).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        assertEquals(expected, TimeHelper.getNextMidnightMillis(dayEndMinutes = dayEndMinutes))
    }

    @Test
    fun formatDurationReturnsZeroSecondsWhenDurationIsNull() {
        val expected = "0${context.getString(R.string.home_timer_second)}"
        val actual = TimeHelper.formatDuration(resources = context.resources, duration = null)

        assertEquals(expected, actual)
    }

    @Test
    fun formatDurationReturnsZeroSecondsForZeroDuration() {
        val expected = "0${context.getString(R.string.home_timer_second)}"
        val actual = TimeHelper.formatDuration(resources = context.resources, duration = Duration.ZERO)

        assertEquals(expected, actual)
    }

    @Test
    fun formatDurationReturnsZeroSecondsForNegativeDuration() {
        val expected = "0${context.getString(R.string.home_timer_second)}"
        val actual = TimeHelper.formatDuration(resources = context.resources, duration = Duration.ofSeconds(-5))

        assertEquals(expected, actual)
    }

    @Test
    fun formatDurationFormatsDaysHoursMinutesAndSeconds() {
        val duration = Duration.ofSeconds(1 * 86400L + 2 * 3600L + 3 * 60L + 4L)
        val expected = "1${context.getString(R.string.home_timer_day)} " +
                "2${context.getString(R.string.home_timer_hour)} " +
                "3${context.getString(R.string.home_timer_minute)} " +
                "4${context.getString(R.string.home_timer_second)}"

        val actual = TimeHelper.formatDuration(resources = context.resources, duration = duration)

        assertEquals(expected, actual)
    }

    @Test
    fun formatDurationFormatsOnlySecondsWhenBelowOneMinute() {
        val expected = "45${context.getString(R.string.home_timer_second)}"
        val actual = TimeHelper.formatDuration(resources = context.resources, duration = Duration.ofSeconds(45))

        assertEquals(expected, actual)
    }

    @Test
    fun getDurationStringReturnsEmptyWhenStartIsAfterEnd() {
        val start = LocalDateTime.of(2026, 1, 2, 10, 0)
        val end = LocalDateTime.of(2026, 1, 1, 10, 0)

        assertEquals("", TimeHelper.getDurationString(resources = context.resources, start = start, end = end))
    }

    @Test
    fun getDurationStringReturnsZeroMinutesWhenStartEqualsEnd() {
        val dateTime = LocalDateTime.of(2026, 1, 1, 10, 0)
        val expected = context.resources.getQuantityString(R.plurals.time_minutes, 0, 0)

        val actual = TimeHelper.getDurationString(resources = context.resources, start = dateTime, end = dateTime)

        assertEquals(expected, actual)
    }

    @Test
    fun getDurationStringFormatsYearsMonthsDaysHoursAndMinutes() {
        val start = LocalDateTime.of(2020, 1, 1, 10, 30)
        val end = LocalDateTime.of(2022, 3, 4, 13, 45)
        val expected = context.resources.getQuantityString(R.plurals.time_years, 2, 2) + " " +
                context.resources.getQuantityString(R.plurals.time_months, 2, 2) + " " +
                context.resources.getQuantityString(R.plurals.time_days, 3, 3) + " " +
                context.resources.getQuantityString(R.plurals.time_hours, 3, 3) + " " +
                context.resources.getQuantityString(R.plurals.time_minutes, 15, 15)

        val actual = TimeHelper.getDurationString(resources = context.resources, start = start, end = end)

        assertEquals(expected, actual)
    }

    @Test
    fun getDurationStringFormatsOnlyMinutesAndHoursWhenNoFullDays() {
        val start = LocalDateTime.of(2026, 1, 1, 10, 0)
        val end = LocalDateTime.of(2026, 1, 1, 12, 30)
        val expected = context.resources.getQuantityString(R.plurals.time_hours, 2, 2) + " " +
                context.resources.getQuantityString(R.plurals.time_minutes, 30, 30)

        val actual = TimeHelper.getDurationString(resources = context.resources, start = start, end = end)

        assertEquals(expected, actual)
    }

    @Test
    fun formatTimeReturnsZeroMinutesForZero() {
        val expected = context.resources.getQuantityString(R.plurals.time_minutes, 0, 0)

        assertEquals(expected, TimeHelper.formatTime(resources = context.resources, totalMinutes = 0))
    }

    @Test
    fun formatTimeReturnsZeroMinutesForNegativeValue() {
        val expected = context.resources.getQuantityString(R.plurals.time_minutes, 0, 0)

        assertEquals(expected, TimeHelper.formatTime(resources = context.resources, totalMinutes = -10))
    }

    @Test
    fun formatTimeFormatsHoursAndMinutes() {
        val expected = context.resources.getQuantityString(R.plurals.time_hours, 2, 2) + " " +
                context.resources.getQuantityString(R.plurals.time_minutes, 5, 5)

        assertEquals(expected, TimeHelper.formatTime(resources = context.resources, totalMinutes = 125))
    }

    @Test
    fun formatTimeFormatsOnlyHoursWhenNoRemainingMinutes() {
        val expected = context.resources.getQuantityString(R.plurals.time_hours, 2, 2)

        assertEquals(expected, TimeHelper.formatTime(resources = context.resources, totalMinutes = 120))
    }

    @Test
    fun formatTimeFormatsOnlyMinutesWhenHoursAreZero() {
        val expected = context.resources.getQuantityString(R.plurals.time_minutes, 15, 15)

        assertEquals(expected, TimeHelper.formatTime(resources = context.resources, totalMinutes = 15))
    }

    @Test
    fun formatIntervalFormatsDays() {
        val expected = context.resources.getQuantityString(R.plurals.time_days, 2, 2)

        assertEquals(expected, TimeHelper.formatInterval(resources = context.resources, interval = 2 * 86400L + 3600L))
    }

    @Test
    fun formatIntervalFormatsHoursWhenLessThanOneDay() {
        val expected = context.resources.getQuantityString(R.plurals.time_hours, 3, 3)

        assertEquals(expected, TimeHelper.formatInterval(resources = context.resources, interval = 3 * 3600L + 120L))
    }

    @Test
    fun formatIntervalFormatsMinutesWhenLessThanOneHour() {
        val expected = context.resources.getQuantityString(R.plurals.time_minutes, 12, 12)

        assertEquals(expected, TimeHelper.formatInterval(resources = context.resources, interval = 12 * 60L + 10L))
    }

    @Test
    fun formatIntervalFormatsSecondsWhenLessThanOneMinute() {
        val expected = context.resources.getQuantityString(R.plurals.time_seconds, 45, 45)

        assertEquals(expected, TimeHelper.formatInterval(resources = context.resources, interval = 45))
    }

    @Test
    fun formatIntervalTreatsNegativeValueAsZeroSeconds() {
        val expected = context.resources.getQuantityString(R.plurals.time_seconds, 0, 0)

        assertEquals(expected, TimeHelper.formatInterval(resources = context.resources, interval = -10))
    }

    @Test
    fun fromLocalDateCreatesCalendarAtStartOfDay() {
        val date = LocalDate.of(2026, 1, 14)
        val calendar = TimeHelper.fromLocalDate(localDate = date)

        assertEquals(date, TimeHelper.toLocalDate(calendar = calendar))
        assertEquals(LocalTime.MIDNIGHT, TimeHelper.toLocalDateTime(calendar = calendar).toLocalTime())
        assertEquals(0, calendar.get(Calendar.MILLISECOND))
    }

    @Test
    fun toLocalDateConvertsCalendarUsingSystemTimeZone() {
        val date = LocalDate.of(2026, 1, 14)
        val calendar = Calendar.getInstance().apply {
            set(date.year, date.monthValue - 1, date.dayOfMonth, 15, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }

        assertEquals(date, TimeHelper.toLocalDate(calendar))
    }

    @Test
    fun toLocalDateTimeConvertsCalendarUsingSystemTimeZone() {
        val dateTime = LocalDateTime.of(2026, 1, 14, 15, 30, 45)
        val calendar = Calendar.getInstance().apply {
            set(dateTime.year, dateTime.monthValue - 1, dateTime.dayOfMonth, dateTime.hour, dateTime.minute, dateTime.second)
            set(Calendar.MILLISECOND, 0)
        }

        assertEquals(dateTime.withNano(0), TimeHelper.toLocalDateTime(calendar))
    }

    @Test
    fun datePickerToLocalDateConvertsCorrectly() {
        val datePicker = DatePicker(context).apply {
            updateDate(2025, 11, 31)
        }

        val actual = with(receiver = TimeHelper) {
            datePicker.toLocalDate()
        }

        assertEquals(LocalDate.of(2025, 12, 31), actual)
    }

    @Test
    fun timePickerToLocalTimeConvertsCorrectly() {
        val timePicker = TimePicker(context).apply {
            hour = 15
            minute = 30
        }

        val actual = with(receiver = TimeHelper) {
            timePicker.toLocalTime()
        }

        assertEquals(LocalTime.of(15, 30), actual)
    }

    @Test
    fun applySelectedDateUpdatesStartDateWhenSelectedDateIsValid() {
        val start = calendarOf(day = 10)
        val end = calendarOf(day = 20)
        val selected = calendarOf(day = 15)
        val result = TimeHelper.applySelectedDate(startDate = start, endDate = end, selectedDate = selected, isStartDate = true)

        assertEquals(selected.timeInMillis, result.first?.timeInMillis)
        assertEquals(end.timeInMillis, result.second?.timeInMillis)
        assertNotNull(result.third)
    }

    @Test
    fun applySelectedDateMovesStartToEndWhenSelectedStartWouldBeAfterEnd() {
        val end = calendarOf(day = 20)
        val selected = calendarOf(day = 25)
        val result = TimeHelper.applySelectedDate(startDate = calendarOf(day = 10), endDate = end, selectedDate = selected, isStartDate = true)

        assertEquals(end.timeInMillis, result.first?.timeInMillis)
        assertEquals(end.timeInMillis, result.second?.timeInMillis)
    }

    @Test
    fun applySelectedDateUpdatesEndDateWhenSelectedDateIsValid() {
        val start = calendarOf(day = 10)
        val selected = calendarOf(day = 20)
        val result = TimeHelper.applySelectedDate(startDate = start, endDate = calendarOf(day = 25), selectedDate = selected, isStartDate = false)

        assertEquals(start.timeInMillis, result.first?.timeInMillis)
        assertEquals(selected.timeInMillis, result.second?.timeInMillis)
    }

    @Test
    fun applySelectedDateMovesEndToStartWhenSelectedEndWouldBeBeforeStart() {
        val start = calendarOf(day = 20)
        val selected = calendarOf(day = 15)
        val result = TimeHelper.applySelectedDate(startDate = start, endDate = calendarOf(day = 25), selectedDate = selected, isStartDate = false)

        assertEquals(start.timeInMillis, result.first?.timeInMillis)
        assertEquals(start.timeInMillis, result.second?.timeInMillis)
    }

    @Test
    fun applySelectedDateSupportsMissingOppositeDate() {
        val selected = calendarOf(day = 15)
        val startResult = TimeHelper.applySelectedDate(startDate = null, endDate = null, selectedDate = selected, isStartDate = true)
        val endResult = TimeHelper.applySelectedDate(startDate = null, endDate = null, selectedDate = selected, isStartDate = false)

        assertEquals(selected.timeInMillis, startResult.first?.timeInMillis)
        assertNull(startResult.second)
        assertNull(endResult.first)
        assertEquals(selected.timeInMillis, endResult.second?.timeInMillis)
    }

    @Test
    fun startTimerInvokesCallbackUntilCancelled() = runBlocking {
        val firstUpdate = CompletableDeferred<Unit>()
        val updates = AtomicInteger(0)

        val job = TimeHelper.startTimer(scope = this, job = null) {
            updates.incrementAndGet()
            firstUpdate.complete(value = Unit)
        }

        firstUpdate.await()
        delay(duration = 50.milliseconds)
        job.cancel()
        job.join()

        assertTrue(updates.get() >= 1)
        assertFalse(job.isActive)
    }

    @Test
    fun startTimerCancelsPreviousJob() = runBlocking {
        val firstJob = TimeHelper.startTimer(scope = this, job = null) {}
        val firstJobCancelled = CompletableDeferred<Unit>()
        firstJob.invokeOnCompletion {
            firstJobCancelled.complete(value = Unit)
        }

        val secondJob = TimeHelper.startTimer(scope = this, job = firstJob) {}

        firstJobCancelled.await()
        assertFalse(firstJob.isActive)

        secondJob.cancel()
        secondJob.join()
        assertFalse(secondJob.isActive)
    }

    @Test
    fun stopTimerCancelsJobAndReturnsNull() = runBlocking {
        val job = Job()
        val result = TimeHelper.stopTimer(job = job)

        assertNull(result)
        assertFalse(job.isActive)
    }

    private fun calendarOf(day: Int): Calendar {
        return Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
}