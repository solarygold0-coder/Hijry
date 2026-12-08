package com.taqwim.ummalqura

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import com.taqwim.ummalqura.ui.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.*
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31],qualifiers="w360dp-h640dp")
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SalaryTaskInteraction574Test {
    @get:Rule val compose=createEmptyComposeRule()
    private lateinit var controller: ActivityController<ComponentActivity>
    @Before fun setup() {
        val c=RuntimeEnvironment.getApplication()
        Cal.initialize(c.assets.open("ummalqura.bin")); AppLanguage.select(c,AppLanguage.ARABIC)
        SalaryTasks.prefs(c).edit().clear().commit()
        controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()
    }
    @After fun close() {controller.pause().stop().destroy()}
    @Test fun touchOnCardRevealsAddActionAndSavesToOnlyThatEvent() {
        val c=RuntimeEnvironment.getApplication()
        controller.get().setContent {TaqwimTheme {OccasionsScreen(today=LocalDate.now())}}
        compose.onNodeWithText("بحث",useUnmergedTree=true).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("حساب المواطن")
        compose.onNodeWithText("اضغط البطاقة لإضافة مهمة أو عرض مهامها").performTouchInput {click()}
        compose.waitForIdle()
        compose.onNodeWithText("إضافة مهمة لهذه المناسبة").assertIsDisplayed().performTouchInput {click()}
        compose.onNode(hasSetTextAction() and hasText("اكتب المهمة")).performTextReplacement("مهمة حساب المواطن")
        compose.onNodeWithText("حفظ").performClick();compose.waitForIdle()
        assertEquals("payment:CITIZEN",SalaryTasks.all(c).single().payroll)
        compose.onNodeWithText("مهمة حساب المواطن").assertExists()
    }
    @Test fun focusedFinancialOccasionOpensItsTasksFromCalendarNavigation() {
        val today=LocalDate.of(2026,12,1)
        val event=Cal.upcoming(today).first {it.id=="payment:PENSION"}
        controller.get().setContent {TaqwimTheme {
            OccasionsScreen(today=today,focusKey=occasionCardKey(event.id,event.date))
        }}
        compose.waitForIdle()
        compose.onNodeWithText("إضافة مهمة لهذه المناسبة").assertIsDisplayed().performClick()
        compose.onNodeWithText("مهمة • "+SalaryTasks.title("payment:PENSION")).assertExists()
    }
    @Test fun draftAndExistingEditorSurviveOriginatingCardDisposal() {
        val c=RuntimeEnvironment.getApplication()
        val show=mutableStateOf(true)
        controller.get().setContent {TaqwimTheme {SalaryTaskEditorHost {
            Column(Modifier.fillMaxSize().visibleVerticalScroll()) {if(show.value) SalaryTasksPanel("payment:PENSION")}
        }}}
        compose.onNodeWithText("إضافة مهمة لهذه المناسبة").performClick()
        compose.onNode(hasSetTextAction() and hasText("اكتب المهمة")).performTextReplacement("تسديد التزام")
        compose.runOnIdle {show.value=false}
        compose.onNode(hasSetTextAction() and hasText("تسديد التزام")).assertExists()
        compose.onNodeWithText("حفظ").performClick();compose.waitForIdle()
        val saved=SalaryTasks.all(c).single();assertEquals("payment:PENSION",saved.payroll)
        compose.runOnIdle {show.value=true}
        compose.onNodeWithText("تسديد التزام").assertExists()
        compose.onNodeWithText("تعديل").performClick()
        compose.runOnIdle {show.value=false}
        compose.onNode(hasSetTextAction() and hasText("اكتب المهمة")).performTextReplacement("التزام معدل")
        compose.onNodeWithText("حفظ").performClick();compose.waitForIdle()
        val updated=SalaryTasks.all(c).single()
        assertEquals(saved.id,updated.id);assertEquals("التزام معدل",updated.text)
        assertEquals("payment:PENSION",updated.payroll)
    }
}
