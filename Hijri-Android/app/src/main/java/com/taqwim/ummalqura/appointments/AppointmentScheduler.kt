package com.taqwim.ummalqura.appointments

import com.taqwim.ummalqura.tr
import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.taqwim.ummalqura.CoreCal
import com.taqwim.ummalqura.MainActivity
import com.taqwim.ummalqura.R
import java.security.MessageDigest
import java.time.*

object AppointmentScheduler {
    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    fun refreshAsync(context: Context) {
        val app=context.applicationContext
        worker.execute { runCatching { reschedule(app) } }
    }
    fun receiveAsync(context: Context,intent: Intent,finished: ()->Unit) {
        val app=context.applicationContext
        worker.execute {
            try {
                runCatching {
                    when(intent.action) {
                        FIRE -> fire(app,intent)
                        SNOOZE -> snooze(app,intent)
                        DISMISS -> {
                            val id=intent.getStringExtra("id")
                            val a=AppointmentStore.all(app).firstOrNull {it.id==id}
                            if(a!=null && a.revision==intent.getLongExtra("revision",-1))
                                AppointmentStore.acknowledge(app,a,intent.getLongExtra("event",0))
                        }
                        // The old process and its ringing service may have stopped while updating.
                        // Restore saved future alarms and keep any elapsed alarms as quiet missed notices.
                        Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_BOOT_COMPLETED,
                        Intent.ACTION_LOCKED_BOOT_COMPLETED -> reschedule(app, restarting = true)
                        else -> reschedule(app)
                    }
                }.onFailure { android.util.Log.w("HijriReminders","Reminder update failed",it) }
            } finally { finished() }
        }
    }

