package com.taqwim.ummalqura.appointments

import com.taqwim.ummalqura.tr
import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.hardware.*
import android.media.*
import android.net.Uri
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.taqwim.ummalqura.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class RingingAlarm(val token: String,val appointment: Appointment,val event: Long,val offset: Int,
    val started: Long=SystemClock.elapsedRealtime(),val muted: Boolean=false,val soundUnavailable: Boolean=false,
    val deleting: Boolean=false,val deleteFailed: Boolean=false)

class AlarmRingingService: Service(),SensorEventListener {
    companion object {
        const val STOP="com.taqwim.ummalqura.ALARM_STOP"
        internal const val DELETE="com.taqwim.ummalqura.ALARM_DELETE"
        const val MUTE="com.taqwim.ummalqura.ALARM_MUTE"
        const val SNOOZE="com.taqwim.ummalqura.ALARM_SNOOZE"
        internal const val CHANNEL="hijri_ringing_alarm_v1"
        private const val NOTICE=4101
        private const val MAX_RING=180_000L
        private val state=MutableStateFlow<RingingAlarm?>(null)
        val active=state.asStateFlow()
        @Volatile private var instance: AlarmRingingService?=null
        fun launch(c: Context,a: Appointment,event: Long,offset: Int): Boolean = runCatching {
            ContextCompat.startForegroundService(c,Intent(c,AlarmRingingService::class.java).putExtra("id",a.id)
                .putExtra("revision",a.revision).putExtra("event",event).putExtra("offset",offset))
            true
        }.getOrDefault(false)
        fun control(c: Context,action: String,token: String) {
            c.sendBroadcast(Intent(c,AlarmControlReceiver::class.java).setAction(action).putExtra("token",token))
        }
        fun cancelAppointment(id: String) { instance?.let { s->s.handler.post {s.removeAppointment(id)} } }
        internal fun dispatch(action: String?,token: String?) { instance?.let {s->s.handler.post {s.act(action,token)}} }
    }
    private var lastStartId=0
    private val handler=Handler(Looper.getMainLooper())
    private val queue=ArrayDeque<RingingAlarm>()
    private var player: MediaPlayer?=null
    private var wake: PowerManager.WakeLock?=null
    private var focus: AudioFocusRequest?=null
    private var detector=FaceDownDetector()
    private val sensors by lazy {getSystemService(SensorManager::class.java)}
    private val vibrator by lazy {@Suppress("DEPRECATION") (getSystemService(VIBRATOR_SERVICE) as Vibrator)}
    private val timeout=Runnable {
        state.value?.let {AppointmentScheduler.deliverMissed(this,it.appointment,it.event,it.offset)}
        advance()
    }
    override fun onBind(intent: Intent?)=null
    override fun onCreate() {super.onCreate();instance=this}
    override fun onStartCommand(intent: Intent?,flags: Int,startId: Int): Int {
        lastStartId=startId
        val a=AppointmentStore.all(this).firstOrNull {it.id==intent?.getStringExtra("id") && it.revision==intent.getLongExtra("revision",-1) && it.notify}
        if(a==null) {if(state.value==null)stopWithoutRinging();return START_NOT_STICKY}
        val event=intent!!.getLongExtra("event",0);val offset=intent.getIntExtra("offset",0)
        if(state.value?.let {it.appointment.id==a.id && it.event==event && it.offset==offset}==true ||
            queue.any {it.appointment.id==a.id && it.event==event && it.offset==offset})return START_NOT_STICKY
        val ring=RingingAlarm(UUID.randomUUID().toString(),a,event,offset)
        if(state.value==null)begin(ring) else queue.addLast(ring)
        return START_NOT_STICKY
    }
    private fun ensureChannel() {
        val nm=getSystemService(NotificationManager::class.java)
        if(nm.getNotificationChannel(CHANNEL)==null)nm.createNotificationChannel(NotificationChannel(CHANNEL,tr("المنبّه وشاشة القفل", "Alarm and lock screen"),NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null,null);enableVibration(false);lockscreenVisibility=Notification.VISIBILITY_PRIVATE
        })
    }
    /**
     * The service is started with startForegroundService(); stopping it before startForeground()
     * makes the system crash the app. When the appointment was deleted or edited just as its
     * alarm fired, enter the foreground with a silent notice and leave at once.
     */
    private fun stopWithoutRinging() {
        runCatching {
            ensureChannel()
            val quiet=NotificationCompat.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_calendar)
                .setContentTitle(tr("منبّه هجري", "Hijri alarm")).setSilent(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).build()
            if(Build.VERSION.SDK_INT>=29)startForeground(NOTICE,quiet,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            else startForeground(NOTICE,quiet)
        }.onFailure {android.util.Log.w("HijriAlarm","Cannot acknowledge a removed alarm",it)}
        stopForeground(STOP_FOREGROUND_REMOVE);stopSelfResult(lastStartId)
    }
    private fun notification(ring: RingingAlarm,update: Boolean=false): Notification {
        ensureChannel()
        val show=PendingIntent.getActivity(this,0,Intent(this,AlarmActivity::class.java)
            .setData(Uri.parse("hijri://ring/${ring.token}")).putExtra("token",ring.token)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        fun action(action: String)=PendingIntent.getBroadcast(this,0,Intent(this,AlarmControlReceiver::class.java)
            .setAction(action).setData(Uri.parse("hijri://ring/${ring.token}/$action")).putExtra("token",ring.token),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        fun button(label: String,command: String)=NotificationCompat.Action.Builder(R.drawable.ic_calendar,label,action(command))
            .setAuthenticationRequired(false).setShowsUserInterface(false).build()
        val stop=button(tr("إيقاف", "Stop"),STOP)
        val mute=button(if(ring.muted) tr("تم الكتم", "Muted") else tr("كتم", "Mute"),MUTE)
        val snooze=button(tr("غفوة 10 دقائق", "Snooze 10 min"),SNOOZE)
        val status=when {
            ring.muted -> tr("تم كتم المنبّه", "Alarm muted")
            ring.soundUnavailable -> tr("تعذّر تشغيل صوت المنبّه", "Alarm sound unavailable")
            ring.appointment.sound=="silent" && ring.appointment.vibrate -> tr("المنبّه يهتز دون صوت", "Alarm vibrating without sound")
            ring.appointment.sound=="silent" -> tr("حان وقت الموعد", "Appointment due")
            else -> tr("المنبّه يرن", "Alarm ringing")
        }
        val publicNotice=NotificationCompat.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_calendar)
            .setContentTitle(tr("منبّه هجري", "Hijri alarm")).setContentText(status)
            .setCategory(NotificationCompat.CATEGORY_ALARM).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(show).setOngoing(true).setSilent(true)
            .addAction(stop).addAction(mute).addAction(snooze).build()
        return NotificationCompat.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_calendar)
            .setContentTitle(ring.appointment.title).setContentText(status)
            .setCategory(NotificationCompat.CATEGORY_ALARM).setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(publicNotice).setOngoing(true).setOnlyAlertOnce(update || ring.muted).setContentIntent(show)
            .addAction(stop).addAction(mute).addAction(snooze).build()
    }
    private fun begin(ring: RingingAlarm) {
        state.value=ring
        try {
            val notice=notification(ring)
            if(Build.VERSION.SDK_INT>=29)startForeground(NOTICE,notice,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            else startForeground(NOTICE,notice)
        } catch(e: RuntimeException) {
            android.util.Log.w("HijriAlarm","Cannot start ringing",e)
            state.value=null
            if (!AppointmentScheduler.notifyFallback(this,ring.appointment,ring.event,ring.offset,false)) {
                AppointmentScheduler.deferMissed(this,ring.appointment,ring.event,ring.offset)
            }
            stopSelfResult(lastStartId);return
        }
        handler.postDelayed(timeout,(ring.started+MAX_RING-SystemClock.elapsedRealtime()).coerceAtLeast(1))
        wake=runCatching {getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Hijri:AlarmRing").apply {acquire(MAX_RING+1000)}}.getOrNull()
        val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        if(ring.appointment.sound!="silent") startSound(ring,attributes)
        if(ring.appointment.vibrate)runCatching {vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0,500,600),0),attributes)}
        detector=FaceDownDetector()
        runCatching {
            val sensor=sensors.getDefaultSensor(Sensor.TYPE_GRAVITY,true) ?: sensors.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER,true) ?: sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if(sensor!=null)sensors.registerListener(this,sensor,SensorManager.SENSOR_DELAY_NORMAL)
        }
    }
    private fun canPlay(ring: RingingAlarm) =
        state.value?.let {it.token==ring.token && !it.muted}==true

    private fun startSound(ring: RingingAlarm,attributes: AudioAttributes) {
        val audio=getSystemService(AudioManager::class.java)
        val sources=AlarmTonePlan.sources(this,ring.appointment.sound)
        val request=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .setAcceptsDelayedFocusGain(true)
            .setOnAudioFocusChangeListener({change->
                if(canPlay(ring))when(change) {
                    AudioManager.AUDIOFOCUS_GAIN -> if(player==null)play(ring,attributes,sources,0)
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> releasePlayer()
                    AudioManager.AUDIOFOCUS_LOSS -> {releasePlayer();reportSoundFailure(ring)}
                }
            },handler).build()
        focus=request
        fun acquire(retries: Int) {
            if(!canPlay(ring) || focus!==request)return
            val result=runCatching {audio.requestAudioFocus(request)}.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
            when(result) {
                AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> if(player==null)play(ring,attributes,sources,0)
                AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> Unit
                else -> if(retries>0)handler.postDelayed({acquire(retries-1)},350L)
                    else reportSoundFailure(ring)
            }
        }
        acquire(2)
    }
    private fun reportSoundFailure(ring: RingingAlarm) = updateSoundStatus(ring,true)

    private fun updateSoundStatus(ring: RingingAlarm,failed: Boolean) {
        val current=state.value?.takeIf {it.token==ring.token && !it.muted && it.soundUnavailable!=failed} ?: return
        val updated=current.copy(soundUnavailable=failed)
        state.value=updated
        runCatching {getSystemService(NotificationManager::class.java).notify(NOTICE,notification(updated,update=true))}
    }
    private fun play(ring: RingingAlarm,attributes: AudioAttributes,sources: List<Uri>,index: Int) {
        if(!canPlay(ring))return
        val source=sources.getOrNull(index) ?: return reportSoundFailure(ring)
        runCatching {
            val media=MediaPlayer()
            player=media
            fun fallback() {
                if(player===media) {
                    releasePlayer()
                    play(ring,attributes,sources,index+1)
                }
            }
            media.setAudioAttributes(attributes)
            media.isLooping=true
            media.setOnPreparedListener {
                if(player===it && canPlay(ring))runCatching {it.start()}.onSuccess {updateSoundStatus(ring,false)}.onFailure {fallback()}
            }
            media.setOnErrorListener {_,_,_->fallback();true}
            media.setDataSource(this,source)
            media.prepareAsync()
        }.onFailure {
            releasePlayer()
            play(ring,attributes,sources,index+1)
        }
    }
    private fun releasePlayer() {val old=player;player=null;old?.let {runCatching {it.reset()};runCatching {it.release()}}}
    private fun releaseRinging() {
        releasePlayer();runCatching {vibrator.cancel()};runCatching {sensors.unregisterListener(this)}
        val old=focus;focus=null;old?.let {runCatching {getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it)}}
        wake?.let {runCatching {if(it.isHeld)it.release()}};wake=null
    }
    private fun mute() {
        val ring=state.value ?: return
        if(ring.muted)return
        val muted=ring.copy(muted=true);state.value=muted
        releaseRinging()
        runCatching {getSystemService(NotificationManager::class.java).notify(NOTICE,notification(muted))}
    }
    private fun advance() {
        handler.removeCallbacks(timeout);state.value=null;releaseRinging()
        val now=SystemClock.elapsedRealtime()
        while(queue.isNotEmpty()) {
            val next=queue.removeFirst()
            if(AppointmentStore.all(this).any {it.id==next.appointment.id && it.revision==next.appointment.revision && it.notify}) {
                if(now-next.started<MAX_RING) {begin(next);return}
                // Keep concurrent missed reminders visible, without starting late overlapping audio.
                AppointmentScheduler.deliverMissed(this,next.appointment,next.event,next.offset)
            }
        }
        stopForeground(STOP_FOREGROUND_REMOVE);stopSelfResult(lastStartId)
    }
    private fun removeAppointment(id: String) {queue.removeAll {it.appointment.id==id};if(state.value?.appointment?.id==id)advance()}
    private fun act(action: String?,token: String?) {
        val ring=state.value?.takeIf {it.token==token} ?: return
        if(ring.deleting)return
        when(action) {
            DELETE->delete(ring)
            MUTE->mute()
            STOP->{AppointmentStore.acknowledge(this,ring.appointment,ring.event);advance()}
            SNOOZE->{
                mute()
                // Keep the service alive until the snooze is durably stored and scheduled.
                AppointmentScheduler.receiveAsync(this,Intent().setAction(AppointmentScheduler.SNOOZE).putExtra("id",ring.appointment.id)
                    .putExtra("revision",ring.appointment.revision).putExtra("event",ring.event)) {
                    handler.post { if(state.value?.token==ring.token) advance() }
                }
            }
        }
    }
    private fun delete(ring: RingingAlarm) {
        state.value=ring.copy(deleting=true,deleteFailed=false)
        handler.removeCallbacks(timeout)
        AppointmentScheduler.deleteRingingAsync(this,ring.appointment.id,ring.appointment.revision) { deleted->
            handler.post {
                val current=state.value?.takeIf {it.token==ring.token} ?: return@post
                if(deleted)advance()
                else {
                    state.value=current.copy(deleting=false,deleteFailed=true)
                    handler.postDelayed(timeout,(current.started+MAX_RING-SystemClock.elapsedRealtime()).coerceAtLeast(1))
                }
            }
        }
    }
    override fun onSensorChanged(event: SensorEvent) {if(detector.update(event.values[0],event.values[1],event.values[2],event.timestamp/1_000_000))mute()}
    override fun onAccuracyChanged(sensor: Sensor?,accuracy: Int) { }
    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null);state.value=null;releaseRinging();queue.clear()
        if(instance===this)instance=null
        super.onDestroy()
    }
}
class AlarmControlReceiver: BroadcastReceiver() {
    override fun onReceive(context: Context,intent: Intent) {AlarmRingingService.dispatch(intent.action,intent.getStringExtra("token"))}
}
