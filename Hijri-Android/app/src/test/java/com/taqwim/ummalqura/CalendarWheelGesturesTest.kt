package com.taqwim.ummalqura

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import com.taqwim.ummalqura.ui.CalendarSpinner
import com.taqwim.ummalqura.ui.TaqwimTheme
import com.taqwim.ummalqura.ui.visibleVerticalScroll
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], qualifiers = "w320dp-h640dp")
class CalendarWheelGesturesTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun tapsAndDragsChangeTheDateInsideAScrollableScreen() {
        val context = RuntimeEnvironment.getApplication()
        AppLanguage.select(context, AppLanguage.ENGLISH)
        context.assets.open("ummalqura.bin").use(Cal::initialize)
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val today = LocalDate.of(2026, 12, 4)
        val date = mutableStateOf(today)
        val theme = mutableStateOf(DesignTheme.ROYAL)
        try {
            activity.get().setContent {
                TaqwimTheme(design = theme.value) {
                    Column(Modifier.visibleVerticalScroll()) {
                        val metallic = theme.value in listOf(DesignTheme.LAVENDER, DesignTheme.ROSE)
                        CalendarSpinner(date.value, CalMode.GREGORIAN, false, Modifier.fillMaxWidth(),
                            compact = true, framed = !metallic, onDateChange = { date.value = it })
                    }
                }
            }
            for (design in listOf(DesignTheme.ROYAL, DesignTheme.EMERALD, DesignTheme.LAVENDER, DesignTheme.ROSE)) {
                compose.runOnIdle {
                    date.value = today
                    theme.value = design
                }
                val label = if (design in listOf(DesignTheme.ROYAL, DesignTheme.EMERALD)) "Day and date" else "Day"
                val wheel = compose.onNodeWithContentDescription(label)
                wheel.performTouchInput { click(Offset(center.x, bottom - 3)) }
                compose.runOnIdle { assertEquals(today.plusDays(1), date.value) }
                wheel.performTouchInput {
                    swipe(Offset(center.x, bottom - 3), Offset(center.x, top + 3))
                }
                compose.runOnIdle { assertTrue(date.value.isAfter(today.plusDays(1))) }
            }
        } finally {
            activity.pause().stop().destroy()
        }
    }
}
