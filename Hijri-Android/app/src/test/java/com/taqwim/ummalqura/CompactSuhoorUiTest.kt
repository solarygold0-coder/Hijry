package com.taqwim.ummalqura

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import com.taqwim.ummalqura.appointments.AppointmentStore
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
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CompactSuhoorUiTest {
    @get:Rule val compose=createEmptyComposeRule()
    private lateinit var controller: ActivityController<ComponentActivity>
    @Before fun setup() {
        val c=RuntimeEnvironment.getApplication();Cal.initialize(c.assets.open("ummalqura.bin"));AppLanguage.select(c,AppLanguage.ARABIC)
        controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()
    }
    @After fun close() {controller.pause().stop().destroy()}
    @Test fun compactSuhoorKeepsSaveCancelAccessibleWithLargeTextInEveryTheme() {
        val scene=mutableStateOf(DesignTheme.ROYAL to false)
        controller.get().setContent {
            val density=LocalDensity.current;val s=scene.value
            CompositionLocalProvider(LocalDensity provides Density(density.density,2f),LocalLayoutDirection provides LayoutDirection.Rtl) {
                TaqwimTheme(s.second,s.first) {key(s) {SuhoorAlarmDialog(FastingSettings()) {}}}
            }
        }
        for(theme in DesignTheme.entries)for(dark in listOf(false,true)) {
            compose.runOnIdle {scene.value=theme to dark}
            compose.onNodeWithText("حفظ").assertIsDisplayed()
            compose.onNodeWithText("إلغاء").assertIsDisplayed()
            compose.onNodeWithText("اسم الموعد").assertDoesNotExist()
        }
        assertTrue(AppointmentStore.all(RuntimeEnvironment.getApplication()).isEmpty())
    }
}
