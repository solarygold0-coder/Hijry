package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.tr
import kotlin.math.roundToInt

/** Embedded Android NumberPicker colours do not follow Compose themes on older phones. */
@Composable
internal fun DayOfMonthControl(day: Int,onChange: (Int)->Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            OutlinedButton(enabled=day>1,onClick={onChange(day-1)},modifier=Modifier.heightIn(min=48.dp).semantics {contentDescription=tr("اليوم السابق", "Previous day")}) {Text("−")}
            Text(day.localized(),style=MaterialTheme.typography.headlineMedium,color=MaterialTheme.colorScheme.primary)
            OutlinedButton(enabled=day<31,onClick={onChange(day+1)},modifier=Modifier.heightIn(min=48.dp).semantics {contentDescription=tr("اليوم التالي", "Next day")}) {Text("+")}
        }
        Slider(day.toFloat(),{onChange(it.roundToInt().coerceIn(1,31))},valueRange=1f..31f,steps=29,
            modifier=Modifier.semantics {contentDescription=tr("يوم الشهر", "Day of month")})
    }
}
