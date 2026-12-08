package com.taqwim.ummalqura.weather

import com.taqwim.ummalqura.tr
import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

object WeatherRepository {
    @Synchronized fun refresh(c: Context,force: Boolean=false): WeatherSnapshot {
        check(WeatherStore.enabled(c)) {tr("الطقس غير مفعّل", "Weather is off")}
        val position=WeatherStore.position(c) ?: error(tr("حدد موقعك أولًا", "Set your location first"))
        val now=System.currentTimeMillis();val cached=WeatherStore.snapshot(c)
        if(!force && cached!=null && cached.days.isNotEmpty() && now-cached.fetchedAt in 0..30*60_000L)return cached
        val prefs=WeatherStore.prefs(c)
        if(prefs.getString("lastAttemptPosition",position.key)==position.key && now-prefs.getLong("lastAttempt",0) in 0..14_999L) {
            // A failed attempt must not turn an old/incomplete cache into a successful job.
            return cached?.takeIf {it.days.isNotEmpty() && now-it.fetchedAt in 0..30*60_000L}
                ?: error(tr("انتظر قليلًا ثم أعد التحديث", "Wait a moment, then try again"))
        }
        prefs.edit().putLong("lastAttempt",now).putString("lastAttemptPosition",position.key).commit()
        val coordinates=apiCoordinates(position)
        val url=forecastUrl(position)
        val raw = fetch(c,url, 5_000, 7_000)
        fun locationStillSelected() = WeatherStore.enabled(c) && WeatherStore.position(c)?.key == position.key
        check(locationStillSelected()) { tr("تغيّر إعداد الموقع", "Location setting changed") }
        // Publish the forecast before waiting for the complementary dust model.
        val forecast = WeatherStore.saveForecast(c, raw, position.key, System.currentTimeMillis())
        val airRaw = runCatching {
            fetch(c,URL("https://air-quality-api.open-meteo.com/v1/air-quality?$coordinates&hourly=dust&forecast_days=3&timeformat=unixtime&timezone=auto&domains=cams_global"), 2_500, 3_500)
        }.getOrNull()
        check(locationStillSelected()) { tr("تغيّر إعداد الموقع", "Location setting changed") }
        return if (airRaw == null) forecast else WeatherStore.saveAir(c, position.key, airRaw)
    }
    /**
     * Coordinates sent to Open-Meteo, rounded to two decimals (about 1.1 km).
     * The forecast grid is coarser than that, so precision beyond it only discloses
     * the user's exact location without improving the forecast. The full-precision
     * position stays on the device.
     */
    internal fun apiCoordinates(position: WeatherPosition): String =
        String.format(Locale.ROOT,"latitude=%.2f&longitude=%.2f",position.latitude,position.longitude)
    private fun forecastUrl(position: WeatherPosition): URL {
        val coordinates=apiCoordinates(position)
        return URL("https://api.open-meteo.com/v1/forecast?$coordinates&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m,is_day&hourly=temperature_2m,precipitation_probability,precipitation,weather_code,wind_gusts_10m,visibility&daily=temperature_2m_max,temperature_2m_min,weather_code,precipitation_probability_max&forecast_days=3&timeformat=unixtime&timezone=auto&temperature_unit=celsius&wind_speed_unit=kmh&precipitation_unit=mm")
    }
    fun refreshForNotice(c: Context): WeatherSnapshot {
        check(WeatherStore.enabled(c))
        val position=WeatherStore.position(c) ?: error(tr("حدد موقعك", "Set your location"))
        val raw=fetch(c,forecastUrl(position),2_000,2_000)
        check(!Thread.currentThread().isInterrupted && WeatherStore.enabled(c) && WeatherStore.position(c)?.key==position.key)
        val now = System.currentTimeMillis()
        return WeatherStore.saveForecast(c,raw,position.key,now)
    }
    private fun fetch(c: Context,url: URL,connect: Int,read: Int): String {
        require(com.taqwim.ummalqura.security.WeatherTransport.allowed(url.toURI()))
        val connection=url.openConnection() as HttpURLConnection
        connection.instanceFollowRedirects=false
        connection.setRequestProperty("Accept","application/json")
        connection.connectTimeout=connect;connection.readTimeout=read;connection.setRequestProperty("User-Agent",com.taqwim.ummalqura.appUserAgent(c))
        try {
            check(connection.responseCode==200) {tr("تعذر الاتصال بمصدر الطقس", "Could not reach the weather service")}
            require(connection.contentLengthLong<=2_000_000L)
            return connection.inputStream.use {com.taqwim.ummalqura.security.WeatherTransport.readBounded(it)}
        } finally {connection.disconnect()}
    }
}
