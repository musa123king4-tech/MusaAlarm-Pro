package com.musa.alarmpro

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.Ringtone
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import kotlin.math.PI
import kotlin.math.sin

/** مؤثرات الرنين: نغمات مولّدة، اهتزاز بأنماط، كشاف بإيقاعات. كلها قابلة للإيقاف الفوري. */
object Effects {
    private val handler = Handler(Looper.getMainLooper())
    private var track: AudioTrack? = null
    private var toneThread: Thread? = null
    @Volatile private var playing = false
    private var systemRingtone: Ringtone? = null
    private var mediaPlayer: MediaPlayer? = null
    private var sleepThread: Thread? = null
    @Volatile private var sleepPlaying = false
    private var torchOn = false
    private var torchRunnable: Runnable? = null
    private var currentMelody: Melody? = null
    var onBeat: (() -> Unit)? = null

    fun startMelody(ctx: Context, melody: Melody, volumePct: Int, rampSec: Int, customUri: String = "") {
        stopMelody()
        currentMelody = melody
        if (melody == Melody.CUSTOM && customUri.isNotEmpty()) {
            try {
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    setDataSource(ctx, Uri.parse(customUri))
                    isLooping = true
                    val v = volumePct / 100f
                    setVolume(if (rampSec > 0) 0.05f else v, if (rampSec > 0) 0.05f else v)
                    prepare(); start()
                    if (rampSec > 0) {
                        var step = 0
                        val r = object : Runnable {
                            override fun run() {
                                step++
                                val f = (0.05f + (v - 0.05f) * step / 20f).coerceAtMost(v)
                                try { setVolume(f, f) } catch (_: Exception) {}
                                if (step < 20) handler.postDelayed(this, rampSec * 50L)
                            }
                        }
                        handler.postDelayed(r, rampSec * 50L)
                    }
                }
                return
            } catch (e: Exception) { Stability.record(ctx, "الصوت الخاص", e) }
        }
        if (melody == Melody.SYSTEM) {
            try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                systemRingtone = RingtoneManager.getRingtone(ctx, uri)?.apply {
                    audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                    if (Build.VERSION.SDK_INT >= 28) isLooping = true
                    play()
                }
            } catch (e: Exception) { Stability.record(ctx, "نغمة النظام", e) }
            return
        }
        playing = true
        val startAt = System.currentTimeMillis()
        toneThread = Thread {
            try {
                val sampleRate = 44100
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
                )
                val t = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder().setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, sampleRate))
                    .setTransferMode(AudioTrack.MODE_STREAM).build()
                track = t; t.play()
                var idx = 0
                while (playing) {
                    val freq = melody.notes[idx % melody.notes.size]
                    idx++
                    handler.post { try { onBeat?.invoke() } catch (_: Exception) {} }
                    val durMs = melody.tempoMs
                    val samples = (sampleRate * durMs / 1000).toInt()
                    val buf = ShortArray(samples)
                    val rampFactor = if (rampSec <= 0) 1f else
                        ((System.currentTimeMillis() - startAt) / (rampSec * 1000f)).coerceIn(0.05f, 1f)
                    val vol = (volumePct / 100f) * rampFactor * 0.85f
                    for (i in 0 until samples) {
                        val env = when {
                            i < samples * 0.08 -> i / (samples * 0.08f)
                            i > samples * 0.75 -> (samples - i) / (samples * 0.25f)
                            else -> 1f
                        }
                        val v = sin(2 * PI * freq * i / sampleRate) * 0.8 +
                            sin(2 * PI * freq * 2 * i / sampleRate) * 0.2
                        buf[i] = (v * env * vol * Short.MAX_VALUE).toInt().toShort()
                    }
                    if (!playing) break
                    t.write(buf, 0, buf.size)
                    // فجوة قصيرة بين النغمات
                    val gap = ShortArray(sampleRate / 20)
                    t.write(gap, 0, gap.size)
                }
                try { t.stop(); t.release() } catch (_: Exception) {}
            } catch (e: Exception) { Stability.record(ctx, "توليد النغمة", e) }
        }.apply { isDaemon = true; start() }
    }

    fun stopMelody() {
        playing = false
        try { systemRingtone?.stop() } catch (_: Exception) {}
        systemRingtone = null
        try { mediaPlayer?.stop(); mediaPlayer?.release() } catch (_: Exception) {}
        mediaPlayer = null
        try { track?.pause(); track?.flush(); track?.stop(); track?.release() } catch (_: Exception) {}
        track = null
    }

    fun previewMelody(ctx: Context, melody: Melody) {
        startMelody(ctx, melody, 80, 0)
        handler.postDelayed({ if (currentMelody == melody) stopMelody() }, 3500)
    }

    private fun vibrator(ctx: Context): Vibrator? = try {
        if (Build.VERSION.SDK_INT >= 31) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else @Suppress("DEPRECATION") ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    } catch (_: Exception) { null }

    fun startVibrate(ctx: Context, pattern: VibratePattern) {
        if (pattern == VibratePattern.OFF) return
        try {
            val (timings, amps) = when (pattern) {
                VibratePattern.GENTLE -> longArrayOf(0, 200, 800) to intArrayOf(0, 90, 0)
                VibratePattern.HEART -> longArrayOf(0, 150, 120, 250, 700) to intArrayOf(0, 200, 0, 255, 0)
                VibratePattern.STRONG -> longArrayOf(0, 600, 200, 600, 200) to intArrayOf(0, 255, 0, 255, 0)
                VibratePattern.SOS -> longArrayOf(0, 150, 100, 150, 100, 150, 300, 450, 100, 450, 100, 450, 300) to
                    intArrayOf(0, 255, 0, 255, 0, 255, 0, 255, 0, 255, 0, 255, 0)
                VibratePattern.WAVE -> longArrayOf(0, 120, 80, 200, 80, 320, 80, 480, 400) to
                    intArrayOf(0, 60, 0, 120, 0, 190, 0, 255, 0)
                VibratePattern.OFF -> return
            }
            vibrator(ctx)?.vibrate(VibrationEffect.createWaveform(timings, amps, 0))
        } catch (e: Exception) { Stability.record(ctx, "الاهتزاز", e) }
    }
    fun previewVibrate(ctx: Context, pattern: VibratePattern) {
        startVibrate(ctx, pattern)
        handler.postDelayed({ stopVibrate(ctx) }, 2500)
    }
    fun stopVibrate(ctx: Context) { try { vibrator(ctx)?.cancel() } catch (_: Exception) {} }
    fun buzz(ctx: Context, ms: Long = 40) {
        try { vibrator(ctx)?.vibrate(VibrationEffect.createOneShot(ms, 160)) } catch (_: Exception) {}
    }

    private fun torchId(ctx: Context): String? = try {
        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id)
                .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    } catch (_: Exception) { null }

    fun setTorch(ctx: Context, on: Boolean) {
        try {
            val id = torchId(ctx) ?: return
            val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cm.setTorchMode(id, on); torchOn = on
        } catch (_: Exception) {}
    }

    fun startTorch(ctx: Context, mode: TorchMode) {
        stopTorch(ctx)
        if (mode == TorchMode.OFF) return
        if (mode == TorchMode.ON) { setTorch(ctx, true); return }
        val pattern: List<Pair<Boolean, Long>> = when (mode) {
            TorchMode.STROBE -> listOf(true to 120L, false to 120L)
            TorchMode.PULSE -> listOf(true to 700L, false to 500L)
            TorchMode.SOS -> listOf(
                true to 200L, false to 200L, true to 200L, false to 200L, true to 200L, false to 500L,
                true to 600L, false to 200L, true to 600L, false to 200L, true to 600L, false to 500L,
                true to 200L, false to 200L, true to 200L, false to 200L, true to 200L, false to 1200L
            )
            TorchMode.MUSIC -> listOf(true to 260L, false to 260L)
            else -> return
        }
        var i = 0
        val r = object : Runnable {
            override fun run() {
                val (on, dur) = pattern[i % pattern.size]; i++
                setTorch(ctx, on)
                handler.postDelayed(this, dur)
            }
        }
        torchRunnable = r; handler.post(r)
    }
    fun previewTorch(ctx: Context, mode: TorchMode) {
        startTorch(ctx, mode)
        handler.postDelayed({ stopTorch(ctx) }, 3000)
    }
    fun stopTorch(ctx: Context) {
        torchRunnable?.let { handler.removeCallbacks(it) }; torchRunnable = null
        if (torchOn) setTorch(ctx, false)
    }

    fun preAlert(ctx: Context, alarm: AlarmItem) {
        // تنبيه لطيف قبل المنبه: كشاف نابض + اهتزاز خفيف لدقيقة
        startTorch(ctx, TorchMode.PULSE)
        startVibrate(ctx, VibratePattern.GENTLE)
        handler.postDelayed({ stopTorch(ctx); stopVibrate(ctx) }, 60000)
    }

    /** أصوات نوم مولّدة: مطر (ضجيج مرشح) وبحر (موجات بطيئة)، تطفي نفسها بعد مدة. */
    fun startSleepSound(ctx: Context, kind: String, minutes: Int) {
        stopSleepSound()
        sleepPlaying = true
        sleepThread = Thread {
            try {
                val sampleRate = 44100
                val minBuf = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                val t = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(maxOf(minBuf, sampleRate))
                    .setTransferMode(AudioTrack.MODE_STREAM).build()
                t.play()
                val rnd = java.util.Random()
                var lp = 0.0
                var sampleIdx = 0L
                val endAt = System.currentTimeMillis() + minutes * 60000L
                while (sleepPlaying && System.currentTimeMillis() < endAt) {
                    val buf = ShortArray(sampleRate / 2)
                    for (i in buf.indices) {
                        val white = rnd.nextDouble() * 2 - 1
                        lp += (if (kind == "sea") 0.02 else 0.12) * (white - lp)
                        val wave = if (kind == "sea")
                            0.45 + 0.55 * (0.5 + 0.5 * sin(2 * PI * sampleIdx / (sampleRate * 9.0)))
                        else 0.8 + 0.2 * sin(2 * PI * sampleIdx / (sampleRate * 3.0))
                        buf[i] = (lp * wave * 0.55 * Short.MAX_VALUE).toInt().toShort()
                        sampleIdx++
                    }
                    t.write(buf, 0, buf.size)
                }
                try { t.stop(); t.release() } catch (_: Exception) {}
            } catch (e: Exception) { Stability.record(ctx, "أصوات النوم", e) }
        }.apply { isDaemon = true; start() }
        if (minutes > 0) handler.postDelayed({ stopSleepSound() }, minutes * 60000L)
    }
    fun stopSleepSound() { sleepPlaying = false }
    fun sleepPlayingNow() = sleepPlaying

    fun stopAll(ctx: Context) { stopMelody(); stopVibrate(ctx); stopTorch(ctx); onBeat = null }

    fun maxAlarmVolume(ctx: Context) {
        try {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
        } catch (_: Exception) {}
    }
}

