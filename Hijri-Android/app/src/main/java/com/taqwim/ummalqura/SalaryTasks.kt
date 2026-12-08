package com.taqwim.ummalqura

import android.app.*
import android.content.*
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.taqwim.ummalqura.appointments.AlarmStorage
import com.taqwim.ummalqura.appointments.AppointmentScheduler
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.*
import java.util.UUID
import java.util.concurrent.Executors

enum class SalaryTaskSound { SOUND, SILENT, VIBRATE }

data class SalaryTask(
    val id: String = UUID.randomUUID().toString(),
    val payroll: String,
    val text: String,
    val offsets: Set<Int> = setOf(0),
    val soundMode: SalaryTaskSound = SalaryTaskSound.SOUND,
    val sound: String = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION).toString(),
    val popup: Boolean = false,
    val revision: String = UUID.randomUUID().toString(),
    val minute: Int = 540,
)

object SalaryTasks {
    private fun paymentKind(id: String): PaymentKind? =
        PaymentKind.entries.firstOrNull { id == "payment:${it.name}" }

    fun isPayroll(id: String): Boolean = paymentKind(id) != null ||
        CompanyPay.entries.any { id == "company:${it.name}" }

    fun isFinancial(id: String): Boolean = isPayroll(id) || BillKind.entries.any {it.id==id}
    fun timingLabel(id: String,offset: Int): String = if(BillKind.entries.any {it.id==id})when(offset) {
        -1->tr("قبل موعد الفاتورة بيوم", "One day before the bill date")
        0->tr("يوم موعد الفاتورة", "Bill date")
        else->tr("بعد موعد الفاتورة بيوم", "One day after the bill date")
    } else when(offset) {
        -1->tr("قبل الراتب بيوم", "One day before payday")
        0->tr("يوم الراتب", "Payday")
        else->tr("بعد الراتب بيوم", "One day after payday")
    }
    fun title(id: String): String = paymentKind(id)?.title
        ?: CompanyPay.entries.firstOrNull { id == "company:${it.name}" }?.title ?: BillKind.entries.firstOrNull {it.id==id}?.title.orEmpty()

    internal fun prefs(c: Context) = AlarmStorage.prefs(c, "salary_tasks")
    private data class Stored(val tasks: List<SalaryTask>, val raw: String, val damaged: Boolean)
    private fun read(c: Context): Stored {
        val storage = prefs(c)
        val raw = storage.all["tasks"]?.let { it as? String ?: return Stored(emptyList(), it.toString(), true) } ?: "[]"
        val array = runCatching { JSONArray(raw) }.getOrElse { return Stored(emptyList(), raw, true) }
        var migrated = false
        val ids = HashSet<String>()
        val tasks = (0 until array.length()).mapNotNull { index ->
            runCatching {
                val obj = array.getJSONObject(index)
                if (!obj.has("minute")) {
                    obj.put("minute", OccasionPreferences.minute(c))
                    migrated = true
                }
                val days = obj.getJSONArray("offsets")
                val task = SalaryTask(
                    id = obj.getString("id"), payroll = obj.getString("payroll"), text = obj.getString("text"),
                    offsets = (0 until days.length()).map { days.getInt(it) }.toSet(),
                    soundMode = SalaryTaskSound.valueOf(obj.getString("soundMode")),
                    sound = obj.getString("sound"), popup = obj.optBoolean("popup"),
                    revision = obj.getString("revision"), minute = obj.getInt("minute"),
                )
                require(valid(task) && ids.add(task.id))
                task
            }.getOrNull()
        }
        val stored = Stored(tasks, raw, tasks.size != array.length())
        // Persist legacy reminder times without discarding malformed neighboring records.
        if (migrated && !stored.damaged) storage.edit().putString("tasks", array.toString()).commit()
        return stored
    }
    @Synchronized fun all(c: Context): List<SalaryTask> = read(c).tasks

    private fun valid(task: SalaryTask) = isFinancial(task.payroll) && task.id.isNotBlank() &&
        task.text.isNotBlank() && task.text.length <= 500 && task.offsets.isNotEmpty() &&
        task.offsets.all { it in -1..1 } && task.revision.isNotBlank() && task.minute in 0..1439

