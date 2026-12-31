package com.musa.alarmpro

import android.Manifest
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** الواجهة الرئيسية: ساعة حية، منبهات، أدوات، مظاهر، رفيق وإنجازات، فحص موثوقية. */
class MainActivity : AppCompatActivity() {
    private lateinit var ui: Ui
    private lateinit var theme: AlarmTheme
    private val handler = Handler(Looper.getMainLooper())
    private var clockTv: TextView? = null
    private var countdownTv: TextView? = null
    private var searchQuery = ""
    private var timerEndAt = 0L
    private var timerTv: TextView? = null
    private var stopwatchStart = 0L
    private var stopwatchAccum = 0L
    private var stopwatchRunning = false
    private var stopwatchTv: TextView? = null

    private val ticker = object : Runnable {
        override fun run() {
            try { updateClock() } catch (_: Exception) {}
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleShortcut(intent)
        build()
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShortcut(intent)
        build()
    }
    override fun onResume() {
        super.onResume()
        build()
        handler.removeCallbacks(ticker); handler.post(ticker)
    }
    override fun onPause() {
        handler.removeCallbacks(ticker)
        super.onPause()
    }

    private fun handleShortcut(intent: Intent?) {
        when (intent?.action) {
            "com.musa.alarmpro.NEW_ALARM" ->
                startActivity(Intent(this, EditorActivity::class.java))
            "com.musa.alarmpro.NAP20" -> quickNap(20)
        }
    }

    private fun chipsRow(options: List<Pair<String, Boolean>>, onPick: (Int) -> Unit): HorizontalScrollView {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        options.forEachIndexed { i, (label, sel) -> row.addView(ui.chip(label, sel) { onPick(i) }) }
        return HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }
    }

    private fun build() {
        theme = Themes.byId(Store.themeId(this))
        val custom = Store.customAccent(this)
        if (custom != 0) theme = theme.copy(accent = custom)
        ui = Ui(this, theme)
        val root = FrameLayout(this)
        root.addView(AnimatedBackgroundView(this).apply {
            theme = this@MainActivity.theme
            style = Store.bgStyle(this@MainActivity)
            animationsOn = Store.bool(this@MainActivity, "animations", true)
            density = Store.int(this@MainActivity, "density", 60)
        }, FrameLayout.LayoutParams(-1, -1))
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(0, ui.dp(16f), 0, ui.dp(50f))
        }
        var delay = 0L
        fun add(view: android.view.View) { col.addView(view); ui.animateIn(view, delay); delay += 60 }

