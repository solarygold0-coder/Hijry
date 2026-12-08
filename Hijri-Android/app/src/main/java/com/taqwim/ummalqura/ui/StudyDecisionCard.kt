package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.*
import java.time.LocalDate

@Composable
internal fun StudyDecisionCard(notice: StudyAnnouncement,authority: EducationAuthority,today: LocalDate) {
    val c=LocalContext.current
    var expanded by rememberSaveable(notice.id) {mutableStateOf(false)}
    DesignCard(Modifier.fillMaxWidth(),shape=designShape(24.dp),
        colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant.copy(alpha=0.55f))) {
        Column(Modifier.padding(horizontal=10.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text(notice.decision.title,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
                TextButton(onClick={runCatching {c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(notice.sourceUrl ?: authority.url)))}}) {Text(tr("المصدر", "Source"))}
            }
            Text(authority.title+" • "+(notice.sourceUrl?.let {if(it.contains("spa.gov.sa"))tr("واس", "SPA") else tr("وزارة التعليم", "Ministry of Education")} ?: tr("موقع الإدارة", "Authority website")),style=MaterialTheme.typography.labelMedium)
            Text(notice.title,maxLines=if(expanded)Int.MAX_VALUE else 2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodyMedium)
            TextButton(onClick={expanded=!expanded},contentPadding=PaddingValues(0.dp)) {Text(if(expanded)tr("اختصار", "Show less") else tr("عرض نص الإعلان", "Read announcement"))}
            if(expanded)Text(tr("راجع المصدر لتحديد المدارس والمحافظات المشمولة؛ القرار قد يكون جزئيًا.", "Check the source for covered schools and districts; the decision may be partial."),style=MaterialTheme.typography.labelSmall)
            notice.days.firstOrNull {it>=today}?.let {day->Text((Cal.gregLabel(day)+" • "+Cal.relativeDays(today,day)).localized(),style=MaterialTheme.typography.bodyMedium)}
        }
    }
}
