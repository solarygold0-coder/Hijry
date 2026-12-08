package com.taqwim.ummalqura

import android.content.pm.ShortcutManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 31, 36])
class LauncherShortcutsTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val manager get() = context.getSystemService(ShortcutManager::class.java)

    @After fun reset() {
        context.createDeviceProtectedStorageContext().getSharedPreferences("app_language", 0)
            .edit().clear().commit()
        AppLanguage.initialize(context)
    }

    @Test fun launcherMenuKeepsDestinationsAndIdsWhenLanguageChangesInEitherDirection() {
        reset()
        shadowOf(manager).setMaxShortcutCountPerActivity(4)
        val destinations = listOf(LaunchDestination.TODAY, LaunchDestination.ADD_APPOINTMENT,
            LaunchDestination.OCCASIONS, LaunchDestination.SETTINGS)

        fun verify(labels: List<String>): List<String> {
            LauncherShortcuts.refresh(context)
            val shortcuts = manager.dynamicShortcuts.sortedBy { it.rank }
            assertEquals(labels, shortcuts.map { it.shortLabel.toString() })
            assertEquals(destinations, shortcuts.map { LaunchDestination.fromIntent(it.intent!!) })
            assertTrue(shortcuts.all { it.intent?.component?.className == MainActivity::class.java.name })
            return shortcuts.map { it.id }
        }

        val arabic = listOf("تاريخ اليوم", "إضافة موعد", "المناسبات", "الإعدادات")
        val ids = verify(arabic)
        assertTrue(AppLanguage.select(context, AppLanguage.ENGLISH))
        assertEquals(ids, verify(listOf("Today", "Add appointment", "Events", "Settings")))
        assertTrue(AppLanguage.select(context, AppLanguage.ARABIC))
        assertEquals(ids, verify(arabic))
    }
}