        // ===== الترويسة والساعة =====
        val head = ui.card()
        head.addView(ui.title("⏰ منبّه موسى الأسطوري", 27f).apply { gravity = Gravity.CENTER })
        head.addView(ui.sub("منبه مخصص بالكامل • كشاف • مهام • عجلة حظ • رفيق ينمو معك").apply {
            gravity = Gravity.CENTER
        })
        val clockStyle = Store.clockStyle(this)
        if (clockStyle == ClockStyle.ANALOG || clockStyle == ClockStyle.BOTH) {
            head.addView(AnalogClockView(this).apply {
                theme = this@MainActivity.theme
                animationsOn = Store.bool(this@MainActivity, "animations", true)
                layoutParams = LinearLayout.LayoutParams(ui.dp(230f), ui.dp(230f)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, ui.dp(10f), 0, ui.dp(4f))
                }
            })
        }
        clockTv = ui.title("", 52f).apply { gravity = Gravity.CENTER }
        head.addView(clockTv)
        countdownTv = ui.sub("", 17f).apply { gravity = Gravity.CENTER; setTextColor(theme.accent2) }
        head.addView(countdownTv)
        add(head)

        // ===== الرفيق والمستوى =====
        val (emoji, stage) = Unlocks.companionStage(this)
        val companion = ui.card()
        companion.addView(ui.title("$emoji رفيقك: $stage", 22f))
        companion.addView(ui.sub(
            "مستوى ${Unlocks.level(this)} • نقاط النمو ${Store.int(this, "companion_points", 0)} • " +
                "سلسلة ${Store.int(this, "wake_streak", 0)} يوم 🔥 • صحوات ${Store.int(this, "wake_total", 0)} • " +
                "بدون غفوة ${Store.int(this, "no_snooze_wakes", 0)} • غفوات ${Store.int(this, "snooze_total", 0)}"
        ))
        companion.addView(ui.sub("اصحَ بدون غفوة لينمو رفيقك، والغفوات تذبله. الإنجازات تفتح ثيمات وأصواتًا 🔒"))
        add(companion)

        // ===== المنبهات =====
        col.addView(ui.section("⏰ منبهاتي"))
        val search = EditText(this).apply {
            hint = "🔍 ابحث في المنبهات…"; setText(searchQuery); setTextColor(theme.text)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(ui.dp(14f), ui.dp(4f), ui.dp(14f), ui.dp(4f))
            }
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) {
                    val q = s?.toString() ?: ""
                    if (q != searchQuery) { searchQuery = q; build() }
                }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        col.addView(search)
        val alarms = Store.loadAlarms(this)
            .filter { searchQuery.isBlank() || it.label.contains(searchQuery, true) }
            .sortedWith(compareBy({ it.hour }, { it.minute }))
        if (alarms.isEmpty()) {
            val empty = ui.card()
            empty.addView(ui.title("لا منبهات بعد 😴", 19f))
            empty.addView(ui.sub("اضغط «منبه جديد» أو اختر قالبًا جاهزًا تحت."))
            add(empty)
        }
        alarms.forEach { alarm ->
            val card = ui.card()
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            }
            val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            texts.addView(ui.title("${alarm.icon} ${alarm.timeText()}", 30f))
            texts.addView(ui.sub("${alarm.label} • ${alarm.daysText()}"))
            val extras = mutableListOf<String>()
            if (alarm.wheel) extras.add("🎡 عجلة حظ")
            else if (alarm.task != TaskType.NONE) extras.add("${alarm.task.icon} ${alarm.task.label}")
            if (alarm.torch != TorchMode.OFF) extras.add("🔦 كشاف")
            if (alarm.wakeCheckMin > 0) extras.add("👀 تأكيد صحوة")
            if (alarm.enabled && alarm.nextTrigger() > 0)
                extras.add("يرن بعد ${formatRemaining(alarm.nextTrigger() - System.currentTimeMillis())}")
            if (extras.isNotEmpty()) texts.addView(ui.sub(extras.joinToString(" • "), 13f))
            row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(android.widget.Switch(this).apply {
                isChecked = alarm.enabled
                setOnCheckedChangeListener { _, v ->
                    alarm.enabled = v
                    if (v) alarm.snoozeUsed = 0
                    Store.upsert(this@MainActivity, alarm)
                    Scheduler.schedule(this@MainActivity, alarm)
                    Effects.buzz(this@MainActivity, 30)
                    build()
                }
            })
            card.addView(row)
            val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            btnRow.addView(ui.button("✏️ تعديل") {
                startActivity(Intent(this, EditorActivity::class.java).putExtra("alarm_id", alarm.id))
            }.apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
            btnRow.addView(ui.button("📋 نسخ") {
                val copy = alarm.copy(id = System.currentTimeMillis(), label = alarm.label + " (نسخة)")
                Store.upsert(this, copy); Scheduler.schedule(this, copy); build()
            }.apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
            btnRow.addView(ui.button("🗑️ حذف") {
                Scheduler.cancel(this, alarm); Store.delete(this, alarm.id); build()
            }.apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
            card.addView(btnRow)
            card.setOnClickListener {
                startActivity(Intent(this, EditorActivity::class.java).putExtra("alarm_id", alarm.id))
            }
            add(card)
        }
        val addCard = ui.card()
        addCard.addView(ui.button("➕ منبه جديد", true) {
            startActivity(Intent(this, EditorActivity::class.java))
        })
        addCard.addView(ui.sub("قوالب جاهزة:"))
        addCard.addView(chipsRow(listOf(
            "🕌 فجر 4:45", "🏫 مدرسة 6:30", "💪 رياضة 5:30", "💊 دواء 9:00", "🌙 نوم 23:00"
        ).map { it to false }) { i ->
            val (h, m, label, icon) = when (i) {
                0 -> listOf(4, 45, "صلاة الفجر", "🕌")
                1 -> listOf(6, 30, "المدرسة", "🏫")
                2 -> listOf(5, 30, "رياضة الصباح", "💪")
                3 -> listOf(9, 0, "الدواء", "💊")
                else -> listOf(23, 0, "وقت النوم", "🌙")
            }
            startActivity(Intent(this, EditorActivity::class.java)
                .putExtra("hour", h as Int).putExtra("minute", m as Int)
                .putExtra("label", label as String).putExtra("icon", icon as String))
        })
        add(addCard)

        // ===== قيلولة ومؤقت وساعة إيقاف =====
        col.addView(ui.section("⚡ أدوات سريعة"))
        val tools = ui.card()
        tools.addView(ui.title("😴 قيلولة سريعة"))
        tools.addView(chipsRow(listOf("10 دقائق", "20 دقيقة", "30 دقيقة", "45 دقيقة", "90 دقيقة")
            .map { it to false }) { i -> quickNap(listOf(10, 20, 30, 45, 90)[i]) })
        tools.addView(ui.title("⏲️ مؤقّت"))
        timerTv = ui.title("00:00", 34f).apply { gravity = Gravity.CENTER }
        tools.addView(timerTv)
        tools.addView(chipsRow(listOf("1د", "5د", "10د", "25د 🍅", "إيقاف").map { it to false }) { i ->
            if (i == 4) { timerEndAt = 0; timerTv?.text = "00:00" }
            else {
                timerEndAt = System.currentTimeMillis() + listOf(1, 5, 10, 25)[i] * 60000L
                Toast.makeText(this, "بدأ المؤقّت ⏲️", Toast.LENGTH_SHORT).show()
            }
        })
        tools.addView(ui.title("⏱️ ساعة إيقاف"))
        stopwatchTv = ui.title("00:00.0", 34f).apply { gravity = Gravity.CENTER }
        tools.addView(stopwatchTv)
        val swRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        swRow.addView(ui.button(if (stopwatchRunning) "⏸️ إيقاف مؤقت" else "▶️ بدء") {
            if (stopwatchRunning) {
                stopwatchAccum += SystemClock.elapsedRealtime() - stopwatchStart
                stopwatchRunning = false
            } else {
                stopwatchStart = SystemClock.elapsedRealtime(); stopwatchRunning = true
            }
            build()
        }.apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        swRow.addView(ui.button("↺ تصفير") {
            stopwatchRunning = false; stopwatchAccum = 0; stopwatchTv?.text = "00:00.0"
        }.apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        tools.addView(swRow)
        add(tools)

        // ===== حاسبة النوم ووضع النوم =====
        val sleep = ui.card()
        sleep.addView(ui.title("🌙 حاسبة دورات النوم"))
        sleep.addView(ui.sub("إذا نمت الحين، أفضل أوقات الصحيان (دورات 90 دقيقة):"))
        val now = Calendar.getInstance()
        val cycles = (1..6).joinToString("\n") { c ->
            val t = (now.clone() as Calendar).apply { add(Calendar.MINUTE, 14 + c * 90) }
            val fmt = SimpleDateFormat("h:mm a", Locale("ar"))
            "• ${fmt.format(t.time)}  (${c} دورات • ${"%.1f".format(c * 1.5)} ساعة)"
        }
        sleep.addView(ui.sub(cycles, 16f))
        sleep.addView(ui.title("🎧 أصوات النوم المولّدة"))
        sleep.addView(chipsRow(listOf("🌧️ مطر", "🌊 بحر", "⏹️ إيقاف").map { it to false }) { i ->
            when (i) {
                0 -> { Effects.startSleepSound(this, "rain", Store.int(this, "sleep_minutes", 30))
                    Toast.makeText(this, "🌧️ مطر لمدة ${Store.int(this, "sleep_minutes", 30)} دقيقة", Toast.LENGTH_SHORT).show() }
                1 -> { Effects.startSleepSound(this, "sea", Store.int(this, "sleep_minutes", 30))
                    Toast.makeText(this, "🌊 بحر لمدة ${Store.int(this, "sleep_minutes", 30)} دقيقة", Toast.LENGTH_SHORT).show() }
                else -> Effects.stopSleepSound()
            }
        })
        sleep.addView(ui.sliderRow("إطفاء صوت النوم بعد", "${Store.int(this, "sleep_minutes", 30)} دقيقة",
            Store.int(this, "sleep_minutes", 30), 120) { v ->
            Store.setInt(this, "sleep_minutes", v.coerceAtLeast(5)); build()
        })
        sleep.addView(ui.switchRow("تذكير بموعد النوم", "إشعار لطيف قبل نومك",
            Store.bool(this, "bedtime_on", false)) { v ->
            Store.setBool(this, "bedtime_on", v); Scheduler.scheduleBedtime(this)
        })
        sleep.addView(ui.button("🕚 موعد النوم: ${Store.int(this, "bedtime_hour", 23)}:${String.format("%02d", Store.int(this, "bedtime_min", 0))}") {
            android.app.TimePickerDialog(this, { _, h, m ->
                Store.setInt(this, "bedtime_hour", h); Store.setInt(this, "bedtime_min", m)
                Scheduler.scheduleBedtime(this); build()
            }, Store.int(this, "bedtime_hour", 23), Store.int(this, "bedtime_min", 0), false).show()
        })
        val nightMsg = EditText(this).apply {
            setText(Store.str(this@MainActivity, "night_message"))
            hint = "💌 رسالة منك الليلة تطلع لك بعد الإيقاف…"
            setTextColor(theme.text)
        }
        sleep.addView(nightMsg)
        sleep.addView(ui.button("💾 حفظ رسالة الليل") {
            Store.setStr(this, "night_message", nightMsg.text.toString())
            Toast.makeText(this, "محفوظة، بتشوفها الصباح 💌", Toast.LENGTH_SHORT).show()
        })
        sleep.addView(ui.switchRow("أذكار الصباح بعد الإيقاف", "قائمة قصيرة بعدّاد",
            Store.bool(this, "azkar_on", true)) { v -> Store.setBool(this, "azkar_on", v) })
        sleep.addView(ui.switchRow("لا إزعاج إلا المنبه", "أثناء الرنين تُكتم بقية الإشعارات (يحتاج إذن)",
            Store.bool(this, "dnd_alarm", false)) { v ->
            Store.setBool(this, "dnd_alarm", v)
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            if (v && !nm.isNotificationPolicyAccessGranted) {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }
        })
        add(sleep)

        // ===== المظهر =====
        col.addView(ui.section("🎨 المظهر"))
        val look = ui.card()
        look.addView(ui.title("الثيمات (بعضها يُفتح بالإنجازات 🔒)"))
        look.addView(chipsRow(Themes.all.map { t ->
            val locked = !Unlocks.themeUnlocked(this, t.id)
            (if (locked) "🔒 ${t.name}" else t.name) to (Store.themeId(this) == t.id)
        }) { i ->
            val t = Themes.all[i]
            if (!Unlocks.themeUnlocked(this, t.id)) {
                Toast.makeText(this, "🔒 يفتح عند: ${Unlocks.themeReq[t.id]?.label}", Toast.LENGTH_LONG).show()
            } else { Store.setTheme(this, t.id); build() }
        })
        look.addView(ui.sub("لون مخصص للتمييز:"))
        look.addView(chipsRow(listOf(
            "افتراضي" to (Store.customAccent(this) == 0),
            "بنفسجي" to false, "سماوي" to false, "وردي" to false,
            "ذهبي" to false, "أخضر" to false, "برتقالي" to false
        )) { i ->
            val colors = listOf(0, "#7C4DFF", "#00B4D8", "#FF2E97", "#FFC400", "#00C853", "#FF6D00")
            Store.setCustomAccent(this, if (i == 0) 0 else Color.parseColor(colors[i] as String))
            build()
        })
        look.addView(ui.sub("الخلفية المتحركة:"))
        look.addView(chipsRow(BgStyle.values().map { it.label to (Store.bgStyle(this) == it) }) { i ->
            Store.setBg(this, BgStyle.values()[i]); build()
        })
        look.addView(ui.sub("شكل الساعة:"))
        look.addView(chipsRow(ClockStyle.values().map { it.label to (Store.clockStyle(this) == it) }) { i ->
            Store.setClock(this, ClockStyle.values()[i]); build()
        })
        look.addView(ui.switchRow("الأنميشن", "حركات الدخول والنبض والخلفيات",
            Store.bool(this, "animations", true)) { v -> Store.setBool(this, "animations", v); build() })
        look.addView(ui.sliderRow("كثافة الجسيمات", "${Store.int(this, "density", 60)}",
            Store.int(this, "density", 60), 140) { v ->
            Store.setInt(this, "density", v.coerceAtLeast(10)); build()
        })
        add(look)

        // ===== فحص المنبه =====
        col.addView(ui.section("🩺 فحص المنبه"))
        add(healthCard())

        // ===== نسخ احتياطي وآخر عطل =====
        val backup = ui.card()
        backup.addView(ui.title("💾 نسخ احتياطي"))
        backup.addView(ui.button("📤 تصدير المنبهات JSON (نسخ للحافظة)") {
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("MusaAlarmPro", Store.exportJson(this)))
            Toast.makeText(this, "نُسخ JSON للحافظة ✅", Toast.LENGTH_LONG).show()
        })
        val importInput = EditText(this).apply {
            hint = "الصق JSON هنا للاستيراد…"; setTextColor(theme.text); minLines = 2
        }
        backup.addView(importInput)
        backup.addView(ui.button("📥 استيراد من النص الملصوق") {
            try {
                val n = Store.importJson(this, importInput.text.toString())
                Scheduler.rescheduleAll(this)
                Toast.makeText(this, "استُورد $n منبه ✅", Toast.LENGTH_LONG).show()
                build()
            } catch (e: Exception) {
                Toast.makeText(this, "JSON غير صالح ❌", Toast.LENGTH_LONG).show()
            }
        })
        val lastErr = Stability.last(this)
        if (lastErr.isNotEmpty()) {
            backup.addView(ui.sub("⚠️ آخر خطأ مسجل: $lastErr"))
            backup.addView(ui.button("مسح سجل الخطأ") { Stability.clear(this); build() })
        }
        backup.addView(ui.sub("منبّه موسى الأسطوري v1.0 • تطبيق مستقل، مو تطبيق نظام 👑"))
        add(backup)

        scroll.addView(col)
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        updateClock()
    }

    private fun healthCard(): LinearLayout {
        val card = ui.card()
        fun row(ok: Boolean, label: String, fixLabel: String, fix: () -> Unit) {
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(0, ui.dp(5f), 0, ui.dp(5f))
            }
            r.addView(ui.title(if (ok) "✅" else "❌", 19f))
            r.addView(ui.sub(label, 15.5f), LinearLayout.LayoutParams(0, -2, 1f))
            if (!ok) r.addView(ui.button(fixLabel) { fix() }.apply {
                layoutParams = LinearLayout.LayoutParams(-2, -2)
            })
            card.addView(r)
        }
        val notifOk = if (Build.VERSION.SDK_INT >= 33)
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        else true
        row(notifOk, "صلاحية الإشعارات", "طلب") {
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 8001)
        }
        row(Scheduler.canExact(this), "المنبهات الدقيقة", "فتح الإعداد") {
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:$packageName")))
                } catch (_: Exception) {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$packageName")))
                }
            }
        }
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        row(pm.isIgnoringBatteryOptimizations(packageName), "استثناء تحسين البطارية", "طلب") {
            try {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:$packageName")))
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val fullOk = if (Build.VERSION.SDK_INT >= 34) nm.canUseFullScreenIntent() else true
        row(fullOk, "الشاشة الكاملة عند الرنين", "فتح الإعداد") {
            if (Build.VERSION.SDK_INT >= 34) {
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:$packageName")))
                } catch (_: Exception) {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$packageName")))
                }
            }
        }
        val needsCamera = Store.loadAlarms(this).any { it.enabled && (it.task == TaskType.QR || it.wheel) }
        if (needsCamera) {
            row(checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
                "الكاميرا لمهمة QR", "طلب") {
                requestPermissions(arrayOf(Manifest.permission.CAMERA), 8002)
            }
        }
        val needsSteps = Store.loadAlarms(this).any { it.enabled && (it.task == TaskType.STEPS || it.wheel) }
        if (needsSteps && Build.VERSION.SDK_INT >= 29) {
            row(checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED,
                "النشاط البدني لتحدي المشي", "طلب") {
                requestPermissions(arrayOf(Manifest.permission.ACTIVITY_RECOGNITION), 8003)
            }
        }
        card.addView(ui.sub("على سامسونج: تأكد أيضًا أن التطبيق مو في «التطبيقات النائمة» من إعدادات البطارية."))
        card.addView(ui.button("🧪 تجربة كاملة: منبه يرن بعد دقيقة", true) {
            val test = AlarmItem(
                id = System.currentTimeMillis() + 555,
                hour = Calendar.getInstance().apply { add(Calendar.MINUTE, 1) }.get(Calendar.HOUR_OF_DAY),
                minute = Calendar.getInstance().apply { add(Calendar.MINUTE, 1) }.get(Calendar.MINUTE),
                label = "تجربة فحص المنبه 🩺", icon = "🧪", daysMask = 0, enabled = true
            )
            Store.upsert(this, test)
            Scheduler.schedule(this, test)
            Toast.makeText(this, "🧪 بيرن بعد دقيقة بنفس مسار الرنين الحقيقي، اقفل الشاشة", Toast.LENGTH_LONG).show()
        })
        return card
    }

    private fun quickNap(minutes: Int) {
        val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, minutes) }
        val nap = AlarmItem(
            id = System.currentTimeMillis(),
            hour = cal.get(Calendar.HOUR_OF_DAY), minute = cal.get(Calendar.MINUTE),
            label = "قيلولة $minutes دقيقة", icon = "😴", daysMask = 0,
            task = TaskType.NONE, torch = TorchMode.PULSE, melody = Melody.SUNRISE
        )
        Store.upsert(this, nap)
        Scheduler.schedule(this, nap)
        Toast.makeText(this, "😴 قيلولة $minutes دقيقة، تصحى ${nap.timeText()}", Toast.LENGTH_LONG).show()
        build()
    }

    private fun formatRemaining(ms: Long): String {
        if (ms <= 0) return "الآن"
        val sec = ms / 1000
        return when {
            sec < 60 -> "$sec ثانية"
            sec < 3600 -> "${sec / 60} دقيقة و${sec % 60} ثانية"
            sec < 86400 -> "${sec / 3600} ساعة و${(sec % 3600) / 60} دقيقة"
            else -> "${sec / 86400} يوم و${(sec % 86400) / 3600} ساعة"
        }
    }

    private fun updateClock() {
        val now = Calendar.getInstance()
        val style = Store.clockStyle(this)
        clockTv?.text = when (style) {
            ClockStyle.WORDS -> {
                val h = now.get(Calendar.HOUR); val m = now.get(Calendar.MINUTE)
                val hoursAr = listOf("الثانية عشرة", "الواحدة", "الثانية", "الثالثة", "الرابعة", "الخامسة",
                    "السادسة", "السابعة", "الثامنة", "التاسعة", "العاشرة", "الحادية عشرة")
                "الساعة ${hoursAr[h]} و$m دقيقة"
            }
            else -> SimpleDateFormat("h:mm:ss a", Locale("ar")).format(Date())
        }
        val next = Scheduler.nextAlarm(this)
        countdownTv?.text = if (next == null) "لا منبه قادم 😴 أضف واحدًا وابدأ الأسطورة"
        else "${next.first.icon} ${next.first.label} بعد ${formatRemaining(next.second - System.currentTimeMillis())}"
        // مؤقّت
        if (timerEndAt > 0) {
            val left = timerEndAt - System.currentTimeMillis()
            if (left <= 0) {
                timerEndAt = 0
                timerTv?.text = "⏰ انتهى المؤقّت!"
                Effects.previewMelody(this, Melody.PARTY)
                Effects.previewVibrate(this, VibratePattern.STRONG)
                Notify.info(this, "⏲️ انتهى المؤقّت", "خلص وقتك يا بطل")
            } else {
                val s = left / 1000
                timerTv?.text = String.format("%02d:%02d", s / 60, s % 60)
            }
        }
        if (stopwatchRunning) {
            val elapsed = stopwatchAccum + (SystemClock.elapsedRealtime() - stopwatchStart)
            val s = elapsed / 1000
            stopwatchTv?.text = String.format("%02d:%02d.%d", s / 60, s % 60, (elapsed % 1000) / 100)
        }
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        build()
    }
}
