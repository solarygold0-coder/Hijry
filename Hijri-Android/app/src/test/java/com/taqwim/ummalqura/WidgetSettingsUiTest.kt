package com.taqwim.ummalqura

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.unit.*
import com.taqwim.ummalqura.ui.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31],qualifiers="w360dp-h640dp")
@LooperMode(LooperMode.Mode.PAUSED)
class WidgetSettingsUiTest {
    @get:Rule val compose=createEmptyComposeRule()
    private lateinit var controller: ActivityController<ComponentActivity>
    @Before fun setup() {
        val c=RuntimeEnvironment.getApplication();AppLanguage.select(c,AppLanguage.ARABIC)
        c.getSharedPreferences("widget_content",0).edit().clear().commit()
        controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()
    }
    @After fun close() {controller.pause().stop().destroy()}
    @Test fun noBlankWidgetAndCancelPreservesSavedChoices() {
        var closed=false
        controller.get().setContent {TaqwimTheme {WidgetSettingsDialog {closed=true}}}
        for(label in listOf("اسم اليوم","التاريخ الهجري","التاريخ الميلادي"))compose.onNodeWithText(label).performScrollTo().performClick()
        compose.onNodeWithText("حفظ").assertIsNotEnabled()
        compose.onNodeWithText("إلغاء").performClick()
        assertTrue(closed)
        assertEquals(WidgetOptions(),WidgetPreferences.read(RuntimeEnvironment.getApplication()))
    }
    @Test fun savePersistsTheSelectedContentBeforeClosing() {
        var closed=false
        controller.get().setContent {TaqwimTheme {WidgetSettingsDialog {closed=true}}}
        compose.onNodeWithText("الطقس ودرجة الحرارة").performScrollTo().performClick()
        compose.onNodeWithText("حفظ").performClick()
        compose.waitUntil(5_000) {closed}
        assertTrue(WidgetField.WEATHER in WidgetPreferences.read(RuntimeEnvironment.getApplication()).fields)
    }
    @Test fun saveAndCancelStayVisibleWithLargeTextAcrossThemes() {
        val theme=mutableStateOf(DesignTheme.ROYAL)
        controller.get().setContent {
            val d=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density,2f)) {
                TaqwimTheme(true,theme.value) {key(theme.value) {WidgetSettingsDialog {}}}
            }
        }
        for(value in DesignTheme.entries) {
            compose.runOnIdle {theme.value=value}
            compose.onNodeWithText("حفظ").assertIsDisplayed()
            compose.onNodeWithText("إلغاء").assertIsDisplayed()
        }
    }
}