    const val DISMISS="com.taqwim.ummalqura.DISMISS_MISSED"
    const val FIRE="com.taqwim.ummalqura.APPOINTMENT"
    const val SNOOZE="com.taqwim.ummalqura.SNOOZE"
    fun calendar(c: Context)=CoreCal(c.assets.open("ummalqura.bin"))
    fun exact(c: Context): Boolean = Build.VERSION.SDK_INT<31 || c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    fun allowed(c: Context): Boolean = (Build.VERSION.SDK_INT<33 || ContextCompat.checkSelfPermission(c,Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED) && NotificationManagerCompat.from(c).areNotificationsEnabled()
    private fun pending(c: Context,id: String,snooze: Boolean=false,event: Long=0,offset: Int=0,revision: Long=0): PendingIntent {
        val intent=Intent(c,AppointmentReceiver::class.java).setAction(FIRE)
            .setData(Uri.parse("hijri://appointment/$id/"+if(snooze)"snooze" else "main"))
            .putExtra("id",id).putExtra("event",event).putExtra("offset",offset)
            .putExtra("revision",revision).putExtra("snoozed",snooze)
        return PendingIntent.getBroadcast(c,0,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
    private fun snoozes(c: Context)=AlarmStorage.prefs(c,"appointment_snoozes")
    @Synchronized fun cancel(c: Context,id: String) {
        AppointmentStore.acknowledge(c,id)
        AlarmRingingService.cancelAppointment(id)
        snoozes(c).edit().remove(id).remove("main_$id").commit()
        val alarms=c.getSystemService(AlarmManager::class.java)
        alarms.cancel(pending(c,id)); alarms.cancel(pending(c,id,true))
        c.getSystemService(NotificationManager::class.java).cancel(id,1)
    }
    fun deleteRingingAsync(context: Context,id: String,revision: Long,finished: (Boolean)->Unit) {
        val app=context.applicationContext
        worker.execute {
            val deleted=runCatching { deleteRinging(app,id,revision) }
                .onFailure { android.util.Log.w("HijriReminders","Could not delete ringing appointment",it) }
                .getOrDefault(false)
            finished(deleted)
        }
    }
    @Synchronized internal fun deleteRinging(c: Context,id: String,revision: Long): Boolean {
        // A stale ringing screen must never delete a newer edit of the same appointment.
        if(!AppointmentStore.delete(c,id,expectedRevision=revision))return false
        runCatching {
            cancel(c,id)
            cleanupChannels(c,id)
        }.onFailure { android.util.Log.w("HijriReminders","Could not clear deleted appointment's reminders",it) }
        return true
    }
    fun cleanupChannels(c: Context,id: String) {
        val nm=c.getSystemService(NotificationManager::class.java)
        nm.notificationChannels.filter { it.id.startsWith("appt_${id}_") }.forEach { nm.deleteNotificationChannel(it.id) }
    }
    @Synchronized fun reschedule(c: Context,restarting: Boolean=false) {
        if (!restarting) retryMissed(c)
        val engine=runCatching { calendar(c) }.getOrNull() ?: return
        val now=System.currentTimeMillis()
        val zone=ZoneId.systemDefault()
        for (a in AppointmentStore.all(c)) {
            val alarms=c.getSystemService(AlarmManager::class.java)
            if(restarting && a.notify) AppointmentStore.unacknowledged(c,a)?.let {
                deliverMissed(c, a, it.eventMillis, it.offset)
            }
            val snoozed=snoozes(c).getString(a.id,null)?.split(":")
            if(a.notify && snoozed?.size==3) {
                val until=snoozed[0].toLongOrNull() ?: 0
                val event=snoozed[1].toLongOrNull() ?: 0
                val rev=snoozed[2].toLongOrNull() ?: 0
                if(rev==a.revision && until>now) schedule(c,until,pending(c,a.id,true,event,revision=rev))
                else {
                    alarms.cancel(pending(c,a.id,true))
                    snoozes(c).edit().remove(a.id).commit()
                    if(rev==a.revision) {
                        deliverMissed(c, a, event, 0, since = until)
                    }
                }
            }
            val saved=snoozes(c).getString("main_${a.id}",null)?.split(":")
            val recovery=runCatching {
                if(saved?.size==4 && saved[3].toLong()==a.revision) {
                    val old=ReminderTrigger(saved[0].toLong(),saved[1].toLong(),saved[2].toInt())
                    if(!AppointmentTimes.matchesEvent(a,old.eventMillis,zone,engine)) return@runCatching null
                    val delivered=AppointmentStore.last(c,a,old.offset)
                    if(AlarmRecovery.missed(a,old,now,delivered,restarting)) {
                        deliverMissed(c, a, old.eventMillis, old.offset)
                        null
                    } else AppointmentTimes.recover(a,old,now,delivered)
                } else null
            }.getOrNull()
            val next=recovery ?: runCatching { AppointmentTimes.nextTrigger(a,now,zone,engine) { AppointmentStore.last(c,a,it) } }.getOrNull()
            if(next==null) {
                alarms.cancel(pending(c,a.id))
                snoozes(c).edit().remove("main_${a.id}").commit()
            } else {
                snoozes(c).edit().putString("main_${a.id}","${next.eventMillis}:${next.triggerMillis}:${next.offset}:${a.revision}").commit()
                schedule(c,next.triggerMillis,pending(c,a.id,event=next.eventMillis,offset=next.offset,revision=a.revision))
            }
        }
    }
    private fun schedule(c: Context, time: Long, pi: PendingIntent) {
        val alarms=c.getSystemService(AlarmManager::class.java)
        if(exact(c)) {
            val show=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java)
                .setAction("com.taqwim.ummalqura.SHOW_NEXT_ALARM")
                .putExtra("open_appointments",true)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            try {
                // Personal alarms and snoozes must wake the device at the selected time.
                alarms.setAlarmClock(AlarmManager.AlarmClockInfo(time,show),pi)
                return
            } catch (_: SecurityException) {
                // Android may revoke exact alarm access between the check and registration.
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,time,pi)
    }
    private fun sound(c: Context,a: Appointment): Uri? {
        val sources=AlarmTonePlan.sources(c,a.sound)
        return sources.firstOrNull {uri->runCatching {
            c.contentResolver.openAssetFileDescriptor(uri,"r")?.use {true} ?: false
        }.getOrDefault(false)} ?: sources.lastOrNull()
    }
    private fun channel(c: Context,a: Appointment,sound: Uri?): String {
        // Keep existing channels for unchanged tones. A missing tone needs a new channel for its fallback.
        val resolvedKey=if(sound!=null && sound.toString()!=a.sound) "${a.sound}:$sound" else a.sound
        val hash=MessageDigest.getInstance("SHA-256").digest((resolvedKey+":"+a.vibrate).toByteArray())
            .take(8).joinToString("") { "%02x".format(it) }
        val id="appt_${a.id}_$hash"
        val nm=c.getSystemService(NotificationManager::class.java)
        if(sound?.scheme=="content") runCatching {
            c.grantUriPermission("com.android.systemui",sound,Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        // Retain the user's settings while a channel remains unchanged.
        if(nm.getNotificationChannel(id)==null) {
            val channel=NotificationChannel(id,a.title,NotificationManager.IMPORTANCE_HIGH)
            channel.setSound(sound,AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            channel.enableVibration(a.vibrate)
            nm.createNotificationChannel(channel)
        }
        nm.notificationChannels.filter { it.id.startsWith("appt_${a.id}_") && it.id!=id }
            .forEach { nm.deleteNotificationChannel(it.id) }
        return id
    }
    @Synchronized fun fire(c: Context,intent: Intent) {
        val a=AppointmentStore.all(c).firstOrNull { it.id==intent.getStringExtra("id") } ?: return
        if(!a.notify || a.revision!=intent.getLongExtra("revision",-1)) return
        val event=intent.getLongExtra("event",0); val offset=intent.getIntExtra("offset",0)
        val snoozed=intent.getBooleanExtra("snoozed",false)
        if(!snoozed && (!AppointmentTimes.matchesEvent(a,event,ZoneId.systemDefault(),calendar(c)) ||
                offset !in a.offsets || AppointmentStore.last(c,a,offset)>=event)) { reschedule(c); return }
        val trigger=if(snoozed) {
            val saved=snoozes(c).getString(a.id,null)?.split(":") ?: return
            if(saved.size!=3 || saved[1].toLongOrNull()!=event || saved[2].toLongOrNull()!=a.revision) return
            saved[0].toLongOrNull() ?: return
        } else event-offset*60_000L
        if(System.currentTimeMillis()+2000<trigger) { reschedule(c); return }
        if(snoozed) snoozes(c).edit().remove(a.id).commit()
        val now = System.currentTimeMillis()
        if (now - trigger > 180_000L) {
            deliverMissed(c, a, event, offset, since = trigger)
        } else if (allowed(c) && (AlarmRingingService.launch(c, a, event, offset) ||
                notifyFallback(c, a, event, offset, snoozed))) {
            AppointmentStore.mark(c, a, offset, event)
        } else {
            deferMissed(c, a, event, offset, trigger)
        }
        val savedMain = snoozes(c).getString("main_${a.id}", null)
        if (!snoozed && savedMain == "$event:$trigger:$offset:${a.revision}") {
            snoozes(c).edit().remove("main_${a.id}").commit()
        }
        reschedule(c)
    }

    private const val MISSED_WINDOW = 86_400_000L
    private fun missedPrefs(c: Context) = AlarmStorage.prefs(c, "appointment_deferred")
    private fun missedKey(a: Appointment,offset: Int) = "${a.id}:${a.revision}:$offset"

    @Synchronized internal fun deferMissed(c: Context,a: Appointment,event: Long,offset: Int,
        since: Long = event-offset*60_000L) {
        val prefs = missedPrefs(c)
        val key = missedKey(a, offset)
        val existing = prefs.getString(key, null)?.substringBefore(':')?.toLongOrNull()
        if (existing == null || event >= existing) prefs.edit().putString(key, "$event:$since").commit()
    }

    @Synchronized internal fun deliverMissed(c: Context,a: Appointment,event: Long,offset: Int,
        since: Long = event-offset*60_000L) {
        val now = System.currentTimeMillis()
        if (event <= 0 || now - since !in 0..MISSED_WINDOW) return
        if (notifyFallback(c,a,event,offset,false,silent=true,missed=true)) {
            AppointmentStore.mark(c,a,offset,event)
            val prefs = missedPrefs(c)
            val key = missedKey(a,offset)
            val deferred = prefs.getString(key,null)?.substringBefore(':')?.toLongOrNull()
            if (deferred == event) prefs.edit().remove(key).commit()
        } else deferMissed(c,a,event,offset,since)
    }

    @Synchronized internal fun retryMissed(c: Context) {
        val prefs = missedPrefs(c)
        if (prefs.all.isEmpty()) return
        val valid = AppointmentStore.all(c).filter { it.notify }.flatMap { a ->
            (a.offsets + 0).distinct().map { missedKey(a, it) to (a to it) }
        }.toMap()
        val now = System.currentTimeMillis()
        for ((key, value) in prefs.all) {
            val target = valid[key]
            val entry = (value as? String)?.split(':')
            val event = entry?.getOrNull(0)?.toLongOrNull()
            val since = entry?.getOrNull(1)?.toLongOrNull()
            if (target == null || event == null || since == null || now < since || now-since > MISSED_WINDOW) {
                prefs.edit().remove(key).commit()
                continue
            }
            val (a, offset) = target
            if (notifyFallback(c,a,event,offset,false,silent=true,missed=true)) {
                AppointmentStore.mark(c,a,offset,event)
                prefs.edit().remove(key).commit()
            }
        }
    }

    fun notifyFallback(c: Context,a: Appointment,event: Long,offset: Int,snoozed: Boolean,silent: Boolean=false,missed: Boolean=false): Boolean {
            if (!allowed(c)) return false
            val open=PendingIntent.getActivity(c,0,Intent(c,AppointmentOpenActivity::class.java)
                .setData(Uri.parse("hijri://appointment/${a.id}/${a.revision}/$event"))
                .putExtra("open_appointments",true).putExtra("missed_id",a.id)
                .putExtra("missed_revision",a.revision).putExtra("missed_event",event).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val snooze=PendingIntent.getBroadcast(c,0,Intent(c,AppointmentReceiver::class.java).setAction(SNOOZE)
                .setData(Uri.parse("hijri://snooze/${a.id}/${a.revision}/$event")).putExtra("id",a.id).putExtra("revision",a.revision)
                .putExtra("event",event),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val whenText=Instant.ofEpochMilli(event).atZone(ZoneId.systemDefault()).let {
                "%02d/%02d/%d • ".format(it.dayOfMonth,it.monthValue,it.year)+AppointmentClock.label(it.hour*60+it.minute)
            }
            val dismiss=PendingIntent.getBroadcast(c,0,Intent(c,AppointmentReceiver::class.java).setAction(DISMISS)
                .setData(Uri.parse("hijri://dismiss/${a.id}/${a.revision}/$event")).putExtra("id",a.id)
                .putExtra("revision",a.revision).putExtra("event",event),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val message=(if(missed) tr("منبّه فائت • ", "Missed alarm • ") else "")+(if(offset>0 && !snoozed) tr("بعد $offset دقيقة • ", "In $offset min • ") else "")+whenText+
                (if(a.notes.isNotBlank()) "\n"+a.notes else "")
            val alarmSound=sound(c,a)
            val channelId = channel(c,a,alarmSound)
            val manager = c.getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(channelId)?.importance == NotificationManager.IMPORTANCE_NONE) return false
            val notification=NotificationCompat.Builder(c,channelId).setSmallIcon(R.drawable.ic_calendar).setSilent(silent)
                .setSound(alarmSound).setContentTitle(a.title).setContentText(message).setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setContentIntent(open).setDeleteIntent(dismiss).setAutoCancel(true).setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .addAction(R.drawable.ic_calendar,tr("تأجيل 10 دقائق", "Snooze 10 min"),snooze).build()
            return runCatching { manager.notify(a.id,1,notification) }.isSuccess
    }
    @Synchronized fun snooze(c: Context,intent: Intent) {
        val a=AppointmentStore.all(c).firstOrNull { it.id==intent.getStringExtra("id") } ?: return
        if(!a.notify || a.revision!=intent.getLongExtra("revision",-1)) return
        val until=System.currentTimeMillis()+600_000
        val event=intent.getLongExtra("event",0)
        // Ignore a stale notification action after a newer occurrence has already arrived.
        if(AppointmentStore.unacknowledged(c,a)?.eventMillis!=event)return
        if(!snoozes(c).edit().putString(a.id,"$until:$event:${a.revision}").commit())return
        AppointmentStore.acknowledge(c,a,event)
        schedule(c,until,pending(c,a.id,true,event,revision=a.revision))
        c.getSystemService(NotificationManager::class.java).cancel(a.id,1)
    }
}
class AppointmentReceiver: BroadcastReceiver() {
    override fun onReceive(context: Context,intent: Intent) {
        if(intent.action !in setOf(AppointmentScheduler.FIRE,AppointmentScheduler.SNOOZE,AppointmentScheduler.DISMISS,
            Intent.ACTION_BOOT_COMPLETED,Intent.ACTION_LOCKED_BOOT_COMPLETED,Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"))return
        val pending=goAsync()
        AppointmentScheduler.receiveAsync(context,intent) { pending.finish() }
    }
}
