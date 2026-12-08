package com.taqwim.ummalqura
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
class GlobalSearchUiTest {
    @get:Rule val compose=createEmptyComposeRule()
    private lateinit var controller: ActivityController<ComponentActivity>
    @Before fun setup() {
        val c=RuntimeEnvironment.getApplication();AppLanguage.select(c,AppLanguage.ARABIC)
        Cal.initialize(c.assets.open("ummalqura.bin"))
        OccasionPreferences.prefs(c).edit().clear().putStringSet("hidden_events",setOf(FASTING_KEY)).putStringSet("muted_events",setOf(FASTING_KEY)).putBoolean("fasting_notifications",false).commit()
        controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()
    }
    @After fun close() {controller.pause().stop().destroy()}
    @Test fun hiddenEventShowsWarningAndDoesNotUnhideItself() {
        controller.get().setContent {TaqwimTheme {OccasionsScreen(today=LocalDate.of(2026,12,1))}}
        compose.onNodeWithText("بحث",useUnmergedTree=true).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("صيام")
        compose.onNodeWithText("مخفية من الإعدادات · اضغط للمراجعة").performScrollTo().performClick()
        compose.onNodeWithText("هذه المناسبة مخفية من الإعدادات. يمكنك إظهارها دون تفعيل إشعاراتها تلقائيًا.").assertExists()
        assertTrue(FASTING_KEY in OccasionPreferences.hidden(RuntimeEnvironment.getApplication()))
        compose.onNodeWithText("إظهار المناسبة").performClick()
        assertFalse(FASTING_KEY in OccasionPreferences.hidden(RuntimeEnvironment.getApplication()))
        assertTrue(FASTING_KEY in OccasionPreferences.muted(RuntimeEnvironment.getApplication()))
    }
    @Test fun featureSearchSendsTheCorrectDestination() {
        var selected=""
        controller.get().setContent {TaqwimTheme {OccasionsScreen(today=LocalDate.of(2026,12,1),onSearchFeature={id,page->selected="$id:$page"})}}
        compose.onNodeWithText("بحث",useUnmergedTree=true).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("widget")
        compose.onNodeWithText("الويدجت ومحتوياته وشاشة القفل").performScrollTo().performClick()
        assertEquals("widget:3",selected)
    }
    @Test fun settingsSearchFocusBringsTheWidgetSectionIntoView() {
        controller.get().setContent {TaqwimTheme {SettingsScreen(appearance="theme",numberSize=22f,today=LocalDate.of(2026,12,1),onLanguageChange={true},onAppearanceChange={},onNumberSizeChange={},focusSection="widget")}}
        compose.waitForIdle()
        compose.onNodeWithText("تخصيص محتوى الويدجت").assertIsDisplayed()
    }
}
