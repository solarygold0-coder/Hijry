package com.taqwim.ummalqura.weather

import com.taqwim.ummalqura.tr
import com.taqwim.ummalqura.domain
import com.taqwim.ummalqura.Bilingual
import java.util.Locale

data class WeatherPosition(val latitude: Double,val longitude: Double,val accuracy: Float,val fixedAt: Long,val city: String="موقعك المحدد") {
    val displayCity: String get() = domain(city)
    val key: String get()=String.format(Locale.ROOT,"%.2f,%.2f",latitude,longitude)
}
data class WeatherHour(val time: Long,val temperature: Double?,val probability: Double?,val precipitation: Double?,val code: Int?,val gust: Double?,val visibility: Double?)
data class WeatherSnapshot(val fetchedAt: Long,val currentAt: Long,val positionKey: String,val temperature: Double?,val feelsLike: Double?,val humidity: Double?,val wind: Double?,val code: Int?,val maximum: Double?,val minimum: Double?,val hours: List<WeatherHour>,val days: List<WeatherDay> = emptyList(),val zoneId: String = "Asia/Riyadh",val dust: List<WeatherDust> = emptyList(),val isDay: Boolean? = null) {
    fun fresh(now: Long)=fetchedAt<=now+300_000L && now-fetchedAt<=90*60_000L
}
enum class WeatherRisk(private val titleText: Bilingual) {
    RAIN(Bilingual("أمطار متوقعة", "Rain expected")),THUNDER(Bilingual("عواصف رعدية متوقعة", "Thunderstorms expected")),WIND(Bilingual("هبات رياح قوية متوقعة", "Strong wind gusts expected")),
    HEAT(Bilingual("حرارة مرتفعة متوقعة", "High temperatures expected")),COLD(Bilingual("برودة شديدة متوقعة", "Very cold conditions expected")),FOG(Bilingual("ضباب أو تدنّي رؤية متوقع", "Fog or poor visibility expected")),SNOW(Bilingual("ثلوج متوقعة", "Snow expected")),DUST(Bilingual("غبار متوقع", "Dust expected")),SANDSTORM(Bilingual("مؤشرات عاصفة رملية متوقعة", "Possible sandstorm expected"));

    val title: String get() = titleText.text

}
data class WeatherSignal(val risk: WeatherRisk,val time: Long)
object WeatherPolicy {
    fun validPosition(latitude: Double,longitude: Double,accuracy: Float,ageMillis: Long): Boolean =
        latitude.isFinite() && longitude.isFinite() && latitude in -90.0..90.0 && longitude in -180.0..180.0 &&
            accuracy.isFinite() && accuracy>0 && accuracy<=50_000 && ageMillis in 0..600_000
    private const val HAZARD_CACHE_MAX_AGE = 6 * 3_600_000L
    fun usableForHazards(snapshot: WeatherSnapshot, now: Long): Boolean =
        snapshot.fetchedAt <= now + 300_000L && now - snapshot.fetchedAt <= HAZARD_CACHE_MAX_AGE &&
            snapshot.hours.any { it.time in (now - 3_600_000L)..(now + 6 * 3_600_000L) }

    fun evaluate(snapshot: WeatherSnapshot, now: Long, cachedNotice: Boolean = false): List<WeatherSignal> {
        if (if (cachedNotice) !usableForHazards(snapshot, now) else !snapshot.fresh(now)) return emptyList()
        return evaluateHours(snapshot,snapshot.hours.filter {it.time>=now-3_600_000 && it.time<=now+6*3_600_000})
    }
    fun evaluateHours(snapshot: WeatherSnapshot,hours: List<WeatherHour>): List<WeatherSignal> {
        val signals=mutableListOf<WeatherSignal>()
        for(h in hours.sortedBy {it.time}) {
            fun add(risk: WeatherRisk,condition: Boolean) {if(condition && signals.none {it.risk==risk})signals.add(WeatherSignal(risk,h.time))}
            add(WeatherRisk.RAIN,h.code in listOf(51,53,55,56,57,61,63,65,66,67,80,81,82) || ((h.precipitation ?: 0.0)>=0.2 && (h.probability ?: -1.0)>=60))
            add(WeatherRisk.THUNDER,h.code in listOf(95,96,99))
            add(WeatherRisk.WIND,(h.gust ?: 0.0)>=50)
            add(WeatherRisk.HEAT,h.temperature?.let {it>=40}==true)
            add(WeatherRisk.COLD,h.temperature?.let {it<=3}==true)
            add(WeatherRisk.FOG,h.code in listOf(45,48) || h.visibility?.let {it<1000}==true)
            add(WeatherRisk.SNOW,h.code in listOf(71,73,75,77,85,86))
            val dust=WeatherForecast.dustAt(snapshot,h.time)
            val storm=WeatherForecast.sandstorm(dust,h.gust,h.visibility)
            add(WeatherRisk.SANDSTORM,storm)
            add(WeatherRisk.DUST,!storm && dust?.let {it>=100}==true)
        }
        return signals
    }
    // Only current conditions belong on the card; future risks stay in notifications.
    fun currentPhenomena(snapshot: WeatherSnapshot,now: Long): List<String> {
        if(!snapshot.fresh(now) || snapshot.currentAt>now+300_000L || now-snapshot.currentAt>90*60_000L)return emptyList()
        return buildList {
            if(snapshot.code in listOf(2,3,45,48,51,53,55,56,57,61,63,65,66,67,71,73,75,77,80,81,82,85,86,95,96,99))add(description(snapshot.code))
            if(snapshot.wind?.let {it>=50}==true)add(tr("رياح قوية", "Strong winds"))
            if(snapshot.temperature?.let {it>=40}==true)add(tr("حرارة مرتفعة", "High temperatures"))
            if(snapshot.temperature?.let {it<=3}==true)add(tr("برودة شديدة", "Very cold"))
        }
    }
    fun mayNotify(lastSent: Long,now: Long)=lastSent==0L || now-lastSent>=6*3_600_000L
    fun description(code: Int?): String=when(code) {
        0->tr("صافٍ", "Clear");1->tr("غالبًا صافٍ", "Mostly clear");2->tr("غائم جزئيًا", "Partly cloudy");3->tr("غائم", "Cloudy");45,48->tr("ضباب", "Fog");51,53,55->tr("رذاذ", "Drizzle");56,57->tr("رذاذ متجمّد", "Freezing drizzle")
        61,63,65->tr("أمطار", "Rain");66,67->tr("مطر متجمّد", "Freezing rain");71,73,75,77->tr("ثلوج", "Snow");80,81,82->tr("زخات مطر", "Rain showers");85,86->tr("زخات ثلج", "Snow showers")
        95->tr("عواصف رعدية", "Thunderstorms");96,99->tr("عواصف رعدية مع بَرَد", "Thunderstorms with hail");else->tr("الحالة غير متوفرة", "Conditions unavailable")
    }
}
