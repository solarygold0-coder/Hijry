package com.taqwim.ummalqura.appointments

import android.content.Context
import com.taqwim.ummalqura.CoreCal
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

object AppointmentStore {
    private fun prefs(c: Context) = AlarmStorage.prefs(c,"appointments")
    private var supportedDays: LongRange? = null
    private fun valid(c: Context,a: Appointment): Boolean = runCatching {
        val range=supportedDays ?: CoreCal(c.assets.open("ummalqura.bin")).let {
            (it.min().toEpochDay()..it.max().toEpochDay()).also { days->supportedDays=days }
        }
        a.id.isNotBlank() && a.id.length<=128 && a.id.none {it.isISOControl()} && a.revision>=0 &&
            a.title.isNotBlank() && LocalDate.ofEpochDay(a.epochDay).toEpochDay() in range &&
            a.minuteOfDay in 0..1439 && a.offsets.all {it in 0..10080} &&
            (a.repeat != Repeat.DAILY_EXCEPT || ExcludedWeekdays.valid(a.excludedWeekdays))
    }.getOrDefault(false)
    private data class Stored(val items: List<Appointment>,val raw: String,val damaged: Boolean)
    private fun read(c: Context): Stored {
        val raw=prefs(c).getString("items","[]") ?: "[]"
        val array=runCatching {JSONArray(raw)}.getOrElse {return Stored(emptyList(),raw,true)}
        val ids=HashSet<String>()
        val items=(0 until array.length()).mapNotNull {index->runCatching {
            val o=array.getJSONObject(index);val offsets=o.getJSONArray("offsets")
            val a=Appointment(o.getString("id"),o.getString("title"),o.optString("notes"),o.getLong("date"),o.getInt("time"),
                Repeat.valueOf(o.getString("repeat")),(0 until offsets.length()).map {offsets.getInt(it)}.distinct(),
                o.optBoolean("notify",true),o.optString("sound"),o.optBoolean("vibrate",true),o.getLong("revision"),o.optBoolean("soundConfirmed",false), o.optInt("excludedWeekdays", 0))
            require(valid(c,a) && ids.add(a.id))
            a.atEventTime()
        }.getOrNull()}
        return Stored(items,raw,items.size!=array.length())
    }
    @Synchronized fun defaultSound(c: Context): String? {
        prefs(c).getString("default_sound",null)?.takeIf { it.isNotBlank() && it!="silent" }?.let { return it }
        val previous=all(c).filter {it.soundConfirmed && it.sound.isNotBlank() && it.sound!="silent"}.maxByOrNull {it.revision}?.sound
        if(previous!=null)confirmDefaultSound(c,previous)
        return previous
    }
    @Synchronized fun confirmDefaultSound(c: Context,sound: String): Boolean {
        require(sound.isNotBlank() && sound!="silent")
        return prefs(c).edit().putString("default_sound",sound).commit()
    }
    // Reading never rewrites a partial list or deletes a malformed neighboring record.
    @Synchronized fun all(c: Context): List<Appointment> = read(c).items
    @Synchronized fun save(c: Context,a: Appointment): Boolean {
        if(!valid(c,a))return false
        val stored=read(c)
        val list=stored.items.filterNot {it.id==a.id}+a.atEventTime()
        return list.size<=100 && write(c,list,stored)
    }
    @Synchronized fun delete(c: Context,id: String,expectedRevision: Long?=null): Boolean {
        val stored=read(c)
        if(expectedRevision!=null && stored.items.none {it.id==id && it.revision==expectedRevision})return false
        return write(c,stored.items.filterNot {it.id==id},stored)
    }
    private fun write(c: Context,list: List<Appointment>,stored: Stored): Boolean {
        val p=prefs(c);val edit=p.edit()
        if(stored.damaged) {
            // Preserve the complete original in the same atomic preference commit.
            // Refuse a second different damaged rewrite rather than overwrite recovery data.
            val previous=p.getString("items_recovery",null)
            if(previous!=null && previous!=stored.raw)return false
            edit.putString("items_recovery",stored.raw)
        }
        val array=JSONArray()
        for(a in list)array.put(JSONObject().put("id",a.id).put("title",a.title).put("notes",a.notes)
            .put("date",a.epochDay).put("time",a.minuteOfDay).put("repeat",a.repeat.name)
            .put("offsets",JSONArray(a.offsets)).put("notify",a.notify).put("sound",a.sound)
            .put("vibrate",a.vibrate).put("revision",a.revision).put("soundConfirmed",a.soundConfirmed)
            .put("excludedWeekdays",a.excludedWeekdays))
        val saved=edit.putString("items",array.toString()).commit()
        if(saved)com.taqwim.ummalqura.HijriWidgetProvider.requestRefresh(c)
        return saved
    }
    fun last(c: Context,a: Appointment,offset: Int): Long = prefs(c).getLong("sent_${a.id}_${a.revision}_$offset",0)
    @Synchronized fun unacknowledged(c: Context,a: Appointment): ReminderTrigger? = runCatching {
        val values=prefs(c).getString("unack_${a.id}",null)?.split(":") ?: return null
        if(values.size!=3 || values[0].toLong()!=a.revision)return null
        val event=values[1].toLong();val offset=values[2].toInt()
        ReminderTrigger(event,event-offset*60_000L,offset)
    }.getOrNull()
    @Synchronized fun acknowledge(c: Context,id: String) {prefs(c).edit().remove("unack_$id").commit()}
    /** An old ringing screen must not acknowledge a later occurrence or a newer edit. */
    @Synchronized fun acknowledge(c: Context,a: Appointment,event: Long): Boolean {
        if(unacknowledged(c,a)?.eventMillis!=event)return false
        return prefs(c).edit().remove("unack_${a.id}").commit()
    }
    @Synchronized fun mark(c: Context,a: Appointment,offset: Int,event: Long) {
        // A delayed snooze for an older occurrence must not move delivery history backwards.
        if(last(c,a,offset)>event)return
        prefs(c).edit().putLong("sent_${a.id}_${a.revision}_$offset",event)
            .putString("unack_${a.id}","${a.revision}:$event:$offset").commit()
    }
}
