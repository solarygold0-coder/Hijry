package com.taqwim.ummalqura.appointments

import android.content.Context
import android.content.SharedPreferences
import android.os.UserManager

/** Alarm data must remain available before the first unlock following a restart. */
object AlarmStorage {
    @Synchronized fun prefs(c: Context, name: String): SharedPreferences {
        val app=c.applicationContext
        val device=app.createDeviceProtectedStorageContext()
        if(app.getSystemService(UserManager::class.java).isUserUnlocked) {
            val legacy=app
            // moveSharedPreferencesFrom preserves the saved civil date, time and delivered markers.
            if(legacy.getSharedPreferences(name,Context.MODE_PRIVATE).all.isNotEmpty()) {
                check(device.moveSharedPreferencesFrom(legacy,name)) { "Cannot migrate alarm data" }
            }
        }
        return device.getSharedPreferences(name,Context.MODE_PRIVATE)
    }
}