object Notify {
    const val CH_RING = "ring"
    const val CH_INFO = "info"
    fun channels(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CH_RING, "رنين المنبه", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "شاشة رنين المنبه الكاملة"; setBypassDnd(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_INFO, "تنبيهات المنبه", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }
    private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 9002, Intent(ctx, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    fun preAlert(ctx: Context, alarm: AlarmItem) {
        channels(ctx)
        val n = NotificationCompat.Builder(ctx, CH_INFO)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("🔦 منبهك بعد ${alarm.preAlertMin} دقيقة")
            .setContentText("${alarm.icon} ${alarm.label} • ${alarm.timeText()}")
            .setContentIntent(openApp(ctx)).setAutoCancel(true).build()
        (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(5001, n)
    }
    fun bedtime(ctx: Context) {
        channels(ctx)
        val n = NotificationCompat.Builder(ctx, CH_INFO)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("🌙 وقت النوم يا بطل")
            .setContentText(Phrases.bedtime.random())
            .setContentIntent(openApp(ctx)).setAutoCancel(true).build()
        (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(5002, n)
    }
    fun info(ctx: Context, title: String, text: String, id: Int = 5003) {
        channels(ctx)
        val n = NotificationCompat.Builder(ctx, CH_INFO)
            .setSmallIcon(R.drawable.ic_launcher).setContentTitle(title).setContentText(text)
            .setContentIntent(openApp(ctx)).setAutoCancel(true).build()
        (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(id, n)
    }
}
