package com.taqwim.ummalqura

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.taqwim.ummalqura.ui.SalaryTasksDialog
import com.taqwim.ummalqura.ui.TaqwimTheme

class SalaryTasksActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(AppLanguage.localizedContext(newBase))
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val payroll = intent.getStringExtra("payroll") ?: ""
        if (!SalaryTasks.isFinancial(payroll)) { finish(); return }
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val design = DesignTheme.fromId(prefs.getString("design_theme", null))
        setContent {
            val dark = when (prefs.getString("appearance", "theme")) {
                "dark" -> true
                "light" -> false
                "theme" -> design.prefersDark
                else -> isSystemInDarkTheme()
            }
            TaqwimTheme(dark = dark, design = design) {
                CompositionLocalProvider(LocalLayoutDirection provides
                    if (AppLanguage.isEnglish) LayoutDirection.Ltr else LayoutDirection.Rtl) {
                    Surface { SalaryTasksDialog(payroll) { finish() } }
                }
            }
        }
    }
}