    @Synchronized fun save(c: Context, task: SalaryTask): Boolean {
        if (!valid(task)) return false
        val stored = read(c)
        val tasks = stored.tasks.filterNot { it.id == task.id } + task.copy(text = task.text.trim())
        val saved = write(c, tasks, stored)
        if (saved) clearNotices(c, task.id)
        return saved
    }
    @Synchronized fun delete(c: Context, id: String): Boolean {
        val stored = read(c)
        val saved = write(c, stored.tasks.filterNot { it.id == id }, stored)
        if (saved) clearNotices(c, id)
        return saved
    }
    private fun clearNotices(c: Context, id: String) {
        val manager = c.getSystemService(NotificationManager::class.java)
        for (offset in -1..1) manager.cancel("salary-task:$id", offset)
    }
    private fun write(c: Context, tasks: List<SalaryTask>, stored: Stored): Boolean {
        val storage = prefs(c)
        val edit = storage.edit()
        if (stored.damaged) {
            val previous = storage.all["tasks_recovery"]
            if (previous != null && previous != stored.raw) return false
            edit.putString("tasks_recovery", stored.raw)
        }
        val array = JSONArray()
        tasks.forEach { task ->
            array.put(JSONObject().put("id", task.id).put("payroll", task.payroll).put("text", task.text)
                .put("offsets", JSONArray(task.offsets.sorted())).put("soundMode", task.soundMode.name)
                .put("sound", task.sound).put("popup", task.popup).put("revision", task.revision).put("minute",task.minute))
        }
        return edit.putString("tasks", array.toString()).commit()
    }

    fun dates(c: Context, payroll: String, today: LocalDate): List<LocalDate> {
        val kind = paymentKind(payroll)
        if (kind != null) {
            return (-1L..3L).map { SaudiPayments.forMonth(kind, YearMonth.from(today).plusMonths(it)).date }
        }
        BillKind.entries.firstOrNull {it.id==payroll}?.let {bill->
            val day=OccasionPreferences.billDays(c)[bill] ?: return emptyList()
            return (-1L..3L).map {offset->
                val month=YearMonth.from(today).plusMonths(offset)
                month.atDay(minOf(day,month.lengthOfMonth()))
            }
        }
        val company = CompanyPay.entries.firstOrNull { payroll == "company:${it.name}" } ?: return emptyList()
        val settings = AlarmStorage.prefs(c, "company_payroll")
        val day = settings.all[company.name + "_day"] as? Int ?: 0
        if (day !in 1..31) return emptyList()
        val weekend = runCatching { PayWeekend.valueOf(settings.getString(company.name + "_weekend", "NONE")!!) }
            .getOrDefault(PayWeekend.NONE)
        return (-1L..3L).map { offset ->
            CustomPayroll.next(YearMonth.from(today).plusMonths(offset).atDay(1).minusDays(3), day, weekend)
        }.distinct()
    }
}

data class SalaryTaskNotice(val task: SalaryTask, val payday: LocalDate, val offset: Int, val at: Instant) {
    val key: String get() = "${task.id}|${task.revision}|$payday|$offset"
}

object SalaryTaskPlan {
    internal fun due(notices: List<SalaryTaskNotice>, now: Instant, delivered: (String) -> Boolean): List<SalaryTaskNotice> =
        notices.filter { it.at in now.minusSeconds(86_400)..now && !delivered(it.key) }.sortedBy { it.at }


    fun notices(task: SalaryTask, dates: List<LocalDate>, zone: ZoneId): List<SalaryTaskNotice> =
        dates.distinct().flatMap { date ->
            task.offsets.sorted().map { offset ->
                SalaryTaskNotice(task, date, offset,
                    date.plusDays(offset.toLong()).atTime(LocalTime.of(task.minute.coerceIn(0,1439) / 60, task.minute.coerceIn(0,1439) % 60))
                        .atZone(zone).toInstant())
            }
        }
}

