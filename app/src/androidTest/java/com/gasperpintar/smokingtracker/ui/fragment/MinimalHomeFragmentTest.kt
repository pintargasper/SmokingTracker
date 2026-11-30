package com.gasperpintar.smokingtracker.ui.fragment

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.NoMatchingViewException
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gasperpintar.smokingtracker.MainActivity
import com.gasperpintar.smokingtracker.R
import com.gasperpintar.smokingtracker.database.Provider
import com.gasperpintar.smokingtracker.database.TestProvider
import com.gasperpintar.smokingtracker.database.dao.HistoryDao
import com.gasperpintar.smokingtracker.database.repository.SettingsRepository
import com.gasperpintar.smokingtracker.database.model.SettingsEntry
import com.gasperpintar.smokingtracker.type.Preferences
import com.gasperpintar.smokingtracker.utils.ElapsedTimeWarning
import com.gasperpintar.smokingtracker.utils.PreferencesHelper
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.R as MaterialR
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class MinimalHomeFragmentTest {

    private lateinit var context: Context
    private lateinit var historyDao: HistoryDao
    private lateinit var settingsRepository: SettingsRepository

    @Before
    fun setup() = runBlocking {
        context = ApplicationProvider.getApplicationContext()

        val database = Provider.getDatabase(context)
        historyDao = database.historyDao()

        settingsRepository = SettingsRepository(settingsDao = database.settingsDao())
        historyDao.deleteAll()

        val settings = settingsRepository.get()
        if (settings == null) settingsRepository.insert(SettingsEntry.default().copy(dayEndMinutes = 0, elapsedTimeWarningMinutes = ElapsedTimeWarning.DEFAULT_MINUTES))
        else settingsRepository.update(settings.copy(dayEndMinutes = 0, elapsedTimeWarningMinutes = ElapsedTimeWarning.DEFAULT_MINUTES))

        PreferencesHelper.with(context = context, name = Preferences.Name.SETTINGS).put(key = Preferences.Key.FIRST_RUN, value = false)

        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val packageName = instrumentation.targetContext.packageName

        instrumentation.uiAutomation.executeShellCommand(
            "pm grant $packageName android.permission.POST_NOTIFICATIONS"
        ).close()
    }

    @After
    fun teardown() {
        TestProvider.closeDatabase()
    }

    @Test
    fun minimalHomeDisplaysInitialState() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.button_add_cigarette)).check(matches(isDisplayed()))
            onView(withId(R.id.today_count)).check(matches(withText("0")))
            onView(withId(R.id.timer_empty_message)).check(matches(isDisplayed()))
        }
    }

    @Test
    fun oneTapAddsOneNonLentEntryAndUpdatesCounter() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.today_count)).check(matches(withText("0")))
            onView(withId(R.id.button_add_cigarette)).perform(click())

            val entries = awaitEntries(expectedCount = 1)

            assertEquals(1, entries.size)

            val smokedToday = runBlocking {
                historyDao.today(LocalDate.now())
            }

            assertEquals(1, smokedToday)

            onView(withId(R.id.today_count)).check(matches(withText("1")))
            onView(withId(R.id.timer_label)).check(matches(isDisplayed()))
        }
    }

    @Test
    fun multipleTapsAddMultipleEntriesAndUpdateCounter() {
        ActivityScenario.launch(MainActivity::class.java).use {
            repeat(times = 3) { index ->
                onView(withId(R.id.button_add_cigarette)).perform(click())
                awaitEntries(expectedCount = index + 1)
            }

            val entries = awaitEntries(expectedCount = 3)

            assertEquals(3, entries.size)

            val smokedToday = runBlocking {
                historyDao.today(LocalDate.now())
            }

            assertEquals(3, smokedToday)

            onView(withId(R.id.today_count)).check(matches(withText("3")))
            onView(withId(R.id.timer_label)).check(matches(isDisplayed()))
        }
    }

    @Test
    fun minimalHomeIsFirstAndAdvancedRemainsAvailable() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            onView(withId(R.id.button_add_cigarette)).check(matches(isDisplayed()))
            onView(withId(R.id.today_count)).check(matches(isDisplayed()))

            scenario.onActivity { activity ->
                val menu = activity.findViewById<BottomNavigationView>(R.id.nav_view).menu
                val actualIds = (0 until menu.size()).map {
                    menu.getItem(it).itemId
                }

                assertEquals(listOf(
                    R.id.navigation_minimal_home,
                    R.id.navigation_home,
                    R.id.navigation_graph,
                    R.id.navigation_more,
                    R.id.navigation_settings
                ), actualIds)
            }

            onView(withId(R.id.navigation_home)).perform(click())
            onView(withId(R.id.button_add_entry)).check(matches(isDisplayed()))
            onView(withId(R.id.navigation_minimal_home)).perform(click())
            onView(withId(R.id.button_add_cigarette)).check(matches(isDisplayed()))
        }
    }

    @Test
    fun returningToMinimalHomeRefreshesData() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.today_count)).check(matches(withText("0")))
            onView(withId(R.id.button_add_cigarette)).perform(click())

            val entries = awaitEntries(expectedCount = 1)

            assertEquals(1, entries.size)

            onView(withId(R.id.today_count)).check(matches(withText("1")))

            awaitSnackbarToDisappear()

            onView(withId(R.id.navigation_home)).perform(click())
            onView(withId(R.id.button_add_entry)).check(matches(isDisplayed()))
            onView(withId(R.id.navigation_minimal_home)).perform(click())
            onView(withId(R.id.button_add_cigarette)).check(matches(isDisplayed()))
            onView(withId(R.id.today_count)).check(matches(withText("1")))
            onView(withId(R.id.timer_label)).check(matches(isDisplayed()))

            assertEquals(1, runBlocking {
                historyDao.today(LocalDate.now())
            })
        }
    }

    @Test
    fun activityRecreationKeepsHistoryAndRefreshesState() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            onView(withId(R.id.button_add_cigarette)).perform(click())

            awaitEntries(expectedCount = 1)

            scenario.recreate()

            onView(withId(R.id.today_count)).check(matches(withText("1")))
            onView(withId(R.id.timer_label)).check(matches(isDisplayed()))

            val entries = awaitEntries(expectedCount = 1)

            assertEquals(1, entries.size)

            val smokedToday = runBlocking {
                historyDao.today(LocalDate.now())
            }

            assertEquals(1, smokedToday)
        }
    }

    @Test
    fun elapsedTimeThresholdSupportsDisablingAndPersistsValidValue() {
        ActivityScenario.launch(MainActivity::class.java).use {

            try {
                onView(withId(R.id.close)).check(matches(isDisplayed())).perform(click())
            } catch (_: NoMatchingViewException) {
            }

            onView(withId(R.id.navigation_settings)).perform(click())
            onView(withId(R.id.tracking_layout)).perform(scrollTo(), click())
            onView(withId(R.id.elapsed_time_warning_layout)).perform(scrollTo(), click())
            onView(withId(R.id.input_warning_minutes)).perform(replaceText("10081"), closeSoftKeyboard())
            onView(withId(R.id.confirm)).perform(click())
            onView(withId(R.id.input_warning_minutes)).check(matches(isDisplayed()))

            assertEquals(60, runBlocking {
                settingsRepository.get()!!.elapsedTimeWarningMinutes
            })

            onView(withId(R.id.input_warning_minutes)).perform(replaceText("0"), closeSoftKeyboard())
            onView(withId(R.id.confirm)).perform(click())

            assertEquals(0, awaitElapsedTimeWarning(expected = 0))

            onView(withId(R.id.elapsed_time_warning_value)).perform(scrollTo()).check(matches(withText(context.resources.getQuantityString(
                            R.plurals.time_minutes,
                            0,
                            0
                        ))))
            onView(withId(R.id.elapsed_time_warning_layout)).perform(scrollTo(), click())
            onView(withId(R.id.input_warning_minutes)).perform(replaceText("120"), closeSoftKeyboard())
            onView(withId(R.id.confirm)).perform(click())

            assertEquals(120, awaitElapsedTimeWarning(expected = 120))

            onView(withId(R.id.elapsed_time_warning_value)).perform(scrollTo()).check(matches(withText(context.resources.getQuantityString(
                            R.plurals.time_minutes,
                            120,
                            120
                        ))))
        }
    }

    @Test
    fun addingMultipleCigarettesUpdatesDatabaseAndCounterConsistently() {
        ActivityScenario.launch(MainActivity::class.java).use {

            repeat(times = 5) {
                onView(withId(R.id.button_add_cigarette)).perform(click())
            }

            val entries = awaitEntries(expectedCount = 5)
            val smokedToday = runBlocking {
                historyDao.today(LocalDate.now())
            }

            assertEquals(5, entries.size)
            assertEquals(5, smokedToday)

            onView(withId(R.id.today_count)).check(matches(withText("5")))
        }
    }

    private fun awaitEntries(
        expectedCount: Int,
        timeoutMillis: Long = 5_000
    ): List<com.gasperpintar.smokingtracker.database.entity.HistoryEntity> {
        val deadline = System.currentTimeMillis() + timeoutMillis
        var entries: List<com.gasperpintar.smokingtracker.database.entity.HistoryEntity>

        do {
            entries = runBlocking {
                historyDao.day(date = LocalDate.now())
            }

            if (entries.size == expectedCount) return entries
            Thread.sleep(100)
        } while (System.currentTimeMillis() < deadline)

        assertEquals(
            "Expected $expectedCount history entries, but got ${entries.size}",
            expectedCount,
            entries.size
        )
        return entries
    }

    private fun awaitElapsedTimeWarning(
        expected: Int,
        timeoutMillis: Long = 5_000
    ): Int? {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            val actual = runBlocking {
                settingsRepository.get()?.elapsedTimeWarningMinutes
            }

            if (actual == expected) return actual
            Thread.sleep(100)
        }

        return runBlocking {
            settingsRepository.get()?.elapsedTimeWarningMinutes
        }
    }

    private fun awaitSnackbarToDisappear(
        timeoutMillis: Long = 5_000
    ) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            try {
                onView(withId(MaterialR.id.snackbar_text)).check(doesNotExist())
                return
            } catch (_: AssertionError) {
            } catch (_: NoMatchingViewException) {
                return
            }
            Thread.sleep(100)
        }
        throw AssertionError("Snackbar did not disappear within $timeoutMillis ms.")
    }
}