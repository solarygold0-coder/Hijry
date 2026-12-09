package app.hijry.plus.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.hijry.plus.HijriPlusApp
import app.hijry.plus.MainActivity
import app.hijry.plus.R
import app.hijry.plus.core.ArabicText
import java.time.LocalDate
import java.time.ZoneId

/** Home-screen widget: weekday, Hijri date and Gregorian date. */
class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        render(context, manager, ids)
    }

    override fun onEnabled(context: Context) = scheduleMidnight(context)

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(midnightIntent(context))
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))
            if (ids.isNotEmpty()) render(context, manager, ids)
        }

        private fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val app = HijriPlusApp.of(context)
            val today = LocalDate.now()
            val ar = app.settings.arabicDigits
            val h = app.calendar.toHijri(today)
            val open = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val views = RemoteViews(context.packageName, R.layout.widget_today).apply {
                setTextViewText(R.id.widget_weekday, ArabicText.weekday(today.dayOfWeek))
                setTextViewText(R.id.widget_day, ArabicText.digits(h.day.toString(), ar))
                setTextViewText(R.id.widget_month, ArabicText.digits("${ArabicText.hijriMonths[h.month - 1]} ${h.year} هـ", ar))
                setTextViewText(R.id.widget_gregorian, ArabicText.gregorian(today, ar))
                setOnClickPendingIntent(R.id.widget_root, open)
            }
            manager.updateAppWidget(ids, views)
            scheduleMidnight(context)
        }

        /** An inexact alarm just after midnight redraws the widget for the new day; it needs no permission. */
        private fun scheduleMidnight(context: Context) {
            val next = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 30_000
            context.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, next, midnightIntent(context))
        }

        private fun midnightIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 1,
            Intent(context, DayChangeReceiver::class.java).setAction(ACTION_NEW_DAY),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        const val ACTION_NEW_DAY = "app.hijry.plus.NEW_DAY"
    }
}

/** Redraws the widget when the day, the clock or the time zone changes. */
class DayChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = TodayWidget.refreshAll(context)
}