object SalaryTaskReminders {
    private val worker = Executors.newSingleThreadExecutor()
    private const val CHECK = "com.taqwim.ummalqura.SALARY_TASK_CHECK"
    private fun pending(c: Context) = PendingIntent.getBroadcast(c, 0,
        Intent(c, SalaryTaskReceiver::class.java).setAction(CHECK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun refresh(c: Context, finished: () -> Unit = {}) {
        val app = c.applicationContext
        worker.execute {
            try { runCatching { check(app) }.onFailure { android.util.Log.w("SalaryTasks", "Reminder refresh failed", it) } }
            finally { finished() }
        }
    }

    @Synchronized private fun check(c: Context) {
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val today = now.atZone(zone).toLocalDate()
        val prefs = AlarmStorage.prefs(c, "salary_task_delivery")
        val tasks = SalaryTasks.all(c)
        val alarms = c.getSystemService(AlarmManager::class.java)
        val manager = c.getSystemService(NotificationManager::class.java)
        val taskIds = tasks.map { it.id }.toSet()
        manager.activeNotifications.filter { it.tag?.startsWith("salary-task:") == true }.forEach {
            if (it.tag!!.removePrefix("salary-task:") !in taskIds) manager.cancel(it.tag, it.id)
        }
        val notices = tasks.flatMap { task ->
            SalaryTaskPlan.notices(task, SalaryTasks.dates(c,task.payroll,today), zone)
        }
        // Preserve recurrence even if notification delivery or marker cleanup fails.
        if (tasks.isEmpty()) { alarms.cancel(pending(c)); return }
        val midnight = today.plusDays(1).atStartOfDay(zone).toInstant()
        val next = (notices.map { it.at }.filter { it > now } + midnight).minOrNull() ?: midnight
        try {
            if (AppointmentScheduler.exact(c)) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.toEpochMilli(),pending(c))
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.toEpochMilli(),pending(c))
        } catch (_: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.toEpochMilli(),pending(c))
        }
        val due = SalaryTaskPlan.due(notices, now, prefs::contains)
        if (AppointmentScheduler.allowed(c)) {
            for (notice in due) {
                synchronized(SalaryTasks) {
                    val current = SalaryTasks.all(c).firstOrNull { it.id == notice.task.id && it.revision == notice.task.revision }
                    if (current != null && post(c, notice)) prefs.edit().putLong(notice.key,today.toEpochDay()).commit()
                }
            }
        }
        val stale = prefs.all.filter { (it.value as? Long ?: Long.MAX_VALUE) < today.minusDays(45).toEpochDay() }.keys
        if (stale.isNotEmpty()) prefs.edit().also { e -> stale.forEach { e.remove(it) } }.commit()

    }

    private fun post(c: Context, notice: SalaryTaskNotice): Boolean = runCatching {
        val task = notice.task
        val manager = c.getSystemService(NotificationManager::class.java)
        val signature = "${task.soundMode}|${task.sound}|${task.popup}"
        val digest = MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).take(12)
            .joinToString("") { "%02x".format(it) }
        val channelId = "salary_tasks_$digest"
        if (manager.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(channelId, tr("مهام المناسبات المالية", "Financial event tasks"),
                if (task.popup) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT)
            val sound = if (task.soundMode == SalaryTaskSound.SOUND) Uri.parse(task.sound) else null
            channel.setSound(sound, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build())
            channel.enableVibration(task.soundMode == SalaryTaskSound.VIBRATE)
            if (task.soundMode == SalaryTaskSound.VIBRATE) channel.vibrationPattern = longArrayOf(0,350,200,350)
            channel.lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            manager.createNotificationChannel(channel)
        }
        if (manager.getNotificationChannel(channelId)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        val open = PendingIntent.getActivity(c, 0,
            Intent(c, SalaryTasksActivity::class.java).setData(Uri.parse("hijri://salary-tasks/${task.payroll}"))
                .putExtra("payroll", task.payroll),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val timing = SalaryTasks.timingLabel(task.payroll,notice.offset)
        manager.notify("salary-task:${task.id}", notice.offset,
            NotificationCompat.Builder(c,channelId).setSmallIcon(R.drawable.ic_calendar)
                .setContentTitle(SalaryTasks.title(task.payroll)).setContentText(task.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText("${task.text}\n$timing • ${Cal.gregLabel(notice.payday)}"))
                .setContentIntent(open).setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setAutoCancel(true).build())
        true
    }.getOrDefault(false)
}

class SalaryTaskReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in setOf("com.taqwim.ummalqura.SALARY_TASK_CHECK", Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED, "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED")) return
        val pending = goAsync()
        SalaryTaskReminders.refresh(context) { pending.finish() }
    }
}
