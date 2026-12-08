package com.taqwim.ummalqura.appointments

import com.taqwim.ummalqura.Bilingual

/** Uses the existing persisted sound/vibration fields; no migration changes saved alarms. */
enum class AppointmentAlertMode(private val labelText: Bilingual,val withSound: Boolean,val withVibration: Boolean) {
    SOUND(Bilingual("تنبيه صوتي فقط", "Sound only"),true,false),
    VIBRATION(Bilingual("اهتزاز فقط (بدون صوت)", "Vibration only (no sound)"),false,true),
    SOUND_VIBRATION(Bilingual("اهتزاز وتنبيه صوتي", "Sound and vibration"),true,true),
    NOTICE(Bilingual("صامت (بدون صوت أو اهتزاز)", "Silent (no sound or vibration)"),false,false);

    val label: String get() = labelText.text


    fun applyTo(a: Appointment): Appointment = a.copy(
        sound=if(withSound) a.sound.takeUnless {it=="silent"}.orEmpty() else "silent",
        vibrate=withVibration,
        soundConfirmed=withSound && a.sound!="silent" && a.soundConfirmed,
    )
    companion object {
        fun from(sound: String,vibrate: Boolean): AppointmentAlertMode =
            entries.first {it.withSound==(sound!="silent") && it.withVibration==vibrate}
    }
}
