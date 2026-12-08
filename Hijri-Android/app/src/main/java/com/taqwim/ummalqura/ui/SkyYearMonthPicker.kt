package com.taqwim.ummalqura.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.taqwim.ummalqura.*
import com.taqwim.ummalqura.R
import java.time.LocalDate

internal fun skyMonthSelection(mode: CalMode, key: MonthKey, original: LocalDate): LocalDate? = runCatching {
    val first = Cal.firstDay(mode,key)
    val last = first.plusDays(Cal.monthLength(mode,key).toLong()-1)
    require(last >= Cal.minDate && first <= Cal.maxDate)
    val day = if(mode==CalMode.HIJRI) Cal.hijri(original).day else original.dayOfMonth
    first.plusDays(minOf(day,Cal.monthLength(mode,key)).toLong()-1).coerceIn(Cal.minDate,Cal.maxDate)
}.getOrNull()

internal fun skyYearCompanion(mode: CalMode, year: Int): String {
    val dates=(1..12).mapNotNull {skyMonthSelection(mode,MonthKey(year,it),Cal.minDate)}
    if(dates.isEmpty()) return ""
    val first=Cal.firstDay(mode,Cal.monthKeyFor(mode,dates.first())).coerceAtLeast(Cal.minDate)
    val key=Cal.monthKeyFor(mode,dates.last())
    val last=Cal.firstDay(mode,key).plusDays(Cal.monthLength(mode,key).toLong()-1).coerceAtMost(Cal.maxDate)
    val a=if(mode==CalMode.HIJRI) first.year else Cal.hijri(first).year
    val b=if(mode==CalMode.HIJRI) last.year else Cal.hijri(last).year
    return (if(a==b) "$a" else "$a–$b")+if(mode==CalMode.HIJRI)tr(" م"," CE") else tr(" هـ"," AH")
}

