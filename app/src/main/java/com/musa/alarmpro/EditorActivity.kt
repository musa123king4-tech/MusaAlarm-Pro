package com.musa.alarmpro

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.integration.android.IntentIntegrator
import com.google.zxing.integration.android.IntentResult
import java.io.File
import java.util.Calendar

/** محرر منبه كامل التخصيص بـCompose، مع معاينة فورية لكل إعداد. */
class EditorActivity : ComponentActivity() {
    private lateinit var alarm: AlarmItem
    private var recorder: MediaRecorder? = null
    private val recordingState = mutableStateOf(false)
    private val versionState = mutableIntStateOf(0)

    private val pickAudioLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val uri = result.data?.data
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
                Toast.makeText(this, "تم اختيار: $name", Toast.LENGTH_LONG).show()
                bump()
            }
        }
    }

    private val pickBgLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val uri = result.data?.data
            if (uri != null) {
                try {
                    contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) {}
                alarm.bgCustomUri = uri.toString()
                alarm.bgChoice = "custom"
                Toast.makeText(this, "انحطت صورتك خلفية لشاشة الرنين", Toast.LENGTH_LONG).show()
                bump()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val id = intent.getLongExtra("alarm_id", -1)
        alarm = Store.get(this, id)?.copy() ?: AlarmItem(
            hour = intent.getIntExtra("hour", 7), minute = intent.getIntExtra("minute", 0),
            label = intent.getStringExtra("label") ?: "استيقظ يا بطل",
            icon = intent.getStringExtra("icon") ?: "alarm"
        )
        setContent { EditorRoot() }
    }

    private fun bump() { versionState.intValue++ }

    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    @Composable
    private fun EditorRoot() {
        val ctx = LocalContext.current
        val baseTheme = remember { Themes.byId(Store.themeId(ctx)) }
        val custom = remember { Store.customAccent(ctx) }
        val theme = if (custom != 0) baseTheme.copy(accent = custom) else baseTheme
        val palette = rememberPalette(theme, DayPhase.now(),
            runCatching { BgMode.valueOf(Store.str(ctx, "bg_mode", "WEATHER_TIME")) }.getOrDefault(BgMode.WEATHER_TIME),
            LiveData.cachedWeather(ctx)?.kind ?: WeatherKind.UNKNOWN,
            Store.cardAlpha(ctx) / 100f,
            runCatching { AppearanceMode.valueOf(Store.str(ctx, "appearance", "SKY")) }.getOrDefault(AppearanceMode.SKY),
            Store.int(ctx, "orb_scale", 100) / 100f,
            Store.bgStyle(ctx),
            if (Store.str(ctx, "bg_source", "sky") == "custom") Store.str(ctx, "app_bg_uri") else "",
            Store.int(ctx, "density", 60))
        val animationsOn = remember { Store.bool(ctx, "animations", true) }
        @Suppress("UNUSED_EXPRESSION") versionState.intValue // إعادة رسم بعد كل تعديل
        val a = alarm
        val isNew = Store.get(ctx, a.id) == null

        AlarmComposeTheme(palette) {
            Box(Modifier.fillMaxSize()) {
                SkyBackground(palette, animationsOn)
                Column(Modifier.fillMaxSize()) {
                LazyColumn(
                    Modifier.weight(1f).statusBarsPadding(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Row(Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { finish() }) {
                                Icon(Icons.Filled.ArrowBack, "رجوع", tint = palette.onSky)
                            }
                            Column(Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    if (isNew) "منبه جديد" else "تعديل المنبه",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = palette.onSky, textAlign = TextAlign.Center
                                )
                                Text("خصّصه على كيفك، كل تغيير يُجرَّب فورًا",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onSkyMuted, textAlign = TextAlign.Center)
                            }
                            Spacer(Modifier.width(48.dp)) // يوازن زر الرجوع
                        }
                    }

                    // ===== الوقت والاسم والأيقونة =====
                    item {
                        CollapsibleCard(palette, Icons.Filled.Timer, "الوقت والاسم", "أساس المنبه", true) {
                            Box(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                                    .background(palette.primary.copy(alpha = 0.20f))
                                    .bounceClick {
                                        TimePickerDialog(ctx, { _, h, m ->
                                            a.hour = h; a.minute = m; bump()
                                        }, a.hour, a.minute, false).show()
                                    }
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(fmtTime(a.hour, a.minute),
                                    style = MaterialTheme.typography.displayLarge
                                        .copy(fontSize = 48.sp),
                                    color = palette.onSky)
                            }
                            Spacer(Modifier.height(14.dp))
                            var label by remember(a.id) { mutableStateOf(a.label) }
                            OutlinedTextField(
                                value = label,
                                onValueChange = { label = it; a.label = it },
                                label = { Text("اسم المنبه") }, singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors(palette),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(12.dp))
                            var note by remember(a.id) { mutableStateOf(a.note) }
                            OutlinedTextField(
                                value = note,
                                onValueChange = { note = it; a.note = it },
                                label = { Text("ملاحظة عند الرنين (اختياري)") },
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors(palette),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(14.dp))
                            Text("الأيقونة", style = MaterialTheme.typography.titleMedium,
                                color = palette.onSky)
                            Spacer(Modifier.height(8.dp))
                            // أيقونات مفتوحة من البداية + أيقونات تنفتح بإنجازات (شرطها تحتها)
                            val iconOptions = listOf(
                                Triple("alarm", "منبه", Icons.Filled.Alarm),
                                Triple("sunrise", "شروق", Icons.Filled.WbSunny),
                                Triple("prayer", "صلاة", Icons.Filled.Mosque),
                                Triple("school", "مدرسة", Icons.Filled.School),
                                Triple("sport", "رياضة", Icons.Filled.SportsSoccer),
                                Triple("medicine", "دواء", Icons.Filled.Medication),
                                Triple("travel", "سفر", Icons.Filled.Flight),
                                Triple("game", "لعب", Icons.Filled.SportsEsports),
                                Triple("heart", "قلب", Icons.Filled.Favorite),
                                Triple("fire", "نار", Icons.Filled.LocalFireDepartment),
                                Triple("coffee", "قهوة", Icons.Filled.Coffee),
                                Triple("work", "دوام", Icons.Filled.Work),
                                Triple("gym", "تمرين", Icons.Filled.FitnessCenter),
                                Triple("book", "مذاكرة", Icons.Filled.MenuBook),
                                Triple("car", "مشوار", Icons.Filled.DirectionsCar),
                                Triple("pet", "حيواني", Icons.Filled.Pets),
                                Triple("party", "مناسبة", Icons.Filled.Celebration),
                                Triple("rocket", "صاروخ", Icons.Filled.RocketLaunch),
                                Triple("crown", "تاج", Icons.Filled.WorkspacePremium),
                                Triple("bolt", "برق", Icons.Filled.Bolt),
                                Triple("star", "نجمة", Icons.Filled.Star),
                                Triple("moon", "قمر", Icons.Filled.Nightlight),
                                Triple("trophy", "كأس", Icons.Filled.EmojiEvents),
                                Triple("diamond", "ألماسة", Icons.Filled.Diamond),
                                Triple("tree", "رفيقي", Icons.Filled.Spa),
                                Triple("legend", "أسطورة", Icons.Filled.AutoAwesome))
                            val ctxIcons = androidx.compose.ui.platform.LocalContext.current
                            FlowRow(Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp,
                                    Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                iconOptions.forEach { (key, label, icon) ->
                                    val unlocked = Unlocks.iconUnlocked(ctxIcons, key)
                                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.width(64.dp)) {
                                        Box(Modifier.size(48.dp).clip(CircleShape)
                                            .background(if (a.icon == key) palette.primary else palette.card)
                                            .border(1.dp, palette.cardBorder, CircleShape)
                                            .bounceClick {
                                                if (unlocked) { a.icon = key; bump() }
                                                else android.widget.Toast.makeText(ctxIcons,
                                                    "تنفتح عند: ${Unlocks.iconReq[key]?.label}",
                                                    android.widget.Toast.LENGTH_LONG).show()
                                            },
                                            contentAlignment = Alignment.Center) {
                                            Icon(if (unlocked) icon else Icons.Filled.Lock, label,
                                                tint = if (a.icon == key) Color.White
                                                    else if (unlocked) palette.onSky else palette.onSkyMuted,
                                                modifier = Modifier.size(22.dp))
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text(label, style = MaterialTheme.typography.labelMedium,
                                            color = palette.onSkyMuted, maxLines = 1)
                                        if (!unlocked) Text(
                                            Unlocks.iconReq[key]?.label ?: "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.accent, maxLines = 2,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            SwitchRow(palette, "المنبه مفعّل", "", a.enabled) { v ->
                                a.enabled = v; bump()
                            }
                        }
                    }

                    // ===== التكرار =====
                    item {
                        CollapsibleCard(palette, Icons.Filled.Repeat, "التكرار", "أيام الرنين") {
                            val dayNames = listOf("أحد", "اثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة", "سبت")
                            WrapChips(palette, dayNames,
                                selected = { a.daysMask and (1 shl it) != 0 }) { i ->
                                a.daysMask = a.daysMask xor (1 shl i)
                                if (a.daysMask != 0) a.oneShotDay = 0
                                bump()
                            }
                            Spacer(Modifier.height(10.dp))
                            WrapChips(
                                palette,
                                listOf("مرة واحدة", "كل يوم", "أيام الدوام"),
                                selected = { i ->
                                    when (i) {
                                        0 -> a.daysMask == 0 && a.oneShotDay == 0L
                                        1 -> a.daysMask == 0b1111111
                                        else -> a.daysMask == 0b0111110
                                    }
                                }
                            ) { i ->
                                when (i) {
                                    0 -> { a.daysMask = 0; a.oneShotDay = 0 }
                                    1 -> a.daysMask = 0b1111111
                                    2 -> a.daysMask = 0b0111110
                                }
                                bump()
                            }
                            Spacer(Modifier.height(12.dp))
                            PrimaryBtn(
                                palette,
                                "تاريخ مرة واحدة" + if (a.oneShotDay > 0) " (محدد)" else "",
                                Icons.Filled.CalendarMonth
                            ) {
                                val cal = Calendar.getInstance()
                                DatePickerDialog(ctx, { _, y, m, d ->
                                    val c = Calendar.getInstance().apply { clear(); set(y, m, d) }
                                    a.oneShotDay = c.timeInMillis / 86400000L
                                    a.daysMask = 0
                                    Toast.makeText(ctx, "تم تحديد التاريخ", Toast.LENGTH_SHORT).show()
                                    bump()
                                }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)).show()
                            }
                        }
                    }

                    // ===== النغمة والصوت =====
                    item {
                        CollapsibleCard(palette, Icons.Filled.MusicNote, "النغمة والصوت", "تسجيلات حقيقية بلا موسيقى، اضغط للتجربة") {
                            WrapChips(
                                palette,
                                Melody.values().map { m -> cleanName(m.label) },
                                selected = { a.melody == Melody.values()[it] }
                            ) { i ->
                                val m = Melody.values()[i]
                                run {
                                    a.melody = m
                                    if (m == Melody.DEVICE && a.deviceRingtoneUri.isEmpty()) {
                                        Toast.makeText(ctx, "اختر نغمة من قائمة نغمات الجهاز تحت",
                                            Toast.LENGTH_LONG).show()
                                    } else if (m == Melody.CUSTOM && a.customAudioUri.isEmpty()) {
                                        Toast.makeText(
                                            ctx, "سجّل صوتك أو اختر مقطعًا أولًا",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    } else Effects.previewMelody(ctx, m)
                                    bump()
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Text("نغمات الجهاز", style = MaterialTheme.typography.titleMedium,
                                color = palette.onSky)
                            Text("منبه ورنين وإشعارات جهازك — اضغط للتجربة والحفظ، يُحفظ الرابط فقط",
                                style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
                            Spacer(Modifier.height(8.dp))
                            val deviceTones = remember {
                                val out = mutableListOf<Triple<String, String, String>>()
                                val seen = mutableSetOf<String>()
                                listOf(
                                    android.media.RingtoneManager.TYPE_ALARM to "منبه",
                                    android.media.RingtoneManager.TYPE_RINGTONE to "رنين",
                                    android.media.RingtoneManager.TYPE_NOTIFICATION to "إشعارات"
                                ).forEach { (type, kind) ->
                                    runCatching {
                                        val rm = android.media.RingtoneManager(ctx).apply { setType(type) }
                                        val cursor = rm.cursor
                                        while (cursor.moveToNext()) {
                                            val title = cursor.getString(
                                                android.media.RingtoneManager.TITLE_COLUMN_INDEX) ?: continue
                                            val uri = rm.getRingtoneUri(cursor.position)?.toString() ?: continue
                                            if (seen.add(uri)) out.add(Triple(title, kind, uri))
                                        }
                                    }
                                }
                                out.sortedWith(compareBy({ if (it.first.contains("Chirping", true)) 0 else 1 },
                                    { it.first.lowercase() }))
                            }
                            if (deviceTones.none { it.first.contains("Chirping", true) }) {
                                Text("ملاحظة: «Chirping Beat» غير ظاهرة في نغمات هذا الجهاز.",
                                    style = MaterialTheme.typography.bodyMedium, color = palette.accent)
                                Spacer(Modifier.height(6.dp))
                            }
                            Column(Modifier.fillMaxWidth().heightIn(max = 280.dp)
                                .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                deviceTones.forEach { (title, kind, uri) ->
                                    val sel = a.melody == Melody.DEVICE && a.deviceRingtoneUri == uri
                                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                        .background(if (sel) palette.primary.copy(alpha = 0.25f) else palette.card)
                                        .border(1.dp, palette.cardBorder, RoundedCornerShape(14.dp))
                                        .bounceClick {
                                            a.melody = Melody.DEVICE
                                            a.deviceRingtoneUri = uri
                                            a.deviceRingtoneTitle = title
                                            Effects.previewDeviceRingtone(ctx, uri)
                                            bump()
                                        }.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Icon(if (sel) Icons.Filled.Check else Icons.Filled.PlayArrow,
                                            null, tint = palette.accent, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Column(Modifier.weight(1f),
                                            horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(title, style = MaterialTheme.typography.bodyLarge,
                                                color = palette.onSky, maxLines = 1,
                                                textAlign = TextAlign.Center)
                                            Text(kind, style = MaterialTheme.typography.bodyMedium,
                                                color = palette.onSkyMuted,
                                                textAlign = TextAlign.Center)
                                        }
                                    }
                                }
                                if (deviceTones.isEmpty()) Text("لا نغمات جهاز متاحة.",
                                    color = palette.onSkyMuted)
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        if (recordingState.value) stopRecording()
                                        else startRecording()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primary.copy(alpha = 0.35f)
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(50.dp)
                                ) {
                                    Icon(
                                        if (recordingState.value) Icons.Filled.Stop
                                        else Icons.Filled.Mic, null,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (recordingState.value) "إيقاف التسجيل"
                                        else "سجّل صوتك")
                                }
                                Button(
                                    onClick = { pickAudio() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primary.copy(alpha = 0.35f)
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(50.dp)
                                ) {
                                    Icon(Icons.Filled.Audiotrack, null,
                                        modifier = Modifier.size(19.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("اختر مقطعًا")
                                }
                            }
                            if (a.customAudioUri.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Check, null, tint = palette.accent,
                                        modifier = Modifier.size(19.dp))
                                    Spacer(Modifier.width(7.dp))
                                    Text("الصوت الخاص جاهز",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = palette.onSky, modifier = Modifier.weight(1f))
                                    Button(
                                        onClick = {
                                            Effects.startMelody(ctx, Melody.CUSTOM, a.volume, 0,
                                                a.customAudioUri)
                                            Handler(Looper.getMainLooper())
                                                .postDelayed({ Effects.stopMelody() }, 4000)
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.primary
                                        ),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, null,
                                            modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("تجربة")
                                    }
                                }
                            }
                            SliderRow(palette, "مستوى الصوت", "${a.volume}٪",
                                a.volume, 10, 100, 5) { v -> a.volume = v; bump() }
                            SliderRow(palette, "تدرّج الصوت", "${a.rampSec} ثانية",
                                a.rampSec, 0, 120, 5) { v -> a.rampSec = v; bump() }
                            SwitchRow(palette, "قراءة صوتية", "ينطق اسم المنبه وعبارة تحفيزية",
                                a.tts) { v -> a.tts = v; bump() }
                        }
                    }

                    // ===== الاهتزاز والكشاف =====
                    item {
                        CollapsibleCard(palette, Icons.Filled.FlashOn, "الاهتزاز والكشاف", "اضغط أي نمط لتجربته") {
                            Text("نمط الاهتزاز", style = MaterialTheme.typography.titleMedium,
                                color = palette.onSky)
                            Spacer(Modifier.height(8.dp))
                            WrapChips(
                                palette,
                                VibratePattern.values().map { it.label },
                                selected = { a.vibrate == VibratePattern.values()[it] }
                            ) { i ->
                                a.vibrate = VibratePattern.values()[i]
                                Effects.previewVibrate(ctx, a.vibrate); bump()
                            }
                            Spacer(Modifier.height(12.dp))
                            Text("الكشاف أثناء الرنين",
                                style = MaterialTheme.typography.titleMedium, color = palette.onSky)
                            Spacer(Modifier.height(8.dp))
                            WrapChips(
                                palette,
                                TorchMode.values().map { it.label },
                                selected = { a.torch == TorchMode.values()[it] }
                            ) { i ->
                                a.torch = TorchMode.values()[i]
                                Effects.previewTorch(ctx, a.torch); bump()
                            }
                            SliderRow(palette, "تنبيه قبل المنبه (كشاف واهتزاز)",
                                if (a.preAlertMin == 0) "مطفأ" else "${a.preAlertMin} دقيقة",
                                a.preAlertMin, 0, 30) { v -> a.preAlertMin = v; bump() }
                            SliderRow(palette, "شروق تدريجي بإضاءة الشاشة",
                                if (a.sunriseMin == 0) "مطفأ" else "${a.sunriseMin} دقيقة",
                                a.sunriseMin, 0, 30) { v -> a.sunriseMin = v; bump() }
                        }
                    }

                    // ===== مهمة الإيقاف =====
                    item {
                        CollapsibleCard(palette, Icons.Filled.TrackChanges, "مهمة الإيقاف", "ما يسكت إلا بعد إنجازها") {
                            SwitchRow(palette, "عجلة الحظ", "مهمة عشوائية كل صباح",
                                a.wheel) { v -> a.wheel = v; bump() }
                            Spacer(Modifier.height(8.dp))
                            WrapChips(
                                palette,
                                TaskType.values().map { it.label },
                                selected = { a.task == TaskType.values()[it] }
                            ) { i -> a.task = TaskType.values()[i]; bump() }
                            Spacer(Modifier.height(12.dp))
                            when (a.task) {
                                TaskType.MATH -> {
                                    Text("مستوى المسائل",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.onSky)
                                    Spacer(Modifier.height(8.dp))
                                    WrapChips(
                                        palette,
                                        listOf("سهل", "متوسط", "صعب", "أسطوري"),
                                        selected = { a.taskLevel == it + 1 }
                                    ) { i -> a.taskLevel = i + 1; bump() }
                                    SliderRow(palette, "عدد المسائل", "${a.taskCount}",
                                        a.taskCount, 1, 10) { v -> a.taskCount = v; bump() }
                                }
                                TaskType.PHRASE -> {
                                    var phrase by remember(a.id) { mutableStateOf(a.phrase) }
                                    OutlinedTextField(
                                        value = phrase,
                                        onValueChange = { phrase = it; a.phrase = it },
                                        label = { Text("العبارة المطلوب كتابتها") },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = fieldColors(palette),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                TaskType.SHAKE -> SliderRow(
                                    palette, "عدد الهزات", "${a.shakeCount}",
                                    a.shakeCount, 3, 60
                                ) { v -> a.shakeCount = v; bump() }
                                TaskType.STEPS -> {
                                    SliderRow(palette, "عدد الخطوات", "${a.stepsGoal}",
                                        a.stepsGoal, 5, 100, 5) { v -> a.stepsGoal = v; bump() }
                                    Text("إن لم يدعم الجهاز حساس الخطوات يُعدّ الهز بديلًا.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.onSkyMuted)
                                    Spacer(Modifier.height(10.dp))
                                    PrimaryBtn(palette, "طلب إذن النشاط البدني") {
                                        requestActivityPermission()
                                    }
                                }
                                TaskType.QR -> {
                                    Text(
                                        if (a.qrCode.isEmpty())
                                            "امسح رمزًا في المطبخ أو الحمام مرة للتسجيل."
                                        else "الرمز مسجل، امسح نفسه عند الرنين.",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = palette.onSky
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    PrimaryBtn(palette, "مسح رمز للتسجيل",
                                        Icons.Filled.PhotoCamera) { launchRegisterScan() }
                                    if (a.qrCode.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        Button(
                                            onClick = { a.qrCode = ""; bump() },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = palette.primary.copy(alpha = 0.35f)
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth().height(48.dp)
                                        ) {
                                            Icon(Icons.Filled.Delete, null,
                                                modifier = Modifier.size(19.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("حذف الرمز المسجل")
                                        }
                                    }
                                }
                                TaskType.MEMORY -> {
                                    Text("طول تسلسل الألوان",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.onSky)
                                    Spacer(Modifier.height(8.dp))
                                    WrapChips(
                                        palette,
                                        listOf("قصير", "متوسط", "طويل", "أسطوري"),
                                        selected = { a.taskLevel == it + 1 }
                                    ) { i -> a.taskLevel = i + 1; bump() }
                                }
                                TaskType.NONE -> Text("يُطفأ بزر الإيقاف مباشرة.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.onSkyMuted)
                            }
                        }
                    }

                    // ===== مهام بعد ما تصحى: خاصة بهذا المنبه =====
                    item {
                        CollapsibleCard(palette, Icons.Filled.Checklist, "مهام بعد ما تصحى",
                            "خاصة بهذا المنبه، غير مهمة الإيقاف") {
                            Text("تظهر قائمة تحقق بعد إيقاف هذا المنبه وحتى بعد غفوته، حتى ما تنسى أشياءك.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSkyMuted, textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(10.dp))
                            val modeOptions = listOf(
                                "default" to "الافتراضية العامة",
                                "own" to "خاصة بهذا المنبه",
                                "off" to "بدون مهام")
                            WrapChips(palette, modeOptions.map { it.second },
                                selected = { modeOptions[it].first == a.wakeTasksMode }) { i ->
                                a.wakeTasksMode = modeOptions[i].first; bump()
                            }
                            Spacer(Modifier.height(10.dp))
                            when (a.wakeTasksMode) {
                                "own" -> WakeTasksListEditor(palette, a.wakeTasks) { list ->
                                    a.wakeTasks = list
                                }
                                "off" -> Text("ما تظهر أي مهام بعد هذا المنبه.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onSkyMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth())
                                else -> Text("تظهر القائمة الافتراضية من الإعدادات. اختر «خاصة بهذا المنبه» لمهام مختلفة له وحده.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onSkyMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }

                    item {
                        CollapsibleCard(palette, Icons.Filled.CalendarMonth, "الصلاة والأذكار",
                            "ربط يومي وذكر بعد الإيقاف") {
                            Text("منبه مربوط بصلاة", style = MaterialTheme.typography.titleMedium,
                                color = palette.onSky)
                            Spacer(Modifier.height(8.dp))
                            val prayerOptions = listOf("" to "بدون") + PrayerTimes.names
                            WrapChips(palette, prayerOptions.map { it.second },
                                selected = { prayerOptions[it].first == a.prayerName }) { i ->
                                a.prayerName = prayerOptions[i].first
                                if (a.prayerName.isNotEmpty()) PrayerTimes.refresh(ctx) { bump() }
                                bump()
                            }
                            if (a.prayerName.isNotEmpty()) {
                                SliderRow(palette, "قبل/بعد الصلاة",
                                    when {
                                        a.prayerOffsetMin < 0 -> "قبل ${-a.prayerOffsetMin} دقيقة"
                                        a.prayerOffsetMin > 0 -> "بعد ${a.prayerOffsetMin} دقيقة"
                                        else -> "عند الأذان"
                                    }, a.prayerOffsetMin, -60, 60, 5) { v ->
                                    a.prayerOffsetMin = v; bump()
                                }
                                val trig = a.nextTrigger()
                                Text(if (trig > 0) "الوقت المحسوب: " +
                                    fmtTime(Calendar.getInstance().apply { timeInMillis = trig }
                                        .get(Calendar.HOUR_OF_DAY),
                                        Calendar.getInstance().apply { timeInMillis = trig }
                                            .get(Calendar.MINUTE)) +
                                    " • يتحدث يوميًا"
                                    else "جارٍ جلب المواقيت…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onSkyMuted)
                            }
                            Spacer(Modifier.height(12.dp))
                            Text("أذكار بعد الإيقاف", style = MaterialTheme.typography.titleMedium,
                                color = palette.onSky)
                            Spacer(Modifier.height(8.dp))
                            val adhkarOptions = listOf("" to "بدون", "morning" to "أذكار الصباح",
                                "evening" to "أذكار المساء")
                            WrapChips(palette, adhkarOptions.map { it.second },
                                selected = { adhkarOptions[it].first == a.adhkarMode }) { i ->
                                a.adhkarMode = adhkarOptions[i].first; bump()
                            }
                            Text(AdhkarStore.SOURCE,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSkyMuted)
                        }
                    }

                    // ===== الغفوة والصحوة ومظهر الرنين =====
                    item {
                        CollapsibleCard(palette, Icons.Filled.Snooze, "الغفوة والصحوة", "ومظهر الرنين") {
                            SliderRow(palette, "مدة الغفوة", "${a.snoozeMin} دقيقة",
                                a.snoozeMin, 1, 30) { v -> a.snoozeMin = v; bump() }
                            SliderRow(palette, "أقصى عدد غفوات", "${a.snoozeMax}",
                                a.snoozeMax, 0, 10) { v -> a.snoozeMax = v; bump() }
                            SliderRow(palette, "تأكيد الصحوة بعد الإيقاف",
                                if (a.wakeCheckMin == 0) "مطفأ" else "${a.wakeCheckMin} دقيقة",
                                a.wakeCheckMin, 0, 30) { v -> a.wakeCheckMin = v; bump() }
                            Text("يسألك «صاحي؟» وإن لم ترد يرجع يرن.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSkyMuted)
                            SliderRow(palette, "إيقاف تلقائي بعد", "${a.autoStopMin} دقيقة",
                                a.autoStopMin, 1, 30) { v -> a.autoStopMin = v; bump() }
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Palette, null, tint = palette.accent,
                                    modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("مظهر شاشة الرنين",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.onSky, textAlign = TextAlign.Center)
                            }
                            Spacer(Modifier.height(10.dp))
                            RingingThemeRow(palette, a.themeId) { id ->
                                a.themeId = id; bump()
                            }
                            Spacer(Modifier.height(14.dp))
                            Text("خلفية شاشة الرنين",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.onSky)
                            Spacer(Modifier.height(8.dp))
                            val bgOptions = listOf(
                                "app" to "مثل التطبيق", "weather" to "حسب الطقس",
                                "theme" to "حسب الثيم", "custom" to "صورة من جوالي")
                            WrapChips(palette, bgOptions.map { it.second },
                                selected = { bgOptions[it].first == a.bgChoice }) { i ->
                                val choice = bgOptions[i].first
                                if (choice == "custom") {
                                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                        type = "image/*"
                                        addCategory(Intent.CATEGORY_OPENABLE)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                                    }
                                    pickBgLauncher.launch(intent)
                                } else { a.bgChoice = choice; bump() }
                            }
                            Text("حسب الطقس: مطر وغيوم وسماء وقت الرنين. صورة من جوالك تظهر خلف المهمة.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSkyMuted)
                        }
                    }

                    if (!isNew) item {
                        Button(
                            onClick = {
                                Scheduler.cancel(ctx, a); Store.delete(ctx, a.id)
                                Toast.makeText(ctx, "حُذف المنبه", Toast.LENGTH_SHORT).show(); finish()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF6B6B).copy(alpha = 0.85f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(54.dp)
                        ) {
                            Icon(Icons.Filled.Delete, null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("حذف المنبه", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                }
                Row(
                    Modifier.fillMaxWidth().background(palette.top.copy(alpha = 0.92f))
                        .navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            if (a.label.isBlank()) a.label = "منبه"
                            Store.upsert(ctx, a); Scheduler.schedule(ctx, a)
                            val next = a.nextTrigger()
                            Toast.makeText(ctx,
                                if (next > 0) "تم الحفظ، يرن ${fmtRemaining(next - System.currentTimeMillis())}"
                                else "تم الحفظ", Toast.LENGTH_LONG).show()
                            finish()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(56.dp)
                    ) {
                        Icon(Icons.Filled.Save, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp)); Text("حفظ")
                    }
                    Button(
                        onClick = {
                            val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, 1) }
                            val test = a.copy(id = System.currentTimeMillis() + 999,
                                label = a.label.ifBlank { "منبه تجريبي" },
                                hour = cal.get(Calendar.HOUR_OF_DAY),
                                minute = cal.get(Calendar.MINUTE),
                                daysMask = 0, oneShotDay = 0, enabled = true, snoozeUsed = 0,
                                prayerName = "")
                            Store.upsert(ctx, test); Scheduler.schedule(ctx, test)
                            Toast.makeText(ctx, "بيرن بعد دقيقة، اقفل الشاشة وجرّب",
                                Toast.LENGTH_LONG).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(56.dp)
                    ) {
                        Icon(Icons.Filled.Timer, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp)); Text("تجربة")
                    }
                }
                }
            }
        }
    }

    @androidx.compose.foundation.layout.ExperimentalLayoutApi
    @Composable
    private fun RingingThemeRow(palette: Palette, selectedId: String, onPick: (String) -> Unit) {
        androidx.compose.foundation.layout.FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ثيم التطبيق
            Column(
                Modifier.width(76.dp).clip(RoundedCornerShape(16.dp))
                    .border(
                        if (selectedId.isEmpty()) 2.5.dp else 1.dp,
                        if (selectedId.isEmpty()) palette.accent else palette.cardBorder,
                        RoundedCornerShape(16.dp)
                    )
                    .bounceClick { onPick("") }
                    .padding(5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(11.dp))
                        .background(palette.card),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Check, null, tint = palette.accent,
                        modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.height(5.dp))
                Text("ثيم التطبيق", style = MaterialTheme.typography.labelMedium,
                    color = palette.onSky, textAlign = TextAlign.Center, maxLines = 1)
            }
            val ctx = LocalContext.current
            Themes.all.forEach { t ->
                val sel = selectedId == t.id
                val locked = !Unlocks.themeUnlocked(ctx, t.id)
                Column(
                    Modifier.width(76.dp).clip(RoundedCornerShape(16.dp))
                        .border(
                            if (sel) 2.5.dp else 1.dp,
                            if (sel) palette.accent else palette.cardBorder,
                            RoundedCornerShape(16.dp)
                        )
                        .bounceClick {
                            if (locked) Toast.makeText(ctx,
                                "يفتح عند: ${Unlocks.themeReq[t.id]?.label}",
                                Toast.LENGTH_LONG).show()
                            else onPick(t.id)
                        }
                        .padding(5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(11.dp))
                            .background(Brush.verticalGradient(listOf(Color(t.bg1), Color(t.bg2)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier.size(26.dp).clip(CircleShape)
                                .border(3.dp, Color(t.accent), CircleShape)
                        )
                        if (locked) {
                            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Lock, "مقفل", tint = Color.White,
                                    modifier = Modifier.size(19.dp))
                            }
                        }
                        if (sel) {
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(3.dp)
                                    .size(18.dp).clip(CircleShape).background(palette.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Check, null, tint = Color.White,
                                    modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(cleanName(t.name), style = MaterialTheme.typography.labelMedium,
                        color = palette.onSky, textAlign = TextAlign.Center, maxLines = 1)
                    if (locked) Text(Unlocks.themeReq[t.id]?.label ?: "",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onSkyMuted, textAlign = TextAlign.Center, maxLines = 2)
                }
            }
        }
    }

    private fun requestActivityPermission() {
        if (Build.VERSION.SDK_INT >= 29 &&
            checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) !=
            PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACTIVITY_RECOGNITION), 7002)
        } else Toast.makeText(this, "الإذن ممنوح", Toast.LENGTH_SHORT).show()
    }

    private fun launchRegisterScan() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), 7001)
            Toast.makeText(this, "نحتاج إذن الكاميرا لمسح الرمز", Toast.LENGTH_LONG).show()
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
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 7003)
            Toast.makeText(this, "نحتاج إذن الميكروفون لتسجيل صوتك", Toast.LENGTH_LONG).show()
            return
        }
        try {
            val file = File(filesDir, "voice_${alarm.id}.m4a")
            recorder = (if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this)
            else @Suppress("DEPRECATION") MediaRecorder()).apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(file.absolutePath)
                prepare(); start()
            }
            recordingState.value = true
            Toast.makeText(this, "يسجل… اضغط إيقاف التسجيل عند الانتهاء",
                Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Stability.record(this, "تسجيل الصوت", e)
            Toast.makeText(this, "تعذّر التسجيل", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopRecording() {
        try { recorder?.stop(); recorder?.release() } catch (_: Exception) {}
        recorder = null; recordingState.value = false
        val file = File(filesDir, "voice_${alarm.id}.m4a")
        if (file.exists() && file.length() > 0) {
            alarm.customAudioUri = Uri.fromFile(file).toString()
            alarm.melody = Melody.CUSTOM
            Toast.makeText(this, "تم تسجيل صوتك", Toast.LENGTH_LONG).show()
        }
        bump()
    }

    private fun pickAudio() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "audio/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        pickAudioLauncher.launch(intent)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val result: IntentResult? =
            IntentIntegrator.parseActivityResult(requestCode, resultCode, data)
        if (result != null) {
            val contents = result.contents
            if (contents != null) {
                alarm.qrCode = contents
                alarm.task = TaskType.QR
                Toast.makeText(this, "تم تسجيل الرمز", Toast.LENGTH_LONG).show()
            } else Toast.makeText(this, "أُلغي المسح", Toast.LENGTH_SHORT).show()
            bump()
        } else super.onActivityResult(requestCode, resultCode, data)
    }

    override fun onDestroy() {
        try { recorder?.release() } catch (_: Exception) {}
        Effects.stopMelody(); Effects.stopTorch(this); Effects.stopVibrate(this)
        super.onDestroy()
    }
}
