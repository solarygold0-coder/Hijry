package app.hijry.plus.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import app.hijry.plus.Settings
import app.hijry.plus.core.UmmAlQura
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/** What every screen needs: the calendar, the user's settings and today's date. */
class AppEnv(val calendar: UmmAlQura, val settings: Settings, val today: LocalDate) {
    val arabicDigits: Boolean get() = settings.arabicDigits
}

val LocalEnv = staticCompositionLocalOf<AppEnv> { error("AppEnv not provided") }

enum class Tab(val title: String, val icon: ImageVector) {
    TODAY("اليوم", Icons.Filled.Home),
    CALENDAR("التقويم", Icons.Filled.DateRange),
    CONVERT("التحويل", Icons.Filled.Refresh),
    OCCASIONS("المناسبات", Icons.Filled.Star),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(calendar: UmmAlQura, settings: Settings, today: MutableState<LocalDate>) {
    // Move to the new day at midnight while the app stays open.
    LaunchedEffect(today.value) {
        val now = LocalDateTime.now()
        delay(Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay()).toMillis() + 1_000)
        today.value = LocalDate.now()
    }
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalEnv provides AppEnv(calendar, settings, today.value),
    ) {
        HijriPlusTheme(settings) {
            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = { Text(if (tab == Tab.TODAY) "هجري+" else tab.title) },
                        actions = {
                            IconButton(onClick = { showSettings = true }, modifier = Modifier.testTag("settings")) {
                                Icon(Icons.Filled.Settings, contentDescription = "الإعدادات")
                            }
                        },
                    )
                },
                bottomBar = {
                    NavigationBar {
                        Tab.entries.forEach { t ->
                            NavigationBarItem(
                                selected = tab == t,
                                onClick = { tab = t },
                                icon = { Icon(t.icon, contentDescription = null) },
                                label = { Text(t.title) },
                                modifier = Modifier.testTag("tab-${t.name}"),
                            )
                        }
                    }
                },
            ) { padding ->
                val modifier = Modifier.padding(padding)
                when (tab) {
                    Tab.TODAY -> TodayScreen(modifier, onShowOccasions = { tab = Tab.OCCASIONS })
                    Tab.CALENDAR -> CalendarScreen(modifier)
                    Tab.CONVERT -> ConvertScreen(modifier)
                    Tab.OCCASIONS -> OccasionsScreen(modifier)
                }
            }
            if (showSettings) SettingsDialog(settings, onDismiss = { showSettings = false })
        }
    }
}
