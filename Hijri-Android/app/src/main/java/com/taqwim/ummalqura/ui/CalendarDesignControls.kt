package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import androidx.compose.foundation.layout.*
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.Cal
import com.taqwim.ummalqura.CalMode
import com.taqwim.ummalqura.DesignTheme
import com.taqwim.ummalqura.tr
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CalendarDesignControls(
    theme: DesignTheme, selected: LocalDate, today: LocalDate,
    arabicDigits: Boolean, onSelect: (LocalDate) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val reset = { onSelect(today) }
    when (theme) {
        DesignTheme.ROYAL, DesignTheme.EMERALD -> DateWheels(selected, arabicDigits, reset, onSelect)
        DesignTheme.LAVENDER, DesignTheme.ROSE -> DesignCard(Modifier.fillMaxWidth()) {
            DateWheels(selected, arabicDigits, reset, onSelect, framed = false)
        }
        DesignTheme.MINIMAL -> DesignCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
                listOf(CalMode.HIJRI, CalMode.GREGORIAN).forEach { mode ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(dateType(mode), style = MaterialTheme.typography.titleSmall)
                        TextButton(onClick = { editing = mode.name }, modifier = Modifier.weight(1f)) {
                            Text(dateLabel(mode, selected).localized())
                        }
                    }
                    HorizontalDivider()
                }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = reset) { Text(tr("تاريخ اليوم", "Today")) }
                    TextButton(onClick = { editing = BIRTH }) { Text(tr("إدخال تاريخ الميلاد", "Enter birth date")) }
                }
            }
        }
        DesignTheme.SKY -> SkyMonthlyCalendar(selected, today, onSelect) { editing = it.name }
    }
    editing?.let { mode ->
        val title = if (mode == BIRTH) tr("إدخال تاريخ الميلاد", "Enter birth date") else dateType(CalMode.valueOf(mode))
        if (theme == DesignTheme.SKY) SkyYearMonthPicker(selected, today, CalMode.valueOf(mode),
            onDismiss = { editing = null }, onConfirm = { date -> onSelect(date); editing = null })
        else ComparisonDatePicker(date = selected, today = today, title = title, arabicDigits = arabicDigits,
            initialMode = if (mode == CalMode.HIJRI.name) CalMode.HIJRI else CalMode.GREGORIAN,
            onDismiss = { editing = null }, onConfirm = { date -> onSelect(date); editing = null })
    }
}

private const val BIRTH = "birth"
private fun dateType(mode: CalMode) =
    if (mode == CalMode.HIJRI) tr("الهجري", "Hijri") else tr("الميلادي", "Gregorian")

private fun dateLabel(mode: CalMode, date: LocalDate) =
    if (mode == CalMode.HIJRI) Cal.hijriLabel(date) else Cal.gregLabel(date)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DateWheels(
    selected: LocalDate, arabicDigits: Boolean, reset: () -> Unit, onSelect: (LocalDate) -> Unit,
    framed: Boolean = true,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (framed) 1.dp else 3.dp)) {
        CalendarSpinner(selected, CalMode.HIJRI, arabicDigits, Modifier.fillMaxWidth(), compact = true,
            framed = framed, onDateChange = onSelect)
        FlowRow(Modifier.align(Alignment.CenterHorizontally),horizontalArrangement=Arrangement.Center) {
            TodayResetButton(reset)
        }
        CalendarSpinner(selected, CalMode.GREGORIAN, arabicDigits, Modifier.fillMaxWidth(), compact = true,
            framed = framed, onDateChange = onSelect)
    }
}

@Composable
private fun TodayResetButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(12.dp)
    val top = lerp(colors.primary, Color.White, 0.23f)
    val bottom = lerp(colors.primary, Color.Black, 0.10f)
    Button(
        onClick = onClick,
        modifier = modifier.padding(vertical = 3.dp)
            .offset(y = if (pressed) 2.dp else 0.dp)
            .shadow(if (pressed) 1.dp else 5.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(
                if (pressed) listOf(bottom, top) else listOf(top, colors.primary, bottom),
            )),
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = ContrastColors.readable(colors.onPrimary,listOf(top,colors.primary,bottom),7.0),
        ),
        border = BorderStroke(1.dp, Brush.verticalGradient(
            listOf(lerp(colors.primary, Color.White, 0.65f), bottom),
        )),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
        interactionSource = interaction,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Text(tr("تاريخ اليوم", "Today"), style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold)
    }
}

