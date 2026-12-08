package com.taqwim.ummalqura.weather

import org.json.JSONObject

object WeatherAirJson {
    fun attach(snapshot: WeatherSnapshot,raw: String?): WeatherSnapshot {
        if(raw==null)return snapshot
        val values=runCatching {
            val o=JSONObject(raw);require(!o.optBoolean("error",false))
            val h=o.getJSONObject("hourly");val time=h.getJSONArray("time");val dust=h.getJSONArray("dust")
            require(time.length() in 1..400)
            (0 until time.length()).mapNotNull {i->
                if(time.isNull(i) || dust.isNull(i))return@mapNotNull null
                val t=time.optDouble(i,Double.NaN);val d=dust.optDouble(i,Double.NaN)
                if(!t.isFinite() || t !in 0.0..7_258_118_400.0 || !d.isFinite() || d !in 0.0..100_000.0)null
                else WeatherDust((t*1000).toLong(),d)
            }
        }.getOrDefault(emptyList())
        return snapshot.copy(dust=values)
    }
}
