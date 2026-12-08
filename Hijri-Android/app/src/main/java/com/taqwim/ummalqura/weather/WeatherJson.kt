package com.taqwim.ummalqura.weather
import org.json.JSONObject
import org.json.JSONArray

object WeatherJson {
    private fun number(o: JSONObject,key: String,range: ClosedFloatingPointRange<Double>): Double? =
        if(o.isNull(key))null else o.optDouble(key,Double.NaN).takeIf {it.isFinite() && it in range}
    private fun number(a: JSONArray?,index: Int,range: ClosedFloatingPointRange<Double>): Double? =
        if(a==null || a.isNull(index))null else a.optDouble(index,Double.NaN).takeIf {it.isFinite() && it in range}
    private fun epoch(value: Double?): Long?=value?.takeIf {it in 0.0..7_258_118_400.0}?.let {(it*1000).toLong()}
    fun parse(raw: String,fetchedAt: Long,positionKey: String): WeatherSnapshot {
        val root=JSONObject(raw);require(!root.optBoolean("error",false))
        val current=root.getJSONObject("current"); val hourly=root.getJSONObject("hourly");val times=hourly.getJSONArray("time")
        require(times.length() in 1..400)
        val daily=root.optJSONObject("daily")
        val zone=runCatching {java.time.ZoneId.of(root.optString("timezone","Asia/Riyadh"))}.getOrDefault(java.time.ZoneId.of("Asia/Riyadh"))
        val dayTimes=daily?.optJSONArray("time")
        val days=(0 until minOf(dayTimes?.length() ?: 0,14)).mapNotNull {i->
            val time=epoch(number(dayTimes,i,0.0..7_258_118_400.0)) ?: return@mapNotNull null
            WeatherDay(java.time.Instant.ofEpochMilli(time).atZone(zone).toLocalDate(),
                number(daily?.optJSONArray("temperature_2m_min"),i,-100.0..70.0),
                number(daily?.optJSONArray("temperature_2m_max"),i,-100.0..70.0),
                number(daily?.optJSONArray("weather_code"),i,0.0..99.0)?.toInt(),
                number(daily?.optJSONArray("precipitation_probability_max"),i,0.0..100.0))
        }
        fun column(name: String)=hourly.optJSONArray(name)
        val temperature=column("temperature_2m");val probability=column("precipitation_probability");val rain=column("precipitation")
        val code=column("weather_code");val gust=column("wind_gusts_10m");val visibility=column("visibility")
        val hours=(0 until times.length()).mapNotNull {index->
            val time=epoch(number(times,index,0.0..7_258_118_400.0)) ?: return@mapNotNull null
            WeatherHour(time,number(temperature,index,-100.0..70.0),number(probability,index,0.0..100.0),number(rain,index,0.0..1000.0),
                number(code,index,0.0..99.0)?.toInt(),number(gust,index,0.0..400.0),number(visibility,index,0.0..1_000_000.0))
        }
        require(hours.isNotEmpty())
        // Missing or malformed provider metadata is unknown, never guessed from device time.
        val dayFlag=current.opt("is_day")
        val isDay=when {
            dayFlag is Number && dayFlag.toDouble()==1.0 -> true
            dayFlag is Number && dayFlag.toDouble()==0.0 -> false
            else -> null
        }
        return WeatherSnapshot(fetchedAt,epoch(number(current,"time",0.0..7_258_118_400.0)) ?: error("Missing weather time"),positionKey,
            number(current,"temperature_2m",-100.0..70.0),number(current,"apparent_temperature",-120.0..90.0),
            number(current,"relative_humidity_2m",0.0..100.0),number(current,"wind_speed_10m",0.0..400.0),number(current,"weather_code",0.0..99.0)?.toInt(),
            number(daily?.optJSONArray("temperature_2m_max"),0,-100.0..70.0),number(daily?.optJSONArray("temperature_2m_min"),0,-100.0..70.0),hours,days,zone.id,isDay=isDay)
    }
}
