
package com.gasperpintar.smokingtracker.utils

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gasperpintar.smokingtracker.database.AppDatabase
import com.gasperpintar.smokingtracker.database.TestProvider
import com.gasperpintar.smokingtracker.database.repository.AchievementRepository
import com.gasperpintar.smokingtracker.database.repository.TriggerRepository
import com.gasperpintar.smokingtracker.model.AchievementJson
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class JsonHelperTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var achievementRepository: AchievementRepository
    private lateinit var triggerRepository: TriggerRepository
    private lateinit var jsonHelper: JsonHelper

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = TestProvider.getInMemoryDatabase(context)

        achievementRepository = AchievementRepository(achievementDao = database.achievementDao())
        triggerRepository = TriggerRepository(triggerDao = database.triggerDao())
        jsonHelper = JsonHelper(achievementRepository = achievementRepository, triggerRepository = triggerRepository)
    }

    @After
    fun teardown() {
        TestProvider.closeDatabase()
    }

    @Test
    fun initializeAchievementsInsertsAchievementsIntoEmptyDatabase() = runBlocking {
        assertTrue(achievementRepository.getAll().isEmpty())

        jsonHelper.initializeAchievements(context)
        val achievements = achievementRepository.getAll()

        assertTrue(achievements.isNotEmpty())
        assertTrue(achievements.all { it.image.isNotBlank() })
        assertTrue(achievements.all { it.title.isNotBlank() })
        assertTrue(achievements.all { it.message.isNotBlank() })
    }

    @Test
    fun initializeAchievementsSetsCorrectUnitsForCategories() = runBlocking {
        jsonHelper.initializeAchievements(context)

        val achievements = achievementRepository.getAll()
        val cigarettesAvoided = achievements.filter {
            it.category == AchievementJson.Category.CIGARETTES_AVOIDED
        }

        assertTrue(cigarettesAvoided.isNotEmpty())
        assertTrue(cigarettesAvoided.all {
            it.unit == AchievementJson.Unit.CIGARETTES
        })
    }

    @Test
    fun initializeAchievementsSetsDefaultValues() = runBlocking {
        jsonHelper.initializeAchievements(context)
        val achievements = achievementRepository.getAll()

        assertTrue(achievements.isNotEmpty())
        achievements.forEach { achievement ->
            assertEquals(0, achievement.times)
            assertEquals(null, achievement.lastAchieved)
            assertTrue(achievement.reset)
            assertTrue(achievement.notify)
            assertTrue(achievement.value > 0)
        }
    }

    @Test
    fun initializeAchievementsConvertsTextToUppercase() = runBlocking {
        jsonHelper.initializeAchievements(context)
        val achievements = achievementRepository.getAll()

        assertTrue(achievements.isNotEmpty())
        achievements.forEach { achievement ->
            assertEquals(achievement.image.uppercase(), achievement.image)
            assertEquals(achievement.title.uppercase(), achievement.title)
            assertEquals(achievement.message.uppercase(), achievement.message)
        }
    }

    @Test
    fun initializeAchievementsDoesNotInsertDuplicates() = runBlocking {
        jsonHelper.initializeAchievements(context)
        val firstInitialization = achievementRepository.getAll()
        val countBefore = firstInitialization.size
        jsonHelper.initializeAchievements(context)
        val secondInitialization = achievementRepository.getAll()

        assertEquals(countBefore, secondInitialization.size)
    }

    @Test
    fun initializeAchievementsKeepsExistingAchievements() = runBlocking {
        jsonHelper.initializeAchievements(context)
        val firstInitialization = achievementRepository.getAll()
        jsonHelper.initializeAchievements(context)
        val secondInitialization = achievementRepository.getAll()

        assertEquals(firstInitialization.map { it.title }.toSet(), secondInitialization.map { it.title }.toSet())
    }

    @Test
    fun initializeTriggersInsertsTriggersIntoEmptyDatabase() = runBlocking {
        assertTrue(triggerRepository.getAll().isEmpty())

        jsonHelper.initializeTriggers(context)
        val triggers = triggerRepository.getAll()

        assertTrue(triggers.isNotEmpty())
    }

    @Test
    fun initializeTriggersDoesNotInsertDuplicates() = runBlocking {
        jsonHelper.initializeTriggers(context)
        val countBefore = triggerRepository.getAll().size
        jsonHelper.initializeTriggers(context)
        val countAfter = triggerRepository.getAll().size

        assertEquals(countBefore, countAfter)
    }

    @Test
    fun initializeTriggersCreatesUniqueTypes() = runBlocking {
        jsonHelper.initializeTriggers(context)
        val triggers = triggerRepository.getAll()

        assertTrue(triggers.isNotEmpty())
        assertEquals(triggers.size, triggers.distinctBy { it.type }.size)
    }

    @Test
    fun initializeTriggersKeepsExistingTriggers() = runBlocking {
        jsonHelper.initializeTriggers(context)
        val firstInitialization = triggerRepository.getAll()
        jsonHelper.initializeTriggers(context)
        val secondInitialization = triggerRepository.getAll()

        assertEquals(firstInitialization.map { it.type }.toSet(), secondInitialization.map { it.type }.toSet())
    }

    @Test
    fun initializeAboutReturnsPlatformsAndContributors() {
        val (platforms, contributors) = jsonHelper.initializeAbout(context)

        assertTrue(platforms.isNotEmpty())
        assertTrue(contributors.isNotEmpty())
    }

    @Test
    fun initializeAboutReturnsValidPlatformEntries() {
        val (platforms, _) = jsonHelper.initializeAbout(context)

        assertTrue(platforms.isNotEmpty())
        assertTrue(platforms.all { it.title.isNotBlank() })
        assertTrue(platforms.all { it.value.isNotBlank() })
        assertTrue(platforms.all { !it.url.isNullOrBlank() })
    }

    @Test
    fun initializeAboutReturnsValidContributorEntries() {
        val (_, contributors) = jsonHelper.initializeAbout(context)

        assertTrue(contributors.isNotEmpty())
        assertTrue(contributors.all { it.title.isNotBlank() })
        assertTrue(contributors.all { it.value.isNotBlank() })
        assertTrue(contributors.all {
            it.url == null || it.url.isNotBlank()
        })
    }

    @Test
    fun initializeAboutReturnsUniquePlatformEntries() {
        val (platforms, _) = jsonHelper.initializeAbout(context)

        assertEquals(platforms.size, platforms.distinctBy { it.title }.size)
    }

    @Test
    fun initializeAboutReturnsUniqueContributorEntries() {
        val (_, contributors) = jsonHelper.initializeAbout(context)

        assertEquals(contributors.size, contributors.distinctBy { it.title }.size)
    }

    @Test
    fun initializeAboutReturnsValidContributorValues() {
        val (_, contributors) = jsonHelper.initializeAbout(context)
        contributors.forEach { contributor ->
            assertNotNull(contributor.value)
            contributor.value.split(", ").forEach { contribution ->
                assertTrue(contribution.isNotBlank())
            }
        }
    }

    @Test
    fun initializeAchievementsWorksWithoutRepository() = runBlocking {
        JsonHelper().initializeAchievements(context)
    }

    @Test
    fun initializeTriggersWorksWithoutRepository() = runBlocking {
        JsonHelper().initializeTriggers(context)
    }

    @Test
    fun initializeAboutWorksWithoutRepositories() {
        val (platforms, contributors) = JsonHelper().initializeAbout(context)

        assertTrue(platforms.isNotEmpty())
        assertTrue(contributors.isNotEmpty())
    }
}