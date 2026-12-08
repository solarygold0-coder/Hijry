package com.taqwim.ummalqura

import com.taqwim.ummalqura.ui.visibleVerticalScroll
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.ui.FastingCard
import com.taqwim.ummalqura.ui.TaqwimTheme
import java.time.LocalDate

class FastingActivity: ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(AppLanguage.localizedContext(newBase))
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Cal.initialize(assets.open("ummalqura.bin"))
        val prefs=getSharedPreferences("settings",MODE_PRIVATE)
        val design=DesignTheme.fromId(prefs.getString("design_theme",null))
        setContent {
            val dark=when(prefs.getString("appearance","theme")) {
                "dark"->true
                "light"->false
                "theme"->design.prefersDark
                else->isSystemInDarkTheme()
            }
            TaqwimTheme(dark=dark,design=design) {
                CompositionLocalProvider(LocalLayoutDirection provides
                    if(AppLanguage.isEnglish)LayoutDirection.Ltr else LayoutDirection.Rtl) {
                    Surface {
                        Column(Modifier.fillMaxSize().safeDrawingPadding().visibleVerticalScroll().padding(12.dp)) {
                            FastingCard(LocalDate.now())
                            TextButton(onClick={finish()}) {Text(tr("إغلاق","Close"))}
                        }
                    }
                }
            }
        }
    }
}
