package com.musa.alarmpro

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * الواجهة كاملة بـJetpack Compose: المنبهات/النوم/رفيقي/الإعدادات + أدوات منفصلة.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleShortcut(intent)
        MissedCheck.check(this)
        setContent { AlarmsRoot() }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShortcut(intent)
    }
    private fun handleShortcut(intent: Intent?) {
        // نوايا النظام القياسية: Gemini/المساعد/Bixby يوجهونها لتطبيق المنبه المختار
        when (intent?.action) {
            android.provider.AlarmClock.ACTION_SET_ALARM -> {
                val h = intent.getIntExtra(android.provider.AlarmClock.EXTRA_HOUR, 7)
                val m = intent.getIntExtra(android.provider.AlarmClock.EXTRA_MINUTES, 0)
                val msg = intent.getStringExtra(android.provider.AlarmClock.EXTRA_MESSAGE)
                val days = intent.getIntegerArrayListExtra(android.provider.AlarmClock.EXTRA_DAYS)
                var mask = 0
                days?.forEach { d -> mask = mask or (1 shl (d - 1)) } // Calendar: 1=أحد
                val a = AlarmItem(hour = h, minute = m, label = msg ?: "منبه المساعد", daysMask = mask)
                Store.upsert(this, a); Scheduler.schedule(this, a)
                Toast.makeText(this, "منبه ${a.timeText()}، ${a.daysText()}", Toast.LENGTH_LONG).show()
                return
            }
            android.provider.AlarmClock.ACTION_SET_TIMER -> {
                val sec = intent.getIntExtra(android.provider.AlarmClock.EXTRA_LENGTH, 0)
                if (sec > 0) {
                    val cal = Calendar.getInstance().apply { add(Calendar.SECOND, sec) }
                    val msg = intent.getStringExtra(android.provider.AlarmClock.EXTRA_MESSAGE)
                    val a = AlarmItem(hour = cal.get(Calendar.HOUR_OF_DAY),
                        minute = cal.get(Calendar.MINUTE), label = msg ?: "مؤقت المساعد",
                        task = TaskType.NONE)
                    Store.upsert(this, a); Scheduler.schedule(this, a)
                    Toast.makeText(this, "مؤقت يرن ${a.timeText()}", Toast.LENGTH_LONG).show()
                }
                return
            }
            android.provider.AlarmClock.ACTION_DISMISS_ALARM -> {
                RingingService.stop(this)
                Scheduler.nextAlarm(this)?.first?.let { a ->
                    a.enabled = false; Store.upsert(this, a); Scheduler.cancel(this, a)
                }
                return
            }
            android.provider.AlarmClock.ACTION_SNOOZE_ALARM -> {
                Scheduler.nextAlarm(this)?.first?.let { Scheduler.scheduleSnooze(this, it) }
                RingingService.stop(this)
                return
            }
            android.provider.AlarmClock.ACTION_SHOW_ALARMS,
            android.provider.AlarmClock.ACTION_SHOW_TIMERS -> return // تفتح الرئيسية/الأدوات
        }
        when (intent?.action) {
            "com.musa.alarmpro.NEW_ALARM" ->
                startActivity(Intent(this, EditorActivity::class.java))
            "com.musa.alarmpro.NAP20" -> {
                val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, 20) }
                val nap = AlarmItem(
                    id = System.currentTimeMillis(),
                    hour = cal.get(Calendar.HOUR_OF_DAY), minute = cal.get(Calendar.MINUTE),
                    label = "قيلولة 20 دقيقة", icon = "alarm", daysMask = 0,
                    task = TaskType.NONE, torch = TorchMode.PULSE, melody = Melody.BIRDS
                )
                Store.upsert(this, nap); Scheduler.schedule(this, nap)
            }
        }
    }
}

