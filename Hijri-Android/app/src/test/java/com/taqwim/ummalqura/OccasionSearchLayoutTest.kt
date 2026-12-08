package com.taqwim.ummalqura

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.ui.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31],qualifiers="w360dp-h640dp")
@LooperMode(LooperMode.Mode.PAUSED)
class OccasionSearchLayoutTest {
    @get:Rule val compose=createEmptyComposeRule()
    private lateinit var controller: ActivityController<ComponentActivity>
    private val viewport=mutableStateOf(280)
    @Before fun setup() {
        val c=RuntimeEnvironment.getApplication()
        AppLanguage.select(c,AppLanguage.ARABIC)
        Cal.initialize(c.assets.open("ummalqura.bin"))
        controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()
    }
    @After fun cleanup() {controller.pause().stop().destroy()}
    private fun screen() {
        controller.get().setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,2f),
                LocalLayoutDirection provides LayoutDirection.Rtl) {
                TaqwimTheme(dark=true,design=DesignTheme.LAVENDER) {
                    Box(Modifier.requiredSize(320.dp,viewport.value.dp)) {
                        Scaffold(bottomBar={DesignNavigation(
                            listOf("التقويم","المناسبات","مواعيدي","الإعدادات"),
                            listOf(R.drawable.ic_calendar,R.drawable.ic_star,R.drawable.ic_appointment_clock,R.drawable.ic_settings),
                            selected=1,atTop=false,onSelect={})}) {padding->
                            OccasionsScreen(modifier=Modifier.fillMaxSize().padding(padding),today=LocalDate.of(2026,11,29))
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("بحث",useUnmergedTree=true).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("رمضان")
        compose.waitForIdle()
    }
    private fun assertUsableLayout() {
        val field=compose.onNode(hasSetTextAction()).fetchSemanticsNode().boundsInRoot
        val list=compose.onNode(hasScrollToIndexAction()).fetchSemanticsNode().boundsInRoot
        val density=RuntimeEnvironment.getApplication().resources.displayMetrics.density
        assertTrue("Search field is vertically clipped: $field",field.height>=48*density)
        val nav=compose.onNode(hasTestTag("design-navigation"),useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
        assertTrue("Results list collapsed below header: list=$list field=$field navigation=$nav viewport=${viewport.value}dp density=$density",list.height>=48*density)
        assertTrue("Results overlap search: field=$field list=$list",list.top>=field.bottom-1)
        compose.onNode(hasSetTextAction()).assertTextContains("رمضان")
    }
    @Test fun smallScreenAndLargeArabicFontKeepFieldAndResultsVisible() {
        screen();assertUsableLayout()
    }
    @Test fun resizingForKeyboardAndRestoringHeightKeepsSearchAndResults() {
        viewport.value=500
        screen();assertUsableLayout()
        compose.runOnIdle {viewport.value=280}
        compose.waitForIdle();assertUsableLayout()
        compose.runOnIdle {viewport.value=500}
        compose.waitForIdle();assertUsableLayout()
    }
}
