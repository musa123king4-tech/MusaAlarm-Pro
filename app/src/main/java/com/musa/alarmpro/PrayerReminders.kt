package com.musa.alarmpro

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import java.util.Calendar

/**
 * رسائل قابلة للتخصيص قبل الصلاة وأذكار الصباح/المساء.
 * أكثر من رسالة (قبل ساعة/نص ساعة/ربع ساعة/أي دقائق يختارها موسى)،
 * نص قابل للتحرير، وأزرار نعم/لا في الإشعار:
 * نعم = أنشئ منبه الصلاة، لا = لا تنشئ، وإن لم يرد (نايم) يُنشأ افتراضيًا
 * قبل الصلاة بخمس دقائق (قابل للإطفاء من الإعدادات).
 * مضبوطة على مواقيت صلاته المحفوظة (موقعه وطريقته في PrayerTimes) وتتحدث يوميًا.
 */
object PrayerReminders {
    const val ACTION_SHOW = "com.musa.alarmpro.PRAYER_REM_SHOW"
    const val ACTION_ANSWER = "com.musa.alarmpro.PRAYER_REM_ANSWER"
    const val ACTION_DEFAULT = "com.musa.alarmpro.PRAYER_REM_DEFAULT"
    const val ACTION_DAILY = "com.musa.alarmpro.PRAYER_REM_DAILY"
    private const val REQ_BASE = 610000
    private const val REQ_SLOTS = 400

