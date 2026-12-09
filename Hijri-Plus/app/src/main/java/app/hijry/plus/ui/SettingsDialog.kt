package app.hijry.plus.ui

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.hijry.plus.Settings
import app.hijry.plus.ThemeMode
import app.hijry.plus.WeekStart

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(settings: Settings, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("تم") } },
        title = { Text("الإعدادات") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("المظهر", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { m ->
                        FilterChip(selected = settings.theme == m, onClick = { settings.theme = m }, label = { Text(m.label) })
                    }
                }
                Text("أول أيام الأسبوع", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WeekStart.entries.forEach { w ->
                        FilterChip(selected = settings.weekStart == w, onClick = { settings.weekStart = w }, label = { Text(w.label) })
                    }
                }
                SwitchRow("أرقام عربية (١٢٣)", settings.arabicDigits, "arabic-digits") { settings.arabicDigits = it }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SwitchRow("ألوان من خلفية الجهاز", settings.dynamicColor, "dynamic-color") { settings.dynamicColor = it }
                }
            }
        },
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, modifier = Modifier.testTag(tag))
    }
}