private data class NavItem(val id: String, val label: String, val icon: ImageVector)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun AlarmsRoot() {
    val ctx = LocalContext.current
    var theme by remember {
        val base = Themes.byId(Store.themeId(ctx))
        val custom = Store.customAccent(ctx)
        mutableStateOf(if (custom != 0) base.copy(accent = custom) else base)
    }
    var tab by remember { mutableStateOf("alarms") }
    // لا نبضة ثانية في الجذر: كانت تعيد تركيب الصفحة والقوائم كل ثانية أثناء التمرير.
    // العدّ التنازلي والساعة لهما نبضتهما المعزولة داخل مكوّناتهما الصغيرة.
    LaunchedEffect(Unit) {
        while (true) {
            ToolsState.tick(ctx)
            delay(1000)
        }
    }
    var phase by remember { mutableStateOf(DayPhase.now()) }
    LaunchedEffect(Unit) {
        while (true) { delay(60000); phase = DayPhase.now() }
    }
    var appearance by remember { mutableStateOf(runCatching {
        AppearanceMode.valueOf(Store.str(ctx, "appearance", "SKY")) }.getOrDefault(AppearanceMode.SKY)) }
    var bgMode by remember { mutableStateOf(runCatching {
        BgMode.valueOf(Store.str(ctx, "bg_mode", "WEATHER_TIME")) }.getOrDefault(BgMode.WEATHER_TIME)) }
    var transparency by remember { mutableStateOf(Store.cardAlpha(ctx) / 100f) }
    var orbScale by remember { mutableStateOf(Store.int(ctx, "orb_scale", 100) / 100f) }
    var weather by remember { mutableStateOf(LiveData.cachedWeather(ctx)) }
    LaunchedEffect(Unit) {
        PrayerTimes.appContext = ctx.applicationContext
        LiveData.refreshWeather(ctx) { weather = it }
        PrayerTimes.refresh(ctx) { PrayerReminders.scheduleAll(ctx) }
    }
    var bgStyle by remember { mutableStateOf(Store.bgStyle(ctx)) }
    var customBg by remember { mutableStateOf(
        if (Store.str(ctx, "bg_source", "sky") == "custom") Store.str(ctx, "app_bg_uri") else "") }
    var density by remember { mutableIntStateOf(Store.int(ctx, "density", 60)) }
    val palette = rememberPalette(theme, phase, bgMode, weather?.kind ?: WeatherKind.UNKNOWN,
        transparency, appearance, orbScale, bgStyle, customBg, density)
    var animationsOn by remember { mutableStateOf(Store.bool(ctx, "animations", true)) }

    var alarms by remember { mutableStateOf(Store.loadAlarms(ctx)) }
    fun reload() { alarms = Store.loadAlarms(ctx) }
    // تحديث عند العودة من المحرر
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                reload()
                bgStyle = Store.bgStyle(ctx)
                customBg = if (Store.str(ctx, "bg_source", "sky") == "custom")
                    Store.str(ctx, "app_bg_uri") else ""
                density = Store.int(ctx, "density", 60)
                LiveData.refreshWeather(ctx) { weather = it }
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    var search by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AlarmItem?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var showVoice by remember { mutableStateOf(false) }
    var showOnboarding by remember {
        mutableStateOf(!Store.bool(ctx, "onboarding_done", false))
    }

