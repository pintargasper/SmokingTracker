
package com.gasperpintar.smokingtracker.ui.dialog

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gasperpintar.smokingtracker.MainActivity
import com.gasperpintar.smokingtracker.type.Preferences
import com.gasperpintar.smokingtracker.utils.PreferencesHelper
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assert.assertNotNull

@RunWith(AndroidJUnit4::class)
class RoundedDialogTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        PreferencesHelper.with(context = context, name = Preferences.Name.SETTINGS).put(key = Preferences.Key.FIRST_RUN, value = false)
    }

    @Test
    fun dialogCanBeShown() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val dialog = RoundedDialog(context = activity)
                dialog.show()

                assertNotNull(dialog.window)
                dialog.dismiss()
            }
        }
    }
}