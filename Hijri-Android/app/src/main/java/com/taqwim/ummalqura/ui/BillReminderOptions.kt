package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import com.taqwim.ummalqura.tr
import android.widget.NumberPicker
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.taqwim.ummalqura.BillKind
import com.taqwim.ummalqura.OccasionPreferences
import androidx.compose.ui.platform.LocalContext

@Composable
fun BillReminderOptions(kind: BillKind,currentDay: Int?,onClose: ()->Unit,onSave: (Int,Boolean)->Boolean) {
    val prefs=OccasionPreferences.prefs(LocalContext.current)
    var day by remember {mutableIntStateOf(currentDay ?: (prefs.all["${kind.name}_bill_day"] as? Int ?: kind.defaultDay ?: 1).coerceIn(1,31))}
    var enabled by remember {mutableStateOf((prefs.all["${kind.name}_bill_enabled"] as? Boolean ?: true))}
    var error by remember {mutableStateOf(false)}
    AppAlertDialog(onDismissRequest=onClose,title={Text(tr("تنبيه ${kind.title}", "${kind.title} alert"))},text={
        Column(Modifier.visibleVerticalScroll(),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {Text(tr("تذكير شهري", "Monthly reminder"),Modifier.weight(1f));Switch(enabled,{enabled=it})}
            Text(tr("يوم التذكير من الشهر الميلادي", "Day of the Gregorian month"))
            DayOfMonthControl(day) {day=it}
            Text(tr("اختر يوم صدور فاتورتك. هذا تذكير بالموعد، ولا يتحقق من صدورها.", "Choose the usual billing day. This is a reminder and does not check whether the bill was issued."),style=MaterialTheme.typography.labelSmall)
            if(error)Text(tr("تعذر حفظ التذكير", "Could not save the reminder"),color=MaterialTheme.colorScheme.error)
        }
    },confirmButton={TextButton(onClick={error=!onSave(day,enabled)}) {Text(tr("حفظ", "Save"))}},
        dismissButton={TextButton(onClick=onClose) {Text(tr("إلغاء", "Cancel"))}})
}
