package com.musa.alarmpro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random
import com.google.zxing.integration.android.IntentIntegrator
import com.google.zxing.integration.android.IntentResult

/** شاشة الرنين الكاملة فوق قفل الشاشة + مهام الإيقاف. */
class RingingActivity : AppCompatActivity(), SensorEventListener {
    private lateinit var alarm: AlarmItem
    private lateinit var theme: AlarmTheme
    private val handler = Handler(Looper.getMainLooper())
    private var taskDone = false
    private var solved = 0
    private var mathAnswer = 0
    private lateinit var taskBox: LinearLayout
    private lateinit var statusTv: TextView
    private var sensorManager: SensorManager? = null
    private var shakes = 0
    private var steps = 0
    private var lastShakeAt = 0L
    private var memorySeq: List<Int> = emptyList()
    private var memoryInput = mutableListOf<Int>()
    private var memoryShowing = false
    private var effectiveTask: TaskType? = null
    private var qrFails = 0
    private var stepBaseline = -1f
    private val taskType: TaskType get() = effectiveTask ?: alarm.task
    private val autoStopReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) { finish() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            if (Build.VERSION.SDK_INT >= 27) {
                setShowWhenLocked(true); setTurnScreenOn(true)
            } else {
                @Suppress("DEPRECATION")
                window.addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                        WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                )
            }
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val id = intent.getLongExtra(Scheduler.EXTRA_ID, -1)
            alarm = Store.get(this, id) ?: AlarmItem()
            theme = if (alarm.themeId.isNotEmpty()) Themes.byId(alarm.themeId)
                    else Themes.byId(Store.themeId(this))
            if (alarm.sunriseMin > 0) sunrise()
            buildUi()
            registerReceiver(autoStopReceiver, IntentFilter(RingingService.ACTION_AUTO_STOPPED))
            startSensors()
            pulseIcon()
        } catch (e: Exception) { Stability.record(this, "شاشة الرنين", e) }
    }

    private fun sunrise() {
        // شروق تدريجي: إضاءة الشاشة ترتفع ببطء أثناء الرنين
        var level = 0.05f
        val r = object : Runnable {
            override fun run() {
                level = (level + 0.02f).coerceAtMost(1f)
                window.attributes = window.attributes.apply { screenBrightness = level }
                if (level < 1f) handler.postDelayed(this, 700)
            }
        }
        handler.post(r)
    }

    private fun tv(text: String, size: Float, color: Int = theme.text, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text; textSize = size; setTextColor(color); gravity = Gravity.CENTER
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private lateinit var iconTv: TextView
    private fun pulseIcon() {
        if (!Store.bool(this, "animations", true)) return
        iconTv.animate().scaleX(1.25f).scaleY(1.25f).rotation(6f).setDuration(420)
            .withEndAction {
                iconTv.animate().scaleX(1f).scaleY(1f).rotation(-6f).setDuration(420)
                    .withEndAction { if (!isFinishing) pulseIcon() }.start()
            }.start()
    }

    private fun buildUi() {
        val root = FrameLayout(this)
        val bg = AnimatedBackgroundView(this).apply {
            theme = this@RingingActivity.theme
            style = Store.bgStyle(this@RingingActivity)
            animationsOn = Store.bool(this@RingingActivity, "animations", true)
            density = Store.int(this@RingingActivity, "density", 70)
        }
        root.addView(bg, FrameLayout.LayoutParams(-1, -1))
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 90, 48, 60)
        }
        iconTv = tv(alarm.icon, 84f)
        col.addView(iconTv)
        col.addView(tv(alarm.label, 34f, theme.accent2, true))
        col.addView(tv(alarm.timeText(), 58f, theme.text, true))
        if (alarm.note.isNotEmpty()) col.addView(tv(alarm.note, 18f))
        col.addView(tv(Phrases.randomWake(), 19f, theme.accent))
        statusTv = tv("", 18f, theme.accent2, true)
        col.addView(statusTv)
        taskBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, 36, 0, 20)
        }
        col.addView(taskBox)
        if (alarm.wheel) spinWheel(col) else buildTask()

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        val snoozeBtn = Button(this).apply {
            text = if (alarm.snoozeUsed < alarm.snoozeMax)
                "😴 غفوة ${alarm.snoozeMin}د (${alarm.snoozeMax - alarm.snoozeUsed} باقية)"
            else "😴 لا غفوات باقية"
            textSize = 18f; isEnabled = alarm.snoozeUsed < alarm.snoozeMax
            setOnClickListener { snooze() }
        }
        val stopBtn = Button(this).apply {
            text = "✅ إيقاف"; textSize = 20f
            setOnClickListener { tryStop() }
        }
        row.addView(snoozeBtn, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(stopBtn, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(row)
        scroll.addView(col)
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        col.alpha = 0f; col.translationY = 80f
        col.animate().alpha(1f).translationY(0f).setDuration(650)
            .setInterpolator(OvershootInterpolator(1.2f)).start()
    }

    private fun buildTask() {
        taskBox.removeAllViews()
        when (taskType) {
            TaskType.NONE -> { taskDone = true; statusTv.text = "اضغط إيقاف لتبدأ يومك 🚀" }
            TaskType.MATH -> {
                solved = 0; newMath()
            }
            TaskType.PHRASE -> {
                statusTv.text = "اكتب العبارة التالية بالضبط لإيقاف المنبه:"
                taskBox.addView(tv("«${alarm.phrase}»", 24f, theme.accent2, true))
                val input = EditText(this).apply { hint = "اكتب هنا…"; gravity = Gravity.CENTER; textSize = 20f }
                taskBox.addView(input)
                taskBox.addView(Button(this).apply {
                    text = "تحقق ✔️"
                    setOnClickListener {
                        if (input.text.toString().trim() == alarm.phrase.trim()) completeTask()
                        else { shakeView(input); statusTv.text = "مو مضبوطة، حاول مرة ثانية 💪" }
                    }
                })
            }
            TaskType.SHAKE -> statusTv.text = "هزّ الجوال ${alarm.shakeCount} مرة! 📳 (0/${alarm.shakeCount})"
            TaskType.STEPS -> statusTv.text = "امشِ ${alarm.stepsGoal} خطوة! 🚶 (0/${alarm.stepsGoal})"
            TaskType.QR -> buildQrTask()
            TaskType.MEMORY -> startMemory()
        }
    }

    private fun newMath() {
        val (q, a) = when (alarm.taskLevel) {
            1 -> { val x = Random.nextInt(3, 20); val y = Random.nextInt(3, 20); "$x + $y" to x + y }
            2 -> if (Random.nextBoolean()) {
                val x = Random.nextInt(12, 60); val y = Random.nextInt(11, 50); "$x + $y" to x + y
            } else { val x = Random.nextInt(4, 13); val y = Random.nextInt(3, 12); "$x × $y" to x * y }
            3 -> { val x = Random.nextInt(13, 29); val y = Random.nextInt(6, 16); "$x × $y" to x * y }
            else -> {
                val x = Random.nextInt(25, 60); val y = Random.nextInt(11, 30); val z = Random.nextInt(5, 40)
                "$x × $y − $z" to x * y - z
            }
        }
        mathAnswer = a
        statusTv.text = "حل المسألة لإيقاف المنبه 🧮 (${solved + 1}/${alarm.taskCount})"
        taskBox.removeAllViews()
        taskBox.addView(tv("= $q", 42f, theme.accent2, true))
        val input = EditText(this).apply {
            hint = "الجواب"; gravity = Gravity.CENTER; textSize = 26f
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_FLAG_SIGNED
        }
        taskBox.addView(input)
        taskBox.addView(Button(this).apply {
            text = "تحقق ✔️"; textSize = 19f
            setOnClickListener {
                val v = input.text.toString().trim().toIntOrNull()
                if (v == mathAnswer) {
                    solved++; Effects.buzz(this@RingingActivity, 60)
                    if (solved >= alarm.taskCount) completeTask() else newMath()
                } else { shakeView(input); statusTv.text = "غلط! ركّز يا بطل 💪 (${solved + 1}/${alarm.taskCount})" }
            }
        })
    }

    private fun startMemory() {
        val len = 3 + alarm.taskLevel
        memorySeq = List(len) { Random.nextInt(4) }
        memoryInput.clear(); memoryShowing = true
        statusTv.text = "احفظ تسلسل الألوان… 🧠"
        taskBox.removeAllViews()
        val colors = listOf(Color.parseColor("#FF2E97"), Color.parseColor("#00E5FF"),
            Color.parseColor("#FFD54F"), Color.parseColor("#00E5A0"))
        val grid = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        val cells = colors.map { c ->
            View(this).apply {
                setBackgroundColor(c); alpha = 0.35f
                layoutParams = LinearLayout.LayoutParams(150, 150).apply { setMargins(10, 10, 10, 10) }
            }
        }
        cells.forEach { grid.addView(it) }
        taskBox.addView(grid)
        memorySeq.forEachIndexed { i, idx ->
            handler.postDelayed({ cells[idx].alpha = 1f }, 700L * (i + 1))
            handler.postDelayed({ cells[idx].alpha = 0.35f }, 700L * (i + 1) + 450)
        }
        handler.postDelayed({
            memoryShowing = false
            statusTv.text = "الحين كرّر التسلسل بالضغط على الألوان 👆"
            cells.forEachIndexed { idx, cell ->
                cell.setOnClickListener {
                    if (memoryShowing || taskDone) return@setOnClickListener
                    cell.alpha = 1f
                    handler.postDelayed({ cell.alpha = 0.35f }, 260)
                    Effects.buzz(this, 35)
                    memoryInput.add(idx)
                    val pos = memoryInput.size - 1
                    if (memoryInput[pos] != memorySeq[pos]) {
                        statusTv.text = "غلط! نعيد من جديد 🧠"
                        handler.postDelayed({ startMemory() }, 900)
                    } else if (memoryInput.size == memorySeq.size) completeTask()
                    else statusTv.text = "أحسنت… (${memoryInput.size}/${memorySeq.size})"
                }
            }
        }, 700L * (memorySeq.size + 1))
    }

    private fun shakeView(v: View) {
        v.animate().translationX(26f).setDuration(55).withEndAction {
            v.animate().translationX(-26f).setDuration(55).withEndAction {
                v.animate().translationX(0f).setDuration(55).start()
            }.start()
        }.start()
        Effects.buzz(this, 120)
    }

    private fun completeTask() {
        taskDone = true
        statusTv.text = "أنجزت المهمة يا أسطورة! 👑 اضغط إيقاف"
        Effects.buzz(this, 200)
        Toast.makeText(this, "✅ المهمة اكتملت", Toast.LENGTH_SHORT).show()
    }

    private fun tryStop() {
        if (!taskDone) {
            statusTv.text = "أكمل المهمة أولًا يا بطل 💪"
            shakeView(taskBox)
            return
        }
        Store.recordWake(this, alarm.snoozeUsed)
        val snoozes = alarm.snoozeUsed
        alarm.snoozeUsed = 0; Store.upsert(this, alarm)
        RingingService.stop(this)
        Scheduler.scheduleWakeCheck(this, alarm)
        showSuccess(snoozes)
    }

    private fun snooze() {
        if (alarm.snoozeUsed >= alarm.snoozeMax) return
        alarm.snoozeUsed++
        Store.upsert(this, alarm)
        Scheduler.scheduleSnooze(this, alarm)
        RingingService.stop(this)
        Toast.makeText(this, "😴 غفوة ${alarm.snoozeMin} دقائق", Toast.LENGTH_SHORT).show()
        finish()
    }

    /** عجلة الحظ: تدور وتختار مهمة إيقاف عشوائية. */
    private fun spinWheel(col: LinearLayout) {
        val options = mutableListOf(TaskType.MATH, TaskType.PHRASE, TaskType.SHAKE, TaskType.MEMORY, TaskType.STEPS)
        if (alarm.qrCode.isNotEmpty()) options.add(TaskType.QR)
        val wheelTv = tv("🎡", 110f)
        taskBox.addView(wheelTv)
        statusTv.text = "عجلة الحظ تدور… وش بتكون مهمتك اليوم؟ 🎡"
        if (Store.bool(this, "animations", true)) {
            wheelTv.animate().rotationBy(1440f + Random.nextInt(360)).setDuration(2600)
                .setInterpolator(android.view.animation.DecelerateInterpolator())
                .withEndAction {
                    effectiveTask = options.random()
                    statusTv.text = "مهمتك: ${taskType.icon} ${taskType.label}"
                    handler.postDelayed({ buildTask(); startSensors() }, 900)
                }.start()
        } else {
            effectiveTask = options.random()
            statusTv.text = "مهمتك: ${taskType.icon} ${taskType.label}"
            buildTask(); startSensors()
        }
    }

    private fun buildQrTask() {
        statusTv.text = "امسح رمز QR/الباركود المسجل (المطبخ/الحمام) 📷"
        taskBox.removeAllViews()
        taskBox.addView(Button(this).apply {
            text = "📷 افتح الكاميرا وامسح"; textSize = 20f
            setOnClickListener { launchScan() }
        })
        val fallback = Button(this).apply {
            text = "تعذّر المسح؟ مهمة بديلة 🧮"; isEnabled = false
            setOnClickListener {
                effectiveTask = TaskType.MATH; solved = 0; buildTask()
            }
        }
        taskBox.addView(fallback)
        // بديل احتياطي بعد 90 ثانية حتى لا يعلق المنبه للأبد
        handler.postDelayed({ fallback.isEnabled = true }, 90000)
    }

    private fun launchScan() {
        try {
            if (checkSelfPermission(android.Manifest.permission.CAMERA) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.CAMERA), 7001)
                statusTv.text = "نحتاج إذن الكاميرا لمسح الرمز 📷"
                return
            }
            IntentIntegrator(this).apply {
                setDesiredBarcodeFormats(IntentIntegrator.ALL_CODE_TYPES)
                setPrompt("وجّه الكاميرا نحو الرمز المسجل")
                setBeepEnabled(true); setOrientationLocked(false)
                initiateScan()
            }
        } catch (e: Exception) {
            Stability.record(this, "مسح QR", e)
            statusTv.text = "تعذّر فتح الماسح، استخدم المهمة البديلة 🧮"
            effectiveTask = TaskType.MATH; solved = 0; buildTask()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val result: IntentResult? = IntentIntegrator.parseActivityResult(requestCode, resultCode, data)
        if (result != null) {
            val contents = result.contents
            when {
                contents == null -> statusTv.text = "أُلغي المسح، حاول مرة ثانية 📷"
                contents == alarm.qrCode -> completeTask()
                else -> {
                    qrFails++
                    statusTv.text = "هذا مو الرمز المسجل! ($qrFails) امسح رمز المطبخ/الحمام الصحيح 📷"
                    shakeView(taskBox)
                    if (qrFails >= 3) {
                        statusTv.text = "ثلاث محاولات خاطئة: مهمة رياضية بديلة 🧮"
                        effectiveTask = TaskType.MATH; solved = 0; buildTask()
                    }
                }
            }
        } else super.onActivityResult(requestCode, resultCode, data)
    }

    /** بعد الإيقاف: رسالة الليل + أذكار الصباح بعدّاد + حالة الرفيق. */
    private fun showSuccess(snoozes: Int) {
        val root = FrameLayout(this)
        root.addView(AnimatedBackgroundView(this).apply {
            theme = this@RingingActivity.theme; style = Store.bgStyle(this@RingingActivity)
            animationsOn = Store.bool(this@RingingActivity, "animations", true)
        }, FrameLayout.LayoutParams(-1, -1))
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 80, 48, 60)
        }
        val (emoji, stage) = Unlocks.companionStage(this)
        col.addView(tv(emoji, 90f))
        col.addView(tv("صحيت يا أسطورة! 👑", 32f, theme.accent2, true))
        col.addView(tv("رفيقك: $stage • مستوى ${Unlocks.level(this)} • سلسلة ${Store.int(this, "wake_streak", 0)} يوم", 17f))
        if (snoozes == 0) col.addView(tv("بدون غفوة! رفيقك نما اليوم 🌱", 17f, theme.accent))
        else col.addView(tv("غفوات اليوم: $snoozes — رفيقك ذبل شوي، بكرة أفضل 💪", 16f))
        val nightMsg = Store.str(this, "night_message")
        if (nightMsg.isNotEmpty()) {
            col.addView(tv("💌 رسالتك من الليل:", 18f, theme.accent, true))
            col.addView(tv(nightMsg, 22f, theme.text, true))
        }
        if (Store.bool(this, "azkar_on", true)) {
            col.addView(tv("🤲 أذكار الصباح", 24f, theme.accent2, true))
            Azkar.list.forEach { (zikr, count) ->
                var left = count
                val btn = Button(this).apply {
                    text = "$zikr\n($left)"; textSize = 17f
                    setOnClickListener {
                        if (left > 0) { left--; text = "$zikr\n($left)"; Effects.buzz(this@RingingActivity, 25) }
                        if (left == 0) { text = "✅ $zikr"; isEnabled = false }
                    }
                }
                col.addView(btn)
            }
        }
        col.addView(Button(this).apply {
            text = "ابدأ يومك 🚀"; textSize = 21f
            setOnClickListener { finish() }
        })
        scroll.addView(col)
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
    }

    private fun startSensors() {
        if (taskType != TaskType.SHAKE && taskType != TaskType.STEPS) return
        try {
            sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
            val type = if (taskType == TaskType.STEPS) Sensor.TYPE_STEP_COUNTER
                       else Sensor.TYPE_ACCELEROMETER
            sensorManager?.getDefaultSensor(type)?.let {
                sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
            }
            if (taskType == TaskType.STEPS &&
                sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) == null &&
                sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) == null) {
                // بديل: عدّ الهزات القوية كخطوات
                sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
                    sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
                }
            }
        } catch (_: Exception) {}
    }

    override fun onSensorChanged(event: SensorEvent) {
        try {
            if (taskDone) return
            if (event.sensor.type == Sensor.TYPE_STEP_COUNTER) {
                val total = event.values[0]
                if (stepBaseline < 0) stepBaseline = total
                steps = (total - stepBaseline).toInt().coerceAtLeast(0)
                statusTv.text = "امشِ ${alarm.stepsGoal} خطوة! 🚶 ($steps/${alarm.stepsGoal})"
                if (steps >= alarm.stepsGoal) completeTask()
                return
            }
            if (event.sensor.type == Sensor.TYPE_STEP_DETECTOR) {
                steps++
                statusTv.text = "امشِ ${alarm.stepsGoal} خطوة! 🚶 ($steps/${alarm.stepsGoal})"
                if (steps >= alarm.stepsGoal) completeTask()
                return
            }
            val (x, y, z) = event.values
            val mag = sqrt(x * x + y * y + z * z)
            val now = System.currentTimeMillis()
            if (mag > 22f && now - lastShakeAt > 350) {
                lastShakeAt = now
                if (taskType == TaskType.SHAKE) {
                    shakes++
                    statusTv.text = "هزّ الجوال ${alarm.shakeCount} مرة! 📳 ($shakes/${alarm.shakeCount})"
                    if (shakes >= alarm.shakeCount) completeTask()
                } else if (taskType == TaskType.STEPS) {
                    steps++
                    statusTv.text = "امشِ ${alarm.stepsGoal} خطوة! 🚶 ($steps/${alarm.stepsGoal})"
                    if (steps >= alarm.stepsGoal) completeTask()
                }
            }
            if (abs(mag - 9.8f) > 30f) { /* حماية من قيم شاذة */ }
        } catch (_: Exception) {}
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        Toast.makeText(this, "أكمل المهمة أو خذ غفوة 😴", Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(autoStopReceiver)
            sensorManager?.unregisterListener(this)
            handler.removeCallbacksAndMessages(null)
        } catch (_: Exception) {}
        super.onDestroy()
    }
}
