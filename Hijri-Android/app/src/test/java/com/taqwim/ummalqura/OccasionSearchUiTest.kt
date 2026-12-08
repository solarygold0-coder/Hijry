package com.taqwim.ummalqura

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import com.taqwim.ummalqura.ui.OccasionsScreen
import com.taqwim.ummalqura.ui.occasionCardKey
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31])
@LooperMode(LooperMode.Mode.PAUSED)
class OccasionSearchUiTest {
    @get:Rule val compose=createEmptyComposeRule()
    private lateinit var controller: ActivityController<ComponentActivity>
    private val today=LocalDate.of(2026,11,26)
    @Before fun setup() {
        val context=RuntimeEnvironment.getApplication()
        AppLanguage.select(context,AppLanguage.ARABIC)
        Cal.initialize(context.assets.open("ummalqura.bin"))
        controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()
    }
    @After fun cleanup() {controller.pause().stop().destroy()}
    private fun screen(staleTarget: Boolean) {
        val occasion=Cal.upcoming(today,400).first {it.id.startsWith("payment:")}
        controller.get().setContent {
            MaterialTheme {OccasionsScreen(today=today,
                focusKey=if(staleTarget)occasionCardKey(occasion.id,occasion.date) else null)}
        }
        compose.waitForIdle()
    }
    @Test fun openingAndTypingMustNotReplayAnAlreadyHandledOccasionJump() {
        // A parent may retain its last navigation key; opening search is not a new request.
        screen(staleTarget=true)
        compose.onNodeWithText("بحث",useUnmergedTree=true).performClick()
        compose.onNodeWithText("بحث المناسبات والخصائص").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextInput("التقاعد")
        compose.mainClock.advanceTimeBy(1000)
        compose.waitForIdle()
        compose.onNodeWithText("بحث المناسبات والخصائص").assertIsDisplayed()
        compose.onNodeWithContentDescription("إغلاق البحث").assertIsDisplayed()
    }
    @Test fun clearingQueryKeepsSearchOpenAndCloseIsExplicit() {
        screen(staleTarget=false)
        compose.onNodeWithText("بحث",useUnmergedTree=true).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("رمضان")
        compose.onNodeWithContentDescription("مسح البحث").performClick()
        compose.onNodeWithText("بحث المناسبات والخصائص").assertIsDisplayed()
        compose.onNodeWithContentDescription("إغلاق البحث").performClick()
        compose.mainClock.advanceTimeBy(1000)
        compose.onNodeWithText("بحث المناسبات والخصائص").assertDoesNotExist()
    }
}