    // ===== الإعدادات =====
    fun prayerOn(ctx: Context) = Store.bool(ctx, "prem_prayer_on", true)
    fun adhkarOn(ctx: Context) = Store.bool(ctx, "prem_adhkar_on", true)
    fun defaultCreate(ctx: Context) = Store.bool(ctx, "prem_default_create", true)
    fun offsets(ctx: Context, adhkar: Boolean): List<Int> {
        val raw = Store.str(ctx, if (adhkar) "prem_adhkar_offsets" else "prem_prayer_offsets", "60,30,15")
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..720 }.distinct().sortedDescending()
    }
    fun setOffsets(ctx: Context, adhkar: Boolean, list: List<Int>) =
        Store.setStr(ctx, if (adhkar) "prem_adhkar_offsets" else "prem_prayer_offsets",
            list.distinct().sortedDescending().joinToString(","))
    fun message(ctx: Context, adhkar: Boolean): String {
        val def = if (adhkar) "هل أحط منبه لأذكار {الصلاة}؟" else "هل أحط منبه لصلاة {الصلاة}؟"
        return Store.str(ctx, if (adhkar) "prem_adhkar_msg" else "prem_prayer_msg", def)
            .ifBlank { def }
    }
    fun setMessage(ctx: Context, adhkar: Boolean, v: String) =
        Store.setStr(ctx, if (adhkar) "prem_adhkar_msg" else "prem_prayer_msg", v)

    private data class Event(val kind: String, val prayer: String, val time: Long, val title: String)

    private fun events(ctx: Context): List<Event> {
        val out = mutableListOf<Event>()
        for (d in 0..1) {
            val day = PrayerTimes.cachedDay(ctx, d)
            if (prayerOn(ctx)) PrayerTimes.names.forEach { (k, label) ->
                day[k]?.let { out.add(Event("prayer", k, it, "صلاة $label")) }
            }
            if (adhkarOn(ctx)) {
                day["Fajr"]?.let { out.add(Event("adhkar_morning", "Fajr", it, "أذكار الصباح")) }
                day["Maghrib"]?.let { out.add(Event("adhkar_evening", "Maghrib", it, "أذكار المساء")) }
            }
        }
        return out
    }

    private fun pending(ctx: Context, req: Int, action: String, e: Event, offset: Int, answer: String = ""): PendingIntent {
        val intent = Intent(ctx, PrayerReminderReceiver::class.java).apply {
            this.action = action
            putExtra("kind", e.kind); putExtra("prayer", e.prayer)
            putExtra("event_time", e.time); putExtra("title", e.title)
            putExtra("offset", offset); putExtra("answer", answer)
        }
        return PendingIntent.getBroadcast(ctx, req, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun exact(ctx: Context, at: Long, pi: PendingIntent) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    @Volatile private var refreshing = false

    /** جدولة كل الرسائل القادمة + تحديث يومي بعد منتصف الليل. */
    fun scheduleAll(ctx: Context) {
        try {
            PrayerTimes.appContext = ctx.applicationContext
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            // إلغاء الجدولة السابقة كلها (أكواد طلب ثابتة النطاق)
            for (i in 0 until REQ_SLOTS) {
                val pi = PendingIntent.getBroadcast(ctx, REQ_BASE + i,
                    Intent(ctx, PrayerReminderReceiver::class.java),
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
                if (pi != null) { am.cancel(pi); pi.cancel() }
            }
            val evs = events(ctx)
            if (evs.isEmpty() && !refreshing) {
                // لا مواقيت محفوظة بعد: اجلبها ثم أعد الجدولة
                refreshing = true
                PrayerTimes.refresh(ctx) { refreshing = false; scheduleAll(ctx) }
                return
            }
            val now = System.currentTimeMillis()
            var req = REQ_BASE
            for (e in evs) {
                if (e.time <= now) continue
                val adhkar = e.kind.startsWith("adhkar")
                for (off in offsets(ctx, adhkar)) {
                    val at = e.time - off * 60000L
                    if (at > now && req < REQ_BASE + REQ_SLOTS - 2) {
                        exact(ctx, at, pending(ctx, req++, ACTION_SHOW, e, off))
                    }
                }
                // موعد الحسم الافتراضي: قبل الحدث بخمس دقائق إن لم يرد
                if (defaultCreate(ctx) && req < REQ_BASE + REQ_SLOTS - 2) {
                    val deadline = e.time - 5 * 60000L
                    if (deadline > now) exact(ctx, deadline, pending(ctx, req++, ACTION_DEFAULT, e, 0))
                }
            }
            // تحديث يومي 00:05 لجلب مواقيت اليوم الجديد وإعادة الجدولة
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 5)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val daily = PendingIntent.getBroadcast(ctx, REQ_BASE + REQ_SLOTS - 1,
                Intent(ctx, PrayerReminderReceiver::class.java).apply { action = ACTION_DAILY },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            exact(ctx, cal.timeInMillis, daily)
        } catch (e: Exception) { Stability.record(ctx, "رسائل قبل الصلاة", e) }
    }

    private fun answeredKey(kind: String, prayer: String, eventTime: Long) =
        "prem_answered_${kind}_${prayer}_$eventTime"

    fun markAnswered(ctx: Context, kind: String, prayer: String, eventTime: Long, answer: String) =
        Store.setStr(ctx, answeredKey(kind, prayer, eventTime), answer)

    fun answerOf(ctx: Context, kind: String, prayer: String, eventTime: Long) =
        Store.str(ctx, answeredKey(kind, prayer, eventTime))

    /** إنشاء منبه الحدث لمرة واحدة (دون تكرار إن وُجد منبه صلاة/أذكار قائم). */
    fun createAlarm(ctx: Context, kind: String, prayer: String, eventTime: Long, title: String): Boolean {
        val adhkarMode = when (kind) {
            "adhkar_morning" -> "morning"; "adhkar_evening" -> "evening"; else -> ""
        }
        val existing = Store.loadAlarms(ctx).any { a ->
            a.enabled && a.prayerName == prayer && a.adhkarMode == adhkarMode &&
                (a.oneShotDay == 0L || a.oneShotDay == eventTime / 86400000L)
        }
        if (existing) return false
        val cal = Calendar.getInstance().apply { timeInMillis = eventTime }
        val alarm = AlarmItem(
            id = System.currentTimeMillis(),
            hour = cal.get(Calendar.HOUR_OF_DAY), minute = cal.get(Calendar.MINUTE),
            label = title, daysMask = 0, oneShotDay = eventTime / 86400000L,
            prayerName = prayer, prayerOffsetMin = 0, adhkarMode = adhkarMode,
            icon = if (adhkarMode.isNotEmpty()) "prayer" else "prayer",
            melody = if (adhkarMode.isNotEmpty()) Melody.BIRDS else Melody.ADHAN,
            task = TaskType.NONE
        )
        Store.upsert(ctx, alarm)
        Scheduler.schedule(ctx, alarm)
        return true
    }

    fun showNotification(ctx: Context, kind: String, prayer: String, eventTime: Long, title: String, offset: Int) {
        Notify.channels(ctx)
        val adhkar = kind.startsWith("adhkar")
        val whenText = when {
            offset >= 60 && offset % 60 == 0 -> "بعد ${offset / 60} ساعة"
            offset == 30 -> "بعد نص ساعة"
            offset == 15 -> "بعد ربع ساعة"
            else -> "بعد $offset دقيقة"
        }
        val body = message(ctx, adhkar)
            .replace("{الصلاة}", PrayerTimes.label(prayer))
            .replace("{العنوان}", title)
            .replace("{الدقائق}", offset.toString())
        val e = Event(kind, prayer, eventTime, title)
        val notifId = 6100 + ((eventTime / 60000L) % 400).toInt()
        val yes = pending(ctx, REQ_BASE + 500 + notifId % 100, ACTION_ANSWER, e, offset, "yes")
        val no = pending(ctx, REQ_BASE + 700 + notifId % 100, ACTION_ANSWER, e, offset, "no")
        val open = PendingIntent.getActivity(ctx, 9003, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, Notify.CH_INFO)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("$title $whenText")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                body + if (defaultCreate(ctx)) "\nإن ما رديت، بينحط المنبه تلقائيًا قبلها بخمس دقائق." else ""))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(0, "نعم، حط منبه", yes)
            .addAction(0, "لا", no)
            .build()
        (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(notifId, n)
    }

    fun dismiss(ctx: Context, eventTime: Long) {
        val notifId = 6100 + ((eventTime / 60000L) % 400).toInt()
        (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(notifId)
    }
}

class PrayerReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        try {
            val kind = intent.getStringExtra("kind") ?: ""
            val prayer = intent.getStringExtra("prayer") ?: ""
            val eventTime = intent.getLongExtra("event_time", 0)
            val title = intent.getStringExtra("title") ?: "صلاة"
            val offset = intent.getIntExtra("offset", 0)
            when (intent.action) {
                PrayerReminders.ACTION_DAILY -> {
                    PrayerTimes.refresh(ctx) {
                        Scheduler.rescheduleAll(ctx)
                        PrayerReminders.scheduleAll(ctx)
                    }
                }
                PrayerReminders.ACTION_SHOW -> {
                    if (PrayerReminders.answerOf(ctx, kind, prayer, eventTime).isEmpty()) {
                        PrayerReminders.showNotification(ctx, kind, prayer, eventTime, title, offset)
                    }
                }
                PrayerReminders.ACTION_ANSWER -> {
                    val answer = intent.getStringExtra("answer") ?: "no"
                    PrayerReminders.markAnswered(ctx, kind, prayer, eventTime, answer)
                    PrayerReminders.dismiss(ctx, eventTime)
                    if (answer == "yes") {
                        val created = PrayerReminders.createAlarm(ctx, kind, prayer, eventTime, title)
                        Notify.info(ctx, title,
                            if (created) "انحط منبه $title" else "عندك منبه $title أصلًا", 6201)
                    } else {
                        Notify.info(ctx, title, "تمام، ما بينحط منبه $title", 6202)
                    }
                }
                PrayerReminders.ACTION_DEFAULT -> {
                    // ما رد (نايم غالبًا): أنشئ افتراضيًا كما طلب
                    if (PrayerReminders.answerOf(ctx, kind, prayer, eventTime).isEmpty() &&
                        PrayerReminders.defaultCreate(ctx)) {
                        PrayerReminders.markAnswered(ctx, kind, prayer, eventTime, "default")
                        PrayerReminders.dismiss(ctx, eventTime)
                        if (PrayerReminders.createAlarm(ctx, kind, prayer, eventTime, title)) {
                            Notify.info(ctx, title, "ما رديت، فحطيت منبه $title تلقائيًا", 6203)
                        }
                    }
                    PrayerReminders.scheduleAll(ctx)
                }
            }
        } catch (e: Exception) { Stability.record(ctx, "مستقبل رسائل الصلاة", e) }
    }
}
