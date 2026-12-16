package com.gasperpintar.smokingtracker

import android.content.Context
import android.net.Uri
import androidx.fragment.app.Fragment
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.swipeLeft
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gasperpintar.smokingtracker.database.AppDatabase
import com.gasperpintar.smokingtracker.database.Provider
import com.gasperpintar.smokingtracker.database.model.SettingsEntry
import com.gasperpintar.smokingtracker.database.repository.AchievementRepository
import com.gasperpintar.smokingtracker.database.repository.CostsRepository
import com.gasperpintar.smokingtracker.database.repository.HistoryRepository
import com.gasperpintar.smokingtracker.database.repository.NotesRepository
import com.gasperpintar.smokingtracker.database.repository.NotificationsRepository
import com.gasperpintar.smokingtracker.database.repository.SettingsRepository
import com.gasperpintar.smokingtracker.database.repository.TriggerRepository
import com.gasperpintar.smokingtracker.database.viewmodel.SettingsViewModel
import com.gasperpintar.smokingtracker.type.Preferences
import com.gasperpintar.smokingtracker.ui.fragment.TrackingFragment
import com.gasperpintar.smokingtracker.ui.fragment.achievements.AchievementFragment
import com.gasperpintar.smokingtracker.ui.fragment.forecast.ForecastFragment
import com.gasperpintar.smokingtracker.ui.fragment.note.NotesFragment
import com.gasperpintar.smokingtracker.ui.fragment.statistics.StatisticsFragment
import com.gasperpintar.smokingtracker.utils.PreferencesHelper
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tools.fastlane.screengrab.Screengrab
import tools.fastlane.screengrab.locale.LocaleTestRule
import java.io.File

@RunWith(value = AndroidJUnit4::class)
class ScreenshotTest {

    @Rule
    @JvmField
    val localeTestRule = LocaleTestRule()

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var achievementRepository: AchievementRepository
    private lateinit var historyRepository: HistoryRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var notificationsRepository: NotificationsRepository
    private lateinit var costsRepository: CostsRepository
    private lateinit var notesRepository: NotesRepository
    private lateinit var triggerRepository: TriggerRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Provider.getDatabase(context = context.applicationContext)

        achievementRepository = AchievementRepository(achievementDao = database.achievementDao())
        historyRepository = HistoryRepository(historyDao = database.historyDao())
        settingsRepository = SettingsRepository(settingsDao = database.settingsDao())
        notificationsRepository = NotificationsRepository(notificationsSettingsDao = database.notificationsSettingsDao())
        costsRepository = CostsRepository(costDao = database.costsDao())
        notesRepository = NotesRepository(notesDao = database.notesDao())
        triggerRepository = TriggerRepository(triggerDao = database.triggerDao())

        grantNotificationPermission()
        importDummyData()
        setTestLanguage()
        setTestCurrency()

