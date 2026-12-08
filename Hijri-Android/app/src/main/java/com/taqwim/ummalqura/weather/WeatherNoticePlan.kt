package com.taqwim.ummalqura.weather

import java.time.*

object WeatherNoticePlan {
    const val RETRY=30*60_000L
    fun next(now: Instant,zone: ZoneId,minute: Int,lastDate: String?,lastAttempt: Long=0): Instant {
        require(minute in 0..1439)
        val today=now.atZone(zone).toLocalDate()
        val due=today.atTime(minute/60,minute%60).atZone(zone).toInstant()
        if(now<due)return due
        val nextDay=today.plusDays(1).atTime(minute/60,minute%60).atZone(zone).toInstant()
        if(lastDate==today.plusDays(1).toString())return nextDay
        val retry=maxOf(now.plusSeconds(30),Instant.ofEpochMilli(lastAttempt.coerceAtMost(now.toEpochMilli())).plusMillis(RETRY))
        return if(retry.atZone(zone).toLocalDate()==today)retry else nextDay
    }
}
