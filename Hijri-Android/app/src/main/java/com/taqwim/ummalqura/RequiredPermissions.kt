package com.taqwim.ummalqura

data class RequiredPermissions(val notifications: Boolean,val exactAlarms: Boolean,val preciseLocation: Boolean=true) {
    val alarmReady: Boolean get() = notifications && exactAlarms
    val ready: Boolean get() = alarmReady && preciseLocation
}