    AlarmComposeTheme(palette) {
        Box(Modifier.fillMaxSize()) {
            SkyBackground(palette, animationsOn)
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                // ===== ترويسة خفيفة =====
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("منبّه موسى", style = MaterialTheme.typography.headlineMedium,
                            color = palette.onSky, textAlign = TextAlign.Center)
                        Text(
                            remember {
                                SimpleDateFormat("EEEE، d MMMM", Locale("ar")).format(Date()) +
                                    " • ${LiveData.hijriToday()}"
                            } +
                                (weather?.let { " • ${it.summary()}" } ?: " • ${phase.label}"),
                            style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                    IconButton(onClick = { tab = "settings" }) {
                        Icon(Icons.Filled.Settings, "الإعدادات",
                            tint = if (tab == "settings") palette.accent else palette.onSky)
                    }
                    if (tab == "alarms") {
                        IconButton(onClick = { showSearch = !showSearch; if (!showSearch) search = "" }) {
                            Icon(Icons.Filled.Search, "بحث", tint = palette.onSky)
                        }
                    }
                }
                AnimatedVisibility(showSearch && tab == "alarms", enter = fadeIn() + slideInVertically(),
                    exit = fadeOut()) {
                    OutlinedTextField(
                        value = search, onValueChange = { search = it },
                        placeholder = { Text("ابحث في المنبهات…") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = palette.onSky, unfocusedTextColor = palette.onSky,
                            focusedBorderColor = palette.accent, unfocusedBorderColor = palette.cardBorder,
                            focusedContainerColor = palette.card, unfocusedContainerColor = palette.card
                        ),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                    )
                }

                // محفوظة: لا قراءة prefs ولا فرز مع كل نبضة ثانية/تمرير
                val next = remember(alarms) { Scheduler.nextAlarm(ctx) }
                val visible = remember(alarms, search) {
                    alarms.filter { search.isBlank() || it.label.contains(search, true) }
                        .sortedWith(compareBy({ it.hour }, { it.minute }))
                }

                if (tab != "alarms") {
                    Box(Modifier.weight(1f)) {
                        when (tab) {
                            "sleep" -> SleepPage(palette)
                            "tools" -> ToolsPage(palette, animationsOn)
                            "companion" -> CompanionPage(palette, animationsOn)
                            else -> SettingsPage(
                                palette,
                                onThemeChange = { t ->
                                    val custom = Store.customAccent(ctx)
                                    theme = if (custom != 0) t.copy(accent = custom) else t
                                },
                                onAlarmsChanged = { reload() },
                                onAnimationsChange = { animationsOn = it },
                                onAppearanceChange = { a, b, t, o ->
                                    appearance = a; bgMode = b; transparency = t; orbScale = o
                                },
                                onWeatherRefresh = { LiveData.refreshWeather(ctx) { weather = it } },
                                onBgChanged = {
                                    bgStyle = Store.bgStyle(ctx)
                                    customBg = if (Store.str(ctx, "bg_source", "sky") == "custom")
                                        Store.str(ctx, "app_bg_uri") else ""
                                    density = Store.int(ctx, "density", 60)
                                }
                            )
                        }
                    }
                } else LazyColumn(
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item { UpdateBanner(palette) }
                    item { WakeTasksHomeCard(palette) }
                    // ===== المنبه القادم: خط كبير وعدّ تنازلي حي =====
                    item {
                        // نبضة الثانية معزولة هنا: تعيد تركيب هذا العنوان فقط لا القائمة
                        var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
                        LaunchedEffect(next?.second) {
                            while (true) { nowMs = System.currentTimeMillis(); delay(1000) }
                        }
                        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            when (remember { Store.clockStyle(ctx) }) {
                                ClockStyle.ANALOG -> {
                                    AnalogClockNow(palette, nowMs)
                                    Spacer(Modifier.height(10.dp))
                                }
                                ClockStyle.BOTH -> {
                                    AnalogClockNow(palette, nowMs, 110.dp)
                                    Spacer(Modifier.height(8.dp))
                                }
                                ClockStyle.WORDS -> {
                                    Text(clockWords(nowMs),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = palette.onSky)
                                    Spacer(Modifier.height(8.dp))
                                }
                                ClockStyle.DIGITAL -> {}
                            }
                            if (next != null) {
                                Text("المنبه القادم • ${next.first.label}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.onSkyMuted)
                                Text(fmtTime(next.first.hour, next.first.minute),
                                    style = MaterialTheme.typography.displayLarge,
                                    color = palette.onSky)
                                Text(fmtRemaining(next.second - nowMs),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.accent)
                            } else {
                                Text("لا منبه قادم", style = MaterialTheme.typography.headlineLarge,
                                    color = palette.onSky)
                                Text("أضف منبهًا وابدأ الأسطورة",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.onSkyMuted)
                            }
                        }
                    }
                    // ===== رفيق مضغوط (من الخطة الأولى) =====
                    item { Box(Modifier.bounceClick { tab = "companion" }) { CompanionStrip(palette) } }
                    item { SleepAssistantCard(palette, onVoiceClick = { showVoice = true }) }
                    item { SystemAlarmCard(palette) }
                    item { DeleteAllSmallRow(palette, alarms.size) { reload() } }
                    // ===== قوالب جاهزة: شرائح تلتف بلا قصّ =====
                    item {
                        Column(Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("قوالب جاهزة", style = MaterialTheme.typography.labelLarge,
                                color = palette.onSkyMuted, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp,
                                    Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val templates = listOf(
                                    Triple(4, 45, "صلاة الفجر"), Triple(6, 30, "المدرسة"),
                                    Triple(5, 30, "رياضة الصباح"), Triple(9, 0, "الدواء"),
                                    Triple(23, 0, "وقت النوم")
                                )
                                templates.forEach { (h, m, label) ->
                                    TemplateChip(palette, "$label ${fmtTime(h, m)}") {
                                        editing = AlarmItem(hour = h, minute = m, label = label)
                                        showSheet = true
                                    }
                                }
                            }
                        }
                    }
                    if (visible.isEmpty()) {
                        item {
                            Text(
                                if (search.isBlank()) "لا منبهات بعد — اضغط + لإضافة أول منبه"
                                else "لا نتائج عن «$search»",
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.onSkyMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)
                            )
                        }
                    }
                    items(visible, key = { it.id }, contentType = { "alarm" }) { alarm ->
                        AlarmCard(palette, alarm,
                            onToggle = { v ->
                                alarm.enabled = v
                                if (v) alarm.snoozeUsed = 0
                                Store.upsert(ctx, alarm)
                                Scheduler.schedule(ctx, alarm)
                                Effects.buzz(ctx, 30)
                                reload()
                            },
                            onClick = { editing = alarm.copy(); showSheet = true },
                            onCopy = {
                                val copy = alarm.copy(
                                    id = System.currentTimeMillis(),
                                    label = alarm.label + " (نسخة)")
                                Store.upsert(ctx, copy); Scheduler.schedule(ctx, copy); reload()
                            },
                            onDelete = {
                                Scheduler.cancel(ctx, alarm); Store.delete(ctx, alarm.id); reload()
                            })
                    }
                    item { Spacer(Modifier.height(190.dp)) } // مساحة حتى لا يغطي المايك و+ آخر بطاقة
                }

                // ===== شريط سفلي: أربع صفحات =====
                BottomBar(palette, tab) { id -> tab = id }
            }

