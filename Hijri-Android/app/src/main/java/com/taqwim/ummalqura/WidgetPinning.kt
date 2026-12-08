package com.taqwim.ummalqura

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.SystemClock

/** Only requests a new launcher widget when no instance exists. Never removes user widgets. */
object WidgetPinning {
    private var pendingAt: Long? = null
    @Synchronized fun request(context: Context): String {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, HijriWidgetProvider::class.java)
        if (manager.getAppWidgetIds(component).isNotEmpty()) {
            pendingAt = null
            HijriWidgetProvider.refreshAll(context)
            return tr("الويدجت موجود بالفعل؛ تم تحديثه", "Widget already exists; refreshed it")
        }
        val now = SystemClock.elapsedRealtime()
        if (pendingAt?.let { now - it < 5000 } == true)
            return tr("طلب الإضافة مفتوح؛ أكمله من الشاشة الرئيسية", "An add request is pending; complete it on the Home screen")
        if (!manager.isRequestPinAppWidgetSupported)
            return tr("أضف هجري من قائمة التطبيقات المصغّرة", "Add Hijri from the widget list")
        val accepted = runCatching { manager.requestPinAppWidget(component, null, null) }.getOrDefault(false)
        if (accepted) pendingAt = now
        return if (accepted) tr("أكمل إضافة الويدجت من نافذة النظام", "Complete adding the widget in the system dialog")
        else tr("تعذر طلب الإضافة؛ استخدم قائمة التطبيقات المصغّرة", "Could not request addition; use the widget list")
    }
}
