package com.musa.alarmpro

import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/** تأكيد الصحوة: «صاحي؟» — إن لم يرد خلال دقيقتين يرجع المنبه يرن. */
class WakeCheckActivity : AppCompatActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private var answered = false
    private lateinit var countdown: TextView
    private var secondsLeft = 120

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val alarmId = intent.getLongExtra(Scheduler.EXTRA_ID, -1)
            val theme = Themes.byId(Store.themeId(this))
            val root = FrameLayout(this)
            root.addView(AnimatedBackgroundView(this).apply {
                this.theme = theme; style = Store.bgStyle(this@WakeCheckActivity)
                animationsOn = Store.bool(this@WakeCheckActivity, "animations", true)
            }, FrameLayout.LayoutParams(-1, -1))
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                setPadding(60, 60, 60, 60)
            }
            col.addView(TextView(this).apply {
                text = "👀"; textSize = 90f; gravity = Gravity.CENTER
            })
            col.addView(TextView(this).apply {
                text = "صاحي يا موسى؟"; textSize = 36f; gravity = Gravity.CENTER
                setTextColor(theme.text); setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            countdown = TextView(this).apply {
                textSize = 19f; gravity = Gravity.CENTER; setTextColor(theme.accent2)
            }
            col.addView(countdown)
            col.addView(Button(this).apply {
                text = "✅ صاحي ونشيط!"; textSize = 24f
                setOnClickListener {
                    answered = true
                    Toast.makeText(this@WakeCheckActivity, "👑 عاش الأسطورة", Toast.LENGTH_LONG).show()
                    finish()
                }
            })
            root.addView(col, FrameLayout.LayoutParams(-1, -1))
            setContentView(root)
            Effects.buzz(this, 300)
            tick(alarmId)
        } catch (e: Exception) { Stability.record(this, "تأكيد الصحوة", e); finish() }
    }

    private fun tick(alarmId: Long) {
        if (answered || isFinishing) return
        countdown.text = "إذا ما رديت خلال $secondsLeft ثانية بيرجع المنبه يرن 🔔"
        if (secondsLeft <= 0) {
            // ما رد: يرجع يرن من جديد
            val alarm = Store.get(this, alarmId)
            if (alarm != null) RingingService.start(this, alarm.id)
            finish()
            return
        }
        secondsLeft--
        handler.postDelayed({ tick(alarmId) }, 1000)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
