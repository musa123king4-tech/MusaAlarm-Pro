package com.musa.alarmpro

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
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
import com.google.zxing.integration.android.IntentIntegrator
import com.google.zxing.integration.android.IntentResult
import java.io.File
import java.util.Calendar

/** محرر منبه كامل التخصيص مع معاينة فورية لكل إعداد. */
class EditorActivity : AppCompatActivity() {
    private lateinit var alarm: AlarmItem
    private lateinit var ui: Ui
    private lateinit var theme: AlarmTheme
    private var recorder: MediaRecorder? = null
    private var recording = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        theme = Themes.byId(Store.themeId(this))
        ui = Ui(this, theme)
        val id = intent.getLongExtra("alarm_id", -1)
        alarm = Store.get(this, id)?.copy() ?: AlarmItem(
            hour = intent.getIntExtra("hour", 7), minute = intent.getIntExtra("minute", 0),
            label = intent.getStringExtra("label") ?: "استيقظ يا بطل",
            icon = intent.getStringExtra("icon") ?: "⏰"
        )
        build()
    }

    private fun chipsRow(options: List<Pair<String, Boolean>>, onPick: (Int) -> Unit): HorizontalScrollView {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        options.forEachIndexed { i, (label, sel) -> row.addView(ui.chip(label, sel) { onPick(i) }) }
        return HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }
    }

    private fun build() {
        val root = FrameLayout(this)
        root.addView(AnimatedBackgroundView(this).apply {
            theme = this@EditorActivity.theme; style = Store.bgStyle(this@EditorActivity)
            animationsOn = Store.bool(this@EditorActivity, "animations", true)
            density = Store.int(this@EditorActivity, "density", 50)
        }, FrameLayout.LayoutParams(-1, -1))
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(0, ui.dp(18f), 0, ui.dp(40f))
        }
        col.addView(ui.section(if (Store.get(this, alarm.id) == null) "⏰ منبه جديد" else "✏️ تعديل المنبه"))

        // الوقت والاسم والأيقونة
        val basic = ui.card()
        val timeBtn = ui.button("🕐 ${alarm.timeText()}", true) {
            TimePickerDialog(this, { _, h, m -> alarm.hour = h; alarm.minute = m; build() },
                alarm.hour, alarm.minute, false).show()
        }
        timeBtn.textSize = 30f
        basic.addView(timeBtn)
        val labelInput = EditText(this).apply {
            setText(alarm.label); hint = "اسم المنبه"; textSize = 19f; setTextColor(theme.text)
        }
        basic.addView(labelInput)
        basic.addView(ui.sub("الأيقونة:"))
        basic.addView(chipsRow(listOf("⏰", "🌅", "🕌", "🏫", "💪", "💊", "✈️", "🎮", "❤️", "🔥")
            .map { it to (alarm.icon == it) }) { i ->
            alarm.icon = listOf("⏰", "🌅", "🕌", "🏫", "💪", "💊", "✈️", "🎮", "❤️", "🔥")[i]; build()
        })
        val noteInput = EditText(this).apply {
            setText(alarm.note); hint = "ملاحظة تظهر عند الرنين (اختياري)"; setTextColor(theme.text)
        }
        basic.addView(noteInput)
        basic.addView(ui.switchRow("المنبه مفعّل", "", alarm.enabled) { alarm.enabled = it })
        col.addView(basic)

        // التكرار
        val repeat = ui.card()
        repeat.addView(ui.title("🔁 التكرار"))
        val dayNames = listOf("أحد", "اثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة", "سبت")
        repeat.addView(chipsRow(dayNames.mapIndexed { i, n -> n to (alarm.daysMask and (1 shl i) != 0) }) { i ->
            alarm.daysMask = alarm.daysMask xor (1 shl i)
            if (alarm.daysMask != 0) alarm.oneShotDay = 0
            build()
        })
        repeat.addView(chipsRow(listOf(
            "مرة واحدة" to (alarm.daysMask == 0 && alarm.oneShotDay == 0L),
            "كل يوم" to (alarm.daysMask == 0b1111111),
            "أيام الدوام" to (alarm.daysMask == 0b0111110)
        )) { i ->
            when (i) {
                0 -> { alarm.daysMask = 0; alarm.oneShotDay = 0 }
                1 -> alarm.daysMask = 0b1111111
                2 -> alarm.daysMask = 0b0111110
            }
            build()
        })
        repeat.addView(ui.button("📅 تاريخ مرة واحدة" +
            if (alarm.oneShotDay > 0) " (محدد)" else "") {
            val cal = Calendar.getInstance()
            DatePickerDialog(this, { _, y, m, d ->
                val c = Calendar.getInstance().apply { clear(); set(y, m, d) }
                alarm.oneShotDay = c.timeInMillis / 86400000L
                alarm.daysMask = 0
                Toast.makeText(this, "تم تحديد التاريخ 📅", Toast.LENGTH_SHORT).show()
                build()
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        })
        col.addView(repeat)

        // الصوت
        val sound = ui.card()
        sound.addView(ui.title("🎵 النغمة والصوت"))
        sound.addView(chipsRow(Melody.values().map { m ->
            val locked = !Unlocks.melodyUnlocked(this, m)
            (if (locked) "🔒 ${m.label}" else m.label) to (alarm.melody == m)
        }) { i ->
            val m = Melody.values()[i]
            if (!Unlocks.melodyUnlocked(this, m)) {
                Toast.makeText(this, "🔒 تفتح عند: ${Unlocks.melodyReq[m]?.label}", Toast.LENGTH_LONG).show()
            } else {
                alarm.melody = m
                if (m == Melody.CUSTOM && alarm.customAudioUri.isEmpty()) {
                    Toast.makeText(this, "سجّل صوتك أو اختر مقطعًا أولًا 🎙️", Toast.LENGTH_LONG).show()
                } else Effects.previewMelody(this, m)
                build()
            }
        })
        sound.addView(ui.button(if (recording) "⏹️ إيقاف التسجيل" else "🎙️ سجّل صوتك كنغمة") {
            if (recording) stopRecording() else startRecording()
        })
        sound.addView(ui.button("🎧 اختر مقطعًا صوتيًا من الجوال") { pickAudio() })
        if (alarm.customAudioUri.isNotEmpty()) {
            sound.addView(ui.sub("الصوت الخاص جاهز ✅"))
            sound.addView(ui.button("▶️ تجربة الصوت الخاص") {
                Effects.startMelody(this, Melody.CUSTOM, alarm.volume, 0, alarm.customAudioUri)
                android.os.Handler(mainLooper).postDelayed({ Effects.stopMelody() }, 4000)
            })
        }
        sound.addView(ui.sliderRow("مستوى الصوت", "${alarm.volume}%", alarm.volume, 100) { v ->
            alarm.volume = v; build()
        })
        sound.addView(ui.sliderRow("تدرّج الصوت", "${alarm.rampSec} ثانية", alarm.rampSec, 120) { v ->
            alarm.rampSec = v; build()
        })
        sound.addView(ui.switchRow("قراءة صوتية TTS", "ينطق اسم المنبه وعبارة تحفيزية", alarm.tts) { alarm.tts = it })
        col.addView(sound)

        // الاهتزاز والكشاف
        val fx = ui.card()
        fx.addView(ui.title("📳 الاهتزاز والكشاف 🔦"))
        fx.addView(ui.sub("نمط الاهتزاز (اضغط للتجربة):"))
        fx.addView(chipsRow(VibratePattern.values().map { it.label to (alarm.vibrate == it) }) { i ->
            alarm.vibrate = VibratePattern.values()[i]
            Effects.previewVibrate(this, alarm.vibrate); build()
        })
        fx.addView(ui.sub("الكشاف أثناء الرنين (اضغط للتجربة):"))
        fx.addView(chipsRow(TorchMode.values().map { it.label to (alarm.torch == it) }) { i ->
            alarm.torch = TorchMode.values()[i]
            Effects.previewTorch(this, alarm.torch); build()
        })
        fx.addView(ui.sliderRow("تنبيه قبل المنبه (كشاف+اهتزاز)", "${alarm.preAlertMin} دقيقة",
            alarm.preAlertMin, 30) { v -> alarm.preAlertMin = v; build() })
        fx.addView(ui.sliderRow("شروق تدريجي بإضاءة الشاشة", "${alarm.sunriseMin} دقيقة",
            alarm.sunriseMin, 30) { v -> alarm.sunriseMin = v; build() })
        col.addView(fx)

        // مهمة الإيقاف + عجلة الحظ
        val task = ui.card()
        task.addView(ui.title("🎯 مهمة الإيقاف"))
        task.addView(ui.switchRow("🎡 عجلة الحظ", "تختار مهمة عشوائية كل صباح بأنميشن", alarm.wheel) {
            alarm.wheel = it; build()
        })
        task.addView(chipsRow(TaskType.values().map { "${it.icon} ${it.label}" to (alarm.task == it) }) { i ->
            alarm.task = TaskType.values()[i]; build()
        })
        when (alarm.task) {
            TaskType.MATH -> {
                task.addView(ui.sub("مستوى المسائل:"))
                task.addView(chipsRow(listOf("سهل", "متوسط", "صعب", "أسطوري")
                    .mapIndexed { i, n -> n to (alarm.taskLevel == i + 1) }) { i ->
                    alarm.taskLevel = i + 1; build()
                })
                task.addView(ui.sliderRow("عدد المسائل", "${alarm.taskCount}", alarm.taskCount, 10) { v ->
                    alarm.taskCount = v.coerceAtLeast(1); build()
                })
            }
            TaskType.PHRASE -> {
                val phraseInput = EditText(this).apply {
                    setText(alarm.phrase); hint = "العبارة المطلوب كتابتها"; setTextColor(theme.text)
                }
                phraseInput.setOnFocusChangeListener { _, has ->
                    if (!has) alarm.phrase = phraseInput.text.toString()
                }
                task.addView(phraseInput)
                task.addView(ui.button("حفظ العبارة") {
                    alarm.phrase = phraseInput.text.toString()
                    Toast.makeText(this, "تم ✅", Toast.LENGTH_SHORT).show()
                })
            }
            TaskType.SHAKE -> task.addView(ui.sliderRow("عدد الهزات", "${alarm.shakeCount}",
                alarm.shakeCount, 60) { v -> alarm.shakeCount = v.coerceAtLeast(3); build() })
            TaskType.STEPS -> {
                task.addView(ui.sliderRow("عدد الخطوات", "${alarm.stepsGoal}",
                    alarm.stepsGoal, 100) { v -> alarm.stepsGoal = v.coerceAtLeast(5); build() })
                task.addView(ui.sub("يحتاج إذن النشاط البدني، وإن لم يدعم الجهاز حساس الخطوات يُعدّ الهز بديلًا."))
                task.addView(ui.button("طلب إذن النشاط البدني 🚶") { requestActivityPermission() })
            }
            TaskType.QR -> {
                task.addView(ui.sub(
                    if (alarm.qrCode.isEmpty()) "امسح رمزًا في المطبخ أو الحمام مرة واحدة للتسجيل، وعند الرنين لن يسكت إلا بمسح نفس الرمز."
                    else "الرمز مسجل ✅ عند الرنين امسح نفس الرمز لإيقاف المنبه."
                ))
                task.addView(ui.button("📷 مسح رمز للتسجيل") { launchRegisterScan() })
                if (alarm.qrCode.isNotEmpty()) task.addView(ui.button("🗑️ حذف الرمز المسجل") {
                    alarm.qrCode = ""; build()
                })
            }
            TaskType.MEMORY -> {
                task.addView(ui.sub("طول تسلسل الألوان بحسب المستوى:"))
                task.addView(chipsRow(listOf("قصير", "متوسط", "طويل", "أسطوري")
                    .mapIndexed { i, n -> n to (alarm.taskLevel == i + 1) }) { i ->
                    alarm.taskLevel = i + 1; build()
                })
            }
            TaskType.NONE -> task.addView(ui.sub("يُطفأ بزر الإيقاف مباشرة."))
        }
        col.addView(task)

        // الغفوة وتأكيد الصحوة والإيقاف التلقائي
        val more = ui.card()
        more.addView(ui.title("😴 الغفوة والصحوة"))
        more.addView(ui.sliderRow("مدة الغفوة", "${alarm.snoozeMin} دقيقة", alarm.snoozeMin, 30) { v ->
            alarm.snoozeMin = v.coerceAtLeast(1); build()
        })
        more.addView(ui.sliderRow("أقصى عدد غفوات", "${alarm.snoozeMax}", alarm.snoozeMax, 10) { v ->
            alarm.snoozeMax = v; build()
        })
        more.addView(ui.sliderRow("تأكيد الصحوة بعد الإيقاف", if (alarm.wakeCheckMin == 0) "مطفأ" else "${alarm.wakeCheckMin} دقيقة",
            alarm.wakeCheckMin, 30) { v -> alarm.wakeCheckMin = v; build() })
        more.addView(ui.sub("بعد الإيقاف يسألك «صاحي؟» وإن لم ترد خلال دقيقتين يرجع يرن."))
        more.addView(ui.sliderRow("إيقاف تلقائي بعد", "${alarm.autoStopMin} دقيقة", alarm.autoStopMin, 30) { v ->
            alarm.autoStopMin = v.coerceAtLeast(1); build()
        })
        more.addView(ui.sub("مظهر شاشة الرنين لهذا المنبه:"))
        more.addView(chipsRow(listOf("ثيم التطبيق" to alarm.themeId.isEmpty()) +
            Themes.all.map { it.name to (alarm.themeId == it.id) }) { i ->
            alarm.themeId = if (i == 0) "" else Themes.all[i - 1].id; build()
        })
        col.addView(more)

        // حفظ / تجربة / حذف
        val actions = ui.card()
        actions.addView(ui.button("💾 حفظ المنبه", true) {
            alarm.label = labelInput.text.toString().ifBlank { "منبه" }
            alarm.note = noteInput.text.toString()
            Store.upsert(this, alarm)
            Scheduler.schedule(this, alarm)
            val next = alarm.nextTrigger()
            Toast.makeText(this,
                if (next > 0) "تم الحفظ ✅ يرن بعد ${formatRemaining(next - System.currentTimeMillis())}"
                else "تم الحفظ ✅", Toast.LENGTH_LONG).show()
            finish()
        })
        actions.addView(ui.button("🧪 تجربة: يرن بعد دقيقة بنفس المسار الحقيقي") {
            alarm.label = labelInput.text.toString().ifBlank { "منبه تجريبي" }
            alarm.note = noteInput.text.toString()
            val test = alarm.copy(
                id = System.currentTimeMillis() + 999,
                hour = Calendar.getInstance().apply { add(Calendar.MINUTE, 1) }.get(Calendar.HOUR_OF_DAY),
                minute = Calendar.getInstance().apply { add(Calendar.MINUTE, 1) }.get(Calendar.MINUTE),
                daysMask = 0, oneShotDay = 0, enabled = true, snoozeUsed = 0
            )
            Store.upsert(this, test)
            Scheduler.schedule(this, test)
            Toast.makeText(this, "🧪 بيرن بعد دقيقة، اقفل الشاشة وجرّب", Toast.LENGTH_LONG).show()
        })
        if (Store.get(this, alarm.id) != null) {
            actions.addView(ui.button("🗑️ حذف المنبه") {
                Scheduler.cancel(this, alarm)
                Store.delete(this, alarm.id)
                Toast.makeText(this, "حُذف المنبه", Toast.LENGTH_SHORT).show()
                finish()
            })
        }
        col.addView(actions)
        scroll.addView(col)
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
    }

    private fun formatRemaining(ms: Long): String {
        val min = ms / 60000
        return when {
            min < 60 -> "$min دقيقة"
            min < 1440 -> "${min / 60} ساعة و${min % 60} دقيقة"
            else -> "${min / 1440} يوم و${(min % 1440) / 60} ساعة"
        }
    }

    private fun requestActivityPermission() {
        if (Build.VERSION.SDK_INT >= 29 &&
            checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACTIVITY_RECOGNITION), 7002)
        } else Toast.makeText(this, "الإذن ممنوح ✅", Toast.LENGTH_SHORT).show()
    }

    private fun launchRegisterScan() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), 7001)
            Toast.makeText(this, "نحتاج إذن الكاميرا لمسح الرمز 📷", Toast.LENGTH_LONG).show()
            return
        }
        IntentIntegrator(this).apply {
            setDesiredBarcodeFormats(IntentIntegrator.ALL_CODE_TYPES)
            setPrompt("امسح رمز المطبخ/الحمام للتسجيل")
            setBeepEnabled(true); setOrientationLocked(false)
            initiateScan()
        }
    }

    private fun startRecording() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 7003)
            Toast.makeText(this, "نحتاج إذن الميكروفون لتسجيل صوتك 🎙️", Toast.LENGTH_LONG).show()
            return
        }
        try {
            val file = File(filesDir, "voice_${alarm.id}.m4a")
            recorder = (if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()).apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(file.absolutePath)
                prepare(); start()
            }
            recording = true
            Toast.makeText(this, "🎙️ يسجل… اضغط إيقاف التسجيل عند الانتهاء", Toast.LENGTH_LONG).show()
            build()
        } catch (e: Exception) {
            Stability.record(this, "تسجيل الصوت", e)
            Toast.makeText(this, "تعذّر التسجيل", Toast.LENGTH_SHORT).show()
        }
    }
    private fun stopRecording() {
        try {
            recorder?.stop(); recorder?.release()
        } catch (_: Exception) {}
        recorder = null; recording = false
        val file = File(filesDir, "voice_${alarm.id}.m4a")
        if (file.exists() && file.length() > 0) {
            alarm.customAudioUri = Uri.fromFile(file).toString()
            alarm.melody = Melody.CUSTOM
            Toast.makeText(this, "تم تسجيل صوتك ✅", Toast.LENGTH_LONG).show()
        }
        build()
    }

    private fun pickAudio() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "audio/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, 7004)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == 7004 && resultCode == RESULT_OK) {
            val uri = data?.data
            if (uri != null) {
                try {
                    contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {}
                alarm.customAudioUri = uri.toString()
                alarm.melody = Melody.CUSTOM
                var name = "مقطع صوتي"
                try {
                    contentResolver.query(uri, null, null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (i >= 0) name = c.getString(i)
                        }
                    }
                } catch (_: Exception) {}
                Toast.makeText(this, "تم اختيار: $name ✅", Toast.LENGTH_LONG).show()
                build()
            }
            return
        }
        val result: IntentResult? = IntentIntegrator.parseActivityResult(requestCode, resultCode, data)
        if (result != null) {
            val contents = result.contents
            if (contents != null) {
                alarm.qrCode = contents
                alarm.task = TaskType.QR
                Toast.makeText(this, "تم تسجيل الرمز ✅", Toast.LENGTH_LONG).show()
            } else Toast.makeText(this, "أُلغي المسح", Toast.LENGTH_SHORT).show()
            build()
        } else super.onActivityResult(requestCode, resultCode, data)
    }

    override fun onDestroy() {
        try { recorder?.release() } catch (_: Exception) {}
        Effects.stopMelody(); Effects.stopTorch(this); Effects.stopVibrate(this)
        super.onDestroy()
    }
}