@Composable
internal fun SkyYearMonthPicker(date: LocalDate,today: LocalDate,initialMode: CalMode,
    onDismiss: ()->Unit,onConfirm: (LocalDate)->Unit) {
    var modeName by rememberSaveable {mutableStateOf(initialMode.name)}
    val mode=CalMode.valueOf(modeName)
    val initial=Cal.monthKeyFor(initialMode,date)
    var year by rememberSaveable {mutableIntStateOf(initial.year)}
    var month by rememberSaveable {mutableIntStateOf(initial.month)}
    var searching by rememberSaveable {mutableStateOf(false)}
    var query by rememberSaveable {mutableStateOf("")}
    val min=Cal.monthKeyFor(mode,Cal.minDate).year
    val max=Cal.monthKeyFor(mode,Cal.maxDate).year
    val list=rememberLazyListState()
    val cs=MaterialTheme.colorScheme
    val preview=skyMonthSelection(mode,MonthKey(year,month),date)
    LaunchedEffect(mode,year) {list.animateScrollToItem((year-min-1).coerceAtLeast(0))}
    AppDialog(onDismiss,DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize().safeDrawingPadding(),color=cs.surface,shape=RoundedCornerShape(24.dp)) {
            Column(Modifier.fillMaxSize().imePadding().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    TextButton(onClick=onDismiss) {Text(tr("رجوع","Back"))}
                    Text(tr("اختيار السنة والشهر","Choose year and month"),Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,textAlign=TextAlign.Center)
                    TextButton(onClick={searching=!searching}) {Text(tr("بحث","Search"))}
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center) {
                    CalMode.entries.forEach {option ->
                        FilterChip(mode==option,onClick={
                            val key=Cal.monthKeyFor(option,preview?:date)
                            modeName=option.name;year=key.year;month=key.month;query=""
                        },label={Text(if(option==CalMode.HIJRI)tr("الهجري","Hijri") else tr("الميلادي","Gregorian"))},modifier=Modifier.padding(horizontal=4.dp))
                    }
                }
                if(searching) {
                    val parsed=query.map {it.digitToIntOrNull()?.toString()?:it.toString()}.joinToString("").toIntOrNull()
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        OutlinedTextField(query,{query=it.take(4)},Modifier.weight(1f).testTag("sky-year-search"),singleLine=true,
                            label={Text(tr("السنة ($min–$max)","Year ($min–$max)"))},isError=query.isNotEmpty()&&(parsed==null||parsed !in min..max))
                        TextButton(enabled=parsed!=null&&parsed in min..max,onClick={
                            year=parsed!!
                            if(skyMonthSelection(mode,MonthKey(year,month),date)==null)month=(1..12).first {skyMonthSelection(mode,MonthKey(year,it),date)!=null}
                        }) {Text(tr("انتقال","Go"))}
                    }
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                    Text(tr("السنة","Year"),style=MaterialTheme.typography.titleMedium)
                    TextButton(onClick={val k=Cal.monthKeyFor(mode,today.coerceIn(Cal.minDate,Cal.maxDate));year=k.year;month=k.month}) {Text(tr("هذا الشهر","This month"))}
                }
                LazyRow(state=list,horizontalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(horizontal=4.dp),modifier=Modifier.testTag("sky-years")) {
                    items((min..max).toList(),key={it}) {value ->
                        Surface(onClick={year=value;if(skyMonthSelection(mode,MonthKey(year,month),date)==null)month=(1..12).first {skyMonthSelection(mode,MonthKey(year,it),date)!=null}},
                            modifier=Modifier.width(136.dp).testTag("sky-year-$value").semantics {selected=year==value},shape=RoundedCornerShape(20.dp),
                            color=if(year==value)cs.primaryContainer else cs.surfaceContainer,
                            border=if(year==value)BorderStroke(2.dp,cs.primary)else null,shadowElevation=if(year==value)4.dp else 0.dp) {
                            Column(Modifier.padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                                Text(value.toString().localized(),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)
                                Text(skyYearCompanion(mode,value).localized(),style=MaterialTheme.typography.labelMedium,textAlign=TextAlign.Center)
                            }
                        }
                    }
                }
                Text(tr("اختر الشهر","Choose month"),style=MaterialTheme.typography.titleMedium)
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val columns=if(LocalDensity.current.fontScale>1.3f||maxWidth<330.dp)2 else if(maxWidth>600.dp)4 else 3
                    Column(Modifier.fillMaxSize().visibleVerticalScroll(),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                        (1..12).chunked(columns).forEach {row ->
                            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                row.forEach {value ->
                                    val key=MonthKey(year,value)
                                    val enabled=skyMonthSelection(mode,key,date)!=null
                                    val chosen=month==value
                                    Surface(onClick={month=value},enabled=enabled,modifier=Modifier.weight(1f).testTag("sky-month-$value").semantics {selected=chosen},
                                        shape=RoundedCornerShape(18.dp),color=if(chosen)cs.primaryContainer else cs.surfaceContainer,
                                        border=if(chosen)BorderStroke(2.dp,cs.primary)else BorderStroke(1.dp,cs.outlineVariant),shadowElevation=if(chosen)3.dp else 0.dp) {
                                        Column(Modifier.padding(12.dp).heightIn(min=100.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)) {
                                            Icon(painterResource(if(mode==CalMode.HIJRI&&value==9)R.drawable.weather_moon else R.drawable.ic_calendar),contentDescription=null,modifier=Modifier.size(28.dp),tint=cs.primary)
                                            Text(Cal.monthName(mode,value).localized(),fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)
                                            if(enabled)Text(Cal.monthSubtitle(mode,key).localized(),style=MaterialTheme.typography.labelSmall,textAlign=TextAlign.Center)
                                            if(chosen)Text(tr("محدد","Selected"),style=MaterialTheme.typography.labelSmall,color=cs.primary)
                                        }
                                    }
                                }
                                repeat(columns-row.size) {Spacer(Modifier.weight(1f))}
                            }
                        }
                    }
                }
                Button(onClick={preview?.let(onConfirm)},enabled=preview!=null,modifier=Modifier.fillMaxWidth().heightIn(min=52.dp).testTag("sky-picker-confirm"),shape=RoundedCornerShape(16.dp)) {Text(tr("تأكيد","Confirm"),fontWeight=FontWeight.Bold)}
            }
        }
    }
}
