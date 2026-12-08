package com.taqwim.ummalqura

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import com.taqwim.ummalqura.appointments.*
import com.taqwim.ummalqura.ui.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.*
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31],qualifiers="w360dp-h800dp")
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SuhoorAndFinancialUiTest {
    @get:Rule val compose=createEmptyComposeRule()
    private lateinit var controller: ActivityController<ComponentActivity>
    @Before fun setup() {
        val c=RuntimeEnvironment.getApplication();Cal.initialize(c.assets.open("ummalqura.bin"));AppLanguage.select(c,AppLanguage.ARABIC)
        controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()
    }
    @After fun close() {controller.pause().stop().destroy()}
    @Test fun tappingFastingCreatesAnAlarmAndReopeningEditsItWithoutDuplicates() {
        val c=RuntimeEnvironment.getApplication()
        controller.get().setContent {TaqwimTheme {Column(Modifier.fillMaxSize().visibleVerticalScroll()) {FastingCard(LocalDate.now())}}}
        repeat(2) {
            compose.onNodeWithText("اضغط البطاقة لضبط منبّه السحور").performScrollTo().performClick()
            compose.onNodeWithText("اختر وقتًا قبل الفجر",substring=true).assertExists()
            val saved=AppointmentStore.all(c).firstOrNull {it.id.startsWith(SuhoorAlarms.PREFIX)}
            if(saved?.sound!="silent") {
                compose.onNodeWithText(AppointmentAlertMode.from(saved?.sound ?: "",saved?.vibrate ?: true).label).performClick()
                compose.onNodeWithText("صامت (بدون صوت أو اهتزاز)",useUnmergedTree=true).performClick()
            }
            compose.onNodeWithText("حفظ").performClick()
            compose.waitForIdle()
            val records=AppointmentStore.all(c).filter {it.id.startsWith(SuhoorAlarms.PREFIX)}
            assertEquals(1,records.size);assertEquals("منبّه السحور",records.single().title)
        }
    }
    @Test fun fastingSettingsLiveInSettingsEntryAndAreAbsentFromTheOccasionCard() {
        controller.get().setContent {TaqwimTheme {Column(Modifier.fillMaxSize().visibleVerticalScroll()) {
            FastingCard(LocalDate.now());FastingSettingsEntry(LocalDate.now())
        }}}
        compose.onNodeWithText("إعدادات",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithText("إعدادات الصيام المستحب").performScrollTo().performClick()
        compose.onNodeWithText("تفعيل الصيام المستحب").assertExists()
        compose.onNodeWithText("اختر وقتًا قبل الفجر",substring=true).assertDoesNotExist()
    }
    @Test fun financialHintLeadsToTaskCreationForThatSpecificEvent() {
        val c=RuntimeEnvironment.getApplication()
        controller.get().setContent {TaqwimTheme {OccasionsScreen(today=LocalDate.now())}}
        compose.onNodeWithText("بحث",useUnmergedTree=true).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("حساب المواطن")
        compose.onNodeWithText("اضغط البطاقة لإضافة مهمة أو عرض مهامها").performClick()
        compose.onNodeWithText("إضافة مهمة لهذه المناسبة").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText("اكتب المهمة")).performTextReplacement("سداد الإيجار")
        compose.onNodeWithText("حفظ").performClick();compose.waitForIdle()
        assertEquals("payment:CITIZEN",SalaryTasks.all(c).single().payroll)
    }
}
