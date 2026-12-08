package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import com.taqwim.ummalqura.tr
import com.taqwim.ummalqura.domain
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taqwim.ummalqura.TraditionalSeasons
import java.time.LocalDate

@Composable
private fun quarterColor(quarter: TraditionalSeasons.Quarter): Color = seasonAccent(quarter,MaterialTheme.colorScheme)

internal fun seasonAccent(quarter: TraditionalSeasons.Quarter,scheme: ColorScheme): Color {
    val dark = scheme.surface.luminance() < 0.5f
    val preferred=when (quarter) {
        TraditionalSeasons.Quarter.WINTER -> if (dark) Color(0xFF9CCEFF) else Color(0xFF1F5E9D)
        TraditionalSeasons.Quarter.SPRING -> if (dark) Color(0xFF91DBA4) else Color(0xFF226B38)
        TraditionalSeasons.Quarter.SUMMER -> if (dark) Color(0xFFF7DB86) else Color(0xFF805700)
        TraditionalSeasons.Quarter.AUTUMN -> if (dark) Color(0xFFFFC49A) else Color(0xFF91451F)
    }
    return ContrastColors.readable(preferred,listOf(scheme.surface,scheme.surfaceVariant,
        ContrastColors.cardBackground(scheme,preferred.copy(alpha=0.10f)),
        ContrastColors.cardBackground(scheme,preferred.copy(alpha=0.13f))),4.6)
}

@Composable
private fun QuarterBadge(period: TraditionalSeasons.Period) {
    val color = quarterColor(period.quarter)
    Surface(shape = designShape(10.dp), color = color.copy(alpha = 0.13f), contentColor = color) {
        Text(period.quarter.title, Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MansionDates(period: TraditionalSeasons.Period) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((label, date) in listOf(tr("من", "From") to period.start, tr("إلى", "To") to period.end)) {
            Surface(Modifier.weight(1f), shape = designShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)) {
                Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(label, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(tr("${date.dayOfMonth} / ${date.monthValue} / ${date.year} م", "${date.dayOfMonth} / ${date.monthValue} / ${date.year} CE").localized(),
                        fontSize = 14.sp, fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr))
                }
            }
        }
    }
}

private fun countdown(period: TraditionalSeasons.Period, today: LocalDate): String = when {
    today < period.start -> tr("تبدأ بعد ${period.daysToStart(today)} يومًا", "Starts in ${period.daysToStart(today)} days")
    today <= period.end -> tr("متبقي على انتهائها ${period.daysToEnd(today)} يومًا", "Ends in ${period.daysToEnd(today)} days")
    else -> tr("انتهت", "Ended")
}

@Composable
fun MansionCard(period: TraditionalSeasons.Period, today: LocalDate) {
    val accent = quarterColor(period.quarter)
    DesignCard(Modifier.fillMaxWidth(), shape = designShape(20.dp),
        border = BorderStroke(1.dp, accent),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.07f))) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(domain(period.name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(domain(period.season), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                QuarterBadge(period)
            }
            MansionDates(period)
            Text(countdown(period, today).localized(), color = accent, fontWeight = FontWeight.Bold,
                fontSize=LocalNumberSize.current.sp)
        }
    }
}

@Composable
fun SeasonCard(periods: List<TraditionalSeasons.Period>, today: LocalDate,
    expanded: Boolean, onToggle: () -> Unit) {
    val current = periods.first()
    val next = periods[1]
    val accent = quarterColor(current.quarter)
    DesignCard(Modifier.fillMaxWidth(), shape = designShape(18.dp),
        border = BorderStroke(1.5.dp, accent),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.10f))) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("الموسم الحالي: ${current.season}", "Current season: ${domain(current.season)}"), Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = accent)
                QuarterBadge(current)
            }
            Text(tr("المنزلة الحالية: ${current.name}", "Current lunar mansion: ${domain(current.name)}"), style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
            MansionDates(current)
            WeatherCard()
            Text(countdown(current, today).localized(), fontSize=LocalNumberSize.current.sp,
                fontWeight = FontWeight.Bold, color = accent)
            Text(tr("التالية: ${next.name} • بعد ${next.daysToStart(today)} يومًا", "Next: ${domain(next.name)} • in ${next.daysToStart(today)} days").localized(),
                style = MaterialTheme.typography.bodyMedium)
            Text(tr("تقويم الأنواء التقريبي", "Traditional seasonal calendar (approximate)"), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onToggle) { Text(if (expanded) tr("إخفاء المنازل", "Hide lunar mansions") else tr("عرض المنازل", "Show lunar mansions")) }
        }
    }
}
