package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import com.taqwim.ummalqura.tr
import com.taqwim.ummalqura.domain
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.roundToInt
import com.taqwim.ummalqura.DesignTheme
import androidx.compose.ui.text.font.FontWeight
import com.taqwim.ummalqura.Cal
import com.taqwim.ummalqura.CalMode
import java.time.LocalDate

@Composable
fun CalendarSpinner(date: LocalDate, mode: CalMode, arabicDigits: Boolean,
    modifier: Modifier = Modifier, compact: Boolean = false, onToday: (() -> Unit)? = null, framed: Boolean = true, onDateChange: (LocalDate) -> Unit) {
    val h = Cal.hijri(date)
    val hijri = mode == CalMode.HIJRI
    val year = if (hijri) h.year else date.year
    val month = if (hijri) h.month else date.monthValue
    val day = if (hijri) h.day else date.dayOfMonth
    val yearMin = if (hijri) Cal.H_MIN_YEAR else Cal.minDate.year
    val yearMax = if (hijri) Cal.H_MAX_YEAR else Cal.maxDate.year
    val monthMin = if (!hijri && year == yearMin) Cal.minDate.monthValue else 1
    val monthMax = if (!hijri && year == yearMax) Cal.maxDate.monthValue else 12
    val dayMin = if (!hijri && year == yearMin && month == monthMin) Cal.minDate.dayOfMonth else 1
    val dayMax = if (!hijri && year == yearMax && month == monthMax) Cal.maxDate.dayOfMonth
        else if (hijri) Cal.hijriMonthLength(year, month) else date.lengthOfMonth()
    fun number(value: Int) = if (arabicDigits) value.toString().toArabicDigits() else value.toString()
    val theme = LocalDesign.current
    val palette = MaterialTheme.colorScheme
    val reference = !framed && (theme == DesignTheme.LAVENDER || theme == DesignTheme.ROSE)
    val wheelContent: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()
            .padding(horizontal = if (reference) 12.dp else 8.dp,
                vertical = if (reference) 7.dp else if (compact) 2.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 2.dp)) {
            val title = if (hijri) tr("الهجري", "Hijri") else tr("الميلادي", "Gregorian")
            if (reference) {
                val headingAction = if (onToday != null) Modifier.clickable(
                    onClickLabel = tr("العودة إلى تاريخ اليوم", "Return to today"), onClick = onToday,
                ) else Modifier
                Text(title, headingAction, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            } else if (onToday == null) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.primary)
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = palette.primary)
                    TextButton(onClick = onToday, shape = CutCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp)) {
                        Text(tr("تاريخ اليوم", "Today"), style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
            if (reference) {
                MetallicDateWheels(
                    day = day, days = dayMin..dayMax,
                    month = month, months = monthMin..monthMax,
                    year = year, years = yearMin..yearMax,
                    number = ::number,
                    dayLabel = { "${Cal.weekdayName(Cal.pickerDate(mode, year, month, it))} ${number(it)}" },
                    monthLabel = {
                        val name = (if (hijri) Cal.HIJRI_MONTHS else Cal.GREG_MONTHS)[it - 1]
                        "${number(it)} ${domain(name)}"
                    },
                    onDay = { onDateChange(Cal.pickerDate(mode, year, month, it)) },
                    onMonth = { onDateChange(Cal.pickerDate(mode, year, it, day)) },
                    onYear = { onDateChange(Cal.pickerDate(mode, it, month, day)) },
                )
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Wheel(tr("اليوم والتاريخ", "Day and date"), day, dayMin, dayMax, (dayMin..dayMax).map {
                        "${Cal.weekdayName(Cal.pickerDate(mode, year, month, it))} ${number(it)}"
                    }, Modifier.weight(1.25f), compact) { onDateChange(Cal.pickerDate(mode, year, month, it)) }
                    Wheel(tr("الشهر", "Month"), month, monthMin, monthMax, (monthMin..monthMax).map {
                        val name = if (hijri) Cal.HIJRI_MONTHS[it - 1] else Cal.GREG_MONTHS[it - 1]
                        "${number(it)} ${domain(name)}"
                    }, Modifier.weight(1.7f), compact) { onDateChange(Cal.pickerDate(mode, year, it, day)) }
                    Wheel(tr("السنة", "Year"), year, yearMin, yearMax,
                        (yearMin..yearMax).map { number(it) }, Modifier.weight(0.8f), compact) {
                        onDateChange(Cal.pickerDate(mode, it, month, day))
                    }
                }
            }
        }
    }
    if (framed) {
        DesignCard(modifier, shape = CutCornerShape(if (compact) 10.dp else 14.dp),
            colors = CardDefaults.cardColors(containerColor = palette.surface),
            border = if (theme == DesignTheme.ROYAL) BorderStroke(1.5.dp, palette.tertiary) else null) {
            wheelContent()
        }
    } else {
        Box(modifier) { wheelContent() }
    }

}

