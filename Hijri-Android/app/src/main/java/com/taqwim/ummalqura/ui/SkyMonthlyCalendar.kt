package com.taqwim.ummalqura.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.taqwim.ummalqura.R
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taqwim.ummalqura.*
import java.time.LocalDate

internal fun skyAdjacentDate(mode: CalMode, date: LocalDate, delta: Int): LocalDate? = runCatching {
    val target=Cal.shift(Cal.monthKeyFor(mode,date),delta)
    val day=if(mode==CalMode.HIJRI)Cal.hijri(date).day else date.dayOfMonth
    val result=Cal.firstDay(mode,target).plusDays((minOf(day,Cal.monthLength(mode,target))-1).toLong())
        .coerceIn(Cal.minDate,Cal.maxDate)
    result.takeIf {it!=date && Cal.monthKeyFor(mode,it)==target}
}.getOrNull()

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SkyMonthlyCalendar(selected: LocalDate,today: LocalDate,onSelect: (LocalDate)->Unit,onPick: (CalMode)->Unit) {
    var modeName by rememberSaveable {mutableStateOf(CalMode.HIJRI.name)}
    val mode=CalMode.valueOf(modeName)
    val key=Cal.monthKeyFor(mode,selected)
    val cells=remember(mode,key) {Cal.grid(mode,key).chunked(7).dropLastWhile {row->row.all {it==null}}}
    val cs=MaterialTheme.colorScheme
    val primaryNumberSize = (LocalNumberSize.current - 4f).sp
    val secondaryNumberSize = (LocalNumberSize.current - 9f).sp
    val context=LocalContext.current
    val prefs=remember(context) {context.getSharedPreferences("settings",android.content.Context.MODE_PRIVATE)}
    var showPickerHint by remember {mutableStateOf(!prefs.getBoolean("sky_year_month_hint_seen",false))}
    val dismissPickerHint={showPickerHint=false;prefs.edit().putBoolean("sky_year_month_hint_seen",true).apply()}
    val openPicker={dismissPickerHint();onPick(mode)}
    val previous=skyAdjacentDate(mode,selected,-1)
    val next=skyAdjacentDate(mode,selected,1)
    DesignCard(Modifier.fillMaxWidth().testTag("sky-month-calendar"),shape=RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                TextButton(onClick={previous?.let(onSelect)},enabled=previous!=null,
                    modifier=Modifier.semantics {contentDescription=tr("الشهر السابق", "Previous month")},contentPadding=PaddingValues(0.dp)) {
                    Text(tr("›", "‹"),fontSize=26.sp)
                }
                Column(Modifier.weight(1f).testTag("sky-open-year-month").semantics {contentDescription=tr("اختيار السنة والشهر", "Choose year and month")}.clickable {openPicker()},horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(Cal.monthTitle(mode,key).localized(),style=MaterialTheme.typography.titleMedium,textAlign=TextAlign.Center)
                    Text(Cal.monthSubtitle(mode,key).localized(),style=MaterialTheme.typography.labelMedium,
                        color=cs.onSurfaceVariant,textAlign=TextAlign.Center)
                }
                TextButton(onClick={next?.let(onSelect)},enabled=next!=null,
                    modifier=Modifier.semantics {contentDescription=tr("الشهر التالي", "Next month")},contentPadding=PaddingValues(0.dp)) {
                    Text(tr("‹", "›"),fontSize=26.sp)
                }
            }
            FilledTonalButton(onClick={openPicker()},modifier=Modifier.fillMaxWidth().testTag("sky-year-month-button"),
                shape=RoundedCornerShape(14.dp)) {
                Icon(painterResource(R.drawable.ic_calendar),contentDescription=null,modifier=Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr("اختيار السنة والشهر", "Choose year and month"),modifier=Modifier.weight(1f),textAlign=TextAlign.Center)
                Text("▼")
            }
            if(showPickerHint && LocalPageActive.current) {
                Surface(color=cs.secondaryContainer,contentColor=cs.onSecondaryContainer,shape=RoundedCornerShape(12.dp),modifier=Modifier.testTag("sky-picker-hint")) {
                    Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=6.dp)) {
                        Text(tr("اضغط الزر أعلاه للتنقل سريعًا بين السنوات والأشهر.", "Tap the button above to jump quickly between years and months."),style=MaterialTheme.typography.bodySmall)
                        TextButton(onClick={dismissPickerHint()},modifier=Modifier.align(Alignment.End)) {Text(tr("فهمت", "Got it"))}
                    }
                }
            }
            FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center) {
                CalMode.entries.forEach {option->
                    FilterChip(selected=mode==option,onClick={modeName=option.name},
                        modifier=Modifier.padding(horizontal=3.dp).testTag("sky-mode-${option.name}"),
                        label={Text(if(option==CalMode.HIJRI)tr("الهجري", "Hijri") else tr("الميلادي", "Gregorian"))})
                }
                TextButton(onClick={onSelect(today.coerceIn(Cal.minDate,Cal.maxDate))},modifier=Modifier.testTag("sky-today")) {Text(tr("اليوم", "Today"))}
            }
            Text(if(mode==CalMode.HIJRI)tr("الرقم الكبير هجري · الصغير ميلادي", "Large: Hijri · Small: Gregorian")
                else tr("الرقم الكبير ميلادي · الصغير هجري", "Large: Gregorian · Small: Hijri"),
                style=MaterialTheme.typography.labelSmall,color=cs.onSurfaceVariant)
            Row(Modifier.fillMaxWidth()) {
                val names=if(AppLanguage.isEnglish)listOf("Sun","Mon","Tue","Wed","Thu","Fri","Sat")
                    else listOf("أحد","اثن","ثلا","أرب","خمي","جمع","سبت")
                names.forEach {Text(it,modifier=Modifier.weight(1f),textAlign=TextAlign.Center,fontSize=10.sp,fontWeight=FontWeight.Medium)}
            }
            Column(Modifier.fillMaxWidth().testTag("sky-month-grid"),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                cells.forEach {week->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(2.dp)) {
                    week.forEach {day->
                        if(day==null)Spacer(Modifier.weight(1f)) else {
                            val dateDescription=(Cal.hijriLabel(day.date)+" • "+Cal.gregLabel(day.date)).localized()
                            val chosen=day.date==selected
                            val current=day.date==today
                            val fill=if(chosen)cs.primary else if(current)cs.primaryContainer else cs.surface
                            val ink=if(chosen)cs.onPrimary else if(current)cs.onPrimaryContainer else cs.onSurface
                            Surface(Modifier.weight(1f).testTag("sky-day-${day.date.toEpochDay()}").semantics {
                                this.selected=chosen
                                contentDescription=dateDescription
                                if(current)stateDescription=tr("تاريخ اليوم", "Today")
                            }.clickable(onClickLabel=tr("اختيار اليوم", "Select day")) {onSelect(day.date)},
                                color=fill,contentColor=ink,shape=RoundedCornerShape(12.dp),
                                border=if(current && !chosen)BorderStroke(1.dp,cs.primary) else null) {
                                Column(Modifier.fillMaxWidth().heightIn(min=40.dp).padding(vertical=2.dp),
                                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                                    BasicText(day.primary.localized(), maxLines = 1, softWrap = false,
                                        style = MaterialTheme.typography.bodyMedium.copy(color = ink, fontWeight = FontWeight.Bold),
                                        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = primaryNumberSize))
                                    BasicText(day.secondary.localized(), maxLines = 1, softWrap = false,
                                        style = MaterialTheme.typography.labelSmall.copy(color = ink),
                                        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = secondaryNumberSize))
                                }
                            }
                        }
                    }
                }}
            }
            HorizontalDivider()
            Text(Cal.hijriLabel(selected).localized(),style=MaterialTheme.typography.bodyMedium,modifier=Modifier.testTag("sky-selected-HIJRI"))
            Text(Cal.gregLabel(selected).localized(),style=MaterialTheme.typography.bodyMedium,modifier=Modifier.testTag("sky-selected-GREGORIAN"))
        }
    }
}
