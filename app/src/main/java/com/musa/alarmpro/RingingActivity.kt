package com.musa.alarmpro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import java.util.Locale
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.integration.android.IntentIntegrator
import com.google.zxing.integration.android.IntentResult
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** شاشة الرنين الكاملة بـCompose فوق قفل الشاشة + مهام الإيقاف (المنطق كما هو). */
class RingingActivity : ComponentActivity(), SensorEventListener {
    private lateinit var alarm: AlarmItem
    private lateinit var theme: AlarmTheme
    private val handler = Handler(Looper.getMainLooper())

    // حالة الواجهة (Compose)
    private var status by mutableStateOf("")
    private var taskDone by mutableStateOf(false)
    private var solved by mutableIntStateOf(0)
    private var mathQuestion by mutableStateOf("")
    private var memoryLit by mutableIntStateOf(-1)
    private var memoryProgress by mutableIntStateOf(0)
    private var wheelSpinning by mutableStateOf(false)
    private var wheelChosen by mutableStateOf<TaskType?>(null)
    private var qrFallbackEnabled by mutableStateOf(false)
    private var shakeTrigger by mutableIntStateOf(0)
    private var successSnoozes by mutableIntStateOf(-1) // -1 = ما زال يرن
    private var initFailed by mutableStateOf(false)

    private var mathAnswer = 0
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
        // قيم افتراضية أولًا: حتى لو فشل أي تهيئة تظهر واجهة واضحة بزر إيقاف، لا شاشة سوداء
        alarm = AlarmItem()
        theme = Themes.byId("")
        try {
            enableEdgeToEdge()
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
            // إضاءة مضمونة: لا تبدأ الشاشة شبه مظلمة أبدًا
            window.attributes = window.attributes.apply {
                if (screenBrightness in 0f..0.44f) screenBrightness = 0.85f
            }
            val id = intent.getLongExtra(Scheduler.EXTRA_ID, -1)
            alarm = Store.get(this, id) ?: AlarmItem()
            theme = if (alarm.themeId.isNotEmpty()) Themes.byId(alarm.themeId)
                    else Themes.byId(Store.themeId(this))
            androidx.core.content.ContextCompat.registerReceiver(this, autoStopReceiver,
                IntentFilter(RingingService.ACTION_AUTO_STOPPED),
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
            if (alarm.wheel) spinWheel() else buildTask()
            startSensors()
            if (alarm.sunriseMin > 0) sunrise()
        } catch (e: Exception) {
            initFailed = true
            Stability.record(this, "شاشة الرنين", e)
        }
        // الواجهة تُعرض دائمًا مهما حدث أعلاه
        setContent { RingingRoot() }
    }

    private fun sunrise() {
        var level = 0.45f
        val r = object : Runnable {
            override fun run() {
                level = (level + 0.02f).coerceIn(0.45f, 1f)
                window.attributes = window.attributes.apply { screenBrightness = level }
                if (level < 1f) handler.postDelayed(this, 700)
            }
        }
        handler.post(r)
    }

