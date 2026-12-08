package com.taqwim.ummalqura.weather

import com.taqwim.ummalqura.tr
import java.time.*
import kotlin.math.roundToInt

data class WeatherDay(val date: LocalDate,val minimum: Double?,val maximum: Double?,val code: Int?,val rainProbability: Double?)
data class WeatherDust(val time: Long,val amount: Double)
enum class WeatherSymbol { SUN,CLOUD,RAIN,THUNDER,SNOW,DUST,WIND,FOG,UNKNOWN,MOON }
data class WeatherCondition(val title: String,val symbol: WeatherSymbol)
data class TomorrowForecast(val day: WeatherDay,val condition: WeatherCondition,val signals: List<WeatherSignal>) {
    val temperatures: String get()=tr("الصغرى ${day.minimum?.roundToInt() ?: "—"}° • الكبرى ${day.maximum?.roundToInt() ?: "—"}°", "Low ${day.minimum?.roundToInt() ?: "—"}° • High ${day.maximum?.roundToInt() ?: "—"}°")
}
object WeatherForecast {
    fun zone(w: WeatherSnapshot): ZoneId=runCatching {ZoneId.of(w.zoneId)}.getOrDefault(ZoneId.of("Asia/Riyadh"))
    fun dustAt(w: WeatherSnapshot,time: Long): Double? = w.dust.filter {it.time<=time && time-it.time<3*3_600_000L}.maxByOrNull {it.time}?.amount
    // App inference from three independent model variables, not an official warning threshold.
    fun sandstorm(dust: Double?,gust: Double?,visibility: Double?) =
        dust?.let {it>=500}==true && gust?.let {it>=50}==true && visibility?.let {it<1000}==true
    // Default daylight applies to a daily forecast summary, not live conditions.
    // current() always passes the provider's nullable is_day explicitly.
    fun condition(code: Int?,dust: Double?=null,gust: Double?=null,visibility: Double?=null,isDay: Boolean?=true): WeatherCondition = when {
        code in listOf(95,96,99)->WeatherCondition(WeatherPolicy.description(code),WeatherSymbol.THUNDER)
        sandstorm(dust,gust,visibility)->WeatherCondition(tr("مؤشرات عاصفة رملية", "Possible sandstorm"),WeatherSymbol.DUST)
        code in listOf(71,73,75,77,85,86)->WeatherCondition(WeatherPolicy.description(code),WeatherSymbol.SNOW)
        code in listOf(51,53,55,56,57,61,63,65,66,67,80,81,82)->WeatherCondition(WeatherPolicy.description(code),WeatherSymbol.RAIN)
        dust?.let {it>=100}==true->WeatherCondition(tr("غبار محتمل", "Possible dust"),WeatherSymbol.DUST)
        code in listOf(45,48)->WeatherCondition(tr("ضباب", "Fog"),WeatherSymbol.FOG)
        gust?.let {it>=50}==true->WeatherCondition(tr("رياح قوية", "Strong winds"),WeatherSymbol.WIND)
        code in listOf(2,3)->WeatherCondition(WeatherPolicy.description(code),WeatherSymbol.CLOUD)
        code in listOf(0,1)->WeatherCondition(WeatherPolicy.description(code),when(isDay) {
            true->WeatherSymbol.SUN;false->WeatherSymbol.MOON;null->WeatherSymbol.UNKNOWN
        })
        else->WeatherCondition(tr("الحالة غير متوفرة", "Conditions unavailable"),WeatherSymbol.UNKNOWN)
    }
    fun current(w: WeatherSnapshot,now: Long): WeatherCondition {
        if(!w.fresh(now) || now-w.currentAt !in -300_000L..90*60_000L)return condition(null)
        val hour=w.hours.filter {it.time<=now && now-it.time<3_600_000L}.maxByOrNull {it.time}
        return condition(w.code,dustAt(w,now),hour?.gust ?: w.wind,hour?.visibility,isDay=w.isDay)
    }
    fun today(w: WeatherSnapshot, now: Long, cachedNotice: Boolean = false): WeatherDay? {
        if (if (cachedNotice) !WeatherPolicy.usableForHazards(w,now) else !w.fresh(now)) return null
        val date=Instant.ofEpochMilli(now).atZone(zone(w)).toLocalDate()
        return w.days.firstOrNull {it.date==date}
    }
    const val NOTICE_MAX_AGE=12*3_600_000L
    fun usableForNotice(w: WeatherSnapshot,now: Long)=w.fetchedAt<=now+300_000L && now-w.fetchedAt<=NOTICE_MAX_AGE
    fun tomorrow(w: WeatherSnapshot,now: Long,cachedNotice: Boolean=false): TomorrowForecast? {
        if(if(cachedNotice)!usableForNotice(w,now) else !w.fresh(now))return null
        val zone=zone(w);val target=Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1)
        val day=w.days.firstOrNull {it.date==target && it.minimum!=null && it.maximum!=null} ?: return null
        val hours=w.hours.filter {Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate()==target}
        val signals=WeatherPolicy.evaluateHours(w,hours)
        // Select the hour with strongest dust indicators, not unrelated daily maxima.
        val storm=hours.firstOrNull {sandstorm(dustAt(w,it.time),it.gust,it.visibility)}
        val dust=hours.mapNotNull {dustAt(w,it.time)}.maxOrNull()
        val condition=if(storm!=null)condition(day.code,dustAt(w,storm.time),storm.gust,storm.visibility)
            else condition(day.code,dust)
        return TomorrowForecast(day,condition,signals)
    }
    fun due(w: WeatherSnapshot,now: Long,minute: Int,lastDate: String?,cachedNotice: Boolean=false): TomorrowForecast? {
        if(minute !in 0..1439)return null
        val local=Instant.ofEpochMilli(now).atZone(zone(w))
        if(local.hour*60+local.minute<minute)return null
        return tomorrow(w,now,cachedNotice)?.takeIf {it.day.date.toString()!=lastDate}
    }
}