            // ===== زر إضافة عائم =====
            if (tab == "alarms") FloatingActionButton(
                onClick = {
                    editing = AlarmItem(hour = 7, minute = 0)
                    showSheet = true
                },
                containerColor = palette.primary, contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier.align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 24.dp, bottom = 92.dp)
            ) { Icon(Icons.Filled.Add, "منبه جديد", Modifier.size(28.dp)) }

            if (tab == "alarms") FloatingActionButton(
                onClick = { showVoice = true },
                containerColor = palette.accent, contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier.align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 24.dp, bottom = 164.dp)
            ) {
                // الرفيق بشكل الذكاء الاصطناعي بدل أيقونة المايكروفون
                CompanionAvatar(palette, remember { Store.int(ctx, "companion_points", 0) },
                    animationsOn, Modifier.size(40.dp))
            }
            if (showVoice) VoiceCommandSheet(palette,
                onDismiss = { showVoice = false }, onDone = { reload() })

            // ===== ورقة إضافة/تعديل سريعة بعجلة وقت =====
            if (showSheet && editing != null) {
                QuickEditSheet(palette, editing!!,
                    onDismiss = { showSheet = false },
                    onSave = { saved ->
                        Store.upsert(ctx, saved)
                        Scheduler.schedule(ctx, saved)
                        showSheet = false; reload()
                        Toast.makeText(ctx, "يرن ${fmtTime(saved.hour, saved.minute)}",
                            Toast.LENGTH_SHORT).show()
                    },
                    onFullEdit = { draft ->
                        // احفظ المسودة ثم افتح المحرر الكامل عليها
                        Store.upsert(ctx, draft)
                        showSheet = false
                        ctx.startActivity(Intent(ctx, EditorActivity::class.java)
                            .putExtra("alarm_id", draft.id))
                    })
            }

            // ===== ترحيب الصلاحيات خطوة خطوة (أول تشغيل) =====
            if (showOnboarding) {
                OnboardingSheet(palette, onDone = {
                    Store.setBool(ctx, "onboarding_done", true)
                    showOnboarding = false
                })
            }
        }
    }
}

@Composable
private fun CompanionStrip(palette: Palette) {
    val ctx = LocalContext.current
    val (_, stage) = remember { Unlocks.companionStage(ctx) }
    val pts = remember { Store.int(ctx, "companion_points", 0) }
    val nextAt = listOf(3, 10, 20, 35, 60).firstOrNull { pts < it } ?: 60
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        modifier = Modifier.fillMaxWidth().border(1.dp, palette.cardBorder, RoundedCornerShape(20.dp))
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            CompanionAvatar(palette, pts, true, Modifier.size(76.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("رفيقك: $stage • مستوى ${remember { Unlocks.level(ctx) }}",
                    style = MaterialTheme.typography.titleMedium, color = palette.onSky)
                Text(remember { "«${companionSpeech(ctx)}»" },
                    style = MaterialTheme.typography.bodyMedium, color = palette.accent)
                Text(remember { "سلسلة ${Store.int(ctx, "wake_streak", 0)} يوم • صحوات ${Store.int(ctx, "wake_total", 0)} • باقي ${maxOf(0, nextAt - pts)} نقطة للمرحلة الجاية" },
                    style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (pts.toFloat() / nextAt).coerceIn(0f, 1f) },
                    color = palette.accent, trackColor = palette.onSky.copy(alpha = 0.15f),
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                )
            }
        }
    }
}

