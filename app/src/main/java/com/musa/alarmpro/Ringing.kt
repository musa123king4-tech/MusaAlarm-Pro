package com.musa.alarmpro

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import java.util.Locale

/** خدمة رنين أمامية: صوت + اهتزاز + كشاف + إشعار شاشة كاملة، وإيقاف تلقائي. */
class RingingService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var wakeLock: PowerManager.WakeLock? = null
    private var tts: TextToSpeech? = null
    private var alarmId: Long = -1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            if (intent?.action == ACTION_STOP) { stopEverything(); return START_NOT_STICKY }
            alarmId = intent?.getLongExtra(Scheduler.EXTRA_ID, -1) ?: -1
            val alarm = Store.get(this, alarmId) ?: AlarmItem(label = "منبه")
            Notify.channels(this)
            val full = PendingIntent.getActivity(
                this, 9100,
                Intent(this, RingingActivity::class.java).apply {
                    putExtra(Scheduler.EXTRA_ID, alarm.id)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notif: Notification = NotificationCompat.Builder(this, Notify.CH_RING)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle("${alarm.icon} ${alarm.label}")
                .setContentText("${alarm.timeText()} • اضغط للإيقاف")
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setOngoing(true).setAutoCancel(false)
                .setFullScreenIntent(full, true)
                .setContentIntent(full)
                .build()
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(9101, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else startForeground(9101, notif)

            try {
                val pm = getSystemService(POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MusaAlarm:ring").apply {
                    acquire(15 * 60 * 1000L)
                }
            } catch (_: Exception) {}

            if (Store.bool(this, "dnd_alarm", false)) setDnd(true)
            Effects.startMelody(this, alarm.melody, alarm.volume, alarm.rampSec,
                if (alarm.melody == Melody.DEVICE) alarm.deviceRingtoneUri else alarm.customAudioUri)
            Effects.startVibrate(this, alarm.vibrate)
            Effects.startTorch(this, alarm.torch)
            if (alarm.tts) speak(alarm)

            // فتح شاشة الرنين مباشرة أيضًا
            try {
                startActivity(Intent(this, RingingActivity::class.java).apply {
                    putExtra(Scheduler.EXTRA_ID, alarm.id)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                })
            } catch (_: Exception) {}

            val autoStop = alarm.autoStopMin.coerceIn(1, 60) * 60000L
            handler.removeCallbacksAndMessages(null)
            handler.postDelayed({
                Notify.info(this, "⏰ توقف المنبه تلقائيًا", "${alarm.label} بعد ${alarm.autoStopMin} دقيقة")
                stopEverything()
                sendBroadcast(Intent(ACTION_AUTO_STOPPED).setPackage(packageName))
            }, autoStop)
        } catch (e: Exception) { Stability.record(this, "خدمة الرنين", e) }
        return START_STICKY
    }

    private fun speak(alarm: AlarmItem) {
        try {
            tts = TextToSpeech(this) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale("ar")
                    val text = "${alarm.label}. ${Phrases.randomWake()}"
                    handler.postDelayed({
                        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "wake")
                    }, 1200)
                }
            }
        } catch (_: Exception) {}
    }

    private fun setDnd(on: Boolean) {
        try {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            if (nm.isNotificationPolicyAccessGranted) {
                nm.setInterruptionFilter(
                    if (on) NotificationManager.INTERRUPTION_FILTER_ALARMS
                    else NotificationManager.INTERRUPTION_FILTER_ALL
                )
            }
        } catch (_: Exception) {}
    }

    private fun stopEverything() {
        try {
            Effects.stopAll(this)
            tts?.stop(); tts?.shutdown(); tts = null
            if (Store.bool(this, "dnd_alarm", false)) setDnd(false)
            wakeLock?.let { if (it.isHeld) it.release() }
            handler.removeCallbacksAndMessages(null)
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {}
        stopSelf()
    }

    override fun onDestroy() {
        try { Effects.stopAll(this) } catch (_: Exception) {}
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.musa.alarmpro.STOP_RING"
        const val ACTION_AUTO_STOPPED = "com.musa.alarmpro.AUTO_STOPPED"
        fun start(ctx: Context, alarmId: Long) {
            val i = Intent(ctx, RingingService::class.java).putExtra(Scheduler.EXTRA_ID, alarmId)
            try {
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
            } catch (e: Exception) {
                Stability.record(ctx, "بدء خدمة الرنين", e)
                try { ctx.startService(i) } catch (_: Exception) {}
            }
        }
        fun stop(ctx: Context) {
            try {
                ctx.startService(Intent(ctx, RingingService::class.java).setAction(ACTION_STOP))
            } catch (_: Exception) {
                try { ctx.stopService(Intent(ctx, RingingService::class.java)) } catch (_: Exception) {}
            }
        }
    }
}
