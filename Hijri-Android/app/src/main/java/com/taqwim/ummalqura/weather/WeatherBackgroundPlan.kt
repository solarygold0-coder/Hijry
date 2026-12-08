package com.taqwim.ummalqura.weather

/** Notification preferences never control whether weather data refreshes. */
object WeatherBackgroundPlan {
    const val INTERVAL=30*60_000L
    const val FLEX=10*60_000L
    enum class Action { CANCEL,KEEP,REPLACE }
    data class Scheduled(val interval: Long,val flex: Long,val persisted: Boolean,val anyNetwork: Boolean)
    fun action(weatherEnabled: Boolean,hasPosition: Boolean,existing: Scheduled?): Action = when {
        !weatherEnabled || !hasPosition -> Action.CANCEL
        existing==Scheduled(INTERVAL,FLEX,true,true) -> Action.KEEP
        else -> Action.REPLACE
    }
}
