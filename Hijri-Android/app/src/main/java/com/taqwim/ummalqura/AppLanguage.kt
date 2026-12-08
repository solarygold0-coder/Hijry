package com.taqwim.ummalqura

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import java.util.Locale

internal enum class AppLanguage(val tag: String, val nativeName: String) {
    ARABIC("ar", "العربية"),
    ENGLISH("en", "English");

    val locale: Locale get() = Locale.forLanguageTag(tag)

    companion object {
        @Volatile var current: AppLanguage = ARABIC
            private set

        val isEnglish: Boolean get() = current == ENGLISH
        val locale: Locale get() = current.locale

        private fun preferences(context: Context) = context.createDeviceProtectedStorageContext()
            .getSharedPreferences("app_language", Context.MODE_PRIVATE)

        fun initialize(context: Context) {
            val tag = preferences(context).getString("language", null)
            current = entries.firstOrNull { it.tag == tag } ?: ARABIC
        }

        fun select(context: Context, language: AppLanguage): Boolean {
            if (current == language) return true
            if (!preferences(context).edit().putString("language", language.tag).commit()) return false
            current = language
            return true
        }

        /** Native controls and dialogs use the same locale as Compose. */
        fun localizedContext(context: Context): Context {
            val config = Configuration(context.resources.configuration)
            config.setLocale(locale)
            return context.createConfigurationContext(config)
        }
    }
}

class HijriApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Install before any receiver, job or service runs so background crashes are kept too.
        CrashReporter.install(this)
        AppLanguage.initialize(this)
    }
}

internal fun tr(arabic: String, english: String): String {
    return if(AppLanguage.isEnglish)english else arabic
}

internal data class Bilingual(val arabic: String, val english: String) {
    val text: String get() = tr(arabic, english)
}
