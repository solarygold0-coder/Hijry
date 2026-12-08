package com.taqwim.ummalqura

import android.content.Context
import com.taqwim.ummalqura.appointments.*
import com.taqwim.ummalqura.weather.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

internal enum class WidgetField(val key: String, val viewId: Int) {
    WEEKDAY("weekday", R.id.widget_weekday),
    HIJRI("hijri", R.id.widget_hijri_date),
    GREGORIAN("gregorian", R.id.widget_gregorian_date),
    WEATHER("weather", R.id.widget_weather),
    OCCASION("occasion", R.id.widget_occasion),
    APPOINTMENT("appointment", R.id.widget_appointment);
    val label: String get() = when(this) {
        WEEKDAY -> tr("اسم اليوم", "Day of the week")
        HIJRI -> tr("التاريخ الهجري", "Hijri date")
        GREGORIAN -> tr("التاريخ الميلادي", "Gregorian date")
        WEATHER -> tr("الطقس ودرجة الحرارة", "Weather and temperature")
        OCCASION -> tr("أقرب مناسبة والمدة المتبقية", "Next occasion and days left")
        APPOINTMENT -> tr("أقرب موعد ووقته", "Next appointment and time")
    }
}
internal data class WidgetOptions(
    val fields: Set<WidgetField> = setOf(WidgetField.WEEKDAY, WidgetField.HIJRI, WidgetField.GREGORIAN),
    val city: Boolean = true,
    val darkBackground: Boolean = false,
)
internal object WidgetPreferences {
    private fun prefs(c: Context) = c.getSharedPreferences("widget_content", Context.MODE_PRIVATE)
    fun read(c: Context): WidgetOptions {
        val p=prefs(c)
        val keys=p.getStringSet("fields",null)
        val fields=keys?.let { saved -> WidgetField.entries.filter {it.key in saved}.toSet() }
        return WidgetOptions(fields?.takeIf {it.isNotEmpty()} ?: WidgetOptions().fields,
            p.getBoolean("city",true),p.getBoolean("dark_background",false))
    }
    fun save(c: Context, value: WidgetOptions): Boolean {
        if(value.fields.isEmpty())return false
        val saved=prefs(c).edit().putStringSet("fields",value.fields.map {it.key}.toSet())
            .putBoolean("city",value.city).putBoolean("dark_background",value.darkBackground).commit()
        if(saved)HijriWidgetProvider.requestRefresh(c)
        return saved
    }
}
internal object WidgetContent {
    fun weatherSymbol(c: Context,now: Long=System.currentTimeMillis()): WeatherSymbol {
        if(!WeatherStore.enabled(c))return WeatherSymbol.UNKNOWN
        val w=WeatherStore.snapshot(c) ?: return WeatherSymbol.UNKNOWN
        return if (weatherIsFresh(w, now)) WeatherForecast.current(w,now).symbol else WeatherSymbol.UNKNOWN
    }
    private fun weatherIsFresh(w: com.taqwim.ummalqura.weather.WeatherSnapshot, now: Long) =
        w.fresh(now) && now-w.currentAt in -300_000L..90*60_000L
    fun weatherText(c: Context, now: Long, city: Boolean): String {
        if(!WeatherStore.enabled(c))return tr("الطقس: فعّله من إعدادات الطقس", "Weather: enable in weather settings")
        val w=WeatherStore.snapshot(c) ?: return tr("الطقس: بانتظار البيانات", "Weather: waiting for data")
        if(!weatherIsFresh(w, now))return tr("الطقس: البيانات قديمة — افتح التطبيق للتحديث", "Weather: outdated — open app to update")
        val place=if(city)WeatherStore.position(c)?.displayCity?.let {"$it · "}.orEmpty() else ""
        val temp=w.temperature?.takeIf {it.isFinite()}?.roundToInt()?.let {"$it° · "}.orEmpty()
        val locationNote=if(!PreciseWeatherLocation.allowed(c))tr("موقع محفوظ · ", "Saved location · ") else ""
        return locationNote+place+temp+WeatherForecast.current(w,now).title
    }
    fun rows(c: Context, options: WidgetOptions, now: Long=System.currentTimeMillis()): Map<WidgetField,String> {
        val date=Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        val arabic=!AppLanguage.isEnglish && c.getSharedPreferences("settings",0).getBoolean("arabic_digits",false)
        val result=linkedMapOf<WidgetField,String>()
        val calendar=CoreCal(c.assets.open("ummalqura.bin"))
        for(field in WidgetField.entries.filter {it in options.fields}) {
            val text=runCatching {when(field) {
                WidgetField.WEEKDAY -> domain(calendar.weekday(date))
                WidgetField.HIJRI -> {
                    val h=calendar.hijri(date)
                    "${h[2]} ${domain(CoreCal.H[h[1]-1])} (${h[1]}) ${h[0]}"+tr(" هـ", " AH")
                }
                WidgetField.GREGORIAN -> "${date.dayOfMonth} ${domain(CoreCal.G[date.monthValue-1])} (${date.monthValue}) ${date.year}"+tr(" م", " CE")
                WidgetField.WEATHER -> weatherText(c,now,options.city)
                WidgetField.OCCASION -> {
                    Cal.initialize(c.assets.open("ummalqura.bin"))
                    val hidden=OccasionPreferences.hidden(c)
                    val next=Cal.upcoming(date,400,OccasionPreferences.schoolCalendar(c),OccasionPreferences.billDays(c))
                        .firstOrNull {it.id !in hidden}
                    next?.let {domain(it.name)+" · "+daysLeft(date,it.date)} ?: tr("لا توجد مناسبة قادمة", "No upcoming occasion")
                }
                WidgetField.APPOINTMENT -> {
                    val next=AppointmentStore.all(c).mapNotNull {a ->
                        runCatching {AppointmentTimes.nextEvent(a,now,ZoneId.systemDefault(),calendar)}.getOrNull()?.let {a.title to it}
                    }.minByOrNull {it.second}
                    next?.let {
                        val at=Instant.ofEpochMilli(it.second).atZone(ZoneId.systemDefault())
                        val day=if(at.toLocalDate()==date)tr("اليوم", "Today") else at.format(DateTimeFormatter.ofPattern("d/M",AppLanguage.locale))
                        it.first+" · "+day+" · "+AppointmentClock.label(at.hour*60+at.minute)
                    } ?: tr("لا يوجد موعد قادم", "No upcoming appointment")
                }
            }}.getOrElse {tr("المعلومة غير متاحة", "Information unavailable")}
            result[field]=WidgetDates.digits(text,arabic)
        }
        return result
    }
    private fun daysLeft(today: LocalDate, date: LocalDate): String {
        val days=ChronoUnit.DAYS.between(today,date)
        return if(days==0L)tr("اليوم", "Today") else tr("باقي $days يوم", "$days days left")
    }
}
