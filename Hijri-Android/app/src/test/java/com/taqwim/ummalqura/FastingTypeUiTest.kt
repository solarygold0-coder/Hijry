package com.taqwim.ummalqura

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.*
import com.taqwim.ummalqura.ui.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31],qualifiers="w360dp-h800dp")
@LooperMode(LooperMode.Mode.PAUSED)
class FastingTypeUiTest {
    @get:Rule val compose=createEmptyComposeRule()
    @Test fun allReasonsStayReadableAcrossThemesWithLargeArabicFont() {
        val c=RuntimeEnvironment.getApplication();Cal.initialize(c.assets.open("ummalqura.bin"));AppLanguage.select(c,AppLanguage.ARABIC)
        val settings=FastingSettings(enabled=true,types=setOf(FastingType.MONDAY,FastingType.WHITE))
        assertTrue(FastingStore.save(c,settings))
        val day=FastingPlan.upcoming(Cal.fromHijri(1448,1,1),settings,365).first {it.types.size==2}
        val theme=mutableStateOf(DesignTheme.ROYAL);val dark=mutableStateOf(false)
        val controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            controller.get().setContent {
                val density=LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density,2f),LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TaqwimTheme(dark.value,theme.value) {
                        Column(Modifier.requiredSize(320.dp,640.dp).visibleVerticalScroll()) {FastingCard(day.date)}
                    }
                }
            }
            for(t in DesignTheme.entries)for(d in listOf(false,true)) {
                compose.runOnIdle {theme.value=t;dark.value=d};compose.waitForIdle()
                compose.onNodeWithText("نوع الصيام").assertIsDisplayed()
                day.typeLabels.forEach {label->
                    val node=compose.onNodeWithText(label,useUnmergedTree=true).performScrollTo().assertIsDisplayed().fetchSemanticsNode()
                    val results=mutableListOf<TextLayoutResult>()
                    node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
                    assertTrue("$t/$d/$label: missing text layout",results.isNotEmpty())
                    assertTrue("$t/$d/$label: type clipped ${results.map {"${it.size}/${it.lineCount}/${it.didOverflowWidth}/${it.didOverflowHeight}"}}",results.none {it.hasVisualOverflow})
                }
            }
        } finally {controller.pause().stop().destroy()}
    }
}
