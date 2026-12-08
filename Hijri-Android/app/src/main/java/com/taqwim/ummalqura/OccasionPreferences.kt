package com.taqwim.ummalqura
import android.content.Context
import com.taqwim.ummalqura.appointments.AlarmStorage
import org.json.JSONArray
internal const val FASTING_KEY="fasting"
object OccasionPreferences {
    fun prefs(c: Context)=AlarmStorage.prefs(c,"occasion_preferences")
    fun schoolCalendar(c: Context)=runCatching {
        SchoolCalendar.valueOf(prefs(c).getString("school_calendar",SchoolCalendar.GENERAL.name)!!)
    }.getOrDefault(SchoolCalendar.GENERAL)
    fun saveSchoolCalendar(c: Context,value: SchoolCalendar)=prefs(c).edit().putString("school_calendar",value.name).commit()
    fun billDays(c: Context): Map<BillKind,Int?> = BillKind.entries.associateWith {kind->
        val p=prefs(c).all
        if(!(p["${kind.name}_bill_enabled"] as? Boolean ?: (kind.defaultDay!=null)))null
        else (p["${kind.name}_bill_day"] as? Int ?: kind.defaultDay ?: 0).takeIf {it in 1..31}
    }
    fun saveBill(c: Context,kind: BillKind,day: Int,enabled: Boolean)=prefs(c).edit()
        .putInt("${kind.name}_bill_day",day.coerceIn(1,31)).putBoolean("${kind.name}_bill_enabled",enabled).commit()
    fun hidden(c: Context): Set<String> = (prefs(c).all["hidden_events"] as? Set<*>)?.filterIsInstance<String>()?.toSet() ?: emptySet()
    // One notification choice is shared by event customization and the fasting editor.
    // Until the first new save, preserve the notification choice from older releases.
    fun fastingNotifications(c: Context): Boolean = prefs(c).all["fasting_notifications"] as? Boolean
        ?: (FastingStore.prefs(c).all["notifications"] as? Boolean ?: true)
    fun muted(c: Context): Set<String> {
        val base=(prefs(c).all["muted_events"] as? Set<*>)?.filterIsInstance<String>()?.toSet() ?: emptySet()
        return if(fastingNotifications(c))base-FASTING_KEY else base+FASTING_KEY
    }
    @Synchronized fun saveEvent(c: Context,id: String,visible: Boolean,notify: Boolean): Boolean {
        val hidden=hidden(c).toMutableSet().apply {if(visible)remove(id) else add(id)}
        val muted=muted(c).toMutableSet().apply {if(notify)remove(id) else add(id)}
        val editor=prefs(c).edit().putStringSet("hidden_events",hidden).putStringSet("muted_events",muted)
        if(id==FASTING_KEY)editor.putBoolean("fasting_notifications",notify)
        val saved=editor.commit()
        if(saved && id==FASTING_KEY) {
            if(!notify)FastingReminders.cancel(c)
        }
        if(saved && !notify)runCatching {
            val nm=c.getSystemService(android.app.NotificationManager::class.java)
            nm.activeNotifications.filter {it.tag?.startsWith("occasion:$id|")==true || (id==STUDY_KEY && it.tag?.startsWith("study:")==true)}.forEach {nm.cancel(it.tag,it.id)}
        }
        return saved
    }
    fun enabled(c: Context)=(prefs(c).all["enabled"] as? Boolean ?: true)
    fun minute(c: Context)=(prefs(c).all["minute"] as? Int ?: 540).coerceIn(0,1439)
    fun order(c: Context): List<String> = runCatching {
        val a=JSONArray(prefs(c).getString("order","[]"))
        (0 until a.length()).map {a.getString(it)}.distinct()
    }.getOrDefault(emptyList())
    fun saveOrder(c: Context,ids: List<String>)=prefs(c).edit().putString("order",JSONArray(ids.distinct()).toString()).commit()
}
