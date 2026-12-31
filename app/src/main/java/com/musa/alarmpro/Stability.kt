package com.musa.alarmpro

import android.app.Application
import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** تسجيل آخر عطل/خطأ محاصَر وعرضه في الواجهة — درس CameraRingPro. */
object Stability {
    fun record(ctx: Context, where: String, e: Throwable) {
        try {
            val time = SimpleDateFormat("MM-dd HH:mm", Locale.US).format(Date())
            val msg = "$time • $where: ${e.javaClass.simpleName} ${e.message ?: ""}".take(220)
            ctx.getSharedPreferences("musa_alarm", Context.MODE_PRIVATE)
                .edit().putString("last_error", msg).apply()
        } catch (_: Exception) {}
    }
    fun last(ctx: Context): String =
        ctx.getSharedPreferences("musa_alarm", Context.MODE_PRIVATE).getString("last_error", "") ?: ""
    fun clear(ctx: Context) =
        ctx.getSharedPreferences("musa_alarm", Context.MODE_PRIVATE).edit().remove("last_error").apply()
}

class AlarmApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            Stability.record(this, "عطل ${thread.name}", e)
            prev?.uncaughtException(thread, e)
        }
        try { Notify.channels(this); Scheduler.rescheduleAll(this) } catch (_: Exception) {}
    }
}