@Composable
private fun Wheel(label: String, value: Int, min: Int, max: Int,
    labels: List<String>, modifier: Modifier, compact: Boolean, onChange: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val digitSize = LocalNumberSize.current
    val wheelSize = (digitSize - 4f).coerceIn(14f, 22f)
    val density = LocalDensity.current
    val wheelHeight = if (compact) {
        maxOf(56f, wheelSize * density.fontScale + 32f).dp
    } else {
        maxOf(90f, wheelSize * density.fontScale * 3f + 30f).dp
    }
    val selectedHeight = maxOf(26f, wheelSize * density.fontScale + 8f).dp
    val selectedValue = value.coerceIn(min, max)
    val pixelsPerStep = with(density) { selectedHeight.toPx() }
    var draggedSteps by remember(selectedValue, min, max) { mutableFloatStateOf(0f) }
    val changeBy by rememberUpdatedState<(Int) -> Unit> { steps ->
        val next = (selectedValue + steps).coerceIn(min, max)
        if (next != selectedValue) onChange(next)
    }
    val drag = rememberDraggableState { delta ->
        draggedSteps = (draggedSteps - delta / pixelsPerStep)
            .coerceIn((min - selectedValue).toFloat(), (max - selectedValue).toFloat())
    }
    val shownValue = (selectedValue + draggedSteps.roundToInt()).coerceIn(min, max)
    val previous = tr("السابق", "Previous")
    val next = tr("التالي", "Next")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold, color = cs.primary)
        Box(
            Modifier.fillMaxWidth().height(wheelHeight)
                .pointerInput(pixelsPerStep) {
                    detectTapGestures { position ->
                        val distance = position.y - size.height / 2f
                        if (distance < -pixelsPerStep / 2f) changeBy(-1)
                        if (distance > pixelsPerStep / 2f) changeBy(1)
                    }
                }
                .draggable(drag, Orientation.Vertical,
                    onDragStarted = { draggedSteps = 0f },
                    onDragStopped = {
                        val steps = draggedSteps.roundToInt()
                        draggedSteps = 0f
                        changeBy(steps)
                    })
                .clearAndSetSemantics {
                    contentDescription = label
                    stateDescription = labels[selectedValue - min]
                    customActions = buildList {
                        if (selectedValue > min) add(CustomAccessibilityAction(previous) {
                            changeBy(-1)
                            true
                        })
                        if (selectedValue < max) add(CustomAccessibilityAction(next) {
                            changeBy(1)
                            true
                        })
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val shape = CutCornerShape(6.dp)
            Box(Modifier.fillMaxWidth().height(selectedHeight).clip(shape)
                .background(cs.primaryContainer.copy(alpha = 0.72f))
                .border(1.dp, cs.outline, shape))
            BasicText(
                text = labels[shownValue - min],
                modifier = Modifier.padding(horizontal = 4.dp).clearAndSetSemantics {},
                style = MaterialTheme.typography.titleMedium.copy(
                    color = cs.onPrimaryContainer,
                    fontSize = wheelSize.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = wheelSize.sp),
            )
            WheelDirectionArrow(up = true, modifier = Modifier.align(Alignment.TopCenter).padding(top = 3.dp))
            WheelDirectionArrow(up = false, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp))
        }
    }
}

@Composable
private fun WheelDirectionArrow(up: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val lightFace = lerp(colors.primary, colors.surface, 0.25f)
    val darkFace = lerp(colors.primary, Color.Black, 0.32f)
    Canvas(modifier.size(width = 14.dp, height = 9.dp)) {
        val edge = size.width * 0.07f
        val depth = size.height * 0.16f
        val tip = if (up) 0f else size.height - depth
        val base = if (up) size.height - depth else 0f
        fun triangle(offsetY: Float) = Path().apply {
            moveTo(size.width / 2f, tip + offsetY)
            lineTo(size.width - edge, base + offsetY)
            lineTo(edge, base + offsetY)
            close()
        }
        drawPath(triangle(depth), color = darkFace)
        drawPath(
            triangle(0f),
            brush = Brush.linearGradient(
                colors = listOf(lightFace, colors.primary),
                start = Offset(edge, 0f),
                end = Offset(size.width - edge, size.height - depth),
            ),
        )
    }
}
