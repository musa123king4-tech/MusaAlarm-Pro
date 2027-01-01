package com.musa.alarmpro

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

object Scheduler {
    const val ACTION_RING = "com.musa.alarmpro.RING"
    const val ACTION_PRE = "com.musa.alarmpro.PRE_ALERT"
    const val ACTION_BEDTIME = "com.musa.alarmpro.BEDTIME"
    const val ACTION_WAKE_CHECK = "com.musa.alarmpro.WAKE_CHECK"
    const val EXTRA_ID = "alarm_id"
    const val EXTRA_SNOOZE = "snooze"

    private fun pending(ctx: Context, alarm: AlarmItem, action: String, reqOffset: Int): PendingIntent {
        val intent = Intent(ctx, AlarmReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_ID, alarm.id)
        }
        val req = (alarm.id % 100000).toInt() * 10 + reqOffset
        return PendingIntent.getBroadcast(
            ctx, req, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun schedule(ctx: Context, alarm: AlarmItem) {
        PrayerTimes.appContext = ctx.applicationContext
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            cancel(ctx, alarm)
            if (!alarm.enabled) return
            val trigger = alarm.nextTrigger()
            if (trigger <= 0) return
            val show = PendingIntent.getActivity(
                ctx, 9001, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val info = AlarmManager.AlarmClockInfo(trigger, show)
            am.setAlarmClock(info, pending(ctx, alarm, ACTION_RING, 1))
            MissedCheck.markScheduled(ctx, alarm.id, trigger)
            if (alarm.preAlertMin > 0) {
                val pre = trigger - alarm.preAlertMin * 60000L
                if (pre > System.currentTimeMillis()) {
                    try {
                        am.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP, pre, pending(ctx, alarm, ACTION_PRE, 2)
                        )
                    } catch (_: SecurityException) {
                        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, pre, pending(ctx, alarm, ACTION_PRE, 2))
                    }
                }
            }
            NextAlarmWidget.updateAll(ctx)
        } catch (e: Exception) { Stability.record(ctx, "جدولة منبه", e) }
    }

    fun scheduleSnooze(ctx: Context, alarm: AlarmItem) {
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val trigger = System.currentTimeMillis() + alarm.snoozeMin * 60000L
            val intent = Intent(ctx, AlarmReceiver::class.java).apply {
                action = ACTION_RING; putExtra(EXTRA_ID, alarm.id); putExtra(EXTRA_SNOOZE, true)
            }
            val req = (alarm.id % 100000).toInt() * 10 + 3
            val pi = PendingIntent.getBroadcast(
                ctx, req, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val show = PendingIntent.getActivity(
                ctx, 9001, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.setAlarmClock(AlarmManager.AlarmClockInfo(trigger, show), pi)
            MissedCheck.markScheduled(ctx, alarm.id, trigger)
            EventLog.add(ctx, "غفوة «${alarm.label}» ${alarm.snoozeMin} دقيقة")
        } catch (e: Exception) { Stability.record(ctx, "جدولة غفوة", e) }
    }

    fun cancel(ctx: Context, alarm: AlarmItem) {
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(pending(ctx, alarm, ACTION_RING, 1))
            am.cancel(pending(ctx, alarm, ACTION_PRE, 2))
            am.cancel(pending(ctx, alarm, ACTION_RING, 3)) // غفوة معلّقة
        } catch (_: Exception) {}
    }

    fun rescheduleAll(ctx: Context) {
        PrayerTimes.appContext = ctx.applicationContext
        if (Store.loadAlarms(ctx).any { it.prayerName.isNotEmpty() }) PrayerTimes.refresh(ctx)
        try { Store.loadAlarms(ctx).forEach { schedule(ctx, it) } } catch (e: Exception) {
            Stability.record(ctx, "إعادة جدولة الكل", e)
        }
        scheduleBedtime(ctx)
        runCatching { PrayerReminders.scheduleAll(ctx) }
        runCatching { WakeTasks.scheduleReminder(ctx) }
    }

    fun scheduleBedtime(ctx: Context) {
        try {
            if (!Store.bool(ctx, "bedtime_on", false)) return
            val hour = Store.int(ctx, "bedtime_hour", 23)
            val min = Store.int(ctx, "bedtime_min", 0)
            val cal = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, hour); set(java.util.Calendar.MINUTE, min)
                set(java.util.Calendar.SECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(java.util.Calendar.DAY_OF_YEAR, 1)
            }
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(ctx, AlarmReceiver::class.java).apply { action = ACTION_BEDTIME }
            val pi = PendingIntent.getBroadcast(
                ctx, 777001, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            } catch (_: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            }
        } catch (_: Exception) {}
    }

    fun scheduleWakeCheck(ctx: Context, alarm: AlarmItem) {
        if (alarm.wakeCheckMin <= 0) return
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val trigger = System.currentTimeMillis() + alarm.wakeCheckMin * 60000L
            val intent = Intent(ctx, AlarmReceiver::class.java).apply {
                action = ACTION_WAKE_CHECK; putExtra(EXTRA_ID, alarm.id)
            }
            val pi = PendingIntent.getBroadcast(ctx, 888001, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            try { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi) }
            catch (_: SecurityException) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi) }
        } catch (e: Exception) { Stability.record(ctx, "تأكيد الصحوة", e) }
    }

    fun canExact(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return am.canScheduleExactAlarms()
    }

    fun nextAlarm(ctx: Context): Pair<AlarmItem, Long>? =
        Store.loadAlarms(ctx).filter { it.enabled }
            .map { it to it.nextTrigger() }.filter { it.second > 0 }
            .minByOrNull { it.second }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        try {
            when (intent.action) {
                Scheduler.ACTION_BEDTIME -> {
                    Notify.bedtime(ctx)
                    Scheduler.scheduleBedtime(ctx)
                }
                Scheduler.ACTION_WAKE_CHECK -> {
                    val id = intent.getLongExtra(Scheduler.EXTRA_ID, -1)
                    try {
                        ctx.startActivity(Intent(ctx, WakeCheckActivity::class.java).apply {
                            putExtra(Scheduler.EXTRA_ID, id)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        })
                    } catch (_: Exception) {}
                    Notify.info(ctx, "صاحي؟", "أكّد صحوتك قبل ما يرجع المنبه يرن", 5004)
                }
                Scheduler.ACTION_PRE -> {
                    val alarm = Store.get(ctx, intent.getLongExtra(Scheduler.EXTRA_ID, -1)) ?: return
                    Effects.preAlert(ctx, alarm)
                    Notify.preAlert(ctx, alarm)
                }
                else -> {
                    val id = intent.getLongExtra(Scheduler.EXTRA_ID, -1)
                    val alarm = Store.get(ctx, id) ?: return
                    val isSnooze = intent.getBooleanExtra(Scheduler.EXTRA_SNOOZE, false)
                    MissedCheck.markFired(ctx, id)
                    EventLog.add(ctx, if (isSnooze) "رن بعد غفوة «${alarm.label}»" else "رن منبه «${alarm.label}»")
                    // منبه مرة واحدة: عطّله بعد الرنين، والمتكرر أعد جدولته
                    if (!isSnooze) {
                        if (alarm.prayerName.isNotEmpty() && alarm.oneShotDay > 0L) {
                            alarm.enabled = false; alarm.snoozeUsed = 0
                            Store.upsert(ctx, alarm)
                        } else if (alarm.prayerName.isNotEmpty()) {
                            alarm.snoozeUsed = 0; Store.upsert(ctx, alarm)
                            PrayerTimes.refresh(ctx) { Scheduler.schedule(ctx, alarm) }
                            Scheduler.schedule(ctx, alarm)
                        } else if (alarm.daysMask == 0) {
                            alarm.enabled = false; alarm.snoozeUsed = 0
                            Store.upsert(ctx, alarm)
                        } else {
                            alarm.snoozeUsed = 0; Store.upsert(ctx, alarm)
                            Scheduler.schedule(ctx, alarm)
                        }
                    }
                    RingingService.start(ctx, alarm.id)
                }
            }
        } catch (e: Exception) { Stability.record(ctx, "مستقبل المنبه", e) }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        try { MissedCheck.check(ctx); Scheduler.rescheduleAll(ctx) } catch (e: Exception) {
            Stability.record(ctx, "إعادة جدولة بعد الإقلاع", e)
        }
    }
}