    // ================= الواجهة =================
    @Composable
    private fun RingingRoot() {
        // خلفية الرنين حسب اختيار المنبه: التطبيق/الطقس/الثيم/صورة من الجوال
        val ringBgMode = when (alarm.bgChoice) {
            "weather" -> BgMode.WEATHER_TIME
            "theme" -> BgMode.THEME
            else -> runCatching { BgMode.valueOf(Store.str(this, "bg_mode", "WEATHER_TIME")) }
                .getOrDefault(BgMode.WEATHER_TIME)
        }
        val ringCustomBg = when (alarm.bgChoice) {
            "custom" -> alarm.bgCustomUri
            "app" -> if (Store.str(this, "bg_source", "sky") == "custom")
                Store.str(this, "app_bg_uri") else ""
            else -> ""
        }
        val palette = rememberPalette(theme, DayPhase.now(),
            ringBgMode,
            LiveData.cachedWeather(this)?.kind ?: WeatherKind.UNKNOWN,
            Store.cardAlpha(this) / 100f,
            runCatching { AppearanceMode.valueOf(Store.str(this, "appearance", "SKY")) }.getOrDefault(AppearanceMode.SKY),
            Store.int(this, "orb_scale", 100) / 100f,
            Store.bgStyle(this), ringCustomBg, Store.int(this, "density", 60))
        val animationsOn = remember { Store.bool(this, "animations", true) }
        AlarmComposeTheme(palette) {
            // خلفية صلبة معتمة دائمًا تحت كل شيء — الرنين لا يعتمد على الشفافية أبدًا
            Box(Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(palette.top.copy(alpha = 1f),
                    palette.bottom.copy(alpha = 1f), palette.sheet)))) {
                SkyBackground(palette, animationsOn)
                when {
                    initFailed -> FallbackScreen(palette)
                    successSnoozes >= 0 -> SuccessScreen(palette, successSnoozes, animationsOn)
                    else -> RingingScreen(palette, animationsOn)
                }
            }
        }
    }

    /** بديل بسيط واضح لو فشلت التهيئة: اسم المنبه وزر إيقاف كبير، لا سواد ولا علقة. */
    @Composable
    private fun FallbackScreen(palette: Palette) {
        Column(
            Modifier.fillMaxSize().background(palette.sheet)
                .statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Filled.Alarm, null, tint = palette.accent, modifier = Modifier.size(72.dp))
            Spacer(Modifier.height(18.dp))
            Text(alarm.label, style = MaterialTheme.typography.headlineLarge,
                color = palette.onSky, textAlign = TextAlign.Center)
            Text(fmtTime(alarm.hour, alarm.minute),
                style = MaterialTheme.typography.displayLarge, color = palette.onSky)
            Spacer(Modifier.height(28.dp))
            Button(
                onClick = { emergencyStop() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().height(68.dp)
            ) { Text("إيقاف المنبه", color = Color.White,
                style = MaterialTheme.typography.titleLarge) }
        }
    }

    @Composable
    private fun RingingScreen(palette: Palette, animationsOn: Boolean) {
        val pulse = rememberInfiniteTransition(label = "pulse")
        val scale by pulse.animateFloat(
            1f, if (animationsOn) 1.14f else 1f,
            infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "pulseScale"
        )
        val shakeX = remember { Animatable(0f) }
        LaunchedEffect(shakeTrigger) {
            if (shakeTrigger > 0) {
                repeat(3) {
                    shakeX.animateTo(14f, tween(50)); shakeX.animateTo(-14f, tween(50))
                }
                shakeX.animateTo(0f, tween(50))
            }
        }
        var confirmEmergency by remember { mutableStateOf(false) }
        if (confirmEmergency) {
            AlertDialog(
                onDismissRequest = { confirmEmergency = false },
                containerColor = palette.sheet, titleContentColor = palette.onSky,
                textContentColor = palette.onSky,
                title = { Text("إيقاف طوارئ؟") },
                text = { Text("سيتوقف المنبه الآن دون إكمال المهمة.") },
                confirmButton = {
                    Button(onClick = { confirmEmergency = false; emergencyStop() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))) {
                        Text("إيقاف الآن", color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmEmergency = false }) {
                        Text("أكمل المهمة", color = palette.onSky)
                    }
                }
            )
        }
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(
            Modifier.weight(1f).fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(18.dp))
            // أيقونة نابضة داخل حلقة
            Box(
                Modifier.size(118.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                    .clip(CircleShape)
                    .background(palette.primary.copy(alpha = 0.22f))
                    .border(2.dp, palette.accent.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Alarm, null, tint = palette.onSky,
                    modifier = Modifier.size(56.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text(alarm.label, style = MaterialTheme.typography.headlineMedium,
                color = palette.accent, textAlign = TextAlign.Center)
            Text(fmtTime(alarm.hour, alarm.minute),
                style = MaterialTheme.typography.displayLarge, color = palette.onSky)
            if (alarm.note.isNotEmpty()) {
                Text(alarm.note, style = MaterialTheme.typography.bodyLarge,
                    color = palette.onSkyMuted, textAlign = TextAlign.Center)
            }
            Text(remember { Phrases.randomWake() },
                style = MaterialTheme.typography.bodyLarge, color = palette.onSkyMuted,
                textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            Text(status, style = MaterialTheme.typography.titleMedium, color = palette.accent,
                textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))

            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = palette.sheet),
                modifier = Modifier.fillMaxWidth()
                    .border(1.dp, palette.cardBorder, RoundedCornerShape(24.dp))
                    .offset { IntOffset(shakeX.value.toInt(), 0) }
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { TaskArea(palette) }
            }
            Spacer(Modifier.height(16.dp))
        }
        // شريط سفلي ثابت معتم: الغفوة والإيقاف والطوارئ ظاهرة دائمًا مهما طالت المهمة
        Column(
            Modifier.fillMaxWidth().background(palette.sheet)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val snoozeLeft = alarm.snoozeMax - alarm.snoozeUsed
                OutlinedButton(
                    onClick = { snooze() },
                    enabled = snoozeLeft > 0,
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                        containerColor = palette.sheet),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f).height(58.dp)
                ) {
                    Icon(Icons.Filled.Snooze, null, tint = palette.onSky)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        if (snoozeLeft > 0) "غفوة ${alarm.snoozeMin}د ($snoozeLeft)"
                        else "لا غفوات باقية",
                        color = palette.onSky, style = MaterialTheme.typography.titleMedium
                    )
                }
                Button(
                    onClick = { tryStop() },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f).height(58.dp)
                ) {
                    Icon(Icons.Filled.Check, null, tint = Color.White)
                    Spacer(Modifier.size(8.dp))
                    Text("إيقاف", color = Color.White,
                        style = MaterialTheme.typography.titleMedium)
                }
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = { confirmEmergency = true },
                modifier = Modifier.fillMaxWidth()) {
                Text("إيقاف طوارئ دون مهمة", color = Color(0xFFFF8A80),
                    style = MaterialTheme.typography.titleMedium)
            }
        }
        }
    }

    /** إيقاف طوارئ: يوقف الرنين فورًا حتى لا يعلق المستخدم أبدًا. */
    private fun emergencyStop() {
        try {
            alarm.snoozeUsed = 0; Store.upsert(this, alarm)
        } catch (_: Exception) {}
        RingingService.stop(this)
        try { WakeTasks.startSession(this, alarm.label) } catch (_: Exception) {}
        finish()
    }

    @Composable
    private fun TaskArea(palette: Palette) {
        when {
            wheelSpinning -> WheelView(palette)
            else -> when (taskType) {
                TaskType.NONE -> {}
                TaskType.MATH -> MathTask(palette)
                TaskType.PHRASE -> PhraseTask(palette)
                TaskType.SHAKE -> BigTaskIcon(palette, Icons.Filled.Vibration)
                TaskType.STEPS -> BigTaskIcon(palette, Icons.Filled.DirectionsWalk)
                TaskType.QR -> QrTask(palette)
                TaskType.MEMORY -> MemoryTask(palette)
            }
        }
    }

    @Composable
    private fun BigTaskIcon(palette: Palette, icon: ImageVector) {
        Icon(icon, null, tint = palette.accent, modifier = Modifier.size(64.dp))
    }

    @Composable
    private fun MathTask(palette: Palette) {
        var input by remember(mathQuestion) { mutableStateOf("") }
        Text("= $mathQuestion", fontSize = 44.sp, fontWeight = FontWeight.ExtraBold,
            color = palette.onSky)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = input, onValueChange = { input = it },
            placeholder = { Text("الجواب") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(16.dp),
            colors = fieldColors(palette),
            textStyle = MaterialTheme.typography.headlineMedium.copy(textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth(0.7f)
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                val v = input.trim().toIntOrNull()
                if (v == mathAnswer) {
                    solved++; Effects.buzz(this@RingingActivity, 60)
                    if (solved >= alarm.taskCount) completeTask() else newMath()
                } else {
                    shakeTrigger++; Effects.buzz(this@RingingActivity, 120)
                    status = "غلط! ركّز يا بطل (${solved + 1}/${alarm.taskCount})"
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(0.7f).height(52.dp)
        ) { Text("تحقق", style = MaterialTheme.typography.titleMedium) }
    }

    @Composable
    private fun PhraseTask(palette: Palette) {
        var input by remember { mutableStateOf("") }
        Text("«${alarm.phrase}»", style = MaterialTheme.typography.headlineMedium,
            color = palette.accent, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = input, onValueChange = { input = it },
            placeholder = { Text("اكتب هنا…") }, singleLine = true,
            shape = RoundedCornerShape(16.dp), colors = fieldColors(palette),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                if (input.trim() == alarm.phrase.trim()) completeTask()
                else {
                    shakeTrigger++; Effects.buzz(this@RingingActivity, 120)
                    status = "مو مضبوطة، حاول مرة ثانية"
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(0.7f).height(52.dp)
        ) { Text("تحقق", style = MaterialTheme.typography.titleMedium) }
    }

    @Composable
    private fun QrTask(palette: Palette) {
        Button(
            onClick = { launchScan() },
            colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(0.85f).height(56.dp)
        ) {
            Icon(Icons.Filled.CameraAlt, null, tint = Color.White)
            Spacer(Modifier.size(8.dp))
            Text("افتح الكاميرا وامسح", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { effectiveTask = TaskType.MATH; solved = 0; buildTask() },
            enabled = qrFallbackEnabled,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(0.85f).height(50.dp)
        ) {
            Text("تعذّر المسح؟ مهمة بديلة", color = palette.onSky)
        }
    }

    @Composable
    private fun MemoryTask(palette: Palette) {
        val colors = listOf(
            Color(0xFFFF2E97), Color(0xFF00E5FF), Color(0xFFFFD54F), Color(0xFF00E5A0)
        )
        Icon(Icons.Filled.Psychology, null, tint = palette.accent,
            modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            colors.forEachIndexed { idx, c ->
                val lit = memoryLit == idx
                val s by androidx.compose.animation.core.animateFloatAsState(
                    if (lit) 1.12f else 1f, spring(stiffness = Spring.StiffnessMedium),
                    label = "memCell")
                Box(
                    Modifier.size(68.dp)
                        .graphicsLayer { scaleX = s; scaleY = s }
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.copy(alpha = if (lit) 1f else 0.35f))
                        .bounceClick { onMemoryTap(idx) }
                )
            }
        }
        if (memoryProgress > 0) {
            Spacer(Modifier.height(10.dp))
            Text("$memoryProgress / ${memorySeq.size}",
                style = MaterialTheme.typography.labelLarge, color = palette.onSkyMuted)
        }
    }

    /** عجلة حظ مرسومة تدور ثم تستقر على مهمة. */
    @Composable
    private fun WheelView(palette: Palette) {
        val rotation = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            if (Store.bool(this@RingingActivity, "animations", true)) {
                rotation.animateTo(
                    1440f + Random.nextInt(360),
                    tween(2600, easing = FastOutSlowInEasing)
                )
            }
            finishWheel()
        }
        val segColors = listOf(palette.primary, palette.accent,
            Color(0xFFFFD54F), Color(0xFF00E5A0), Color(0xFFFF2E97), Color(0xFF00B4D8))
        Canvas(Modifier.size(210.dp).graphicsLayer { rotationZ = rotation.value }) {
            val r = size.minDimension / 2
            val n = 6
            for (i in 0 until n) {
                drawArc(
                    color = segColors[i % segColors.size],
                    startAngle = i * 360f / n, sweepAngle = 360f / n - 3f,
                    useCenter = true
                )
            }
            drawCircle(Color.White, r * 0.20f)
            drawCircle(palette.primary, r * 0.13f)
        }
        Spacer(Modifier.height(10.dp))
        Text("عجلة الحظ تدور…", style = MaterialTheme.typography.titleMedium,
            color = palette.onSkyMuted)
    }

    /** احتفال بعد الإيقاف: انفجار قصاصات + رسالة الليل + أذكار بعدّاد. */
    @Composable
    private fun SuccessScreen(palette: Palette, snoozes: Int, animationsOn: Boolean) {
        val (_, stage) = Unlocks.companionStage(this)
        Box(Modifier.fillMaxSize()) {
            if (animationsOn) ConfettiBurst(palette)
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Filled.Alarm, null, tint = palette.accent, modifier = Modifier.size(64.dp))
                Text("صحيت يا أسطورة!", style = MaterialTheme.typography.headlineLarge,
                    color = palette.accent, textAlign = TextAlign.Center)
                Text(
                    "رفيقك: $stage • مستوى ${Unlocks.level(this@RingingActivity)} • " +
                        "سلسلة ${Store.int(this@RingingActivity, "wake_streak", 0)} يوم",
                    style = MaterialTheme.typography.bodyLarge, color = palette.onSkyMuted,
                    textAlign = TextAlign.Center
                )
                Text(
                    if (snoozes == 0) "بدون غفوة! رفيقك نما اليوم"
                    else "غفوات اليوم: $snoozes — رفيقك ذبل شوي، بكرة أفضل",
                    style = MaterialTheme.typography.bodyLarge, color = palette.onSky,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                if (WakeTasksChecklist(palette)) Spacer(Modifier.height(14.dp))
                Card(shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = palette.card),
                    modifier = Modifier.fillMaxWidth()
                        .border(1.dp, palette.cardBorder, RoundedCornerShape(20.dp))) {
                    Column(Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("ملخص اليوم", style = MaterialTheme.typography.labelLarge,
                            color = palette.accent)
                        Text(LiveData.hijriToday() +
                            (LiveData.cachedWeather(this@RingingActivity)?.let { " • ${it.summary()}" } ?: ""),
                            style = MaterialTheme.typography.titleMedium, color = palette.onSky,
                            textAlign = TextAlign.Center)
                        if (LiveData.isFriday()) Text("يوم الجمعة: لا تنسَ سورة الكهف",
                            style = MaterialTheme.typography.bodyLarge, color = palette.accent,
                            textAlign = TextAlign.Center)
                    }
                }
                val nightMsg = Store.str(this@RingingActivity, "night_message")
                if (nightMsg.isNotEmpty()) {
                    Spacer(Modifier.height(18.dp))
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = palette.card),
                        modifier = Modifier.fillMaxWidth()
                            .border(1.dp, palette.cardBorder, RoundedCornerShape(20.dp))
                    ) {
                        Column(Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("رسالتك من الليل", style = MaterialTheme.typography.labelLarge,
                                color = palette.accent)
                            Text(nightMsg, style = MaterialTheme.typography.titleLarge,
                                color = palette.onSky, textAlign = TextAlign.Center)
                        }
                    }
                }
                // الأذكار في وقتها فقط: كانت تظهر بعد كل منبه (حتى قيلولة 1:46 فجرًا)
                // لأن azkar_on افتراضيًا مفعّل. الآن: وضع صريح في المنبه، أو
                // صباحًا في وقته (3–10) / مساءً في وقته (15–19)، ولا قيلولة/غفوة أبدًا.
                val hourNow = java.util.Calendar.getInstance()
                    .get(java.util.Calendar.HOUR_OF_DAY)
                val isNap = alarm.label.contains("قيلولة") || alarm.label.contains("غفوة")
                val adhkarMode = alarm.adhkarMode.ifEmpty {
                    if (!isNap && Store.bool(this@RingingActivity, "azkar_on", true))
                        when (hourNow) {
                            in 3..10 -> "morning"
                            in 15..19 -> "evening"
                            else -> ""
                        }
                    else ""
                }
                if (adhkarMode.isNotEmpty()) {
                    Spacer(Modifier.height(22.dp))
                    Text(if (adhkarMode == "morning") "أذكار الصباح" else "أذكار المساء",
                        style = MaterialTheme.typography.headlineMedium, color = palette.accent)
                    Text(AdhkarStore.SOURCE, style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSkyMuted)
                    Spacer(Modifier.height(10.dp))
                    AdhkarSequence(palette, adhkarMode)
                }
                Spacer(Modifier.height(22.dp))
                Button(
                    onClick = { finish() },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().height(58.dp)
                ) { Text("ابدأ يومك", style = MaterialTheme.typography.titleMedium) }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    @Composable
    private fun AdhkarSequence(palette: Palette, mode: String) {
        val items = remember(mode) { AdhkarStore.list(this@RingingActivity, mode) }
        var index by remember(mode) { mutableIntStateOf(0) }
        var left by remember(mode, index) {
            mutableIntStateOf(items.getOrNull(index)?.repeat ?: 0)
        }
        if (items.isEmpty()) {
            Text("قائمتك فارغة، أضف أذكارًا من صفحة النوم.",
                color = palette.onSkyMuted)
            return
        }
        if (index >= items.size) {
            Icon(Icons.Filled.Check, null, tint = palette.accent,
                modifier = Modifier.size(44.dp))
            Text("تمت الأذكار، تقبل الله", style = MaterialTheme.typography.titleLarge,
                color = palette.onSky)
            return
        }
        val item = items[index]
        // يبدأ بتشغيل أول ذكر صوتيًا، ثم كل ذكر عند الوصول إليه (TTS عربي الجهاز)
        val tts = remember {
            var engine: TextToSpeech? = null
            engine = TextToSpeech(this@RingingActivity) { status ->
                if (status == TextToSpeech.SUCCESS) engine?.language = Locale("ar")
            }
            engine
        }
        DisposableEffect(Unit) { onDispose { try { tts?.stop(); tts?.shutdown() } catch (_: Exception) {} } }
        LaunchedEffect(index) {
            try { tts?.speak(item.text(mode), TextToSpeech.QUEUE_FLUSH, null, "dhikr-$index") } catch (_: Exception) {}
        }
        Text("${index + 1} / ${items.size}",
            style = MaterialTheme.typography.labelLarge, color = palette.onSkyMuted)
        Card(shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = palette.card),
            modifier = Modifier.fillMaxWidth()
                .border(1.dp, palette.cardBorder, RoundedCornerShape(20.dp))
                .bounceClick {
                    if (left > 1) { left--; Effects.buzz(this@RingingActivity, 25) }
                    else { Effects.buzz(this@RingingActivity, 60); index++ }
                }) {
            Column(Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(item.text(mode), style = MaterialTheme.typography.titleLarge,
                    color = palette.onSky, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Text("$left", style = MaterialTheme.typography.displayLarge
                    .copy(fontSize = 44.sp), color = palette.accent)
                Text("اضغط البطاقة مع كل مرة",
                    style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
            }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { index++ }) {
            Text("تخطي هذا الذكر", color = palette.onSkyMuted)
        }
    }

    /** قصاصات احتفال تنفجر مرة واحدة ثم تختفي (لا جسيمات دائمة فوق المحتوى). */
    @Composable
    private fun ConfettiBurst(palette: Palette) {
        val progress = remember { Animatable(0f) }
        LaunchedEffect(Unit) { progress.animateTo(1f, tween(2200, easing = FastOutSlowInEasing)) }
        val pieces = remember {
            List(70) {
                Triple(Random.nextFloat() * 360f, 0.35f + Random.nextFloat() * 0.65f,
                    Random.nextInt(5))
            }
        }
        val colors = listOf(palette.primary, palette.accent, Color(0xFFFFD54F),
            Color(0xFF00E5A0), Color(0xFFFF2E97))
        Canvas(Modifier.fillMaxSize()) {
            val t = progress.value
            if (t >= 1f) return@Canvas
            val cx = size.width / 2; val cy = size.height * 0.32f
            pieces.forEach { (ang, speed, ci) ->
                val dist = speed * size.width * 0.55f * t
                val x = cx + cos(Math.toRadians(ang.toDouble())).toFloat() * dist
                val y = cy + sin(Math.toRadians(ang.toDouble())).toFloat() * dist +
                    t * t * size.height * 0.35f
                drawCircle(colors[ci].copy(alpha = 1f - t), 7f * (1f - t * 0.5f), Offset(x, y))
            }
        }
    }

    @Composable
    private fun fieldColors(palette: Palette) = OutlinedTextFieldDefaults.colors(
        focusedTextColor = palette.onSky, unfocusedTextColor = palette.onSky,
        focusedBorderColor = palette.accent, unfocusedBorderColor = palette.cardBorder,
        focusedContainerColor = palette.card, unfocusedContainerColor = palette.card,
        focusedPlaceholderColor = palette.onSkyMuted,
        unfocusedPlaceholderColor = palette.onSkyMuted
    )

    // ================= منطق المهام (كما هو) =================
    private fun buildTask() {
        when (taskType) {
            TaskType.NONE -> { taskDone = true; status = "اضغط إيقاف لتبدأ يومك" }
            TaskType.MATH -> { solved = 0; newMath() }
            TaskType.PHRASE -> status = "اكتب العبارة التالية بالضبط لإيقاف المنبه:"
            TaskType.SHAKE -> status = "هزّ الجوال ${alarm.shakeCount} مرة! (0/${alarm.shakeCount})"
            TaskType.STEPS -> status = "امشِ ${alarm.stepsGoal} خطوة! (0/${alarm.stepsGoal})"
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
        mathQuestion = q
        status = "حل المسألة لإيقاف المنبه (${solved + 1}/${alarm.taskCount})"
    }

    private fun startMemory() {
        val len = 3 + alarm.taskLevel
        memorySeq = List(len) { Random.nextInt(4) }
        memoryInput.clear(); memoryShowing = true; memoryProgress = 0; memoryLit = -1
        status = "احفظ تسلسل الألوان…"
        memorySeq.forEachIndexed { i, idx ->
            handler.postDelayed({ memoryLit = idx }, 700L * (i + 1))
            handler.postDelayed({ if (memoryLit == idx) memoryLit = -1 }, 700L * (i + 1) + 450)
        }
        handler.postDelayed({
            memoryShowing = false
            status = "الحين كرّر التسلسل بالضغط على الألوان"
        }, 700L * (memorySeq.size + 1))
    }

    private fun onMemoryTap(idx: Int) {
        if (memoryShowing || taskDone) return
        memoryLit = idx
        handler.postDelayed({ if (memoryLit == idx) memoryLit = -1 }, 260)
        Effects.buzz(this, 35)
        memoryInput.add(idx)
        memoryProgress = memoryInput.size
        val pos = memoryInput.size - 1
        if (memoryInput[pos] != memorySeq[pos]) {
            status = "غلط! نعيد من جديد"
            handler.postDelayed({ startMemory() }, 900)
        } else if (memoryInput.size == memorySeq.size) completeTask()
        else status = "أحسنت… (${memoryInput.size}/${memorySeq.size})"
    }

    private fun completeTask() {
        taskDone = true
        status = "أنجزت المهمة يا أسطورة! اضغط إيقاف"
        Effects.buzz(this, 200)
        Toast.makeText(this, "المهمة اكتملت", Toast.LENGTH_SHORT).show()
    }

    private fun tryStop() {
        if (!taskDone) {
            status = "أكمل المهمة أولًا يا بطل"
            shakeTrigger++; Effects.buzz(this, 120)
            return
        }
        Store.recordWake(this, alarm.snoozeUsed, alarm.task != TaskType.NONE || alarm.wheel)
        WakeTasks.startSession(this, alarm.label)
        val snoozes = alarm.snoozeUsed
        alarm.snoozeUsed = 0; Store.upsert(this, alarm)
        RingingService.stop(this)
        Scheduler.scheduleWakeCheck(this, alarm)
        successSnoozes = snoozes
    }

    private fun snooze() {
        if (alarm.snoozeUsed >= alarm.snoozeMax) return
        alarm.snoozeUsed++
        Store.upsert(this, alarm)
        Scheduler.scheduleSnooze(this, alarm)
        RingingService.stop(this)
        Toast.makeText(this, "غفوة ${alarm.snoozeMin} دقائق", Toast.LENGTH_SHORT).show()
        finish()
    }

    /** عجلة الحظ: تدور وتختار مهمة إيقاف عشوائية. */
    private fun spinWheel() {
        status = "عجلة الحظ تدور… وش بتكون مهمتك اليوم؟"
        wheelSpinning = true
    }
    private fun finishWheel() {
        if (!wheelSpinning) return
        val options = mutableListOf(TaskType.MATH, TaskType.PHRASE, TaskType.SHAKE,
            TaskType.MEMORY, TaskType.STEPS)
        if (alarm.qrCode.isNotEmpty()) options.add(TaskType.QR)
        effectiveTask = options.random()
        wheelChosen = effectiveTask
        status = "مهمتك: ${taskType.label}"
        handler.postDelayed({
            wheelSpinning = false
            buildTask(); startSensors()
        }, 900)
    }

    private fun buildQrTask() {
        status = "امسح رمز QR/الباركود المسجل (المطبخ/الحمام)"
        qrFallbackEnabled = false
        handler.postDelayed({ qrFallbackEnabled = true }, 90000)
    }

    private fun launchScan() {
        try {
            if (checkSelfPermission(android.Manifest.permission.CAMERA) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.CAMERA), 7001)
                status = "نحتاج إذن الكاميرا لمسح الرمز"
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
            status = "تعذّر فتح الماسح، استخدم المهمة البديلة"
            effectiveTask = TaskType.MATH; solved = 0; buildTask()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val result: IntentResult? = IntentIntegrator.parseActivityResult(requestCode, resultCode, data)
        if (result != null) {
            val contents = result.contents
            when {
                contents == null -> status = "أُلغي المسح، حاول مرة ثانية"
                contents == alarm.qrCode -> completeTask()
                else -> {
                    qrFails++
                    status = "هذا مو الرمز المسجل! ($qrFails) امسح رمز المطبخ/الحمام الصحيح"
                    shakeTrigger++
                    if (qrFails >= 3) {
                        status = "ثلاث محاولات خاطئة: مهمة رياضية بديلة"
                        effectiveTask = TaskType.MATH; solved = 0; buildTask()
                    }
                }
            }
        } else super.onActivityResult(requestCode, resultCode, data)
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
                status = "امشِ ${alarm.stepsGoal} خطوة! ($steps/${alarm.stepsGoal})"
                if (steps >= alarm.stepsGoal) completeTask()
                return
            }
            if (event.sensor.type == Sensor.TYPE_STEP_DETECTOR) {
                steps++
                status = "امشِ ${alarm.stepsGoal} خطوة! ($steps/${alarm.stepsGoal})"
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
                    status = "هزّ الجوال ${alarm.shakeCount} مرة! ($shakes/${alarm.shakeCount})"
                    if (shakes >= alarm.shakeCount) completeTask()
                } else if (taskType == TaskType.STEPS) {
                    steps++
                    status = "امشِ ${alarm.stepsGoal} خطوة! ($steps/${alarm.stepsGoal})"
                    if (steps >= alarm.stepsGoal) completeTask()
                }
            }
            if (abs(mag - 9.8f) > 30f) { /* حماية من قيم شاذة */ }
        } catch (_: Exception) {}
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        Toast.makeText(this, "أكمل المهمة أو خذ غفوة", Toast.LENGTH_SHORT).show()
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
