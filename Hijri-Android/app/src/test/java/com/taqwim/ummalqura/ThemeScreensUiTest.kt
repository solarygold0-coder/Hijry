package com.taqwim.ummalqura

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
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
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31],qualifiers="w360dp-h800dp")
@LooperMode(LooperMode.Mode.PAUSED)
class ThemeScreensUiTest {
    @get:Rule val compose=createEmptyComposeRule()
    private lateinit var controller: ActivityController<ComponentActivity>
    private data class Scene(val theme: DesignTheme=DesignTheme.ROYAL,val dark: Boolean=false,val page: Int=0)
    private val scene=mutableStateOf(Scene())
    private val titles=listOf("التقويم","المناسبات","مواعيدي","الإعدادات")
    @Before fun setup() {
        val c=RuntimeEnvironment.getApplication();AppLanguage.select(c,AppLanguage.ARABIC)
        Cal.initialize(c.assets.open("ummalqura.bin"));StudyStore.prefs(c).edit().clear().commit()
        controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()
    }
    @After fun cleanup() {controller.pause().stop().destroy()}
    @Test fun fourMainScreensAndNavigationFitLargeArabicTextAcrossEveryThemeAndAppearance() {
        controller.get().setContent {
            val s=scene.value;val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,2f),LocalLayoutDirection provides LayoutDirection.Rtl) {
                TaqwimTheme(dark=s.dark,design=s.theme) {
                    Box(Modifier.requiredSize(320.dp,640.dp)) {
                        Scaffold(bottomBar={DesignNavigation(titles,listOf(R.drawable.ic_calendar,R.drawable.ic_star,R.drawable.ic_appointment_clock,R.drawable.ic_settings),s.page,false,{})}) {padding->
                            key(s.page) {
                                val m=Modifier.fillMaxSize().padding(padding)
                                when(s.page) {
                                    0->CalendarScreen(m,LocalDate.now(),false,0,active=false,onOpenOccasions={},onOpenAppointments={})
                                    1->OccasionsScreen(m,LocalDate.now())
                                    2->AppointmentsScreen(m)
                                    else->SettingsScreen(m,"theme",26f,LocalDate.now(),{true},{},{},design=s.theme,dark=s.dark,onDesignChange={true})
                                }
                            }
                        }
                    }
                }
            }
        }
        for(theme in DesignTheme.entries)for(dark in listOf(false,true))for(page in 0..3) {
            compose.runOnIdle {scene.value=Scene(theme,dark,page)};compose.waitForIdle()
            val nav=compose.onNodeWithTag("design-navigation").fetchSemanticsNode().boundsInRoot
            for(title in titles) {
                val matches=compose.onAllNodes(hasText(title) and hasAnyAncestor(hasTestTag("design-navigation")),useUnmergedTree=true).fetchSemanticsNodes()
                // Minimal design intentionally shows only the selected label.
                if(theme==DesignTheme.MINIMAL && title!=titles[page])continue
                assertEquals("${theme.id}/$dark/$page/$title",1,matches.size)
                val n=matches.single();val out=mutableListOf<TextLayoutResult>()
                n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(out)
                assertTrue("Navigation text outside its bar ${theme.id}/$title",n.boundsInRoot.top>=nav.top-1 && n.boundsInRoot.bottom<=nav.bottom+1)
                out.forEach {assertTrue("Navigation clipped: ${theme.id}/$title",n.boundsInRoot.height+2>=it.size.height)}
            }
        }
    }
    @Test fun educationListSignalsMoreAndCanReachSouthernAuthoritiesInAllThemes() {
        val q=mutableStateOf("");var selected: EducationAuthority?=null
        controller.get().setContent {
            val s=scene.value;val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,2f),LocalLayoutDirection provides LayoutDirection.Rtl) {
                TaqwimTheme(s.dark,s.theme) {key(s.theme,s.dark) {EducationAuthorityDialog(null,q.value,{q.value=it},{selected=it},{})}}
            }
        }
        for(theme in DesignTheme.entries)for(dark in listOf(false,true)) {
            compose.runOnIdle {scene.value=Scene(theme,dark);q.value=""};compose.waitForIdle()
            compose.onNodeWithText("المزيد بالأسفل ↓").assertIsDisplayed().assertIsEnabled().performClick()
            compose.onNodeWithTag("education-list").performScrollToNode(hasText("تعليم جازان"))
            compose.onNodeWithText("تعليم جازان").assertIsDisplayed()
            compose.onNodeWithText("↑ أعلى").assertIsEnabled()
            val bounds=compose.onNodeWithTag("education-list").fetchSemanticsNode().boundsInRoot
            assertTrue("List collapsed in ${theme.id}",bounds.height>48*RuntimeEnvironment.getApplication().resources.displayMetrics.density)
            compose.onNode(hasSetTextAction()).performTextReplacement("جازان")
            compose.onNodeWithText("المزيد بالأسفل ↓").assertIsNotEnabled()
            compose.onNodeWithText("تعليم جازان").performClick()
            assertEquals(EducationAuthority.JAZAN,selected)
        }
    }
    @Test fun themedDayPickerKeepsTheChosenCalendarDayAtSliderRoundingBoundaries() {
        val day=mutableIntStateOf(31)
        controller.get().setContent {TaqwimTheme(dark=true,design=DesignTheme.LAVENDER) {DayOfMonthControl(day.intValue) {day.intValue=it}}}
        compose.onNodeWithContentDescription("اليوم التالي").assertIsNotEnabled()
        compose.onNodeWithContentDescription("يوم الشهر").performSemanticsAction(SemanticsActions.SetProgress) {it(23.999998f)}
        compose.waitForIdle();assertEquals(24,day.intValue)
        compose.onNodeWithContentDescription("اليوم التالي").performClick();assertEquals(25,day.intValue)
        compose.onNodeWithContentDescription("اليوم السابق").performClick();assertEquals(24,day.intValue)
    }

    @Test fun privacyExplanationOpensOfflineScrollsAndClosesWithoutChangingPreferences() {
        val c=RuntimeEnvironment.getApplication()
        val p=c.getSharedPreferences("settings",android.content.Context.MODE_PRIVATE)
        p.edit().putString("privacy_test_sentinel","preserved").commit()
        controller.get().setContent {TaqwimTheme(dark=true,design=DesignTheme.EMERALD) {RightsEntry()}}
        compose.onNodeWithText("الحقوق والخصوصية").performClick()
        compose.onAllNodesWithText("الحقوق والخصوصية").assertCountEquals(2)
        compose.onNodeWithText("الأذونات والتنبيهات").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("إغلاق").assertIsDisplayed().performClick()
        compose.onAllNodesWithText("الحقوق والخصوصية").assertCountEquals(1)
        assertEquals("preserved",p.getString("privacy_test_sentinel",null))
    }

    @Test fun fastingCanBeHiddenAndMutedSeparatelyAndInactiveEventsCanBeMoved() {
        val c=RuntimeEnvironment.getApplication();OccasionPreferences.prefs(c).edit().clear().commit()
        FastingStore.prefs(c).edit().clear().commit()
        controller.get().setContent {TaqwimTheme {Column(Modifier.fillMaxSize().visibleVerticalScroll()) {OccasionVisibilitySettings(LocalDate.now())}}}
        compose.onNodeWithText("تخصيص ظهور المناسبات وإشعاراتها").performScrollTo().performClick()
        val fasting=hasAnyAncestor(hasTestTag("event-controls:fasting"))
        compose.onAllNodes(isToggleable() and fasting)[0].performClick()
        assertTrue(FASTING_KEY in OccasionPreferences.hidden(c));assertTrue(FastingStore.load(c).notifications)
        compose.onAllNodes(isToggleable() and fasting)[1].performClick()
        assertTrue(FASTING_KEY in OccasionPreferences.hidden(c));assertFalse(FastingStore.load(c).notifications)
        compose.onNodeWithText("تم").performClick()
        compose.onNodeWithText("ترتيب المناسبات").performScrollTo().performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("event-order:"+BillKind.TELECOM.id))
        compose.onNodeWithContentDescription("نقل ${BillKind.TELECOM.title} للأعلى").performClick()
        compose.onNodeWithText("حفظ الترتيب").performClick()
        val order=OccasionPreferences.order(c)
        assertTrue(BillKind.TELECOM.id in order);assertTrue(FASTING_KEY in order);assertTrue(STUDY_KEY in order)
        assertTrue(FASTING_KEY in OccasionPreferences.hidden(c));assertFalse(FastingStore.load(c).notifications)
    }
    @Test fun hiddenFastingCardDisappearsAndReturnsWithoutReopeningEvents() {
        val c=RuntimeEnvironment.getApplication();OccasionPreferences.prefs(c).edit().clear().commit()
        controller.get().setContent {TaqwimTheme {OccasionsScreen(today=LocalDate.now())}}
        compose.onNodeWithText("الصيام المستحب").assertIsDisplayed()
        compose.runOnIdle {OccasionPreferences.saveEvent(c,FASTING_KEY,false,true)}
        compose.onNodeWithText("الصيام المستحب").assertDoesNotExist()
        compose.runOnIdle {OccasionPreferences.saveEvent(c,FASTING_KEY,true,true)}
        compose.onNodeWithText("الصيام المستحب").assertIsDisplayed()
    }

}