        PreferencesHelper.with(context = context, name = Preferences.Name.SETTINGS).put(key = Preferences.Key.FIRST_RUN, false)
    }

    @Test
    fun captureAllScreenshots() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.recreate()
            captureScreenshot(name = "1")

            listOf("2", "3").forEach {
                onView(withId(R.id.main_view_pager)).perform(swipeLeft())
                captureScreenshot(name = it, delayMs = if (it == "3") 5_000 else 1_500)
            }

            openSubFragment(scenario = scenario, fragment = StatisticsFragment())
            captureScreenshot(name = "4")

            onView(withId(R.id.statistics_view_pager)).perform(swipeLeft())
            captureScreenshot(name = "5")

            openSubFragment(scenario = scenario, fragment = ForecastFragment())
            captureScreenshot(name = "6")

            openSubFragment(scenario = scenario, fragment = AchievementFragment())
            captureScreenshot(name = "7")

            openSubFragment(scenario = scenario, fragment = NotesFragment())
            captureScreenshot(name = "8")

            openSubFragment(scenario = scenario, fragment = TrackingFragment())
            captureScreenshot(name = "9")
        }
    }

    private fun openSubFragment(
        scenario: ActivityScenario<MainActivity>,
        fragment: Fragment
    ) {
        scenario.onActivity { activity ->
            if (activity.supportFragmentManager.backStackEntryCount > 0) {
                activity.supportFragmentManager.popBackStackImmediate()
            }
            activity.openSubFragment(fragment)
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }

    private fun importDummyData() = runBlocking {
        val file = File(context.cacheDir, "dummy_data.json")

        // Local use: Copy dummy data from test assets to the application's internal storage androidTest/assets/dummy_data.json
        /*InstrumentationRegistry.getInstrumentation().context.assets.open("dummy_data.json").use { input ->
            file.outputStream().use { output ->
                input.copyTo(out = output)
            }
        }*/

        check(value = file.exists()) {
            "Dummy data file not found: ${file.absolutePath}"
        }

        val settingsViewModel = SettingsViewModel(
            achievementRepository = achievementRepository,
            historyRepository = historyRepository,
            settingsRepository = settingsRepository,
            notificationsRepository = notificationsRepository,
            costsRepository = costsRepository,
            notesRepository = notesRepository,
            triggerRepository = triggerRepository
        )

        var restoreSuccessful = false
        var restoreFailed = false

        settingsViewModel.restoreFile(
            context = context,
            fileUri = Uri.fromFile(file),
            onFinished = {
                restoreSuccessful = true
            },
            onError = {
                restoreFailed = true
            }
        )

        check(value = restoreSuccessful && !restoreFailed) {
            "Failed to restore dummy data."
        }
    }

    private fun grantNotificationPermission() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val packageName = instrumentation.targetContext.packageName
        instrumentation.uiAutomation
            .executeShellCommand("pm grant $packageName android.permission.POST_NOTIFICATIONS")
            .close()
    }

    private fun setTestLanguage() = runBlocking {
        val language = getDefaultLanguageIndex()
        val settings = settingsRepository.get()
        if (settings == null) settingsRepository.insert(SettingsEntry.default(language = language))
        else settingsRepository.update(settings.copy(language = language))
    }

    private fun setTestCurrency() = runBlocking {
        val currency = getDefaultCurrency()
        val settings = settingsRepository.get()
        if (settings == null) settingsRepository.insert(SettingsEntry.default(currency = currency))
        else settingsRepository.update(settings.copy(currency = currency))
    }

    private fun getDefaultLanguageIndex(): String {
        val languageTag = InstrumentationRegistry.getArguments()
            .getString("testLocale")
            ?.replace(oldChar = '_', newChar = '-')
            ?: return "system"

        return when {
            languageTag.startsWith(prefix = "de") -> "de"
            languageTag.startsWith(prefix = "en") -> "en"
            languageTag.startsWith(prefix = "fr") -> "fr"
            languageTag.startsWith(prefix = "hu") -> "hu"
            languageTag.startsWith(prefix = "sl") -> "sl"
            languageTag.startsWith(prefix = "sr-Latn") -> "sr-Latn"
            languageTag.startsWith(prefix = "sr-Cyrl") -> "sr-Cyrl"
            languageTag.startsWith(prefix = "uk") -> "uk"
            languageTag.startsWith(prefix = "zh-Hans") -> "zh-Hans"
            languageTag.startsWith(prefix = "zh-Hant") -> "zh-Hant"
            else -> "system"
        }
    }

    private fun getDefaultCurrency(): String {
        val languageTag = InstrumentationRegistry.getArguments()
            .getString("testLocale")
            ?.replace(oldChar = '_', newChar = '-')
            ?: return "€"

        return when {
            languageTag.startsWith(prefix = "en") -> "$"
            languageTag.startsWith(prefix = "hu") -> "Ft"
            languageTag.startsWith(prefix = "sr") -> "дин."
            languageTag.startsWith(prefix = "uk") -> "₴"
            languageTag.startsWith(prefix = "zh-Hans") -> "¥"
            languageTag.startsWith(prefix = "zh-Hant") -> "¥"
            else -> "€"
        }
    }

    private fun captureScreenshot(
        name: String,
        delayMs: Long = 1_500
    ) {
        Thread.sleep(delayMs)
        Screengrab.screenshot(name)
    }
}