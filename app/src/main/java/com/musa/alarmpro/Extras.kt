package com.musa.alarmpro

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NextAlarmWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { updateOne(ctx, mgr, it) }
    }
    companion object {
        fun updateAll(ctx: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(ctx)
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, NextAlarmWidget::class.java))
                ids.forEach { updateOne(ctx, mgr, it) }
            } catch (_: Exception) {}
        }
        private fun updateOne(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val views = RemoteViews(ctx.packageName, R.layout.widget_next_alarm)
            val next = Scheduler.nextAlarm(ctx)
            views.setTextViewText(
                R.id.widget_body,
                if (next == null) "لا منبهات مفعّلة 😴"
                else {
                    val (alarm, at) = next
                    val day = SimpleDateFormat("EEE", Locale("ar")).format(Date(at))
                    "${alarm.icon} ${alarm.timeText()} • $day\n${alarm.label}"
                }
            )
            val pi = PendingIntent.getActivity(
                ctx, 9200, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_body, pi)
            mgr.updateAppWidget(id, views)
        }
    }
}

/** بلاطة إعدادات سريعة: تعرض المنبه القادم، والضغط يفتح التطبيق، والضغط المطوّل قيلولة 20د. */
class AlarmTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        try {
            val next = Scheduler.nextAlarm(this)
            qsTile?.apply {
                label = "منبّه موسى"
                state = if (next != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    subtitle = next?.let { "${it.first.icon} ${it.first.timeText()}" } ?: "لا منبه"
                }
                updateTile()
            }
        } catch (_: Exception) {}
    }
    override fun onClick() {
        super.onClick()
        try {
            val intent = Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                val pi = PendingIntent.getActivity(
                    this, 9201, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pi)
            } else {
                @Suppress("DEPRECATION") startActivityAndCollapse(intent)
            }
        } catch (_: Exception) {}
    }
}
