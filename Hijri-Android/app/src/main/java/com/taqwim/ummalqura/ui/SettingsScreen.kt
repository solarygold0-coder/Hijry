package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import com.taqwim.ummalqura.tr
import com.taqwim.ummalqura.AppLanguage
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

@Composable
internal fun SettingsScreen(modifier: Modifier = Modifier, appearance: String, numberSize: Float, today: LocalDate,
    onLanguageChange: (AppLanguage) -> Boolean,
    onAppearanceChange: (String) -> Unit, onNumberSizeChange: (Float) -> Unit, onPermissions: ()->Unit = {}, design: com.taqwim.ummalqura.DesignTheme = com.taqwim.ummalqura.DesignTheme.ROYAL,
    dark: Boolean = false, navigationTop: Boolean = true, onNavigationChange: (Boolean)->Boolean = {false}, onDesignChange: (com.taqwim.ummalqura.DesignTheme)->Boolean = {false}, focusSection: String?=null, onSectionFocused: ()->Unit={}) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var showLockWidgetGuide by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val sections = linkedMapOf(
        "language" to tr("اللغة", "Language"), "rights" to tr("الحقوق", "Rights"),
        "permissions" to tr("الأذونات", "Permissions"), "visibility" to tr("المناسبات", "Events"),
        "weather" to tr("الطقس", "Weather"), "study" to tr("الدراسة", "School"),
        "fasting" to tr("الصيام", "Fasting"), "navigation" to tr("التنقل", "Navigation"),
        "theme" to tr("الثيمات", "Themes"), "appearance" to tr("المظهر", "Appearance"),
        "font" to tr("حجم الأرقام", "Number size"), "widget" to tr("الويدجت", "Widget"),
    )
    var section by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("theme") }
    val groups = listOf(
        tr("العرض", "Display") to listOf("theme", "appearance", "font", "navigation"),
        tr("الخدمات", "Services") to listOf("visibility", "weather", "study", "fasting"),
        tr("التطبيق", "App") to listOf("language", "rights", "permissions", "widget"),
    )
    var menuGroup by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(focusSection) {
        if (focusSection in sections.keys) {
            section = focusSection!!
            onSectionFocused()
        }
    }
    @Composable fun Section(id: String, content: @Composable () -> Unit) {
        if (section == id) content()
    }
    Column(modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Text(tr("الإعدادات", "Settings"), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            groups.forEachIndexed { index, (label, ids) ->
                Box(Modifier.weight(1f)) {
                    FilterChip(modifier = Modifier.fillMaxWidth(), selected = section in ids,
                        onClick = { menuGroup = index }, label = { Text(label) })
                    DropdownMenu(expanded = menuGroup == index, onDismissRequest = { menuGroup = null }) {
                        ids.forEach { id ->
                            DropdownMenuItem(text = { Text(sections.getValue(id)) },
                                onClick = { section = id; menuGroup = null })
                        }
                    }
                }
            }
        }
        key(section) {
        PagedColumn(Modifier.weight(1f).fillMaxWidth()) {
                Section("language") {AppLanguageSettings(onLanguageChange)}
                Section("rights") {RightsEntry()}
                Section("permissions") {OutlinedButton(onClick=onPermissions,modifier=Modifier.fillMaxWidth()) {Text(tr("مراجعة أذونات التطبيق", "Review app permissions"))}}
                Section("visibility") {OccasionVisibilitySettings(today)}
                Section("weather") {WeatherSettingsEntry()}
                Section("study") {StudySettingsEntry()}
                Section("fasting") {FastingSettingsEntry(today)}
                Section("navigation") {NavigationPositionSettings(navigationTop,onNavigationChange)}
                Section("theme") {DesignThemePicker(design,dark,onDesignChange)}
                Section("appearance") {
                DesignCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal=10.dp,vertical=8.dp)) {
                        Text(tr("مظهر التطبيق", "Appearance"), style = MaterialTheme.typography.titleMedium)
                        listOf("theme" to tr("حسب الثيم", "Follow theme"), "system" to tr("حسب إعداد الجهاز", "Follow device setting"), "light" to tr("فاتح", "Light"), "dark" to tr("داكن", "Dark")).forEach { (value, label) ->
                            Row(Modifier.fillMaxWidth().selectable(selected = appearance == value,
                                role = androidx.compose.ui.semantics.Role.RadioButton,
                                onClick = { onAppearanceChange(value) }).padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = appearance == value, onClick = null)
                                Text(label, Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                }
                }
                Section("font") {
                DesignCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal=10.dp,vertical=8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("حجم الأرقام", "Number size"), style = MaterialTheme.typography.titleMedium)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tr("أصغر", "Smaller"))
                            Text(numberSize.toInt().localized())
                            Text(tr("أكبر", "Larger"))
                        }
                        Slider(value = numberSize, onValueChange = { onNumberSizeChange(it.toInt().toFloat()) },
                            valueRange = 18f..26f, steps = 7)
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Text(24.localized(), fontSize = numberSize.sp, fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary)
                            Text(tr(" هـ  /  ", " AH  /  "), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(14.localized(), fontSize = (numberSize - 4f).sp, fontWeight = FontWeight.Bold)
                            Text(tr(" م", " CE"), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { onNumberSizeChange(DefaultNumberSize) }) { Text(tr("الحجم الافتراضي", "Default size")) }
                    }
                }
                }
                Section("widget") {
                DesignCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal=10.dp,vertical=8.dp)) {
                        Text(tr("الويدجت", "Widget"), style = MaterialTheme.typography.titleMedium)
                        WidgetSettingsEntry()
                        Button(onClick = {
                            val message = com.taqwim.ummalqura.WidgetPinning.request(context)
                            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
                        }) { Text(tr("إضافة للشاشة الرئيسية", "Add to Home screen")) }
                        TextButton(onClick = { showLockWidgetGuide = true }) {
                            Text(tr("إضافة التاريخ إلى شاشة القفل", "Add dates to the lock screen"))
                        }
                    }
                }
                }
            }
        }
    }
    if (showLockWidgetGuide) AppAlertDialog(
        onDismissRequest = { showLockWidgetGuide = false },
        title = { Text(tr("ويدجت التاريخ على شاشة القفل", "Dates widget on the lock screen")) },
        text = { Text(tr(
            "إذا كان هاتفك يدعم ويدجت التطبيقات على شاشة القفل، افتح تخصيص شاشة القفل ثم التطبيقات المصغّرة واختر «هجري». يعرض الويدجت المحتوى الذي تختاره من إعدادات الويدجت. يتحكم الهاتف في توفره على شاشة القفل والشاشة الدائمة.",
            "If your phone supports third-party lock-screen widgets, open lock-screen customization, go to Widgets, and select Hijri. The widget displays the content you choose in widget settings. Your phone controls availability on the lock screen and always-on display.",
        )) },
        confirmButton = { TextButton(onClick = { showLockWidgetGuide = false }) { Text(tr("تم", "Done")) } },
    )

}

@Composable
private fun AppLanguageSettings(onLanguageChange: (AppLanguage) -> Boolean) {
    var error by remember { mutableStateOf(false) }
    DesignCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(tr("لغة التطبيق", "App language"), style = MaterialTheme.typography.titleMedium)
            AppLanguage.entries.forEach { language ->
                val selected = AppLanguage.current == language
                Row(
                    Modifier.fillMaxWidth()
                        .selectable(selected = selected, role = androidx.compose.ui.semantics.Role.RadioButton,
                            onClick = { error = !onLanguageChange(language) })
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Text(language.nativeName, Modifier.padding(start = 8.dp))
                }
            }
            if (error) {
                Text(tr("تعذر حفظ لغة التطبيق", "Could not save the app language"),
                    color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
