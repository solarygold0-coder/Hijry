package com.taqwim.ummalqura

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import com.taqwim.ummalqura.appointments.ExcludedWeekdays
import com.taqwim.ummalqura.ui.TaqwimTheme
import com.taqwim.ummalqura.ui.WeekdayExclusions
import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], qualifiers = "w360dp-h640dp")
class WeekdayExclusionsUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun tappingThursdayFridayAndSaturdayExcludesExactlyThoseDays() {
        AppLanguage.select(RuntimeEnvironment.getApplication(), AppLanguage.ARABIC)
        val excluded = mutableIntStateOf(0)
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            activity.get().setContent {
                TaqwimTheme {
                    Column { WeekdayExclusions(excluded.intValue) { excluded.intValue = it } }
                }
            }
            for (day in listOf("الخميس", "الجمعة", "السبت")) {
                compose.onNodeWithText(day).assertIsNotSelected().performClick()
                compose.onNodeWithText(day).assertIsSelected()
            }
            compose.onNodeWithText("الأحد").assertIsNotSelected()
            compose.runOnIdle {
                assertEquals(setOf(DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY),
                    DayOfWeek.values().filter { ExcludedWeekdays.contains(excluded.intValue, it) }.toSet())
            }
        } finally {
            activity.pause().stop().destroy()
        }
    }
}
