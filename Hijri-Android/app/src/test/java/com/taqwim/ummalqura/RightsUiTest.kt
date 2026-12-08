package com.taqwim.ummalqura
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import com.taqwim.ummalqura.ui.*
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31],qualifiers="w360dp-h640dp")
@LooperMode(LooperMode.Mode.PAUSED)
class RightsUiTest {
    @get:Rule val compose=createEmptyComposeRule()
    private lateinit var controller: ActivityController<ComponentActivity>
    @Before fun setup() {controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()}
    @After fun close() {controller.pause().stop().destroy()}
    @Test fun creditsRemainReadableAndClosableInBothLanguagesWithLargeText() {
        val language=mutableStateOf(AppLanguage.ARABIC)
        controller.get().setContent {
            val selected=language.value;val d=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density,2f),LocalLayoutDirection provides if(selected==AppLanguage.ARABIC)LayoutDirection.Rtl else LayoutDirection.Ltr) {
                TaqwimTheme {key(selected) {RightsDialog {}}}
            }
        }
        for(l in AppLanguage.entries) {
            compose.runOnIdle {AppLanguage.select(RuntimeEnvironment.getApplication(),l);language.value=l}
            compose.onNodeWithText(if(l==AppLanguage.ARABIC)"إغلاق" else "Close").assertIsDisplayed()
            compose.onNodeWithText(RightsInformation.development,substring=true).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Kotlin / Apache 2.0").performScrollTo().assertIsDisplayed()
        }
    }
}
