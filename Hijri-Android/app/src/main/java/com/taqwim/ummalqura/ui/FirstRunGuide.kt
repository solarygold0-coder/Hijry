package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.tr

@Composable
internal fun WelcomeGuide(onFinish: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val pages = listOf(
        tr("التقويم واختيار التاريخ", "Calendar and date controls") to listOf(
            tr("اليوم والشهر والسنة: اسحب داخل الخانة لتغيير القيمة. تتزامن العجلتان الهجرية والميلادية. في تصميم البطاقات اضغط التاريخ لفتح العجلات.", "Day, month and year: swipe inside a field to change it. The two calendars stay in sync. In card layouts, tap a date to open the wheels."),
            tr("اضغط زر «تاريخ اليوم» بين التاريخين للعودة إلى التاريخ الحالي.", "Tap Today between the date wheels to return to the current date."),
            tr("العمر: اختر تاريخ ميلادك لتراه بالهجري والميلادي.", "Age: select your birth date to see your age in both calendars.")),
        tr("الفرق بين تاريخين", "Between two dates") to listOf(
            tr("من وإلى: افتح كل طرف وحدد تاريخ البداية أو النهاية.", "From and To: open each endpoint and choose its date."),
            tr("هجري وميلادي: اختر التقويم الذي تريد إدخال التاريخ به. زر «تم» يثبت اختيارك و«إلغاء» يغلق النافذة.", "Hijri and Gregorian: choose a calendar for entering the date. Done accepts it and Cancel closes the picker.")),
        tr("المناسبات والمواعيد", "Occasions and appointments") to listOf(
            tr("أقرب مناسبة: تعرض المناسبة القادمة وتفتحها عند الضغط.", "Next occasion: shows the upcoming event and opens that event when tapped."),
            tr("أقرب موعد: يعرض موعدك القادم ويفتح مواعيدي عند الضغط.", "Next appointment: shows your nearest appointment and opens Appointments when tapped."),
            tr("إضافة موعد: احفظ التاريخ والوقت واختر التكرار والتنبيه من صفحة مواعيدي.", "Add appointment: save the date and time, then choose repeat and alert options.")),
        tr("التنقّل والإعدادات", "Navigation and settings") to listOf(
            tr("التقويم، المناسبات، ومواعيدي: تنقّل بالأزرار أو بالسحب بين الصفحات.", "Calendar, Occasions and Appointments: use the tabs or swipe between pages."),
            tr("الإعدادات: اضبط اللغة وتعرّف على طريقة إضافة ويدجت التاريخ وأذونات التطبيق.", "Settings: change the language or find date widget and permission settings.")),
    )
    val current = pages[page]
    AppAlertDialog(
        onDismissRequest = onFinish,
        title = { Text(current.first) },
        text = {
            Column(Modifier.visibleVerticalScroll(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("${page + 1} من ${pages.size}", "${page + 1} of ${pages.size}").localized(),
                    style = MaterialTheme.typography.labelMedium)
                current.second.forEach { Text(it) }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (page == pages.lastIndex) onFinish() else page++ }) {
                Text(if (page == pages.lastIndex) tr("تم", "Done") else tr("التالي", "Next"))
            }
        },
        dismissButton = {
            TextButton(onClick = { if (page > 0) page-- else onFinish() }) {
                Text(if (page > 0) tr("السابق", "Back") else tr("تخطي", "Skip"))
            }
        },
    )
}
