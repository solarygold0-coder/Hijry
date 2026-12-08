package com.taqwim.ummalqura

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import com.taqwim.ummalqura.ui.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31])
@LooperMode(LooperMode.Mode.PAUSED)
class StudyUpdatesUiTest {
    @get:Rule val compose=createEmptyComposeRule()
    @Test fun selectingAuthorityEnablesOnlyThatAuthorityAndSwitchDisables() {
        val c=RuntimeEnvironment.getApplication()
        AppLanguage.select(c,AppLanguage.ARABIC)
        StudyStore.prefs(c).edit().clear().commit()
        val controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            controller.get().setContent {MaterialTheme {Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {StudyUpdatesSettingsCard()}}}
            compose.onNodeWithText("اختر إدارة التعليم لتفعيل المتابعة").performScrollTo().performClick()
            compose.onNode(hasSetTextAction()).performTextInput("الرياض")
            compose.onNodeWithText("تعليم الرياض").performClick()
            compose.waitForIdle()
            assertEquals(EducationAuthority.RIYADH,StudyStore.settings(c).authority)
            assertTrue(StudyStore.settings(c).enabled)
            compose.onAllNodes(isToggleable())[0].performScrollTo().performClick()
            compose.waitForIdle()
            assertFalse(StudyStore.settings(c).enabled)
        } finally {controller.pause().stop().destroy()}
    }
    @Test fun searchingPartialNameKeepsStudyResultAndSearchVisible() {
        val c=RuntimeEnvironment.getApplication();AppLanguage.select(c,AppLanguage.ARABIC)
        Cal.initialize(c.assets.open("ummalqura.bin"))
        StudyStore.prefs(c).edit().clear().commit()
        val now=System.currentTimeMillis()
        StudyStore.saveSettings(c,EducationAuthority.RIYADH,true)
        val n=StudyAnnouncement("a".repeat(64),"تعليق الدراسة اليوم",now,listOf(java.time.LocalDate.now(StudyAnnouncementParser.zone)),StudyDecision.SUSPENDED)
        StudyStore.accept(c,StudyStore.settings(c).token,StudyParseResult(listOf(n),0,1),now)
        val controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            controller.get().setContent {MaterialTheme {OccasionsScreen(today=java.time.LocalDate.now())}}
            compose.onNodeWithText("بحث",useUnmergedTree=true).performClick()
            compose.onNode(hasSetTextAction()).performTextInput("تعليق الدرا")
            compose.waitForIdle()
            compose.onNodeWithText("بحث المناسبات والخصائص").assertIsDisplayed()
            compose.onNodeWithText("تعليق الحضور").assertIsDisplayed()
        } finally {controller.pause().stop().destroy()}
    }
}
