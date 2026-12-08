package com.taqwim.ummalqura

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.edit
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.taqwim.ummalqura.ui.alarmPermissionStatus
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.taqwim.ummalqura.ui.CalendarScreen
import com.taqwim.ummalqura.ui.WelcomeGuide
import com.taqwim.ummalqura.ui.LocalArabicDigits
import com.taqwim.ummalqura.appointments.AppointmentScheduler
import com.taqwim.ummalqura.ui.AppointmentsScreen
import com.taqwim.ummalqura.ui.OccasionsScreen
import com.taqwim.ummalqura.ui.TaqwimTheme
import com.taqwim.ummalqura.ui.SettingsScreen
import com.taqwim.ummalqura.ui.DesignBackdrop
import com.taqwim.ummalqura.ui.DesignNavigation
import com.taqwim.ummalqura.ui.DefaultNumberSize
import com.taqwim.ummalqura.ui.LocalNumberSize
import com.taqwim.ummalqura.ui.LaunchIntro
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.localizedContext(newBase))
    }

    private fun selectLanguage(language: AppLanguage): Boolean {
        if (AppLanguage.current == language) return true
        if (!AppLanguage.select(this, language)) return false
        LauncherShortcuts.refreshAsync(this)
        recreate()
        return true
    }

    private var lastBackAt = 0L
    private var exitToast: android.widget.Toast? = null
    private fun confirmExit() {
        val now=android.os.SystemClock.elapsedRealtime()
        if(lastBackAt!=0L && now-lastBackAt<=2500L) { exitToast?.cancel(); finish() }
        else {
            lastBackAt=now
            exitToast?.cancel()
            exitToast=android.widget.Toast.makeText(this,tr("اضغط رجوع مرة أخرى للخروج", "Press Back again to exit"),android.widget.Toast.LENGTH_SHORT).also { it.show() }
        }
    }
    private fun showSystemBars() {
        WindowCompat.getInsetsController(window,window.decorView).apply {
            systemBarsBehavior=androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus) showSystemBars() else lastBackAt=0L
    }
    private var showLaunchIntro by mutableStateOf(false)
    private var pendingDestination by mutableStateOf<LaunchDestination?>(null)
    private val today = mutableStateOf(LocalDate.now())
    private val dateHandler = Handler(Looper.getMainLooper())
    private val dateRefresh = object : Runnable {
        override fun run() {
            today.value = LocalDate.now()
            val now=java.time.ZonedDateTime.now()
            val untilMidnight=java.time.Duration.between(now,now.toLocalDate().plusDays(1).atStartOfDay(now.zone)).toMillis()
            dateHandler.postDelayed(this,minOf(30_000L,untilMidnight.coerceAtLeast(1L)))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LegacyDateNotification.remove(this)
        BackgroundMaintenance.schedule(this)
        SalaryTaskReminders.refresh(this)
        FastingReminders.refresh(this)
        pendingDestination = if(savedInstanceState==null)LaunchDestination.fromIntent(intent)
            else LaunchDestination.entries.firstOrNull {it.name==savedInstanceState.getString("pending_destination")}
        showLaunchIntro = savedInstanceState == null && intent.action == Intent.ACTION_MAIN && pendingDestination==null
        CrashReporter.install(this)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        val launchUi = {
            Cal.initialize(assets.open("ummalqura.bin"))
            setContent {
                TaqwimApp(today = today.value, prefs = prefs, pendingDestination = pendingDestination,
                    onDestinationOpened = { destination -> if(pendingDestination==destination)pendingDestination=null },
                    onExitRequest = ::confirmExit, onLanguageChange = ::selectLanguage,
                    showLaunchIntro = showLaunchIntro, onLaunchIntroFinished = { showLaunchIntro = false })
            }
        }
        val report = CrashReporter.read(this)
        if (report == null) launchUi() else {
            android.app.AlertDialog.Builder(this)
                .setTitle(tr("حدث توقف في التشغيل السابق", "The app closed unexpectedly last time"))
                .setCancelable(false)
                .setPositiveButton(tr("نسخ التقرير", "Copy report")) { _, _ ->
                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText(tr("تقرير توقف هجري", "Hijri crash report"), report))
                    CrashReporter.clear(this)
                    launchUi()
                }
                .setNegativeButton(tr("إغلاق", "Close")) { _, _ -> CrashReporter.clear(this); launchUi() }
                .show()
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        LaunchDestination.fromIntent(intent)?.let { destination ->
            pendingDestination = destination
            showLaunchIntro = false
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("pending_destination",pendingDestination?.name)
    }
    override fun onResume() {
        super.onResume()
        showSystemBars()
        dateHandler.removeCallbacks(dateRefresh)
        dateRefresh.run()
        LauncherShortcuts.refreshAsync(this)
        HijriWidgetProvider.requestRefresh(this)
        AppointmentScheduler.refreshAsync(this)
        OccasionNotifications.refreshAsync(this)
        StudyUpdates.schedule(this)
        com.taqwim.ummalqura.weather.WeatherUpdates.schedule(this)

    }
    override fun onDestroy() {
        dateHandler.removeCallbacks(dateRefresh)
        exitToast?.cancel()
        super.onDestroy()
    }
    override fun onPause() {
        HijriWidgetProvider.requestRefresh(this)
        lastBackAt=0L
        exitToast?.cancel()
        dateHandler.removeCallbacks(dateRefresh)
        super.onPause()
    }
}

internal enum class LaunchDestination(val page: Int) {
    TODAY(0), OCCASIONS(1), STUDY_UPDATES(1), APPOINTMENTS(2), ADD_APPOINTMENT(2), SETTINGS(3);

    companion object {
        fun fromIntent(intent: Intent): LaunchDestination? = when(intent.action) {
            LauncherShortcuts.TODAY -> TODAY
            LauncherShortcuts.ADD_APPOINTMENT -> ADD_APPOINTMENT
            LauncherShortcuts.OCCASIONS -> OCCASIONS
            LauncherShortcuts.SETTINGS -> SETTINGS
            else -> runCatching {
                when {
                    intent.getBooleanExtra("open_study_updates",false) -> STUDY_UPDATES
                    intent.getBooleanExtra("open_settings",false) -> SETTINGS
                    intent.getBooleanExtra("open_appointments",false) -> APPOINTMENTS
                    intent.getBooleanExtra("open_occasions",false) -> OCCASIONS
                    else -> null
                }
            }.getOrNull()
        }
    }
}

private data class Tab(val title: String, val icon: Int)

@Composable
private fun TaqwimApp(today: LocalDate, prefs: SharedPreferences, pendingDestination: LaunchDestination?,
    onDestinationOpened: (LaunchDestination) -> Unit, onExitRequest: ()->Unit = {},
    onLanguageChange: (AppLanguage) -> Boolean,
    showLaunchIntro: Boolean = false, onLaunchIntroFinished: ()->Unit = {}) {
    BackHandler { onExitRequest() }
    val tabs = listOf(
        Tab(tr("التقويم", "Calendar"), R.drawable.ic_calendar),
        Tab(tr("المناسبات", "Events"), R.drawable.ic_star),
        Tab(tr("مواعيدي", "Appointments"), R.drawable.ic_appointment_clock),
        Tab(tr("الإعدادات", "Settings"), R.drawable.ic_settings),
    )
    val pager = rememberPagerState(pageCount = { tabs.size })
    val navigationScope = rememberCoroutineScope()
    val tab = pager.currentPage
    fun selectPage(index: Int) { navigationScope.launch { pager.animateScrollToPage(index) } }
    var settingsFocus by androidx.compose.runtime.saveable.rememberSaveable {mutableStateOf<String?>(null)}
    var searchAdd by androidx.compose.runtime.saveable.rememberSaveable {mutableStateOf(false)}
    var pendingAppointment by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var pendingOccasion by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var todayReset by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    var guideSeen by remember { mutableStateOf(prefs.getBoolean("welcome_guide_540", false)) }
    var setupCompleted by remember { mutableStateOf(prefs.getBoolean("permissions_setup_48",false)) }
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var alarmPermissionsReady by remember(context) {mutableStateOf(alarmPermissionStatus(context).alarmReady)}
    DisposableEffect(lifecycle,context) {
        val observer=LifecycleEventObserver {_,event->
            if(event==Lifecycle.Event.ON_RESUME)alarmPermissionsReady=alarmPermissionStatus(context).alarmReady
        }
        lifecycle.addObserver(observer)
        onDispose {lifecycle.removeObserver(observer)}
    }
    val arabicDigits = !AppLanguage.isEnglish && prefs.getBoolean("arabic_digits", false)

    var design by remember {
        val migrated = prefs.getBoolean("reference_layout_initialized", false)
        if (!migrated) {
            prefs.edit().putBoolean("reference_layout_initialized", true)
                .putString("design_theme", DesignTheme.LAVENDER.id)
                .putString("navigation_position", "bottom").apply()
        }
        mutableStateOf(DesignTheme.fromId(prefs.getString("design_theme", null)))
    }
    var navigationPosition by remember {mutableStateOf(prefs.getString("navigation_position","theme") ?: "theme")}
    val navigationTop = navigationPosition=="top" || (navigationPosition=="theme" && design==DesignTheme.ROYAL)
    var appearance by remember { mutableStateOf(prefs.getString("appearance", "theme") ?: "theme") }
    var numberSize by remember { mutableStateOf(prefs.getFloat("number_size", DefaultNumberSize).coerceIn(18f, 26f)) }
    val dark = when (appearance) { "dark" -> true; "light" -> false; "theme" -> design.prefersDark; else -> isSystemInDarkTheme() }

    val view = LocalView.current
    SideEffect {
        val window = (view.context as android.app.Activity).window
        WindowCompat.getInsetsController(window, view).apply {
            show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    TaqwimTheme(dark = dark, design = design) {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (AppLanguage.isEnglish) LayoutDirection.Ltr else LayoutDirection.Rtl,
            LocalArabicDigits provides arabicDigits,
            LocalNumberSize provides numberSize,
        ) {
            if(showLaunchIntro) {
                LaunchIntro(onLaunchIntroFinished)
                return@CompositionLocalProvider
            }
            if(!setupCompleted || !alarmPermissionsReady) {
                com.taqwim.ummalqura.ui.PermissionsSetup(requireLocation=!setupCompleted) {
                    val weatherReady=prefs.getBoolean("weather_bootstrapped_48",false) ||
                        com.taqwim.ummalqura.weather.WeatherStore.prefs(view.context).edit().putBoolean("enabled",true).commit()
                    val saved=weatherReady && prefs.edit().putBoolean("permissions_setup_48",true).putBoolean("weather_bootstrapped_48",true).commit()
                    if(saved) {
                        setupCompleted=true;alarmPermissionsReady=alarmPermissionStatus(context).alarmReady
                        AppointmentScheduler.refreshAsync(context);OccasionNotifications.refreshAsync(context)
                    }
                    saved
                }
                return@CompositionLocalProvider
            }
            androidx.compose.runtime.LaunchedEffect(pendingDestination) {
                pendingDestination?.let { destination ->
                    if(destination==LaunchDestination.STUDY_UPDATES)pendingOccasion=STUDY_KEY
                    pager.scrollToPage(destination.page)
                    if(destination==LaunchDestination.TODAY)todayReset++
                    if(destination!=LaunchDestination.ADD_APPOINTMENT)onDestinationOpened(destination)
                }
            }
            if (!guideSeen) {
                WelcomeGuide {
                    prefs.edit { putBoolean("welcome_guide_540", true) }
                    guideSeen = true
                }
            }
            DesignBackdrop {
            Scaffold(
                containerColor=androidx.compose.ui.graphics.Color.Transparent,
                contentColor=androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
                topBar={if(navigationTop)DesignNavigation(tabs.map {it.title},tabs.map {it.icon},tab,atTop=true) {selectPage(it)}},
                bottomBar={if(!navigationTop)DesignNavigation(tabs.map {it.title},tabs.map {it.icon},tab,atTop=false) {selectPage(it)}},
            ) { inner ->
                HorizontalPager(state = pager, modifier = Modifier.padding(inner).fillMaxSize(), key = { it }) { page ->
                    val m = Modifier.fillMaxSize()
                    CompositionLocalProvider(com.taqwim.ummalqura.ui.LocalPageActive provides (tab==page)) {
                    when (page) {
                        0 -> CalendarScreen(
                            modifier = m.consumeWindowInsets(inner).safeDrawingPadding(),
                            arabicDigits = arabicDigits,
                            today = today,
                            todayReset = todayReset,
                            active = tab == 0,
                            onOpenOccasions = { key -> pendingOccasion = key; selectPage(1) },
                            onOpenAppointments = { id -> pendingAppointment = id; selectPage(2) },
                        )
                        1 -> OccasionsScreen(modifier = m.consumeWindowInsets(inner), today = today, focusKey = pendingOccasion,
                            active = pager.settledPage == 1, onFocusHandled = { pendingOccasion = null },onSearchFeature={id,page->
                                if(id=="add")searchAdd=true
                                if(page==3)settingsFocus=id
                                selectPage(page)
                            })
                        2 -> AppointmentsScreen(modifier = m,
                            focusId = pendingAppointment, active = pager.settledPage == 2,
                            onFocusHandled = { pendingAppointment = null },
                            openNew = (searchAdd || pendingDestination==LaunchDestination.ADD_APPOINTMENT) && pager.currentPage==2,
                            onNewOpened = {searchAdd=false;onDestinationOpened(LaunchDestination.ADD_APPOINTMENT) })
                        else -> SettingsScreen(modifier = m, appearance = appearance, numberSize = numberSize, today = today,
                            onLanguageChange = onLanguageChange,
                            onAppearanceChange = { appearance = it; prefs.edit { putString("appearance", it) } },
                            onNumberSizeChange = { numberSize = it; prefs.edit { putFloat("number_size", it) } },
                            onPermissions = {setupCompleted=false}, design=design, dark=dark,
                            focusSection=settingsFocus,onSectionFocused={settingsFocus=null},
                            navigationTop=navigationTop,onNavigationChange={top->
                                val value=if(top)"top" else "bottom"
                                val saved=prefs.edit().putString("navigation_position",value).commit()
                                if(saved)navigationPosition=value
                                saved
                            },
                            onDesignChange={next->
                                val saved=prefs.edit().putString("design_theme",next.id).commit()
                                if(saved)design=next
                                saved
                            })
                    }
                    }
                }
            }
            }
        }
    }
}
