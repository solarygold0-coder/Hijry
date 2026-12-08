package com.taqwim.ummalqura

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.Executors

class HijriWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) { refreshAll(context, ids) }
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) { refreshAll(context, intArrayOf(id)) }
    override fun onEnabled(context: Context) { requestRefresh(context) }
    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(refreshIntent(context))
    }
    override fun onReceive(context: Context, intent: Intent) {
        when(intent.action) {
            ACTION_REFRESH, ACTION_MANUAL_REFRESH, Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                val pending=goAsync()
                val app=context.applicationContext
                worker.execute {try {runCatching {
                    refreshAll(app)
                    if(intent.action==ACTION_MANUAL_REFRESH && WidgetField.WEATHER in WidgetPreferences.read(app).fields)
                        com.taqwim.ummalqura.weather.WeatherUpdates.requestNow(app)
                }} finally {pending.finish()}}
            }
            else -> super.onReceive(context,intent)
        }
    }
    companion object {
        private val worker=Executors.newSingleThreadExecutor()
        private const val ACTION_MANUAL_REFRESH="com.taqwim.ummalqura.WIDGET_MANUAL_REFRESH"
        private const val ACTION_REFRESH="com.taqwim.ummalqura.WIDGET_REFRESH"
        private fun refreshIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context,51,Intent(context,HijriWidgetProvider::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        fun requestRefresh(context: Context) {
            val manager=AppWidgetManager.getInstance(context)
            if(manager.getAppWidgetIds(ComponentName(context,HijriWidgetProvider::class.java)).isNotEmpty())
                context.sendBroadcast(Intent(context,HijriWidgetProvider::class.java).setAction(ACTION_REFRESH))
        }
        private fun openIntent(c: Context, request: Int, extra: String?=null): PendingIntent {
            val intent=Intent(c,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .setAction("com.taqwim.ummalqura.WIDGET_OPEN_$request")
            if(extra!=null)intent.putExtra(extra,true)
            return PendingIntent.getActivity(c,request,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        internal fun createViews(c: Context, options: WidgetOptions, rows: Map<WidgetField,String>, now: Long=System.currentTimeMillis()): RemoteViews {
            val views=RemoteViews(c.packageName,if(options.darkBackground) R.layout.widget_hijri_dark else R.layout.widget_hijri)
            views.setInt(R.id.widget_root,"setLayoutDirection",if(AppLanguage.isEnglish)View.LAYOUT_DIRECTION_LTR else View.LAYOUT_DIRECTION_RTL)
            views.setInt(R.id.widget_root,"setBackgroundColor",android.graphics.Color.TRANSPARENT)
            for(field in WidgetField.entries) {
                val visible=field in options.fields && rows.containsKey(field)
                views.setViewVisibility(field.viewId,if(visible)View.VISIBLE else View.GONE)
                views.setTextViewText(field.viewId,if(visible)rows[field] else "")
                views.setTextColor(field.viewId,when(field) {
                    WidgetField.WEEKDAY -> android.graphics.Color.rgb(255,228,166)
                    WidgetField.HIJRI -> android.graphics.Color.rgb(188,247,219)
                    else -> android.graphics.Color.WHITE
                })
            }
            val showWeather=WidgetField.WEATHER in options.fields && rows.containsKey(WidgetField.WEATHER)
            views.setViewVisibility(R.id.widget_weather_row,if(showWeather)View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_weather_credit,if(showWeather)View.VISIBLE else View.GONE)
            views.setContentDescription(R.id.widget_weather_credit,tr("مصدر بيانات الطقس: Open-Meteo وCAMS", "Weather data source: Open-Meteo and CAMS"))
            views.setOnClickPendingIntent(R.id.widget_weather_credit,PendingIntent.getActivity(c,58,
                Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://open-meteo.com/")),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            if(showWeather) {
                val symbol=com.taqwim.ummalqura.weather.WeatherArtwork.resource(WidgetContent.weatherSymbol(c,now))
                views.setImageViewResource(R.id.widget_weather_icon,symbol)
                views.setContentDescription(R.id.widget_weather_icon,rows[WidgetField.WEATHER])
            }
            views.setContentDescription(R.id.widget_root,tr("فتح هجري", "Open Hijri"))
            views.setContentDescription(R.id.widget_refresh,tr("تحديث محتوى الويدجت", "Refresh widget content"))
            views.setContentDescription(R.id.widget_settings,tr("تخصيص الويدجت من الإعدادات", "Customize widget in Settings"))
            views.setOnClickPendingIntent(R.id.widget_root,openIntent(c,52))
            for (target in listOf(R.id.widget_weather, R.id.widget_weather_row, R.id.widget_weather_icon))
                views.setOnClickPendingIntent(target,openIntent(c,53,"open_occasions"))
            views.setOnClickPendingIntent(R.id.widget_occasion,openIntent(c,54,"open_occasions"))
            views.setOnClickPendingIntent(R.id.widget_appointment,openIntent(c,55,"open_appointments"))
            views.setOnClickPendingIntent(R.id.widget_settings,openIntent(c,56,"open_settings"))
            views.setOnClickPendingIntent(R.id.widget_refresh,PendingIntent.getBroadcast(c,57,
                Intent(c,HijriWidgetProvider::class.java).setAction(ACTION_MANUAL_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            return views
        }
        fun refreshAll(context: Context, requestedIds: IntArray? = null) {
            val manager=AppWidgetManager.getInstance(context)
            val ids=requestedIds ?: manager.getAppWidgetIds(ComponentName(context,HijriWidgetProvider::class.java))
            val alarms=context.getSystemService(AlarmManager::class.java)
            if(ids.isEmpty()) {alarms.cancel(refreshIntent(context));return}
            val options=WidgetPreferences.read(context)
            val now=System.currentTimeMillis()
            val rows=runCatching {WidgetContent.rows(context,options,now)}.getOrElse {
                options.fields.associateWith {tr("المعلومة غير متاحة", "Information unavailable")}
            }
            val views=createViews(context,options,rows,now)
            ids.forEach {manager.updateAppWidget(it,views)}
            // Retire the previously scheduled widget-specific midnight alarm after upgrade.
            alarms.cancel(refreshIntent(context))
        }
    }
}
