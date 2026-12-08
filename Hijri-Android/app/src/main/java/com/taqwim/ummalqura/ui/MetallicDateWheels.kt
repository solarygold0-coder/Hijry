package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taqwim.ummalqura.tr
import com.taqwim.ummalqura.DesignTheme
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun MetallicDateWheels(
    day: Int, days: IntRange,
    month: Int, months: IntRange,
    year: Int, years: IntRange,
    number: (Int) -> String,
    dayLabel: (Int) -> String,
    monthLabel: (Int) -> String,
    onDay: (Int) -> Unit,
    onMonth: (Int) -> Unit,
    onYear: (Int) -> Unit,
) {
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val rowHeight = LocalNumberSize.current + 5f
    val rose = LocalDesign.current == DesignTheme.ROSE
    val shape = RoundedCornerShape(11.dp)
    val scheme = MaterialTheme.colorScheme
    val frame = if (rose) Modifier.border(1.dp, scheme.outline, shape) else Modifier
    Row(
        Modifier.fillMaxWidth().height(((rowHeight * 3 + 4) * scale).dp).clip(shape).then(frame)
            .background(if (rose) scheme.surface else Color(0xFF060708))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        MetallicDrum(Modifier.weight(1.35f), tr("اليوم", "Day"), day, days, dayLabel, onDay)
        MetallicDrum(Modifier.weight(1.85f), tr("الشهر", "Month"), month, months, monthLabel, onMonth)
        MetallicDrum(Modifier.weight(0.85f), tr("السنة", "Year"), year, years, number, onYear)
    }
}

private val DrumShape = GenericShape { size, _ ->
    val margin = size.width * 0.045f
    moveTo(margin, 0f)
    lineTo(size.width - margin, 0f)
    quadraticTo(size.width + margin, size.height / 2f, size.width - margin, size.height)
    lineTo(margin, size.height)
    quadraticTo(-margin, size.height / 2f, margin, 0f)
    close()
}

@Composable
private fun MetallicDrum(
    modifier: Modifier, label: String, value: Int, range: IntRange,
    number: (Int) -> String, onChange: (Int) -> Unit,
) {
    val rose = LocalDesign.current == DesignTheme.ROSE
    val scheme = MaterialTheme.colorScheme
    val numberSize = LocalNumberSize.current
    val step = with(LocalDensity.current) {
        ((numberSize + 5f) * fontScale.coerceAtLeast(1f)).dp.toPx()
    }
    var displacement by remember(value, range) { mutableFloatStateOf(0f) }
    val latestSelection by rememberUpdatedState<(Int) -> Unit> { offset ->
        val next = (value + offset).coerceIn(range)
        displacement = 0f
        if (next != value) onChange(next)
    }
    val draggable = rememberDraggableState { delta ->
        displacement = (displacement + delta / step).coerceIn(
            (value - range.last).toFloat(), (value - range.first).toFloat(),
        )
    }
    Box(
        modifier.fillMaxHeight().clip(DrumShape)
            .pointerInput(step) {
                detectTapGestures { position ->
                    latestSelection(((position.y - size.height / 2f) / step).roundToInt())
                }
            }
            .draggable(draggable, Orientation.Vertical, onDragStopped = {
                latestSelection((-displacement).roundToInt())
            })
            .clearAndSetSemantics {
                contentDescription = label
                stateDescription = number(value)
                customActions = buildList {
                    if (value > range.first) add(CustomAccessibilityAction(tr("السابق", "Previous")) {
                        latestSelection(-1)
                        true
                    })
                    if (value < range.last) add(CustomAccessibilityAction(tr("التالي", "Next")) {
                        latestSelection(1)
                        true
                    })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            if (rose) {
                drawRect(Brush.verticalGradient(listOf(scheme.primaryContainer, scheme.surface, scheme.primaryContainer)))
                val inset = 1.dp.toPx()
                val rail = (size.height - step) / 2f
                val start = Offset(inset, rail)
                val band = Size(size.width - inset * 2, step)
                val radius = CornerRadius(5.dp.toPx())
                drawRoundRect(Brush.horizontalGradient(listOf(
                    scheme.primaryContainer, scheme.surface, scheme.primaryContainer,
                )), start, band, radius)
                drawRoundRect(scheme.primary, start, band, radius, style = Stroke(inset))
                return@Canvas
            }
            drawRect(Brush.verticalGradient(
                0f to Color(0xFF111315), 0.12f to Color(0xFF727477),
                0.28f to Color(0xFFC4C5C7), 0.42f to Color(0xFFE2E4E6),
                0.62f to Color(0xFFD2D4D6), 0.78f to Color(0xFFC1C2C4),
                0.91f to Color(0xFF727477), 1f to Color(0xFF111315),
            ))
            drawRect(Brush.horizontalGradient(
                0f to Color(0xB0111417), 0.045f to Color(0x70FFFFFF),
                0.08f to Color.Transparent, 0.94f to Color.Transparent,
                0.97f to Color(0x65FFFFFF), 1f to Color(0xBA131619),
            ))
            val rail = (size.height - step) / 2f
            val band = Size(size.width - 2.dp.toPx(), step)
            val start = Offset(1.dp.toPx(), rail)
            val radius = CornerRadius(3.dp.toPx())
            drawRoundRect(
                Brush.verticalGradient(
                    0f to Color(0xFF50585F), 0.57f to Color(0xFF30373E), 1f to Color(0xFF444C54),
                    startY = rail, endY = rail + band.height,
                ),
                topLeft = start, size = band, cornerRadius = radius,
            )
            drawRoundRect(Color(0xFF30373E), start, band, radius, style = Stroke(0.8.dp.toPx()))
            drawLine(Color(0xBBFFFFFF), Offset(start.x * 2, rail + band.height),
                Offset(size.width - start.x * 2, rail + band.height), 1.dp.toPx())
        }

        val center = (value - displacement).roundToInt().coerceIn(range)
        val first = (center - 3).coerceAtLeast(range.first)
        val last = (center + 3).coerceAtMost(range.last)
        for (entry in first..last) {
            val distance = entry - value + displacement
            if (abs(distance) <= 2.55f) {
                val selected = entry == center
                val fontSize = (numberSize - if (selected) 2f else 4f).sp
                BasicText(
                    number(entry),
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                        .offset { IntOffset(0, (distance * step).roundToInt()) },
                    style = TextStyle(
                        color = if (rose) scheme.onSurface else if (selected) Color.White else Color(0xFF191B1D)
                            .copy(alpha = if (abs(distance) > 1.5f) 0.54f else 0.93f),
                        fontSize = fontSize,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.SansSerif,
                        shadow = if (selected && !rose) Shadow(Color(0xFF23272B), Offset(0f, 1.5f), 2.5f) else null,
                    ),
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = fontSize),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        if (!rose) Canvas(Modifier.matchParentSize()) {
            drawRect(Brush.verticalGradient(
                0f to Color(0xE008090A), 0.24f to Color.Transparent,
                0.76f to Color.Transparent, 1f to Color(0xE008090A),
            ))
        }
    }
}
