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
class UiAudit572Test {
    @get:Rule val compose=createEmptyComposeRule()
    private lateinit var controller: ActivityController<ComponentActivity>
    @Before fun setup() {
        val c=RuntimeEnvironment.getApplication()
        AppLanguage.select(c,AppLanguage.ARABIC)
        Cal.initialize(c.assets.open("ummalqura.bin"))
        OccasionPreferences.prefs(c).edit().clear().commit()
        controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()
    }
    @After fun cleanup() {controller.pause().stop().destroy()}

    @Test fun hiddenAnnualEventCanHaveTwoSearchResultsWithoutDuplicateLazyKeys() {
        val today=LocalDate.of(2026,9,1)
        val id="اليوم الوطني السعودي"
        val occurrences=Cal.upcoming(today,400).filter {it.id==id}
        assertEquals(listOf(LocalDate.of(2026,9,23),LocalDate.of(2027,9,23)),occurrences.map {it.date})
        val c=RuntimeEnvironment.getApplication()
        assertTrue(OccasionPreferences.saveEvent(c,id,false,false))
        controller.get().setContent {TaqwimTheme {OccasionsScreen(today=today)}}
        compose.onNodeWithText("بحث",useUnmergedTree=true).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("اليوم الوطني")
        compose.waitForIdle()
        // Both occurrences need separate row identities; the old hidden-$id key crashed.
        for(event in occurrences) {
            compose.onNode(hasScrollToIndexAction()).performScrollToKey("hidden-${occasionCardKey(event.id,event.date)}")
            compose.waitForIdle()
            compose.onNode(hasSetTextAction()).assertTextContains("اليوم الوطني")
        }
        assertTrue(id in OccasionPreferences.hidden(c))
    }
}
