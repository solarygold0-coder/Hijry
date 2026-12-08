package com.taqwim.ummalqura.weather
import android.content.Context
import org.json.JSONObject

object WeatherStore {
    private const val FILE="weather_cache.json"
    fun prefs(c: Context)=c.getSharedPreferences("weather",Context.MODE_PRIVATE)
    fun enabled(c: Context)=prefs(c).getBoolean("enabled",false)
    fun position(c: Context): WeatherPosition?=runCatching {
        val p=prefs(c);if(!p.contains("latitude"))return null
        val lat=p.getString("latitude",null)!!.toDouble();val lon=p.getString("longitude",null)!!.toDouble()
        require(lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0)
        WeatherPosition(lat,lon,p.getFloat("accuracy",0f),p.getLong("fixedAt",0),p.getString("city","موقعك المحدد")!!)
    }.getOrNull()
    @Synchronized fun savePosition(c: Context,p: WeatherPosition): Boolean = prefs(c).edit()
        .putString("latitude",p.latitude.toString()).putString("longitude",p.longitude.toString()).putFloat("accuracy",p.accuracy)
        .putLong("fixedAt",p.fixedAt).putString("city",p.city).putBoolean("enabled",true).commit()
    @Synchronized fun save(c: Context,raw: String,positionKey: String,fetchedAt: Long,airRaw: String?=null): WeatherSnapshot {
        val data=WeatherAirJson.attach(WeatherJson.parse(raw,fetchedAt,positionKey),airRaw)
        val file=android.util.AtomicFile(java.io.File(c.noBackupFilesDir,FILE));val output=file.startWrite()
        try {
            output.write(JSONObject().put("raw",raw).put("position",positionKey).put("fetchedAt",fetchedAt).put("airRaw",airRaw ?: JSONObject.NULL).toString().toByteArray(Charsets.UTF_8))
            file.finishWrite(output)
            prefs(c).edit().putLong("cache_updated_at",fetchedAt).apply()
            com.taqwim.ummalqura.HijriWidgetProvider.requestRefresh(c)
        } catch(e: Exception) {file.failWrite(output);throw e}
        return data
    }
    @Synchronized fun saveForecast(c: Context,raw: String,positionKey: String,fetchedAt: Long): WeatherSnapshot {
        check(enabled(c) && position(c)?.key==positionKey) { "Weather location changed" }
        val air=runCatching {
            val file=android.util.AtomicFile(java.io.File(c.noBackupFilesDir,FILE))
            val old=JSONObject(file.openRead().use {it.readBytes().toString(Charsets.UTF_8)})
            old.optString("airRaw").takeIf {old.optString("position")==positionKey && it!="null" && it.isNotBlank()}
        }.getOrNull()
        return save(c,raw,positionKey,fetchedAt,air)
    }
    // The air request completes after the forecast and may overlap a notice refresh or
    // a location change. Merge into the current forecast under the same store lock.
    @Synchronized fun saveAir(c: Context,positionKey: String,airRaw: String): WeatherSnapshot {
        check(enabled(c) && position(c)?.key==positionKey) { "Weather location changed" }
        val file=android.util.AtomicFile(java.io.File(c.noBackupFilesDir,FILE))
        val current=JSONObject(file.openRead().use {it.readBytes().toString(Charsets.UTF_8)})
        check(current.getString("position")==positionKey) { "Weather cache location changed" }
        return save(c,current.getString("raw"),positionKey,current.getLong("fetchedAt"),airRaw)
    }
    @Synchronized fun snapshot(c: Context): WeatherSnapshot?=runCatching {
        val text=android.util.AtomicFile(java.io.File(c.noBackupFilesDir,FILE)).openRead().use {it.readBytes().toString(Charsets.UTF_8)}
        val o=JSONObject(text)
        WeatherAirJson.attach(WeatherJson.parse(o.getString("raw"),o.getLong("fetchedAt"),o.getString("position")),o.optString("airRaw").takeUnless {it=="null" || it.isBlank()}).takeIf {it.positionKey==position(c)?.key}
    }.getOrNull()
}
