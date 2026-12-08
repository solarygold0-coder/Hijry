package com.taqwim.ummalqura

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.UserManager
import android.util.Log
import java.util.concurrent.Executors

internal object LauncherShortcuts {
    const val TODAY = "com.taqwim.ummalqura.shortcut.TODAY"
    const val ADD_APPOINTMENT = "com.taqwim.ummalqura.shortcut.ADD_APPOINTMENT"
    const val OCCASIONS = "com.taqwim.ummalqura.shortcut.OCCASIONS"
    const val SETTINGS = "com.taqwim.ummalqura.shortcut.SETTINGS"

    private data class Entry(val id: String, val action: String, val icon: Int, val label: Bilingual)

    // Fresh IDs avoid clashes with pinned copies of the previous immutable manifest shortcuts.
    // The intent actions stay the same so the existing navigation paths are reused.
    private val entries = listOf(
        Entry("quick_today", TODAY, R.drawable.ic_calendar, Bilingual("تاريخ اليوم", "Today")),
        Entry("quick_appointment", ADD_APPOINTMENT, R.drawable.ic_appointment_clock, Bilingual("إضافة موعد", "Add appointment")),
        Entry("quick_occasions", OCCASIONS, R.drawable.ic_star, Bilingual("المناسبات", "Events")),
        Entry("quick_settings", SETTINGS, R.drawable.ic_settings, Bilingual("الإعدادات", "Settings")),
    )

    private val worker = Executors.newSingleThreadExecutor()

    fun refreshAsync(context: Context, finished: () -> Unit = {}) {
        val app = context.applicationContext
        worker.execute {
            try {
                runCatching { refresh(app) }
                    .onFailure { Log.w("HijriShortcuts", "Could not refresh launcher shortcuts", it) }
            } finally {
                finished()
            }
        }
    }

    /** Called off the UI thread. If a launcher rate limit applies, the next resume can retry. */
    fun refresh(context: Context) {
        if (!context.getSystemService(UserManager::class.java).isUserUnlocked) return
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return
        val activity = ComponentName(context, MainActivity::class.java)
        val manifestCount = manager.manifestShortcuts.count { it.activity == activity }
        val capacity = (manager.maxShortcutCountPerActivity - manifestCount).coerceAtLeast(0)
        val language = AppLanguage.current
        val desired = entries.take(capacity).mapIndexed { rank, entry ->
            val label = if (language == AppLanguage.ENGLISH) entry.label.english else entry.label.arabic
            ShortcutInfo.Builder(context, entry.id)
                .setActivity(activity)
                .setShortLabel(label)
                .setIcon(Icon.createWithResource(context, entry.icon))
                .setRank(rank)
                .setIntent(Intent(context, MainActivity::class.java).setAction(entry.action))
                .build()
        }
        val current = manager.dynamicShortcuts.associateBy { it.id }
        if (current.size == desired.size && desired.all { next ->
            current[next.id]?.let { old ->
                old.shortLabel.toString() == next.shortLabel.toString() &&
                    old.intent?.action == next.intent?.action && old.rank == next.rank
            } == true
        }) return

        manager.setDynamicShortcuts(desired)
    }
}

/** Refresh the menu after an update, also when the app has not yet been opened again. */
class LauncherShortcutsUpgradeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        LegacyDateNotification.remove(context)
        val pending = goAsync()
        LauncherShortcuts.refreshAsync(context) { pending.finish() }
    }
}