@Composable
private fun TemplateChip(palette: Palette, text: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(palette.card)
            .border(1.dp, palette.cardBorder, RoundedCornerShape(50))
            .bounceClick { onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = palette.onSky)
    }
}

@Composable
private fun AlarmCard(
    palette: Palette, alarm: AlarmItem,
    onToggle: (Boolean) -> Unit, onClick: () -> Unit,
    onCopy: () -> Unit, onDelete: () -> Unit
) {
    val alphaState = animateFloatAsState(if (alarm.enabled) 1f else 0.55f,
        spring(stiffness = Spring.StiffnessLow), label = "alarmAlpha")
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
            .graphicsLayer { alpha = alphaState.value }
            .border(1.dp, palette.cardBorder, RoundedCornerShape(24.dp))
            .bounceClick { onClick() }
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(fmtTime(alarm.hour, alarm.minute),
                        style = MaterialTheme.typography.headlineLarge, color = palette.onSky)
                    Text("${alarm.label} • ${alarm.daysText()}",
                        style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
                }
                Switch(
                    checked = alarm.enabled, onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = palette.primary,
                        uncheckedThumbColor = palette.onSky.copy(alpha = 0.8f),
                        uncheckedTrackColor = palette.onSky.copy(alpha = 0.18f),
                        uncheckedBorderColor = Color.Transparent
                    )
                )
            }
            val extras = mutableListOf<Pair<ImageVector, String>>()
            if (alarm.wheel) extras.add(Icons.Filled.Alarm to "عجلة حظ")
            else if (alarm.task != TaskType.NONE) extras.add(Icons.Filled.Check to alarm.task.label)
            if (alarm.torch != TorchMode.OFF) extras.add(Icons.Filled.FlashOn to "كشاف")
            if (alarm.wakeCheckMin > 0) extras.add(Icons.Filled.Visibility to "تأكيد صحوة")
            if (alarm.snoozeMax > 0) extras.add(Icons.Filled.Snooze to "غفوة ${alarm.snoozeMin}د")
            if (alarm.prayerName.isNotEmpty()) extras.add(Icons.Filled.Alarm to PrayerTimes.label(alarm.prayerName))
            if (alarm.adhkarMode.isNotEmpty()) extras.add(Icons.Filled.Check to if (alarm.adhkarMode == "morning") "أذكار الصباح" else "أذكار المساء")
            if (extras.isNotEmpty() || true) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        extras.take(3).forEach { (icon, label) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(icon, null, tint = palette.accent, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(label, style = MaterialTheme.typography.labelMedium,
                                    color = palette.onSkyMuted)
                            }
                        }
                    }
                    IconButton(onClick = onClick, Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Edit, "تعديل", tint = palette.onSkyMuted,
                            modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onCopy, Modifier.size(36.dp)) {
                        Icon(Icons.Filled.ContentCopy, "نسخ", tint = palette.onSkyMuted,
                            modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Delete, "حذف", tint = palette.onSkyMuted,
                            modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

/**
 * الشريط السفلي قابل للتخصيص: ضغطة طويلة على أي خيار ثم سحبه
 * لنقل مكانه، ويُحفظ الترتيب. الإعدادات فوق على اليسار لا هنا.
 */
@Composable
private fun BottomBar(palette: Palette, selectedTab: String, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    val all = remember {
        listOf(
            NavItem("alarms", "المنبهات", Icons.Filled.Alarm),
            NavItem("sleep", "النوم", Icons.Filled.Bedtime),
            NavItem("tools", "الأدوات", Icons.Filled.Timer),
            NavItem("companion", "رفيقي", Icons.Filled.Pets)
        )
    }
    var order by remember {
        val saved = Store.str(ctx, "nav_order").split(",").filter { id -> all.any { it.id == id } }
        mutableStateOf(saved + all.map { it.id }.filter { it !in saved })
    }
    // سطر التلميح يظهر عند دخول التطبيق ثواني ثم يختفي حتى لا يأخذ من الشاشة
    var showHint by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(4000); showHint = false }
    var dragId by remember { mutableStateOf<String?>(null) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var itemW by remember { mutableIntStateOf(1) }
    fun saveOrder() = Store.setStr(ctx, "nav_order", order.joinToString(","))
    Column(
        Modifier.fillMaxWidth()
            .background(palette.phase.top.copy(alpha = 0.55f))
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            order.forEach { id ->
                val item = all.first { it.id == id }
                val selected = id == selectedTab
                val dragging = id == dragId
                val bg by animateColorAsState(
                    when {
                        dragging -> palette.accent
                        selected -> palette.primary
                        else -> Color.Transparent
                    }, label = "navBg")
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                        .onSizeChanged { itemW = it.width }
                        .zIndex(if (dragging) 1f else 0f)
                        .offset { IntOffset(if (dragging) dragX.roundToInt() else 0, 0) }
                        .clip(RoundedCornerShape(50))
                        .background(bg)
                        .pointerInput(id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { dragId = id; dragX = 0f },
                                onDragEnd = { dragId = null; dragX = 0f; saveOrder() },
                                onDragCancel = { dragId = null; dragX = 0f }
                            ) { change, amount ->
                                change.consume()
                                dragX += amount.x
                                val idx = order.indexOf(id)
                                // في RTL السحب لليمين ينقل لموضع سابق بصريًا والعكس
                                if (dragX > itemW / 2 && idx > 0) {
                                    order = order.toMutableList().apply {
                                        removeAt(idx); add(idx - 1, id)
                                    }
                                    dragX -= itemW
                                } else if (dragX < -itemW / 2 && idx < order.lastIndex) {
                                    order = order.toMutableList().apply {
                                        removeAt(idx); add(idx + 1, id)
                                    }
                                    dragX += itemW
                                }
                            }
                        }
                        .bounceClick { onPick(id) }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Icon(item.icon, item.label,
                        tint = if (selected || dragging) Color.White else palette.onSkyMuted,
                        modifier = Modifier.size(22.dp))
                    Text(item.label, style = MaterialTheme.typography.labelMedium,
                        color = if (selected || dragging) Color.White else palette.onSkyMuted,
                        maxLines = 1)
                }
            }
        }
        AnimatedVisibility(showHint, enter = fadeIn(), exit = fadeOut()) {
            Text("ضغطة طويلة على أي خيار واسحبه لترتيب الشريط",
                style = MaterialTheme.typography.labelSmall, color = palette.onSkyMuted,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

/**
 * عجلة وقت: ارتفاع الصف ثابت، والمربع في المنتصف تمامًا، وسناب عند التوقف.
 * الرقم المختار هو الأقرب لمركز العجلة فعليًا من معلومات التخطيط، لا تخمين.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun WheelColumn(
    palette: Palette, values: List<String>, initial: Int, onSettle: (Int) -> Unit
) {
    val repeat = 40
    val rowDp = 52
    val start = repeat / 2 * values.size + initial
    val state = rememberLazyListState(initialFirstVisibleItemIndex = start - 2)
    var settled by remember { mutableIntStateOf(start) }
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.collect { scrolling ->
            if (!scrolling) {
                val info = state.layoutInfo
                val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
                val nearest = info.visibleItemsInfo.minByOrNull {
                    kotlin.math.abs((it.offset + it.size / 2) - center)
                }
                if (nearest != null) {
                    settled = nearest.index
                    if (nearest.offset + nearest.size / 2 != center) {
                        state.animateScrollToItem(nearest.index,
                            -(info.viewportEndOffset - info.viewportStartOffset - nearest.size) / 2)
                    }
                    onSettle(((nearest.index % values.size) + values.size) % values.size)
                }
            }
        }
    }
    Box(Modifier.height((rowDp * 5).dp).width(88.dp), contentAlignment = Alignment.Center) {
        // مربع التحديد: صف المنتصف بالضبط
        Box(Modifier.fillMaxWidth().height(rowDp.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.primary.copy(alpha = 0.22f))
            .border(1.dp, palette.primary.copy(alpha = 0.55f), RoundedCornerShape(14.dp)))
        LazyColumn(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            items(repeat * values.size) { i ->
                val dist = kotlin.math.abs(i - settled)
                Box(Modifier.height(rowDp.dp).fillMaxWidth(),
                    contentAlignment = Alignment.Center) {
                    Text(
                        values[i % values.size],
                        fontSize = if (dist == 0) 34.sp else 24.sp,
                        lineHeight = 36.sp,
                        fontWeight = if (dist == 0) FontWeight.ExtraBold else FontWeight.Medium,
                        color = palette.onSky.copy(alpha = when (dist) {
                            0 -> 1f; 1 -> 0.55f; else -> 0.28f })
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun QuickEditSheet(
    palette: Palette, initial: AlarmItem,
    onDismiss: () -> Unit, onSave: (AlarmItem) -> Unit, onFullEdit: (AlarmItem) -> Unit
) {
    var hour12 by remember { mutableIntStateOf(when {
        initial.hour == 0 -> 12; initial.hour > 12 -> initial.hour - 12; else -> initial.hour }) }
    var isPm by remember { mutableStateOf(initial.hour >= 12) }
    val hour: Int = when {
        hour12 == 12 -> if (isPm) 12 else 0
        isPm -> hour12 + 12
        else -> hour12
    }
    var minute by remember { mutableIntStateOf(initial.minute) }
    var label by remember { mutableStateOf(initial.label) }
    val days = remember {
        mutableStateListOf<Boolean>().apply {
            repeat(7) { add(initial.daysMask and (1 shl it) != 0) }
        }
    }
    val dayNames = listOf("أحد", "اثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة", "سبت")
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.sheet,
        contentColor = palette.onSky
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(if (Store.get(LocalContext.current, initial.id) == null) "منبه جديد" else "تعديل المنبه",
                style = MaterialTheme.typography.titleLarge, color = palette.onSky)
            Spacer(Modifier.height(12.dp))
            // العجلة: ساعات يمين، دقائق يسار في RTL تظهر مرتبة بصريًا
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center) {
                WheelColumn(palette, (1..12).map { "$it" }, hour12 - 1) { hour12 = it + 1 }
                Text(":", fontSize = 34.sp, fontWeight = FontWeight.ExtraBold,
                    color = palette.onSky, modifier = Modifier.padding(horizontal = 4.dp))
                WheelColumn(palette, (0..59).map { String.format("%02d", it) },
                    minute) { minute = it }
            }
            Text(fmtTime(hour, minute), style = MaterialTheme.typography.titleMedium,
                color = palette.accent)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false to "صباحًا (ص)", true to "مساءً (م)").forEach { (pm, label) ->
                    val sel = isPm == pm
                    Box(Modifier.clip(RoundedCornerShape(50))
                        .background(if (sel) palette.primary else palette.card)
                        .border(1.dp, palette.cardBorder, RoundedCornerShape(50))
                        .bounceClick { isPm = pm }
                        .padding(horizontal = 18.dp, vertical = 10.dp)) {
                        Text(label, style = MaterialTheme.typography.labelLarge,
                            color = if (sel) Color.White else palette.onSky)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = label, onValueChange = { label = it },
                label = { Text("اسم المنبه") }, singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.onSky, unfocusedTextColor = palette.onSky,
                    focusedBorderColor = palette.accent, unfocusedBorderColor = palette.cardBorder,
                    focusedLabelColor = palette.accent, unfocusedLabelColor = palette.onSkyMuted
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dayNames.forEachIndexed { i, name ->
                    val sel = days[i]
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(if (sel) palette.primary else palette.card)
                            .border(1.dp, palette.cardBorder, RoundedCornerShape(50))
                            .bounceClick { days[i] = !days[i] }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Text(name, style = MaterialTheme.typography.labelLarge,
                            color = if (sel) Color.White else palette.onSky)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    var mask = 0
                    days.forEachIndexed { i, on -> if (on) mask = mask or (1 shl i) }
                    onSave(initial.copy(
                        hour = hour, minute = minute,
                        label = label.ifBlank { "منبه" },
                        daysMask = mask,
                        oneShotDay = if (mask != 0) 0 else initial.oneShotDay,
                        enabled = true
                    ))
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) { Text("حفظ المنبه", style = MaterialTheme.typography.titleMedium) }
            TextButton(onClick = {
                var mask = 0
                days.forEachIndexed { i, on -> if (on) mask = mask or (1 shl i) }
                onFullEdit(initial.copy(hour = hour, minute = minute,
                    label = label.ifBlank { "منبه" }, daysMask = mask, enabled = true))
            }) {
                Text("تخصيص كامل: مهمة إيقاف، كشاف، نغمة…", color = palette.accent)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** ترحيب أول تشغيل: صلاحيات خطوة خطوة مع مؤشر جاهزية وشرح لكل بند. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OnboardingSheet(palette: Palette, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    var refresh by remember { mutableIntStateOf(0) }
    val nm = ctx.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as NotificationManager
    val pm = ctx.getSystemService(android.content.Context.POWER_SERVICE) as PowerManager
    data class PermStep(val title: String, val desc: String, val ok: Boolean, val fix: () -> Unit)
    val steps = listOf(
        PermStep("الإشعارات", "تنبيه الرنين وتأكيد الصحوة.",
            if (Build.VERSION.SDK_INT >= 33)
                ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED else true) {
            if (Build.VERSION.SDK_INT >= 33 && ctx is android.app.Activity)
                ctx.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 8001)
        },
        PermStep("المنبه الدقيق", "يرن في وقته بالضبط.",
            Scheduler.canExact(ctx)) {
            if (Build.VERSION.SDK_INT >= 31) runCatching {
                ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:${ctx.packageName}")))
            }
        },
        PermStep("استثناء البطارية", "حتى لا يُقفل التطبيق بالليل.",
            pm.isIgnoringBatteryOptimizations(ctx.packageName)) {
            runCatching {
                ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:${ctx.packageName}")))
            }
        },
        PermStep("الشاشة الكاملة", "شاشة الرنين فوق القفل.",
            if (Build.VERSION.SDK_INT >= 34) nm.canUseFullScreenIntent() else true) {
            if (Build.VERSION.SDK_INT >= 34) runCatching {
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    Uri.parse("package:${ctx.packageName}")))
            }
        }
    )
    @Suppress("UNUSED_EXPRESSION") refresh // إعادة حساب عند العودة من الإعدادات
    val readyCount = steps.count { it.ok }
    ModalBottomSheet(
        onDismissRequest = onDone,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.sheet, contentColor = palette.onSky
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("أهلًا بك في منبّه موسى", style = MaterialTheme.typography.headlineMedium,
                color = palette.onSky)
            Text("أربع خطوات لموثوقية كاملة",
                style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
            Spacer(Modifier.height(16.dp))
            // مؤشر جاهزية (من الخطة الأولى)
            Box(contentAlignment = Alignment.Center) {
                androidx.compose.material3.CircularProgressIndicator(
                    progress = { readyCount / steps.size.toFloat() },
                    color = palette.accent, trackColor = palette.onSky.copy(alpha = 0.15f),
                    strokeWidth = 8.dp, modifier = Modifier.size(92.dp)
                )
                Text("${readyCount * 100 / steps.size}٪",
                    style = MaterialTheme.typography.titleLarge, color = palette.onSky)
            }
            Spacer(Modifier.height(16.dp))
            steps.forEachIndexed { i, s ->
                val active = i == step
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (active) palette.card
                        else palette.card.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
                        .border(1.dp, if (active) palette.accent else palette.cardBorder,
                            RoundedCornerShape(18.dp))
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(34.dp).clip(CircleShape)
                                .background(if (s.ok) palette.accent else palette.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            if (s.ok) Icon(Icons.Filled.Check, null, tint = Color.White,
                                modifier = Modifier.size(18.dp))
                            else Text("${i + 1}", color = Color.White,
                                style = MaterialTheme.typography.labelLarge)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.title, style = MaterialTheme.typography.titleMedium,
                                color = palette.onSky)
                            Text(s.desc, style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSkyMuted)
                        }
                        if (!s.ok) {
                            Button(onClick = { s.fix(); refresh++ },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary),
                                shape = RoundedCornerShape(12.dp)) { Text("فعّل") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onDone) {
                    Text("تخطي الآن", color = palette.onSkyMuted)
                }
                Button(
                    onClick = {
                        refresh++
                        if (step < steps.lastIndex) step++ else onDone()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (step < steps.lastIndex) "التالي" else "ابدأ")
                }
            }
            Spacer(Modifier.height(12.dp))
            // إعادة حساب الحالات بعد العودة من الإعدادات
            val owner = LocalLifecycleOwner.current
            DisposableEffect(owner) {
                val obs = LifecycleEventObserver { _, e ->
                    if (e == Lifecycle.Event.ON_RESUME) refresh++
                }
                owner.lifecycle.addObserver(obs)
                onDispose { owner.lifecycle.removeObserver(obs) }
            }
        }
    }
}
