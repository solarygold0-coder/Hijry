package com.taqwim.ummalqura.appointments

import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import com.taqwim.ummalqura.R

internal object AlarmTonePlan {
    fun sources(context: Context,selected: String): List<Uri> {
        if(selected=="silent")return emptyList()
        val system=runCatching {RingtoneManager.getActualDefaultRingtoneUri(context,RingtoneManager.TYPE_ALARM)?.toString()}.getOrNull()
        return sources(selected,system,"android.resource://${context.packageName}/${R.raw.alarm_fallback}").map(Uri::parse)
    }

    fun sources(selected: String,system: String?,bundled: String): List<String> =
        if(selected=="silent")emptyList()
        else listOfNotNull(selected.takeIf {it.isNotBlank()},system?.takeIf {it.isNotBlank()},bundled).distinct()
}
