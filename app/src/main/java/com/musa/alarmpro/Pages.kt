package com.musa.alarmpro

import android.Manifest
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ===== مكوّنات مشتركة بنفس الهوية: شرح عنوان + سطر واحد، شرائح تلتف، أزرار ترتد =====

@Composable
fun PageTitle(palette: Palette, icon: ImageVector, title: String, sub: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(palette.primary.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = palette.accent, modifier = Modifier.size(24.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = palette.onSky,
                textAlign = TextAlign.Center)
            Text(sub, style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted,
                textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun SoftCard(palette: Palette, content: @Composable () -> Unit) {
    // Box بخلفية مشكّلة بدل Card: بلا طبقة قصّ إضافية لكل بطاقة أثناء التمرير
    Box(Modifier.fillMaxWidth().background(palette.card, RoundedCornerShape(24.dp))) {
        // المحتوى في النص افتراضيًا (طلب موسى)؛ الصفوف كاملة العرض تبقى كما هي
        Column(Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally) { content() }
    }
}

@Composable
fun CardHead(palette: Palette, icon: ImageVector, title: String, sub: String = "") {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = palette.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(9.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = palette.onSky,
                textAlign = TextAlign.Center)
            if (sub.isNotEmpty())
                Text(sub, style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted,
                    textAlign = TextAlign.Center)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WrapChips(
    palette: Palette,
    options: List<String>,
    selected: (Int) -> Boolean,
    onPick: (Int) -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEachIndexed { i, label ->
            val sel = selected(i)
            Box(
                Modifier.clip(RoundedCornerShape(50))
                    .background(if (sel) palette.primary else palette.card)
                    .border(1.dp, palette.cardBorder, RoundedCornerShape(50))
                    .bounceClick { onPick(i) }
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Text(
                    label, style = MaterialTheme.typography.labelLarge,
                    color = if (sel) Color.White else palette.onSky
                )
            }
        }
    }
}

@Composable
fun SwitchRow(
    palette: Palette, title: String, sub: String, checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.onSky,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            if (sub.isNotEmpty())
                Text(sub, style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.primary,
                uncheckedThumbColor = palette.onSky.copy(alpha = 0.8f),
                uncheckedTrackColor = palette.onSky.copy(alpha = 0.18f),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
fun SliderRow(
    palette: Palette, title: String, valueText: String,
    value: Int, min: Int, max: Int, step: Int = 1,
    onChange: (Int) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title, style = MaterialTheme.typography.titleMedium, color = palette.onSky,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
            )
            Text(valueText, style = MaterialTheme.typography.titleMedium, color = palette.accent)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt().coerceIn(min, max)) },
            valueRange = min.toFloat()..max.toFloat(),
            steps = if (step > 1) ((max - min) / step - 1).coerceAtLeast(0) else 0,
            colors = SliderDefaults.colors(
                thumbColor = palette.accent,
                activeTrackColor = palette.primary,
                inactiveTrackColor = palette.onSky.copy(alpha = 0.18f)
            )
        )
    }
}

@Composable
fun PrimaryBtn(palette: Palette, text: String, icon: ImageVector? = null, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)
    ) {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center, softWrap = true, maxLines = 2)
    }
}

@Composable
fun fieldColors(palette: Palette) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = palette.onSky, unfocusedTextColor = palette.onSky,
    focusedBorderColor = palette.accent, unfocusedBorderColor = palette.cardBorder,
    focusedContainerColor = palette.card, unfocusedContainerColor = palette.card,
    focusedLabelColor = palette.accent, unfocusedLabelColor = palette.onSkyMuted,
    cursorColor = palette.accent
)

/** اسم نظيف بلا إيموجي للعرض في المعاينات. */
fun cleanName(s: String): String =
    s.replace(Regex("[^\\p{L}\\p{N} ]"), "").replace(Regex(" +"), " ").trim()

// ===== صفحة النوم =====

private fun cycleLabel(c: Int): String = when (c) {
    1 -> "دورة واحدة"
    2 -> "دورتان"
    else -> "$c دورات"
}

private fun hoursLabel(c: Int): String {
    val whole = c * 3 / 2
    val half = c % 2 == 1
    return when {
        whole == 0 -> "نصف ساعة"
        whole == 1 && half -> "ساعة ونصف"
        whole == 1 -> "ساعة"
        whole == 2 && !half -> "ساعتان"
        half -> "$whole ساعات ونصف"
        else -> "$whole ساعات"
    }
}

@Composable
fun SleepPage(palette: Palette) {
    // وقت الحاسبة يتحدث كل دقيقة داخل الصفحة فقط، لا نبضة في الجذر
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) { kotlinx.coroutines.delay(60000); nowMs = System.currentTimeMillis() }
    }
    val ctx = LocalContext.current
    var sleepKind by remember { mutableStateOf(if (Effects.sleepPlayingNow()) "on" else "") }
    var sleepMin by remember { mutableIntStateOf(Store.int(ctx, "sleep_minutes", 30)) }
    var bedtimeOn by remember { mutableStateOf(Store.bool(ctx, "bedtime_on", false)) }
    var bedHour by remember { mutableIntStateOf(Store.int(ctx, "bedtime_hour", 23)) }
    var bedMin by remember { mutableIntStateOf(Store.int(ctx, "bedtime_min", 0)) }
    var nightMsg by remember { mutableStateOf(Store.str(ctx, "night_message")) }
    var azkarOn by remember { mutableStateOf(Store.bool(ctx, "azkar_on", true)) }
    var dndOn by remember { mutableStateOf(Store.bool(ctx, "dnd_alarm", false)) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { PageTitle(palette, Icons.Filled.Bedtime, "النوم", "نم زين واصحَ أسطورة") }
        item { SleepAssistantCard(palette) }

        item {
            SoftCard(palette) {
                CardHead(palette, Icons.Filled.DarkMode, "حاسبة دورات النوم", "تشمل 14 دقيقة حتى تغفى، ثم دورات 90 دقيقة")
                Spacer(Modifier.height(14.dp))
                val base = Calendar.getInstance().apply { timeInMillis = nowMs }
                (1..6).forEach { c ->
                    val t = (base.clone() as Calendar).apply { add(Calendar.MINUTE, 14 + c * 90) }
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            fmtTime(t.get(Calendar.HOUR_OF_DAY), t.get(Calendar.MINUTE)),
                            style = MaterialTheme.typography.titleLarge, color = palette.onSky,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${cycleLabel(c)} • ${hoursLabel(c)}",
                            style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted
                        )
                    }
                }
            }
        }

        item {
            SoftCard(palette) {
                CardHead(palette, Icons.Filled.Waves, "أصوات النوم", "مطر أو بحر يطفي نفسه")
                Spacer(Modifier.height(14.dp))
                WrapChips(
                    palette,
                    listOf("مطر", "بحر", "إيقاف"),
                    selected = { i ->
                        (i == 0 && sleepKind == "rain") || (i == 1 && sleepKind == "sea")
                    }
                ) { i ->
                    when (i) {
                        0 -> {
                            Effects.startSleepSound(ctx, "rain", sleepMin); sleepKind = "rain"
                            Toast.makeText(ctx, "مطر لمدة $sleepMin دقيقة", Toast.LENGTH_SHORT).show()
                        }
                        1 -> {
                            Effects.startSleepSound(ctx, "sea", sleepMin); sleepKind = "sea"
                            Toast.makeText(ctx, "بحر لمدة $sleepMin دقيقة", Toast.LENGTH_SHORT).show()
                        }
                        else -> { Effects.stopSleepSound(); sleepKind = "" }
                    }
                }
                SliderRow(palette, "إطفاء الصوت بعد", "$sleepMin دقيقة", sleepMin, 5, 120, 5) { v ->
                    sleepMin = v; Store.setInt(ctx, "sleep_minutes", v)
                }
            }
        }

        item {
            SoftCard(palette) {
                CardHead(palette, Icons.Filled.Hotel, "موعد النوم", "تذكير لطيف قبل نومك")
                Spacer(Modifier.height(6.dp))
                SwitchRow(palette, "تذكير بموعد النوم", "", bedtimeOn) { v ->
                    bedtimeOn = v; Store.setBool(ctx, "bedtime_on", v)
                    Scheduler.scheduleBedtime(ctx)
                }
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(palette.primary.copy(alpha = 0.20f))
                        .bounceClick {
                            TimePickerDialog(ctx, { _, h, m ->
                                bedHour = h; bedMin = m
                                Store.setInt(ctx, "bedtime_hour", h)
                                Store.setInt(ctx, "bedtime_min", m)
                                Scheduler.scheduleBedtime(ctx)
                            }, bedHour, bedMin, false).show()
                        }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "موعد النوم: ${fmtTime(bedHour, bedMin)}",
                        style = MaterialTheme.typography.titleLarge, color = palette.onSky
                    )
                }
            }
        }

        item {
            SoftCard(palette) {
                CardHead(palette, Icons.Filled.Favorite, "رسالة الليل", "تطلع لك بعد إيقاف المنبه")
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = nightMsg, onValueChange = { nightMsg = it },
                    placeholder = { Text("اكتب لنفسك كلمة تشجعك الصباح…") },
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors(palette),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                PrimaryBtn(palette, "حفظ الرسالة", Icons.Filled.Save) {
                    Store.setStr(ctx, "night_message", nightMsg)
                    Toast.makeText(ctx, "محفوظة، بتشوفها الصباح", Toast.LENGTH_SHORT).show()
                }
            }
        }

        item {
            SoftCard(palette) {
                CardHead(palette, Icons.Filled.Spa, "بعد الاستيقاظ", "هدوء وأذكار")
                Spacer(Modifier.height(6.dp))
                SwitchRow(palette, "أذكار الصباح بعد الإيقاف", "قائمة قصيرة بعدّاد", azkarOn) { v ->
                    azkarOn = v; Store.setBool(ctx, "azkar_on", v)
                }
                SwitchRow(palette, "لا إزعاج إلا المنبه", "أثناء الرنين تُكتم بقية الإشعارات", dndOn) { v ->
                    dndOn = v; Store.setBool(ctx, "dnd_alarm", v)
                    val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    if (v && !nm.isNotificationPolicyAccessGranted) {
                        runCatching {
                            ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                        }
                    }
                }
            }
        }
        item { AdhkarManagerCard(palette) }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

// ===== صفحة رفيقي =====

@Composable
fun CompanionPage(palette: Palette, animationsOn: Boolean) {
    val ctx = LocalContext.current
    val pts = Store.int(ctx, "companion_points", 0)
    val (_, stage) = Unlocks.companionStage(ctx)
    val streak = Store.int(ctx, "wake_streak", 0)
    val total = Store.int(ctx, "wake_total", 0)
    val clean = Store.int(ctx, "no_snooze_wakes", 0)
    val snoozes = Store.int(ctx, "snooze_total", 0)
    val nextAt = listOf(3, 10, 20, 35, 60).firstOrNull { pts < it } ?: 60

    data class Ach(val title: String, val reward: String, val cur: Int, val target: Int)
    val achievements = listOf(
        Ach("سلسلة صحوة يومين", "بذرة تستيقظ ووسام البداية", streak, 2),
        Ach("سلسلة صحوة 3 أيام", "ثيم ذهبي ملكي", streak, 3),
        Ach("5 صحوات بدون غفوة", "برعم ينمو ووسام النشاط", clean, 5),
        Ach("سلسلة صحوة 7 أيام", "ثيم جليد قطبي", streak, 7),
        Ach("10 صحوات بدون غفوة", "ثيم بركان", clean, 10),
        Ach("20 صحوة إجمالًا", "ثيم حلوى", total, 20)
    )

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { PageTitle(palette, Icons.Filled.Spa, "رفيقي", "ينمو مع صحواتك بدون غفوة") }

        item {
            SoftCard(palette) {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CompanionAvatar(palette, pts, animationsOn, Modifier.size(190.dp))
                    Text("«${companionSpeech(ctx)}»",
                        style = MaterialTheme.typography.titleMedium, color = palette.accent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp))
                    Spacer(Modifier.height(6.dp))
                    CompanionPlant(palette, pts, animationsOn, Modifier.size(170.dp))
                    Text(stage, style = MaterialTheme.typography.headlineMedium, color = palette.onSky)
                    Text(
                        "مستوى ${Unlocks.level(ctx)} • نقاط النمو $pts",
                        style = MaterialTheme.typography.bodyLarge, color = palette.onSkyMuted
                    )
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { (pts.toFloat() / nextAt).coerceIn(0f, 1f) },
                        color = palette.accent, trackColor = palette.onSky.copy(alpha = 0.15f),
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (pts >= 60) "وصلت لأعلى مرحلة، شجرة أسطورية"
                        else "باقي ${nextAt - pts} نقطة للمرحلة الجاية",
                        style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted
                    )
                }
            }
        }

        item {
            SoftCard(palette) {
                CardHead(palette, Icons.Filled.Spa, "مراحل نمو رفيقك",
                    "كل صحوة بدون غفوة +3 نقاط، وكل غفوة تنقص نقطة")
                Spacer(Modifier.height(12.dp))
                val stages = listOf(
                    0 to "بذرة نائمة", 3 to "بذرة استيقظت", 10 to "برعم ينمو",
                    20 to "نبتة قوية", 35 to "نخلة شامخة", 60 to "شجرة أسطورية"
                )
                stages.forEachIndexed { i, (need, name) ->
                    val reached = pts >= need
                    val isCurrent = reached && (i == stages.lastIndex || pts < stages[i + 1].first)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 5.dp)
                            .alpha(if (reached) 1f else 0.65f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(34.dp).clip(CircleShape)
                                .background(if (isCurrent) palette.primary
                                    else if (reached) palette.accent.copy(alpha = 0.25f)
                                    else palette.onSky.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (reached) Icons.Filled.Check else Icons.Filled.Lock, null,
                                tint = if (isCurrent) Color.White
                                    else if (reached) palette.accent else palette.onSkyMuted,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name + if (isCurrent) " — أنت هنا" else "",
                                style = MaterialTheme.typography.titleMedium, color = palette.onSky)
                            Text(
                                when {
                                    isCurrent && i < stages.lastIndex ->
                                        "القادم: ${stages[i + 1].second} عند ${stages[i + 1].first} نقطة"
                                    reached -> "انفتحت"
                                    else -> "تنفتح عند $need نقطة نمو"
                                },
                                style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted
                            )
                        }
                        Text("$need", style = MaterialTheme.typography.labelLarge,
                            color = palette.accent)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("النغمات كلها مفتوحة دائمًا — الإنجازات تفتح ثيمات وأوسمة ومراحل رفيقك فقط",
                    style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatBox(palette, Icons.Filled.Whatshot, "$streak", "يوم سلسلة", Modifier.weight(1f))
                StatBox(palette, Icons.Filled.CheckCircle, "$clean", "بدون غفوة", Modifier.weight(1f))
                StatBox(palette, Icons.Filled.Bedtime, "$snoozes", "غفوة", Modifier.weight(1f))
            }
        }

        item {
            SoftCard(palette) {
                CardHead(palette, Icons.Filled.EmojiEvents, "الإنجازات", "تفتح ثيمات — وكل النغمات مفتوحة")
                Spacer(Modifier.height(10.dp))
                achievements.forEach { a ->
                    val done = a.cur >= a.target
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 7.dp)
                            .alpha(if (done) 1f else 0.75f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(38.dp).clip(CircleShape)
                                .background(if (done) palette.accent.copy(alpha = 0.25f)
                                    else palette.onSky.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (done) Icons.Filled.Check else Icons.Filled.Lock, null,
                                tint = if (done) palette.accent else palette.onSkyMuted,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.title, style = MaterialTheme.typography.titleMedium,
                                color = palette.onSky)
                            Text("يفتح: ${a.reward}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSkyMuted)
                            Spacer(Modifier.height(5.dp))
                            LinearProgressIndicator(
                                progress = { (a.cur.toFloat() / a.target).coerceIn(0f, 1f) },
                                color = palette.primary,
                                trackColor = palette.onSky.copy(alpha = 0.15f),
                                modifier = Modifier.fillMaxWidth().height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text("${minOf(a.cur, a.target)}/${a.target}",
                            style = MaterialTheme.typography.labelLarge, color = palette.accent)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun StatBox(
    palette: Palette, icon: ImageVector, value: String, label: String, modifier: Modifier
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        modifier = modifier
    ) {
        Column(
            Modifier.padding(vertical = 16.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, null, tint = palette.accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, color = palette.onSky)
            Text(label, style = MaterialTheme.typography.labelMedium, color = palette.onSkyMuted)
        }
    }
}

/** رفيق مرسوم: بذرة تنمو نبتة ثم شجرة، يتمايل بهدوء. */
@Composable
fun CompanionPlant(palette: Palette, points: Int, animationsOn: Boolean, modifier: Modifier) {
    var sway by remember { mutableFloatStateOf(0f) }
    if (animationsOn) androidx.compose.runtime.LaunchedEffect(Unit) {
        var t = 0f
        while (true) { kotlinx.coroutines.delay(120); t += 0.12f; sway = sin(t * 2.4f).toFloat() }
    }
    // تُقرأ القيمة داخل الرسم فقط حتى لا يعيد التمايل تركيب الصفحة كل إطار
    val stageIdx = when {
        points >= 60 -> 5; points >= 35 -> 4; points >= 20 -> 3
        points >= 10 -> 2; points >= 3 -> 1; else -> 0
    }
    Canvas(modifier) {
        val s = if (animationsOn) sway else 0f
        val w = size.width; val h = size.height
        val cx = w / 2
        val groundY = h * 0.88f
        val green = Color(0xFF2ECC71)
        val darkGreen = Color(0xFF1E9E57)
        val trunk = Color(0xFF8D5A2B)
        // تربة
        drawOval(
            color = trunk.copy(alpha = 0.55f),
            topLeft = Offset(cx - w * 0.30f, groundY - h * 0.035f),
            size = Size(w * 0.60f, h * 0.07f)
        )
        val lean = s * w * 0.012f * (stageIdx + 1)
        if (stageIdx == 0) {
            // بذرة نائمة بعيون مغمضة
            drawOval(
                color = Color(0xFFB07B45),
                topLeft = Offset(cx - w * 0.11f, groundY - h * 0.16f),
                size = Size(w * 0.22f, h * 0.17f)
            )
            drawArc(
                color = Color(0xFF5C3A17), startAngle = 15f, sweepAngle = 150f, useCenter = false,
                topLeft = Offset(cx - w * 0.075f, groundY - h * 0.115f),
                size = Size(w * 0.055f, h * 0.04f), style = Stroke(3.5f, cap = StrokeCap.Round)
            )
            drawArc(
                color = Color(0xFF5C3A17), startAngle = 15f, sweepAngle = 150f, useCenter = false,
                topLeft = Offset(cx + w * 0.02f, groundY - h * 0.115f),
                size = Size(w * 0.055f, h * 0.04f), style = Stroke(3.5f, cap = StrokeCap.Round)
            )
            return@Canvas
        }
        val stemH = h * (0.16f + stageIdx * 0.085f)
        val topX = cx + lean
        val topY = groundY - stemH
        // جذع/ساق منحنية
        val stem = Path().apply {
            moveTo(cx, groundY)
            quadraticBezierTo(cx + lean * 0.3f, groundY - stemH * 0.55f, topX, topY)
        }
        drawPath(
            stem, if (stageIdx >= 4) trunk else darkGreen,
            style = Stroke(w * (0.018f + stageIdx * 0.008f), cap = StrokeCap.Round)
        )
        // أوراق جانبية بعدد يزيد مع المرحلة
        val leaves = 1 + stageIdx
        for (i in 0 until leaves) {
            val f = 0.35f + 0.55f * i / maxOf(1, leaves - 1).toFloat()
            val lx = cx + lean * f
            val ly = groundY - stemH * f
            val side = if (i % 2 == 0) -1f else 1f
            val leafLen = w * (0.10f + stageIdx * 0.012f)
            val leaf = Path().apply {
                moveTo(lx, ly)
                quadraticBezierTo(
                    lx + side * leafLen * 0.7f, ly - leafLen * 0.55f,
                    lx + side * leafLen, ly - leafLen * 0.15f
                )
                quadraticBezierTo(
                    lx + side * leafLen * 0.45f, ly + leafLen * 0.10f, lx, ly
                )
                close()
            }
            drawPath(leaf, if (i % 2 == 0) green else darkGreen)
        }
        if (stageIdx >= 4) {
            // تاج شجرة: دوائر خضراء متداخلة
            val r = w * (0.16f + (stageIdx - 4) * 0.05f)
            drawCircle(darkGreen, r, Offset(topX - r * 0.65f, topY + r * 0.25f))
            drawCircle(darkGreen, r, Offset(topX + r * 0.65f, topY + r * 0.25f))
            drawCircle(green, r * 1.08f, Offset(topX, topY - r * 0.35f))
            drawCircle(green.copy(alpha = 0.75f), r * 0.62f,
                Offset(topX - r * 0.35f, topY - r * 0.62f))
            if (stageIdx >= 5) {
                // ثمار ذهبية للشجرة الأسطورية
                val fruit = Color(0xFFFFC400)
                listOf(-0.7f to 0.1f, 0.55f to -0.25f, -0.15f to -0.75f, 0.8f to 0.35f)
                    .forEach { (dx, dy) ->
                        drawCircle(fruit, w * 0.022f, Offset(topX + dx * r, topY + dy * r))
                    }
            }
        } else {
            // برعم/زهرة في القمة
            val r = w * (0.045f + stageIdx * 0.014f)
            if (stageIdx >= 3) {
                for (k in 0 until 6) {
                    val ang = k * PI / 3 + s * 0.05
                    drawCircle(
                        palette.accent, r * 0.72f,
                        Offset(topX + cos(ang).toFloat() * r, topY + sin(ang).toFloat() * r)
                    )
                }
                drawCircle(Color(0xFFFFD54F), r * 0.62f, Offset(topX, topY))
            } else {
                drawCircle(green, r, Offset(topX, topY))
                drawCircle(green.copy(alpha = 0.7f), r * 0.7f,
                    Offset(topX - r * 0.8f, topY + r * 0.4f))
            }
        }
        // وجه لطيف على الساق/التاج
        val faceY = if (stageIdx >= 4) topY - h * 0.02f else groundY - stemH * 0.45f
        val faceX = cx + lean * 0.8f
        val eye = Color(0xFF14213D)
        drawCircle(eye, w * 0.013f, Offset(faceX - w * 0.035f, faceY))
        drawCircle(eye, w * 0.013f, Offset(faceX + w * 0.035f, faceY))
        drawArc(
            color = eye, startAngle = 20f, sweepAngle = 140f, useCenter = false,
            topLeft = Offset(faceX - w * 0.032f, faceY + h * 0.008f),
            size = Size(w * 0.064f, h * 0.045f), style = Stroke(3.5f, cap = StrokeCap.Round)
        )
    }
}


/**
 * كلام الرفيق والمساعد: عبارة صباحية قوية تُختار أول فتح في الصباح وتبقى
 * ثابتة بقية الصباح، وتتغير كل يوم دون تكرار قريب. المجموعة تتأثر بالوقت
 * والسلسلة والصحوات وقرب مرحلة الرفيق التالية.
 */
fun companionSpeech(ctx: Context): String {
    val pts = Store.int(ctx, "companion_points", 0)
    val streak = Store.int(ctx, "wake_streak", 0)
    val total = Store.int(ctx, "wake_total", 0)
    val clean = Store.int(ctx, "no_snooze_wakes", 0)
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val nextAt = listOf(3, 10, 20, 35, 60).firstOrNull { pts < it }
    val left = if (nextAt == null) 0 else nextAt - pts
    val leftText = when (left) { 1 -> "نقطة واحدة"; 2 -> "نقطتان"; else -> "$left نقاط" }

    val dawn = listOf(
        "قبل أن تستيقظ المدينة، أنت أخذت أول خطوة منها. لا تترك هذا السبق يبرد.",
        "الفجر لا يكافئ من سمعه فقط، بل من قام له. وأنت قمت؛ أكمل اليوم بنفس الحسم.",
        "الظلام انسحب خطوة، وأنت تقدمت خطوة. حافظ على هذا الفرق حتى آخر اليوم.",
        "هذه الساعة لا تمنح وعودًا، تمنح بداية نظيفة. اكتب أول سطر فيها بيدك.",
        "من يسبق الضجيج يملك صوته. رتّب يومك الآن قبل أن يرتبه لك الآخرون.",
        "الناس نائمة والأهداف صاحية؛ اختر هدفًا واحدًا واجعل أول ساعة تخدمه.",
        "لا تنتظر حماسًا يوقظك، أنت أثبتّ أن القرار يسبق الشعور.",
        "البداية المبكرة ليست وقتًا إضافيًا فقط، هي مساحة تتنفس فيها خططك."
    )
    val morning = listOf(
        "اليوم لن يتحسن وحده، لكنه ينتظر أول قرار صحيح منك. ابدأ بالأهم لا بالأسهل.",
        "أمس انتهى بكل ما فيه؛ اليوم صفحة لم تُكتب بعد، فلا تنسخ عليها أعذار الأمس.",
        "طاقتك هذا الصباح رأس مالك. لا تصرفها كلها على أول إزعاج يعبر طريقك.",
        "الانضباط لا يصرخ، يهمس كل صباح: مرة أخرى. وأنت تسمعه وتمضي.",
        "لا تحتاج يومًا مثاليًا، تحتاج بداية صادقة وخطوة لا تؤجلها.",
        "اجعل أول إنجاز صغيرًا وواضحًا؛ العقل الذي يرى تقدمًا يطلب المزيد.",
        "الوقت الذي تملكه الآن لن يعود بصيغة أخرى. عامله كأنه موعد لا يقبل التأجيل.",
        "قوتك ليست أنك لا تتعب، بل أنك تعرف متى تنهض رغم التعب.",
        "رتب أولوياتك قبل أن تفتح باب المشتتات؛ من يبدأ مشتتًا يطارد يومه كله.",
        "هذا الصباح فرصة لتصحيح مسار، لا لإعادة جلد الذات. خطوة واحدة تكفي لتبدأ."
    )
    val streakLines = listOf(
        "سلسلتك وصلت إلى $streak، وهذا لم يعد حماس يوم واحد؛ هذا نظام يبنيك.",
        "كل صباح في سلسلتك شاهد أن وعدك لنفسك صار له وزن. لا تكسر الشهادة اليوم.",
        "أنت لا تحافظ على رقم، أنت تحافظ على صورة جديدة لنفسك. أكملها.",
        "التكرار الذي تصنعه الآن سيصبح سهولة لاحقًا. لا تستهن بثقل الاستمرار.",
        "حين يصبح النهوض عادة، تتفرغ إرادتك لأهداف أكبر. هذا ما تفعله سلسلتك.",
        "لا تجعل تعب ليلة واحدة يهزم ما بنته أيام كاملة؛ امضِ بالحد الأدنى ولا تتوقف."
    )
    val nearStage = listOf(
        "رفيقك على بُعد $leftText عن مرحلة جديدة؛ صحوة نظيفة واحدة قد تغيّر شكله وحكايتك معه.",
        "بينك وبين نموّ رفيقك $leftText فقط. لا تترك خط النهاية لقرار مؤجل.",
        "المرحلة التالية قريبة بما يكفي لتُرى، وبعيدة بما يكفي لتُستحق. اقترب اليوم.",
        "كل نقطة جمعتها كانت صباحًا انتصرت فيه على التردد؛ أكمل آخر $leftText بنفس الطريقة.",
        "رفيقك يكبر حين تثبت، لا حين تتمنى. باقي $leftText لتثبتها من جديد.",
        "لا تجعل القرب من الهدف سببًا للتراخي؛ آخر الخطوات هي التي تصنع الفرق."
    )
    val wakes = listOf(
        "سجلّك يقول إنك نهضت $total من المرات؛ هذا ليس رقمًا، هذا دليل أنك تستطيع حين تقرر.",
        "صحواتك المسجلة $total، وكل واحدة منها رفض صغير للاستسلام. زدها واحدة اليوم.",
        "من جمع $total من الصحوات لا يبدأ من الصفر، بل يبني فوق أرض صلبة.",
        "انظر إلى ما أنجزته لا إلى ما ينقصك: $total من الصحوات تقف خلفك وتدفعك.",
        "الخبرة التي صنعتها في $total من الصحوات أثقل من مزاج هذا الصباح. ثق بها.",
        "أنت تعرف الطريق لأنك مشيته $total من المرات؛ لا تتظاهر أن البداية غريبة عليك."
    )
    val cleanLines = listOf(
        "عندك $clean من الصحوات دون غفوة؛ هذا إيقاع لا يصنعه الحظ، بل قرار يتكرر.",
        "الصحوات النظيفة عندك $clean. اجعل هذا الصباح امتدادًا لها لا استثناءً منها.",
        "كل صحوة بلا غفوة تقصّر المسافة بين نيتك وفعلك، وقد قطعت منها $clean.",
        "أنت جرّبت شعور النهوض من أول مرة $clean من المرات؛ لا تتنازل عنه بسهولة."
    )
    val fresh = listOf(
        "لا تنتظر نسخة أقوى منك لتأتي وتنقذك؛ النسخة التي نهضت الآن هي البداية.",
        "أول صباح منضبط قد يبدو صغيرًا، لكنه الباب الذي تدخل منه كل العادات الكبيرة.",
        "لا تحتاج أن تغيّر حياتك اليوم، يكفي أن لا تخون أول قرار اتخذته فيها.",
        "البدايات لا تطلب الكمال، تطلب حضورك. وقد حضرت؛ فلا تغادر قبل أول خطوة.",
        "اجعل هذا الصباح مرجعك حين تتردد غدًا: لقد فعلتها مرة، وتستطيع فعلها ثانية."
    )
    val dayLines = listOf(
        "النهار لم ينتهِ بعد، وما زال فيه متسع لخطوة تصحح اتجاهه.",
        "لا تقس يومك بما فات منه، قسه بما تستطيع إنقاذه في ساعاته الباقية.",
        "توقف قصير لترتيب الأولويات خير من اندفاع طويل في الاتجاه الخطأ.",
        "إن ثقل اليوم عليك، صغّر المهمة ولا تلغها؛ التقدم البطيء ما زال تقدمًا."
    )
    val evening = listOf(
        "المساء وقت إغلاق الحسابات بهدوء: ما تمّ يُحمد، وما تأخر يُجدول، ولا شيء يُحمل إلى السرير.",
        "جهّز صباحك قبل أن تنام؛ القرارات الصغيرة الليلة تخفف معركة الغد.",
        "لا تجعل آخر ساعة في يومك أسيرة أول إزعاج فيه. اختمه بما ينفعك.",
        "النوم الجيد ليس هروبًا من اليوم، بل استعداد محترم لليوم التالي."
    )
    val night = listOf(
        "الليل للراحة لا لمحاكمة النفس؛ ضع الغد في مكانه ونم بذهن أخف.",
        "أطفئ ضجيج اليوم قبل أن تطفئ النور، واترك لعقلك فرصة أن يهدأ.",
        "من يحترم موعد نومه يحترم موعد نهوضه؛ الاثنان وعد واحد.",
        "لا تسهر لتثبت أنك متعب أكثر؛ نم لتثبت غدًا أنك قادر أكثر."
    )

    val (poolName, pool) = when {
        hour in 4..11 && nextAt != null && left in 1..3 -> "near" to nearStage
        hour in 4..11 && streak >= 3 -> "streak" to streakLines
        hour in 4..11 && clean >= 3 -> "clean" to cleanLines
        hour in 4..11 && total >= 5 -> "wakes" to wakes
        hour in 4..6 -> "dawn" to dawn
        hour in 7..11 && total == 0 -> "fresh" to fresh
        hour in 7..11 -> "morning" to morning
        hour in 12..16 -> "day" to dayLines
        hour in 17..20 -> "evening" to evening
        else -> "night" to night
    }

    val cal = Calendar.getInstance()
    val epochDay = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
    val morningNow = hour in 4..11
    if (morningNow) {
        val savedDay = Store.str(ctx, "morning_phrase_day")
        val saved = Store.str(ctx, "morning_phrase_text")
        if (savedDay == epochDay.toString() && saved.isNotEmpty()) return saved
    }

    // تاريخ العبارات يمنع تكرار القريبة منها، والبذرة تتغير باليوم والتقدم.
    val history = Store.str(ctx, "companion_phrase_history")
        .split(",").filter { it.isNotBlank() }
    val recent = history.takeLast(14).toSet()
    val candidates = pool.indices.filter { "$poolName:$it" !in recent }
        .ifEmpty { pool.indices.toList() }
    val seed = epochDay * 31L + pts * 17L + streak * 13L + total * 7L + hour
    val idx = candidates[kotlin.math.abs((seed % candidates.size).toInt())]
    val phrase = pool[idx]
    val newHistory = (history + "$poolName:$idx").takeLast(24).joinToString(",")
    Store.setStr(ctx, "companion_phrase_history", newHistory)
    if (morningNow) {
        Store.setStr(ctx, "morning_phrase_day", epochDay.toString())
        Store.setStr(ctx, "morning_phrase_text", phrase)
    }
    return phrase
}

/**
 * الرفيق بشكل ذكاء اصطناعي حيوي: روبوت صغير تنمو على رأسه نبتة،
 * يتغير شكله كل مرحلة (برعم، أوراق، زهرة، هالة، تاج ذهبي) ويرمش بعينيه.
 * الحركة تُقرأ داخل الرسم فقط فلا تقطيع تمرير.
 */
@Composable
fun CompanionAvatar(palette: Palette, points: Int, animationsOn: Boolean, modifier: Modifier) {
    var blinkT by remember { mutableFloatStateOf(0f) }
    var bobT by remember { mutableFloatStateOf(0f) }
    if (animationsOn) androidx.compose.runtime.LaunchedEffect(Unit) {
        var t = 0f
        while (true) {
            kotlinx.coroutines.delay(120); t += 0.12f
            blinkT = (t % 3.4f) / 3.4f; bobT = sin(t * 2.85f).toFloat()
        }
    }
    val stage = when {
        points >= 60 -> 5; points >= 35 -> 4; points >= 20 -> 3
        points >= 10 -> 2; points >= 3 -> 1; else -> 0
    }
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val cx = w / 2
        val lift = if (animationsOn) bobT * h * 0.015f else 0f
        val headW = w * 0.72f; val headH = h * 0.58f
        val headX = cx - headW / 2; val headY = h * 0.30f + lift
        val green = Color(0xFF2ECC71); val darkGreen = Color(0xFF1E9E57)
        // هالة المرحلات العليا
        if (stage >= 4) drawCircle(
            brush = Brush.radialGradient(
                listOf(palette.accent.copy(alpha = 0.30f), Color.Transparent),
                center = Offset(cx, headY + headH / 2), radius = w * 0.52f),
            radius = w * 0.52f, center = Offset(cx, headY + headH / 2))
        // هوائي + نبتة تنمو مع المرحلة
        drawLine(palette.primary, Offset(cx, headY), Offset(cx, headY - h * 0.10f),
            strokeWidth = w * 0.03f, cap = StrokeCap.Round)
        val sproutY = headY - h * 0.10f
        if (stage == 0) {
            drawCircle(Color(0xFFB07B45), w * 0.055f, Offset(cx, sproutY - h * 0.03f))
        } else {
            val leafLen = w * (0.10f + stage * 0.025f)
            listOf(-1f, 1f).forEach { side ->
                val leaf = Path().apply {
                    moveTo(cx, sproutY)
                    quadraticBezierTo(cx + side * leafLen * 0.7f, sproutY - leafLen * 0.75f,
                        cx + side * leafLen, sproutY - leafLen * 0.25f)
                    quadraticBezierTo(cx + side * leafLen * 0.4f, sproutY + leafLen * 0.05f, cx, sproutY)
                    close()
                }
                drawPath(leaf, if (side < 0) green else darkGreen)
            }
            if (stage >= 3) {
                val r = w * 0.045f
                for (k in 0 until 6) {
                    val ang = k * PI / 3
                    drawCircle(palette.accent, r * 0.75f,
                        Offset(cx + cos(ang).toFloat() * r, sproutY - h * 0.045f + sin(ang).toFloat() * r))
                }
                drawCircle(Color(0xFFFFD54F), r * 0.65f, Offset(cx, sproutY - h * 0.045f))
            }
        }
        if (stage >= 5) {
            // تاج ذهبي للمرحلة الأسطورية
            val crown = Path().apply {
                moveTo(cx - headW * 0.30f, headY - h * 0.02f)
                lineTo(cx - headW * 0.30f, headY - h * 0.13f)
                lineTo(cx - headW * 0.15f, headY - h * 0.05f)
                lineTo(cx, headY - h * 0.16f)
                lineTo(cx + headW * 0.15f, headY - h * 0.05f)
                lineTo(cx + headW * 0.30f, headY - h * 0.13f)
                lineTo(cx + headW * 0.30f, headY - h * 0.02f)
                close()
            }
            drawPath(crown, Color(0xFFFFC400))
        }
        // أذنان جانبيتان مضيئتان من المرحلة الثانية
        if (stage >= 2) listOf(-1f, 1f).forEach { side ->
            drawRoundRect(palette.primary,
                topLeft = Offset(cx + side * headW * 0.52f - w * 0.035f, headY + headH * 0.32f),
                size = Size(w * 0.07f, headH * 0.36f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f))
        }
        // الرأس وشاشة الوجه
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(palette.primary, palette.accent)),
            topLeft = Offset(headX, headY), size = Size(headW, headH),
            cornerRadius = CornerRadius(w * 0.16f, w * 0.16f))
        val faceW = headW * 0.82f; val faceH = headH * 0.74f
        drawRoundRect(Color(0xFF0B1026),
            topLeft = Offset(cx - faceW / 2, headY + headH * 0.13f),
            size = Size(faceW, faceH), cornerRadius = CornerRadius(w * 0.12f, w * 0.12f))
        // عينان مضيئتان ترمشان (أو مغمضتان في مرحلة البذرة النائمة)
        val eyeY = headY + headH * 0.42f
        val eyeDx = faceW * 0.22f
        val blinking = animationsOn && blinkT > 0.92f
        if (stage == 0 || blinking) {
            listOf(-1f, 1f).forEach { side ->
                drawArc(palette.accent, startAngle = 15f, sweepAngle = 150f, useCenter = false,
                    topLeft = Offset(cx + side * eyeDx - w * 0.045f, eyeY - h * 0.02f),
                    size = Size(w * 0.09f, h * 0.05f),
                    style = Stroke(w * 0.022f, cap = StrokeCap.Round))
            }
        } else {
            listOf(-1f, 1f).forEach { side ->
                drawCircle(palette.accent, w * 0.045f, Offset(cx + side * eyeDx, eyeY))
                drawCircle(Color.White, w * 0.016f,
                    Offset(cx + side * eyeDx - w * 0.014f, eyeY - h * 0.014f))
            }
        }
        // فم مبتسم
        drawArc(Color.White, startAngle = 25f, sweepAngle = 130f, useCenter = false,
            topLeft = Offset(cx - w * 0.07f, headY + headH * 0.52f),
            size = Size(w * 0.14f, h * 0.09f),
            style = Stroke(w * 0.022f, cap = StrokeCap.Round))
        // خدود
        listOf(-1f, 1f).forEach { side ->
            drawCircle(Color(0xFFFF8FA3).copy(alpha = 0.65f), w * 0.035f,
                Offset(cx + side * faceW * 0.36f, headY + headH * 0.62f))
        }
    }
}


/** رسائل قبل الصلاة والأذكار: أوقات ونص قابلان للتخصيص، نعم/لا، وافتراضي عند النوم. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrayerRemindersCard(palette: Palette) {
    val ctx = LocalContext.current
    var prayerOn by remember { mutableStateOf(PrayerReminders.prayerOn(ctx)) }
    var adhkarOn by remember { mutableStateOf(PrayerReminders.adhkarOn(ctx)) }
    var defaultCreate by remember { mutableStateOf(PrayerReminders.defaultCreate(ctx)) }
    var prayerOffsets by remember { mutableStateOf(PrayerReminders.offsets(ctx, false)) }
    var adhkarOffsets by remember { mutableStateOf(PrayerReminders.offsets(ctx, true)) }
    var prayerMsg by remember { mutableStateOf(PrayerReminders.message(ctx, false)) }
    var adhkarMsg by remember { mutableStateOf(PrayerReminders.message(ctx, true)) }
    var customMin by remember { mutableStateOf("") }
    fun reschedule() { PrayerReminders.scheduleAll(ctx) }

    @Composable
    fun OffsetsRow(adhkar: Boolean, current: List<Int>, onChange: (List<Int>) -> Unit) {
        Column(horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()) {
            Text(if (adhkar) "رسائل الأذكار قبلها بـ" else "رسائل الصلاة قبلها بـ",
                style = MaterialTheme.typography.titleMedium, color = palette.onSky,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            val presets = listOf(60, 45, 30, 20, 15, 10, 5)
            WrapChips(palette,
                (presets + current).distinct().sortedDescending().map {
                    when (it) { 60 -> "ساعة"; 30 -> "نص ساعة"; 15 -> "ربع ساعة"; else -> "$it دقيقة" }
                },
                selected = { i ->
                    (presets + current).distinct().sortedDescending()[i] in current
                }) { i ->
                val v = (presets + current).distinct().sortedDescending()[i]
                val next = if (v in current) current - v else current + v
                onChange(next.sortedDescending())
                PrayerReminders.setOffsets(ctx, adhkar, next)
                reschedule()
            }
            // قيم أضافها موسى بنفسه: اضغطها لحذفها
            val custom = current.filter { it !in presets }
            if (custom.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("أضفتها أنت — اضغط لحذفها",
                    style = MaterialTheme.typography.labelMedium, color = palette.onSkyMuted,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                WrapChips(palette, custom.map { "$it دقيقة ✕" }, selected = { true }) { i ->
                    val next = current - custom[i]
                    onChange(next)
                    PrayerReminders.setOffsets(ctx, adhkar, next)
                    reschedule()
                    Toast.makeText(ctx, "حُذفت ${custom[i]} دقيقة", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    SoftCard(palette) {
        CardHead(palette, Icons.Filled.Notifications, "رسائل قبل الصلاة والأذكار",
            "على مواقيت صلاتك، وتتحدث كل يوم")
        Spacer(Modifier.height(6.dp))
        Text("تجيك رسالة بأزرار نعم/لا: نعم يحط منبه الصلاة، لا ما يحط، وإن ما رديت لأنك نايم ينحط افتراضيًا.",
            style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        SwitchRow(palette, "رسائل قبل الصلاة", "لكل صلاة من صلواتك الخمس", prayerOn) { v ->
            prayerOn = v; Store.setBool(ctx, "prem_prayer_on", v); reschedule()
        }
        if (prayerOn) {
            OffsetsRow(false, prayerOffsets) { prayerOffsets = it }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = prayerMsg,
                onValueChange = { prayerMsg = it; PrayerReminders.setMessage(ctx, false, it) },
                label = { Text("نص رسالة الصلاة") },
                supportingText = { Text("{الصلاة} تنكتب اسم الصلاة، {الدقائق} عدد الدقائق") },
                singleLine = true, shape = RoundedCornerShape(16.dp),
                colors = fieldColors(palette), modifier = Modifier.fillMaxWidth())
        }
        SwitchRow(palette, "رسائل أذكار الصباح والمساء", "الصباح مع الفجر والمساء مع المغرب", adhkarOn) { v ->
            adhkarOn = v; Store.setBool(ctx, "prem_adhkar_on", v); reschedule()
        }
        if (adhkarOn) {
            OffsetsRow(true, adhkarOffsets) { adhkarOffsets = it }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = adhkarMsg,
                onValueChange = { adhkarMsg = it; PrayerReminders.setMessage(ctx, true, it) },
                label = { Text("نص رسالة الأذكار") },
                singleLine = true, shape = RoundedCornerShape(16.dp),
                colors = fieldColors(palette), modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = customMin, onValueChange = { customMin = it.filter { c -> c.isDigit() } },
                label = { Text("دقائق من عندك") }, singleLine = true,
                shape = RoundedCornerShape(16.dp), colors = fieldColors(palette),
                modifier = Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            Button(
                onClick = {
                    val v = customMin.toIntOrNull()
                    if (v != null && v in 1..720) {
                        prayerOffsets = (prayerOffsets + v).distinct().sortedDescending()
                        adhkarOffsets = (adhkarOffsets + v).distinct().sortedDescending()
                        PrayerReminders.setOffsets(ctx, false, prayerOffsets)
                        PrayerReminders.setOffsets(ctx, true, adhkarOffsets)
                        customMin = ""; reschedule()
                        Toast.makeText(ctx, "انضافت رسالة قبل $v دقيقة", Toast.LENGTH_SHORT).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                shape = RoundedCornerShape(16.dp), modifier = Modifier.height(54.dp)
            ) { Text("أضف") }
        }
        SwitchRow(palette, "إن ما رديت، حط المنبه تلقائيًا",
            "قبل الصلاة أو الأذكار بخمس دقائق، لأنك يمكن نايم", defaultCreate) { v ->
            defaultCreate = v; Store.setBool(ctx, "prem_default_create", v); reschedule()
        }
    }
}

// ===== صفحة الإعدادات =====

@Composable
fun SettingsPage(
    palette: Palette,
    onThemeChange: (AlarmTheme) -> Unit,
    onAlarmsChanged: () -> Unit,
    onAnimationsChange: (Boolean) -> Unit = {},
    onAppearanceChange: (AppearanceMode, BgMode, Float, Float) -> Unit = { _, _, _, _ -> },
    onWeatherRefresh: () -> Unit = {},
    onBgChanged: () -> Unit = {}
) {
    val ctx = LocalContext.current
    var themeId by remember { mutableStateOf(Store.themeId(ctx)) }
    var accent by remember { mutableIntStateOf(Store.customAccent(ctx)) }
    var bg by remember { mutableStateOf(Store.bgStyle(ctx)) }
    var clock by remember { mutableStateOf(Store.clockStyle(ctx)) }
    var animations by remember { mutableStateOf(Store.bool(ctx, "animations", true)) }
    var density by remember { mutableIntStateOf(Store.int(ctx, "density", 60)) }
    var importText by remember { mutableStateOf("") }
    var lastErr by remember { mutableStateOf(Stability.last(ctx)) }
    var appearance by remember { mutableStateOf(runCatching {
        AppearanceMode.valueOf(Store.str(ctx, "appearance", "SKY")) }.getOrDefault(AppearanceMode.SKY)) }
    var bgMode by remember { mutableStateOf(runCatching {
        BgMode.valueOf(Store.str(ctx, "bg_mode", "WEATHER_TIME")) }.getOrDefault(BgMode.WEATHER_TIME)) }
    var cardAlpha by remember { mutableIntStateOf(Store.cardAlpha(ctx)) }
    var orbScale by remember { mutableIntStateOf(Store.int(ctx, "orb_scale", 100)) }
    fun pushAppearance() = onAppearanceChange(appearance, bgMode, cardAlpha / 100f, orbScale / 100f)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { PageTitle(palette, Icons.Filled.Palette, "الإعدادات", "المظهر والموثوقية والنسخ") }
        item { CloudAiSettingsCard(palette) }
        item { UpdateSettingsCard(palette) }
        item { DeleteAllAlarmsCard(palette, onAlarmsChanged) }
        item { PrayerRemindersCard(palette) }
        item { WakeTasksSettingsCard(palette) }
        item {
            SoftCard(palette) {
                CardHead(palette, Icons.Filled.Notifications, "الارتباط بالساعة والطقس والمساعد", "نوايا نظام قياسية، بلا ادعاء تكامل غير موجود")
                Spacer(Modifier.height(10.dp))
                Text("Gemini وBixby يوجّهان «حط منبه» لتطبيق المنبه الافتراضي؛ اجعلنا الافتراضي من إعدادات التطبيقات الافتراضية إن ظهر خيار المنبه.",
                    style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
                Spacer(Modifier.height(8.dp))
                Text("طقسنا من Open-Meteo لأن سامسونج لا توفر API طقس عامًا لتطبيقات الطرف الثالث.",
                    style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryBtn(palette, "تطبيق الساعة") { SystemLinks.openClockApp(ctx) }
                    PrimaryBtn(palette, "تطبيق الطقس") { SystemLinks.openWeatherApp(ctx) }
                    PrimaryBtn(palette, "جعله المنبه الافتراضي") { SystemLinks.openDefaultAppsSettings(ctx) }
                }
            }
        }

        item {
            SoftCard(palette) {
                CardHead(palette, Icons.Filled.Palette, "الثيم", "بعضها يُفتح بالإنجازات")
                Spacer(Modifier.height(14.dp))
                ThemePreviewGrid(palette, themeId) { t ->
                    if (!Unlocks.themeUnlocked(ctx, t.id)) {
                        Toast.makeText(
                            ctx, "يفتح عند: ${Unlocks.themeReq[t.id]?.label}",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        themeId = t.id; Store.setTheme(ctx, t.id); onThemeChange(t)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("لون التمييز", style = MaterialTheme.typography.titleMedium,
                    color = palette.onSky)
                Spacer(Modifier.height(8.dp))
                AccentRow(palette, accent) { c ->
                    accent = c; Store.setCustomAccent(ctx, c)
                    onThemeChange(Themes.byId(themeId))
                }
                Spacer(Modifier.height(14.dp))
                Text("طور المظهر", style = MaterialTheme.typography.titleMedium, color = palette.onSky)
                Spacer(Modifier.height(8.dp))
                WrapChips(palette, AppearanceMode.values().map { it.label },
                    selected = { AppearanceMode.values()[it] == appearance }) { i ->
                    appearance = AppearanceMode.values()[i]
                    Store.setStr(ctx, "appearance", appearance.name); pushAppearance()
                }
                Spacer(Modifier.height(10.dp))
                Text("الخلفية", style = MaterialTheme.typography.titleMedium, color = palette.onSky)
                Spacer(Modifier.height(8.dp))
                WrapChips(palette, BgMode.values().map { it.label },
                    selected = { BgMode.values()[it] == bgMode }) { i ->
                    bgMode = BgMode.values()[i]
                    Store.setStr(ctx, "bg_mode", bgMode.name); pushAppearance()
                    if (bgMode == BgMode.WEATHER_TIME) onWeatherRefresh()
                }
                SliderRow(palette, "عتمة البطاقات", "$cardAlpha%", cardAlpha, 40, 95, 5) { v ->
                    cardAlpha = v; Store.setInt(ctx, "card_alpha", v); pushAppearance()
                }
                SliderRow(palette, "حجم الشمس/القمر", "$orbScale%", orbScale, 35, 220, 5) { v ->
                    orbScale = v; Store.setInt(ctx, "orb_scale", v); pushAppearance()
                }
                Text("المعاينة فورية على الخلفية، والشمس دائمًا خلف النصوص.",
                    style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
            }
        }

        item {
            SoftCard(palette) {
                CardHead(palette, Icons.Filled.Waves, "الخلفية والساعة", "اضغط أي معاينة وتتطبق فورًا على التطبيق كله")
                Spacer(Modifier.height(8.dp))
                Text("الخلفية: جسيمات خلف المحتوى. الساعة: شكل وقت المنبه القادم في الرئيسية. والطقس يحدّث عند فتح التطبيق ويغيّر السماء والغيوم والمطر.",
                    style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
                Spacer(Modifier.height(12.dp))
                var bgSource by remember { mutableStateOf(Store.str(ctx, "bg_source", "sky")) }
                val pickBg = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()) { uri ->
                    if (uri != null) {
                        runCatching { ctx.contentResolver.takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                        Store.setStr(ctx, "app_bg_uri", uri.toString())
                        Store.setStr(ctx, "bg_source", "custom"); bgSource = "custom"
                        onBgChanged()
                        Toast.makeText(ctx, "انحطت صورتك خلفية للتطبيق", Toast.LENGTH_SHORT).show()
                    }
                }
                WrapChips(palette, listOf("سماء وطقس", "صورة من جوالي"),
                    selected = { (it == 1) == (bgSource == "custom") }) { i ->
                    if (i == 1) pickBg.launch(arrayOf("image/*"))
                    else { Store.setStr(ctx, "bg_source", "sky"); bgSource = "sky"; onBgChanged() }
                }
                Spacer(Modifier.height(14.dp))
                BgPreviewGrid(palette, bg) { s -> bg = s; Store.setBg(ctx, s); onBgChanged() }
                Spacer(Modifier.height(14.dp))
                ClockPreviewRow(palette, clock) { s -> clock = s; Store.setClock(ctx, s) }
                Spacer(Modifier.height(6.dp))
                SwitchRow(palette, "الأنميشن", "حركات هادئة في كل الشاشات", animations) { v ->
                    animations = v; Store.setBool(ctx, "animations", v); onAnimationsChange(v)
                }
                SliderRow(palette, "كثافة الجسيمات", "$density", density, 10, 140, 5) { v ->
                    density = v; Store.setInt(ctx, "density", v); onBgChanged()
                }
            }
        }

        item { LiveInfoCard(palette, onWeatherRefresh) }

        item { HealthCard(palette) }

        item {
            SoftCard(palette) {
                CardHead(palette, Icons.Filled.CheckCircle, "سجل المنبه", "آخر رنين وغفوة وصحوة ومنبه فائت")
                val logEntries = remember { EventLog.entries(ctx) }
                Spacer(Modifier.height(8.dp))
                if (logEntries.isEmpty()) {
                    Text("لا أحداث بعد — يبدأ التسجيل من أول رنين",
                        style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
                } else logEntries.take(12).forEach { (t, x) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text(x, style = MaterialTheme.typography.bodyMedium,
                            color = palette.onSky, modifier = Modifier.weight(1f))
                        Text(EventLog.fmt(t), style = MaterialTheme.typography.bodySmall,
                            color = palette.onSkyMuted)
                    }
                }
            }
        }
        item {
            SoftCard(palette) {
                CardHead(palette, Icons.Filled.Save, "نسخ احتياطي كامل", "كل شيء: منبهات وإعدادات ومهام وأذكار ورفيق — عدا مفتاح Gemini يبقى على جهازك")
                Spacer(Modifier.height(12.dp))
                val saveBackup = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("application/json")) { uri ->
                    if (uri != null) try {
                        ctx.contentResolver.openOutputStream(uri)?.use {
                            it.write(FullBackup.export(ctx).toByteArray(Charsets.UTF_8))
                        }
                        Toast.makeText(ctx, "انحفظت النسخة الكاملة", Toast.LENGTH_LONG).show()
                    } catch (_: Exception) {
                        Toast.makeText(ctx, "تعذر حفظ الملف", Toast.LENGTH_LONG).show()
                    }
                }
                val openBackup = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()) { uri ->
                    if (uri != null) try {
                        val raw = ctx.contentResolver.openInputStream(uri)
                            ?.bufferedReader()?.readText().orEmpty()
                        val n = FullBackup.import(ctx, raw)
                        Scheduler.rescheduleAll(ctx); onAlarmsChanged(); onBgChanged()
                        Toast.makeText(ctx, "استُعيدت النسخة ($n بند) وأُعيدت الجدولة", Toast.LENGTH_LONG).show()
                    } catch (_: Exception) {
                        Toast.makeText(ctx, "ملف غير صالح", Toast.LENGTH_LONG).show()
                    }
                }
                PrimaryBtn(palette, "حفظ نسخة كاملة في ملف", Icons.Filled.Save) {
                    saveBackup.launch("musa-alarm-backup.json")
                }
                Spacer(Modifier.height(12.dp))
                PrimaryBtn(palette, "استعادة من ملف نسخة") {
                    openBackup.launch(arrayOf("application/json", "text/plain", "*/*"))
                }
                Spacer(Modifier.height(12.dp))
                PrimaryBtn(palette, "تصدير المنبهات (نسخ للحافظة)", Icons.Filled.ContentCopy) {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("MusaAlarmPro", Store.exportJson(ctx)))
                    Toast.makeText(ctx, "نُسخ JSON للحافظة", Toast.LENGTH_LONG).show()
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = importText, onValueChange = { importText = it },
                    placeholder = { Text("الصق JSON هنا للاستيراد…") },
                    shape = RoundedCornerShape(16.dp), colors = fieldColors(palette),
                    minLines = 2, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                PrimaryBtn(palette, "استيراد من النص الملصوق") {
                    try {
                        val n = Store.importJson(ctx, importText)
                        Scheduler.rescheduleAll(ctx)
                        onAlarmsChanged()
                        Toast.makeText(ctx, "استُورد $n منبه", Toast.LENGTH_LONG).show()
                    } catch (_: Exception) {
                        Toast.makeText(ctx, "JSON غير صالح", Toast.LENGTH_LONG).show()
                    }
                }
                if (lastErr.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("آخر خطأ مسجل: $lastErr",
                        style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
                    TextButton(onClick = { Stability.clear(ctx); lastErr = "" }) {
                        Text("مسح سجل الخطأ", color = palette.accent)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("منبّه موسى الأسطوري v1.9 • تطبيق مستقل، مو تطبيق نظام",
                    style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemePreviewGrid(palette: Palette, selectedId: String, onPick: (AlarmTheme) -> Unit) {
    val ctx = LocalContext.current
    // عمودان متساويان يملآن العرض كاملًا (طلب موسى): weight بدل عرض محسوب
    // كان يقصّ عمودًا كاملًا بسبب تقريب البكسل ويترك فراغًا على اليسار
    val unlocked = remember { Themes.all.associate { it.id to Unlocks.themeUnlocked(ctx, it.id) } }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Themes.all.chunked(2).forEach { rowThemes ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        rowThemes.forEach { t ->
            val locked = unlocked[t.id] != true
            val sel = selectedId == t.id
            Column(
                Modifier.weight(1f)
                    .border(
                        if (sel) 2.5.dp else 1.dp,
                        if (sel) palette.accent else palette.cardBorder,
                        RoundedCornerShape(18.dp)
                    )
                    .clickable { onPick(t) }
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.fillMaxWidth().height(112.dp)
                        .background(
                            remember(t.id) { Brush.verticalGradient(listOf(Color(t.bg1), Color(t.bg2))) },
                            RoundedCornerShape(13.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    // ساعة مصغرة بألوان الثيم
                    Canvas(Modifier.size(74.dp)) {
                        drawCircle(Color(t.accent), size.minDimension / 2,
                            style = Stroke(3.5f))
                        drawLine(
                            Color(t.accent2), center,
                            Offset(center.x, center.y - size.minDimension * 0.32f),
                            strokeWidth = 3.5f, cap = StrokeCap.Round
                        )
                        drawLine(
                            Color(t.text), center,
                            Offset(center.x + size.minDimension * 0.24f, center.y),
                            strokeWidth = 3.5f, cap = StrokeCap.Round
                        )
                    }
                    if (locked) {
                        Box(
                            Modifier.fillMaxSize().background(
                                Color.Black.copy(alpha = 0.45f), RoundedCornerShape(13.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Lock, null, tint = Color.White,
                                modifier = Modifier.size(20.dp))
                        }
                    }
                    if (sel) {
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(4.dp)
                                .size(20.dp).clip(CircleShape).background(palette.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Check, null, tint = Color.White,
                                modifier = Modifier.size(13.dp))
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(cleanName(t.name), style = MaterialTheme.typography.labelMedium,
                    color = palette.onSky, textAlign = TextAlign.Center, maxLines = 2)
                if (locked) {
                    Text(Unlocks.themeReq[t.id]?.label ?: "",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onSkyMuted, textAlign = TextAlign.Center, maxLines = 2)
                }
            }
        }
        if (rowThemes.size == 1) Spacer(Modifier.weight(1f))
        }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccentRow(palette: Palette, current: Int, onPick: (Int) -> Unit) {
    val options = listOf(
        0 to "افتراضي",
        android.graphics.Color.parseColor("#7C4DFF") to "بنفسجي",
        android.graphics.Color.parseColor("#00B4D8") to "سماوي",
        android.graphics.Color.parseColor("#FF2E97") to "وردي",
        android.graphics.Color.parseColor("#FFC400") to "ذهبي",
        android.graphics.Color.parseColor("#00C853") to "أخضر",
        android.graphics.Color.parseColor("#FF6D00") to "برتقالي"
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        options.forEach { (color, label) ->
            val sel = current == color
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.bounceClick { onPick(color) }
            ) {
                Box(
                    Modifier.size(42.dp).clip(CircleShape)
                        .background(if (color == 0) palette.card else Color(color))
                        .border(
                            if (sel) 3.dp else 1.dp,
                            if (sel) palette.accent else palette.cardBorder, CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (sel) Icon(Icons.Filled.Check, null, tint = Color.White,
                        modifier = Modifier.size(19.dp))
                    else if (color == 0) Icon(Icons.Filled.Refresh, null,
                        tint = palette.onSkyMuted, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, color = palette.onSky)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BgPreviewGrid(palette: Palette, selected: BgStyle, onPick: (BgStyle) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BgStyle.values().toList().chunked(3).forEach { rowStyles ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        rowStyles.forEach { s ->
            val sel = selected == s
            Column(
                Modifier.weight(1f)
                    .border(
                        if (sel) 2.5.dp else 1.dp,
                        if (sel) palette.accent else palette.cardBorder,
                        RoundedCornerShape(16.dp)
                    )
                    .clickable { onPick(s) }
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Canvas(
                    Modifier.fillMaxWidth().height(80.dp)
                        .background(
                            remember(palette.phase) {
                                Brush.verticalGradient(listOf(palette.phase.top, palette.phase.bottom)) },
                            RoundedCornerShape(11.dp))
                ) {
                    val w = size.width; val h = size.height
                    val c = palette.accent
                    when (s) {
                        BgStyle.STARS -> listOf(
                            0.2f to 0.3f, 0.5f to 0.6f, 0.78f to 0.25f, 0.65f to 0.8f, 0.35f to 0.85f
                        ).forEach { (x, y) -> drawCircle(c, 3f, Offset(w * x, h * y)) }
                        BgStyle.WAVES -> for (r in 0..2) {
                            val p = Path().apply {
                                moveTo(0f, h * (0.35f + r * 0.22f))
                                quadraticBezierTo(w * 0.25f, h * (0.15f + r * 0.22f),
                                    w * 0.5f, h * (0.35f + r * 0.22f))
                                quadraticBezierTo(w * 0.75f, h * (0.55f + r * 0.22f),
                                    w, h * (0.35f + r * 0.22f))
                            }
                            drawPath(p, c.copy(alpha = 0.9f - r * 0.25f),
                                style = Stroke(3f, cap = StrokeCap.Round))
                        }
                        BgStyle.BUBBLES -> listOf(
                            Triple(0.25f, 0.65f, 9f), Triple(0.55f, 0.4f, 13f), Triple(0.8f, 0.7f, 7f)
                        ).forEach { (x, y, r) ->
                            drawCircle(c, r, Offset(w * x, h * y), style = Stroke(2.5f))
                        }
                        BgStyle.HEARTS -> listOf(0.3f to 0.5f, 0.68f to 0.42f).forEach { (x, y) ->
                            val cx = w * x; val cy = h * y; val r = w * 0.09f
                            val p = Path().apply {
                                moveTo(cx, cy + r * 1.1f)
                                cubicTo(cx - r * 1.6f, cy - r * 0.2f, cx - r * 0.7f,
                                    cy - r * 1.3f, cx, cy - r * 0.35f)
                                cubicTo(cx + r * 0.7f, cy - r * 1.3f, cx + r * 1.6f,
                                    cy - r * 0.2f, cx, cy + r * 1.1f)
                                close()
                            }
                            drawPath(p, c)
                        }
                        BgStyle.RAIN -> for (i in 0..4) {
                            val x = w * (0.15f + i * 0.18f)
                            drawLine(c, Offset(x, h * 0.25f), Offset(x - w * 0.05f, h * 0.65f),
                                strokeWidth = 3f, cap = StrokeCap.Round)
                        }
                        BgStyle.SNOW -> listOf(
                            0.25f to 0.35f, 0.55f to 0.65f, 0.8f to 0.3f
                        ).forEach { (x, y) ->
                            val cx = w * x; val cy = h * y; val r = 7f
                            for (k in 0 until 3) {
                                val a = k * PI / 3
                                drawLine(
                                    c,
                                    Offset(cx - cos(a).toFloat() * r, cy - sin(a).toFloat() * r),
                                    Offset(cx + cos(a).toFloat() * r, cy + sin(a).toFloat() * r),
                                    strokeWidth = 2.5f, cap = StrokeCap.Round
                                )
                            }
                        }
                        BgStyle.ORBITS -> {
                            drawCircle(c, 5f, center)
                            drawCircle(c.copy(alpha = 0.7f), w * 0.22f, center, style = Stroke(2.5f))
                            drawCircle(palette.primary, 4.5f,
                                Offset(center.x + w * 0.22f, center.y))
                            drawCircle(c.copy(alpha = 0.45f), w * 0.36f, center, style = Stroke(2f))
                        }
                        BgStyle.CONFETTI -> listOf(
                            Triple(0.22f, 0.3f, 0.5f), Triple(0.5f, 0.6f, -0.4f),
                            Triple(0.78f, 0.35f, 0.9f), Triple(0.62f, 0.82f, 0.2f)
                        ).forEach { (x, y, rot) ->
                            drawRoundRect(
                                c, topLeft = Offset(w * x - 6f, h * y - 3f),
                                size = Size(12f, 6f), cornerRadius = CornerRadius(2f, 2f)
                            )
                            @Suppress("UNUSED_EXPRESSION") rot
                        }
                        BgStyle.AURORA -> for (r in 0..2) {
                            val p = Path().apply {
                                moveTo(0f, h * (0.3f + r * 0.18f))
                                cubicTo(w * 0.3f, h * 0.05f, w * 0.6f, h * (0.55f + r * 0.1f),
                                    w, h * (0.25f + r * 0.18f))
                            }
                            drawPath(p, c.copy(alpha = 0.85f - r * 0.25f),
                                style = Stroke(7f - r * 1.5f, cap = StrokeCap.Round))
                        }
                        BgStyle.GALAXY -> listOf(
                            0.2f to 0.3f, 0.5f to 0.6f, 0.78f to 0.25f, 0.65f to 0.8f
                        ).forEach { (x, y) ->
                            drawCircle(c.copy(alpha = 0.45f), 10f, Offset(w * x, h * y))
                            drawCircle(Color.White, 2.5f, Offset(w * x, h * y))
                        }
                        BgStyle.CLOUDS -> listOf(0.32f to 0.42f, 0.68f to 0.68f).forEach { (x, y) ->
                            drawSoftCloud(w * x, h * y, w * 0.16f, Color(0xFFDCE8F8), 0.85f)
                        }
                        BgStyle.GRID -> {
                            var gx = w * 0.15f
                            while (gx < w) { drawLine(c, Offset(gx, 0f), Offset(gx, h), 2f); gx += w * 0.22f }
                            var gy = h * 0.2f
                            while (gy < h) { drawLine(c, Offset(0f, gy), Offset(w, gy), 2f); gy += h * 0.28f }
                        }
                        BgStyle.NONE -> drawLine(
                            palette.onSkyMuted, Offset(w * 0.3f, h * 0.7f),
                            Offset(w * 0.7f, h * 0.3f), strokeWidth = 3f, cap = StrokeCap.Round
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(cleanName(s.label), style = MaterialTheme.typography.labelMedium,
                    color = palette.onSky, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
        repeat(3 - rowStyles.size) { Spacer(Modifier.weight(1f)) }
        }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClockPreviewRow(palette: Palette, selected: ClockStyle, onPick: (ClockStyle) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ClockStyle.values().toList().chunked(2).forEach { rowStyles ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        rowStyles.forEach { s ->
            val sel = selected == s
            Column(
                Modifier.weight(1f)
                    .border(
                        if (sel) 2.5.dp else 1.dp,
                        if (sel) palette.accent else palette.cardBorder,
                        RoundedCornerShape(16.dp)
                    )
                    .clickable { onPick(s) }
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.fillMaxWidth().height(66.dp)
                        .background(palette.card, RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    when (s) {
                        ClockStyle.DIGITAL -> Text(
                            "4:45", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
                            color = palette.onSky
                        )
                        ClockStyle.ANALOG -> MiniAnalog(palette)
                        ClockStyle.BOTH -> Row(verticalAlignment = Alignment.CenterVertically) {
                            MiniAnalog(palette, 34.dp)
                            Spacer(Modifier.width(6.dp))
                            Text("4:45", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
                                color = palette.onSky)
                        }
                        ClockStyle.WORDS -> Text(
                            "الرابعة وخمسة وأربعون", fontSize = 11.sp,
                            fontWeight = FontWeight.Bold, color = palette.onSky,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(s.label, style = MaterialTheme.typography.labelMedium,
                    color = palette.onSky, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
        if (rowStyles.size == 1) Spacer(Modifier.weight(1f))
        }
        }
    }
}

@Composable
fun MiniAnalog(palette: Palette, size: androidx.compose.ui.unit.Dp = 42.dp) {
    Canvas(Modifier.size(size)) {
        val r = this.size.minDimension / 2
        drawCircle(palette.primary, r, style = Stroke(3.5f))
        drawLine(palette.accent, center, Offset(center.x, center.y - r * 0.62f),
            strokeWidth = 3.5f, cap = StrokeCap.Round)
        drawLine(palette.onSky, center, Offset(center.x + r * 0.45f, center.y + r * 0.2f),
            strokeWidth = 3.5f, cap = StrokeCap.Round)
        drawCircle(palette.accent, 3.5f, center)
    }
}

/** فحص المنبه: مؤشر جاهزية، كل بند عنوان + سطر + زر إصلاح، وتجربة دقيقة. */
@Composable
fun HealthCard(palette: Palette) {
    val ctx = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) refresh++
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    @Suppress("UNUSED_EXPRESSION") refresh

    data class Item(val title: String, val sub: String, val ok: Boolean, val fix: () -> Unit)
    val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
    val items = mutableListOf(
        Item(
            "صلاحية الإشعارات", "تنبيه الرنين وتأكيد الصحوة",
            if (Build.VERSION.SDK_INT >= 33)
                ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED else true
        ) {
            if (Build.VERSION.SDK_INT >= 33 && ctx is android.app.Activity)
                ctx.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 8001)
        },
        Item("المنبهات الدقيقة", "يرن في وقته بالضبط", Scheduler.canExact(ctx)) {
            if (Build.VERSION.SDK_INT >= 31) runCatching {
                ctx.startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:${ctx.packageName}"))
                )
            }.onFailure {
                runCatching {
                    ctx.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${ctx.packageName}"))
                    )
                }
            }
        },
        Item(
            "استثناء البطارية", "حتى لا يُقفل التطبيق بالليل",
            pm.isIgnoringBatteryOptimizations(ctx.packageName)
        ) {
            runCatching {
                ctx.startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${ctx.packageName}"))
                )
            }.onFailure {
                runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
        },
        Item(
            "الشاشة الكاملة عند الرنين", "شاشة الرنين فوق القفل",
            if (Build.VERSION.SDK_INT >= 34) nm.canUseFullScreenIntent() else true
        ) {
            if (Build.VERSION.SDK_INT >= 34) runCatching {
                ctx.startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:${ctx.packageName}"))
                )
            }.onFailure {
                runCatching {
                    ctx.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${ctx.packageName}"))
                    )
                }
            }
        }
    )
    val alarms = Store.loadAlarms(ctx)
    if (alarms.any { it.enabled && (it.task == TaskType.QR || it.wheel) }) {
        items.add(
            Item(
                "الكاميرا لمهمة QR", "مسح رمز المطبخ أو الحمام",
                ctx.checkSelfPermission(Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
            ) {
                if (ctx is android.app.Activity)
                    ctx.requestPermissions(arrayOf(Manifest.permission.CAMERA), 8002)
            }
        )
    }
    if (Build.VERSION.SDK_INT >= 29 &&
        alarms.any { it.enabled && (it.task == TaskType.STEPS || it.wheel) }) {
        items.add(
            Item(
                "النشاط البدني لتحدي المشي", "عدّ خطواتك عند الرنين",
                ctx.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) ==
                    PackageManager.PERMISSION_GRANTED
            ) {
                if (ctx is android.app.Activity)
                    ctx.requestPermissions(arrayOf(Manifest.permission.ACTIVITY_RECOGNITION), 8003)
            }
        )
    }
    val ready = items.count { it.ok }

    SoftCard(palette) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { ready / items.size.toFloat() },
                    color = palette.accent, trackColor = palette.onSky.copy(alpha = 0.15f),
                    strokeWidth = 7.dp, modifier = Modifier.size(76.dp)
                )
                Text("${ready * 100 / items.size}٪",
                    style = MaterialTheme.typography.titleLarge, color = palette.onSky)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.HealthAndSafety, null, tint = palette.accent,
                        modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("فحص المنبه", style = MaterialTheme.typography.titleLarge,
                        color = palette.onSky)
                }
                Text(
                    if (ready == items.size) "كل شيء جاهز، نام مطمئن"
                    else "باقي ${items.size - ready} للجاهزية الكاملة",
                    style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        items.forEach { item ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (item.ok) Icons.Filled.CheckCircle else Icons.Filled.Notifications,
                    null,
                    tint = if (item.ok) palette.accent else Color(0xFFFF6B6B),
                    modifier = Modifier.size(23.dp)
                )
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium,
                        color = palette.onSky)
                    Text(item.sub, style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSkyMuted)
                }
                if (!item.ok) {
                    Button(
                        onClick = { item.fix(); refresh++ },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("إصلاح") }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("على سامسونج: تأكد أن التطبيق مو في «التطبيقات النائمة».",
            style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
        Spacer(Modifier.height(12.dp))
        PrimaryBtn(palette, "تجربة كاملة: منبه يرن بعد دقيقة", Icons.Filled.Timer) {
            val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, 1) }
            val test = AlarmItem(
                id = System.currentTimeMillis() + 555,
                hour = cal.get(Calendar.HOUR_OF_DAY), minute = cal.get(Calendar.MINUTE),
                label = "تجربة فحص المنبه", icon = "alarm", daysMask = 0, enabled = true
            )
            Store.upsert(ctx, test)
            Scheduler.schedule(ctx, test)
            Toast.makeText(
                ctx, "بيرن بعد دقيقة بنفس مسار الرنين الحقيقي، اقفل الشاشة",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}

// ===== شاشة الأدوات: قيلولة ومؤقّت وساعة إيقاف =====

/** حالة الأدوات تبقى حيّة أثناء التنقل بين الصفحات. */
object ToolsState {
    var timerEndAt by mutableLongStateOf(0L)
    var timerTotalMs by mutableLongStateOf(0L)
    var timerLeftMs by mutableLongStateOf(0L)
    var timerLabel by mutableStateOf("00:00")
    var napEndAt by mutableLongStateOf(0L)
    var napLabel by mutableStateOf("")
    var swTargetMs by mutableLongStateOf(0L)
    var swTargetFired = false
    var swRunning by mutableStateOf(false)
    var swStart = 0L
    var swAccum by mutableLongStateOf(0L)
    val laps = mutableStateListOf<String>()

    fun tick(ctx: Context) {
        if (timerEndAt > 0) {
            val left = timerEndAt - System.currentTimeMillis()
            if (left <= 0) {
                timerEndAt = 0; timerLeftMs = 0
                timerLabel = "انتهى المؤقّت"
                Effects.previewMelody(ctx, Melody.BELL)
                Effects.previewVibrate(ctx, VibratePattern.STRONG)
                Notify.info(ctx, "انتهى المؤقّت", "خلص وقتك يا بطل")
            } else {
                timerLeftMs = left
                timerLabel = fmtDuration(left)
            }
        }
        if (napEndAt > 0 && System.currentTimeMillis() >= napEndAt) {
            napEndAt = 0; napLabel = ""
        }
    }

    fun swElapsed(): Long =
        swAccum + if (swRunning) SystemClock.elapsedRealtime() - swStart else 0L

    fun swText(): String {
        val e = swElapsed(); val s = e / 1000
        return if (s >= 3600) String.format("%d:%02d:%02d.%d", s / 3600, (s % 3600) / 60, s % 60, (e % 1000) / 100)
        else String.format("%02d:%02d.%d", s / 60, s % 60, (e % 1000) / 100)
    }

    fun fmtDuration(ms: Long): String {
        val s = (ms + 999) / 1000
        return if (s >= 3600) String.format("%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
        else String.format("%02d:%02d", s / 60, s % 60)
    }
}

enum class CompanionMode { IDLE, RUN, SLEEP }

/**
 * الرفيق يتفاعل مع الأداة: يجري مع المؤقّت وساعة الإيقاف، وينام على سرير
 * مع القيلولة. الحركة خطوات 120ms داخل هذا المكوّن الصغير فقط،
 * فلا إعادة تركيب للقائمة ولا تقطيع تمرير.
 */
@Composable
private fun ToolsCompanion(palette: Palette, mode: CompanionMode, animationsOn: Boolean, caption: String) {
    val ctx = LocalContext.current
    val pts = remember { Store.int(ctx, "companion_points", 0) }
    var phase by remember { mutableFloatStateOf(0f) }
    if (animationsOn && mode != CompanionMode.IDLE)
        androidx.compose.runtime.LaunchedEffect(mode) {
            var t = 0f
            while (true) { kotlinx.coroutines.delay(90); t += 0.09f; phase = t }
        }
    Row(
        Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(width = 170.dp, height = 118.dp), contentAlignment = Alignment.BottomCenter) {
            val run = mode == CompanionMode.RUN
            val sleep = mode == CompanionMode.SLEEP
            val stride = if (run && animationsOn) sin(phase * 10f) else 0f
            val bounce = if (run && animationsOn) -kotlin.math.abs(cos(phase * 10f)) * 9f else 0f
            val breathe = if (sleep && animationsOn) sin(phase * 2.0f) * 1.6f else 0f
            // الطبقة الخلفية: أرض وغبار للجري، هيكل سرير للنوم
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val h = size.height
                if (run) {
                    // أرض تتحرك تحت قدميه
                    val groundY = h * 0.96f
                    drawLine(palette.onSkyMuted.copy(alpha = 0.5f), Offset(0f, groundY),
                        Offset(w, groundY), strokeWidth = 3f, cap = StrokeCap.Round)
                    val shift = if (animationsOn) (phase * w * 0.55f) % (w * 0.18f) else 0f
                    var gx = -shift
                    while (gx < w) {
                        drawLine(palette.accent.copy(alpha = 0.55f),
                            Offset(gx, groundY + h * 0.025f), Offset(gx + w * 0.07f, groundY + h * 0.025f),
                            strokeWidth = 3.5f, cap = StrokeCap.Round)
                        gx += w * 0.18f
                    }
                    // أرجل بركب تنثني بالتناوب + حذاء
                    listOf(-1f, 1f).forEach { side ->
                        val sw = stride * side
                        val hip = Offset(w * 0.52f + side * w * 0.045f, h * 0.72f + bounce)
                        val knee = Offset(hip.x + sw * w * 0.13f, h * 0.84f + bounce * 0.4f -
                            kotlin.math.max(0f, -sw) * h * 0.05f)
                        val foot = Offset(knee.x - sw * w * 0.10f + w * 0.03f,
                            h * 0.955f - kotlin.math.max(0f, sw) * h * 0.07f)
                        drawLine(palette.primary, hip, knee, strokeWidth = w * 0.038f, cap = StrokeCap.Round)
                        drawLine(palette.primary, knee, foot, strokeWidth = w * 0.034f, cap = StrokeCap.Round)
                        drawRoundRect(palette.accent,
                            topLeft = Offset(foot.x - w * 0.015f, foot.y - h * 0.022f),
                            size = Size(w * 0.085f, h * 0.032f),
                            cornerRadius = CornerRadius(w * 0.016f, w * 0.016f))
                    }
                    // ذراعان تتأرجحان عكس الأرجل
                    listOf(-1f, 1f).forEach { side ->
                        val sw = -stride * side
                        val shoulder = Offset(w * 0.52f + side * w * 0.16f, h * 0.46f + bounce)
                        val elbow = Offset(shoulder.x + sw * w * 0.09f, h * 0.58f + bounce)
                        val hand = Offset(elbow.x + w * 0.045f, h * 0.50f + bounce - kotlin.math.abs(sw) * h * 0.03f)
                        drawLine(palette.accent, shoulder, elbow, strokeWidth = w * 0.032f, cap = StrokeCap.Round)
                        drawLine(palette.accent, elbow, hand, strokeWidth = w * 0.030f, cap = StrokeCap.Round)
                        drawCircle(palette.accent, w * 0.024f, hand)
                    }
                    // خطوط سرعة وغبار خلفه
                    for (i in 0 until 3) {
                        val y = h * (0.30f + i * 0.17f)
                        val len = w * (0.10f + 0.06f * ((phase * 2.2f + i * 0.37f) % 1f))
                        drawLine(palette.accent.copy(alpha = 0.5f),
                            Offset(w * 0.02f, y), Offset(w * 0.02f + len, y),
                            strokeWidth = w * 0.018f, cap = StrokeCap.Round)
                    }
                    val dust = if (animationsOn) (phase * 2.5f) % 1f else 0.5f
                    drawCircle(palette.onSkyMuted.copy(alpha = 0.30f * (1f - dust)),
                        w * (0.025f + dust * 0.035f), Offset(w * (0.34f - dust * 0.10f), h * 0.93f))
                } else if (sleep) {
                    // هيكل سرير: لوح رأس وفرشة وأرجل
                    drawRoundRect(palette.primary.copy(alpha = 0.9f),
                        topLeft = Offset(w * 0.04f, h * 0.34f), size = Size(w * 0.07f, h * 0.52f),
                        cornerRadius = CornerRadius(w * 0.03f, w * 0.03f))
                    drawRoundRect(palette.primary.copy(alpha = 0.65f),
                        topLeft = Offset(w * 0.90f, h * 0.58f), size = Size(w * 0.06f, h * 0.28f),
                        cornerRadius = CornerRadius(w * 0.03f, w * 0.03f))
                    drawRoundRect(Color.White.copy(alpha = 0.92f),
                        topLeft = Offset(w * 0.08f, h * 0.72f), size = Size(w * 0.86f, h * 0.13f),
                        cornerRadius = CornerRadius(w * 0.05f, w * 0.05f))
                    // وسادة تحت رأسه
                    drawRoundRect(Color.White,
                        topLeft = Offset(w * 0.10f, h * 0.60f), size = Size(w * 0.30f, h * 0.15f),
                        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f))
                    listOf(w * 0.13f, w * 0.88f).forEach { x ->
                        drawLine(palette.primary, Offset(x, h * 0.85f), Offset(x, h * 0.98f),
                            strokeWidth = w * 0.03f, cap = StrokeCap.Round)
                    }
                }
            }
            // الرفيق نفسه: مائل للأمام وهو يجري، مستلقٍ على الوسادة وهو نايم
            CompanionAvatar(palette, pts, animationsOn,
                Modifier
                    .size(if (sleep) 84.dp else 92.dp)
                    .align(if (sleep) Alignment.BottomStart else Alignment.BottomCenter)
                    .offset(
                        x = if (sleep) 26.dp else 6.dp,
                        y = (bounce + breathe - if (sleep) 30f else 26f).dp)
                    .graphicsLayer {
                        rotationZ = when {
                            run -> -7f
                            sleep -> -82f
                            else -> 0f
                        }
                    })
            // بطانية فوق جسمه وهو نايم (فوق الرفيق لا تحته)
            if (sleep) Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val h = size.height
                val lift = breathe * 0.6f
                val blanket = Path().apply {
                    moveTo(w * 0.40f, h * 0.86f)
                    quadraticBezierTo(w * 0.44f, h * (0.62f) + lift, w * 0.62f, h * 0.64f + lift)
                    quadraticBezierTo(w * 0.82f, h * 0.62f + lift, w * 0.93f, h * 0.72f)
                    lineTo(w * 0.93f, h * 0.86f)
                    close()
                }
                drawPath(blanket, palette.accent.copy(alpha = 0.92f))
                drawPath(blanket, palette.primary.copy(alpha = 0.35f),
                    style = Stroke(w * 0.012f))
                // طيّة البطانية
                drawLine(Color.White.copy(alpha = 0.55f),
                    Offset(w * 0.46f, h * 0.70f + lift), Offset(w * 0.88f, h * 0.72f + lift),
                    strokeWidth = w * 0.014f, cap = StrokeCap.Round)
                // نجوم صغيرة فوق السرير
                listOf(0.62f to 0.18f, 0.80f to 0.30f, 0.48f to 0.08f).forEach { (x, y) ->
                    drawCircle(palette.accent.copy(alpha = 0.8f), w * 0.014f, Offset(w * x, h * y))
                }
            }
            if (sleep) {
                // فقاعة من أنفه تكبر وتصغر مع إيقاع تنفسه نفسه
                Canvas(Modifier.fillMaxSize()) {
                    val w = size.width; val h = size.height
                    val breath01 = if (animationsOn) (sin(phase * 2.0f) + 1f) / 2f else 0.55f
                    val radius = w * (0.030f + breath01 * 0.045f)
                    val center = Offset(w * 0.49f, h * 0.34f - breath01 * h * 0.035f)
                    drawCircle(Color.White.copy(alpha = 0.16f + breath01 * 0.10f), radius, center)
                    drawCircle(palette.accent.copy(alpha = 0.75f), radius, center,
                        style = Stroke(w * 0.012f))
                    drawCircle(Color.White.copy(alpha = 0.85f), radius * 0.22f,
                        Offset(center.x - radius * 0.34f, center.y - radius * 0.36f))
                }
                val z = if (animationsOn) (phase % 2.4f) / 2.4f else 0.4f
                Text("Z", style = MaterialTheme.typography.headlineMedium, color = palette.accent,
                    modifier = Modifier.align(Alignment.TopStart)
                        .offset(x = 34.dp, y = (16 - z * 14).dp))
                Text("z", style = MaterialTheme.typography.titleLarge,
                    color = palette.accent.copy(alpha = 0.7f),
                    modifier = Modifier.align(Alignment.TopStart)
                        .offset(x = 58.dp, y = (34 - z * 10).dp))
                Text("z", style = MaterialTheme.typography.titleMedium,
                    color = palette.accent.copy(alpha = 0.45f),
                    modifier = Modifier.align(Alignment.TopStart)
                        .offset(x = 76.dp, y = (48 - z * 8).dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(caption, style = MaterialTheme.typography.bodyMedium, color = palette.accent,
            modifier = Modifier.weight(1f))
    }
}

/** مدة مخصصة بالساعات والدقائق والثواني من عند موسى. */
@Composable
private fun CustomDurationRow(palette: Palette, buttonText: String, onStart: (Long) -> Unit) {
    var hh by remember { mutableStateOf("") }
    var mm by remember { mutableStateOf("") }
    var ss by remember { mutableStateOf("") }
    @Composable
    fun Field(v: String, label: String, onV: (String) -> Unit) {
        OutlinedTextField(
            value = v, onValueChange = { onV(it.filter { c -> c.isDigit() }.take(3)) },
            label = { Text(label) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(14.dp), colors = fieldColors(palette),
            modifier = Modifier.width(86.dp))
    }
    Text("أو مدة من عندك", style = MaterialTheme.typography.labelLarge,
        color = palette.onSkyMuted, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically) {
        Field(ss, "ثواني") { ss = it }
        Spacer(Modifier.width(8.dp))
        Field(mm, "دقائق") { mm = it }
        Spacer(Modifier.width(8.dp))
        Field(hh, "ساعات") { hh = it }
    }
    Spacer(Modifier.height(8.dp))
    Button(
        onClick = {
            val total = ((hh.toLongOrNull() ?: 0) * 3600 +
                (mm.toLongOrNull() ?: 0) * 60 + (ss.toLongOrNull() ?: 0)) * 1000
            if (total > 0) onStart(total)
        },
        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp)
    ) { Text(buttonText, color = Color.White, maxLines = 1) }
}

@Composable
private fun RingDial(palette: Palette, progress: Float, label: String, sub: String) {
    Box(Modifier.size(216.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.055f
            val inset = stroke
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            // علامات دقائق حول الحلقة
            for (i in 0 until 60) {
                val a = i * PI / 30
                val r1 = size.minDimension / 2 - inset * 0.15f
                val r2 = r1 - if (i % 5 == 0) stroke * 0.85f else stroke * 0.45f
                drawLine(palette.onSkyMuted.copy(alpha = if (i % 5 == 0) 0.75f else 0.35f),
                    Offset(center.x + sin(a).toFloat() * r1, center.y - cos(a).toFloat() * r1),
                    Offset(center.x + sin(a).toFloat() * r2, center.y - cos(a).toFloat() * r2),
                    strokeWidth = if (i % 5 == 0) 3.5f else 2f, cap = StrokeCap.Round)
            }
            drawArc(palette.onSky.copy(alpha = 0.14f), -90f, 360f, false,
                topLeft = Offset(inset, inset), size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round))
            val sweep = progress.coerceIn(0f, 1f) * 360f
            if (sweep > 0.5f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(palette.primary, palette.accent, palette.primary)),
                    startAngle = -90f, sweepAngle = sweep, useCenter = false,
                    topLeft = Offset(inset, inset), size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round))
                val endA = (-90f + sweep) * PI / 180
                val r = size.minDimension / 2 - inset
                drawCircle(Color.White, stroke * 0.42f,
                    Offset(center.x + cos(endA).toFloat() * r, center.y + sin(endA).toFloat() * r))
                drawCircle(palette.accent, stroke * 0.30f,
                    Offset(center.x + cos(endA).toFloat() * r, center.y + sin(endA).toFloat() * r))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.displayLarge.copy(fontSize = 44.sp),
                color = palette.onSky, textAlign = TextAlign.Center, maxLines = 1)
            if (sub.isNotEmpty())
                Text(sub, style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
        }
    }
}

/** صفحة الأدوات الرئيسية: قيلولة ومؤقّت وساعة إيقاف، تبويب في الشريط السفلي. */
@Composable
fun ToolsPage(palette: Palette, animationsOn: Boolean) {
    val ctx = LocalContext.current
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { PageTitle(palette, Icons.Filled.Timer, "الأدوات", "قيلولة ومؤقّت وساعة إيقاف") }

        item {
            SoftCard(palette) {
                CardHead(palette, Icons.Filled.Hotel, "قيلولة سريعة", "منبه بعد مدة تختارها")
                Spacer(Modifier.height(8.dp))
                val napping = ToolsState.napEndAt > System.currentTimeMillis()
                ToolsCompanion(palette,
                    if (napping) CompanionMode.SLEEP else CompanionMode.IDLE, animationsOn,
                    if (napping) "رفيقك نايم معك… يصحى ${ToolsState.napLabel} ويوقّظك"
                    else "اختر مدة وأنام معك، وأصحى أوقّظك")
                Spacer(Modifier.height(10.dp))
                WrapChips(
                    palette,
                    listOf("10 دقائق", "20 دقيقة", "30 دقيقة", "45 دقيقة", "90 دقيقة"),
                    selected = { false }
                ) { i ->
                    val minutes = listOf(10, 20, 30, 45, 90)[i]
                    val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, minutes) }
                    val nap = AlarmItem(
                        id = System.currentTimeMillis(),
                        hour = cal.get(Calendar.HOUR_OF_DAY),
                        minute = cal.get(Calendar.MINUTE),
                        label = "قيلولة $minutes دقيقة", icon = "alarm", daysMask = 0,
                        task = TaskType.NONE, torch = TorchMode.PULSE,
                        melody = Melody.BIRDS
                    )
                    Store.upsert(ctx, nap)
                    Scheduler.schedule(ctx, nap)
                    ToolsState.napEndAt = cal.timeInMillis
                    ToolsState.napLabel = fmtTime(nap.hour, nap.minute)
                    Toast.makeText(
                        ctx,
                        "قيلولة $minutes دقيقة، تصحى ${fmtTime(nap.hour, nap.minute)}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

        item {
            SoftCard(palette) {
                CardHead(palette, Icons.Filled.Timer, "المؤقّت", "تنبيه صوتي واهتزاز عند الانتهاء")
                Spacer(Modifier.height(8.dp))
                val running = ToolsState.timerEndAt > 0
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    RingDial(palette,
                        progress = if (ToolsState.timerTotalMs > 0)
                            ToolsState.timerLeftMs.toFloat() / ToolsState.timerTotalMs else 0f,
                        label = ToolsState.timerLabel,
                        sub = if (running) "رفيقك يجري مع الوقت" else "اختر مدة ويبدأ الجري")
                }
                ToolsCompanion(palette,
                    if (running) CompanionMode.RUN else CompanionMode.IDLE, animationsOn,
                    if (running) "أجري معك لين يخلص المؤقّت!" else "جاهز أجري معك")
                Spacer(Modifier.height(10.dp))
                WrapChips(
                    palette,
                    listOf("دقيقة", "5 دقائق", "10 دقائق", "25 دقيقة", "إيقاف"),
                    selected = { false }
                ) { i ->
                    if (i == 4) {
                        ToolsState.timerEndAt = 0; ToolsState.timerLeftMs = 0
                        ToolsState.timerTotalMs = 0; ToolsState.timerLabel = "00:00"
                    } else {
                        val minutes = listOf(1, 5, 10, 25)[i]
                        ToolsState.timerTotalMs = minutes * 60000L
                        ToolsState.timerLeftMs = ToolsState.timerTotalMs
                        ToolsState.timerEndAt =
                            System.currentTimeMillis() + minutes * 60000L
                        ToolsState.timerLabel = ToolsState.fmtDuration(ToolsState.timerTotalMs)
                        Toast.makeText(ctx, "بدأ المؤقّت", Toast.LENGTH_SHORT).show()
                    }
                }
                Spacer(Modifier.height(12.dp))
                CustomDurationRow(palette, "ابدأ مؤقّتًا بمدتي") { total ->
                    ToolsState.timerTotalMs = total
                    ToolsState.timerLeftMs = total
                    ToolsState.timerEndAt = System.currentTimeMillis() + total
                    ToolsState.timerLabel = ToolsState.fmtDuration(total)
                    Toast.makeText(ctx, "بدأ المؤقّت ${ToolsState.fmtDuration(total)}",
                        Toast.LENGTH_SHORT).show()
                }
            }
        }

        item {
            SoftCard(palette) {
                CardHead(palette, Icons.Filled.Timer, "ساعة الإيقاف", "مع تسجيل لفات")
                Spacer(Modifier.height(8.dp))
                StopwatchDial(palette)
                ToolsCompanion(palette,
                    if (ToolsState.swRunning) CompanionMode.RUN else CompanionMode.IDLE,
                    animationsOn,
                    if (ToolsState.swRunning) "أجري! سجّل لفة ونشوف سرعتك" else "اضغط بدء وأجري معك")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (ToolsState.swRunning) {
                                ToolsState.swAccum +=
                                    SystemClock.elapsedRealtime() - ToolsState.swStart
                                ToolsState.swRunning = false
                            } else {
                                ToolsState.swStart = SystemClock.elapsedRealtime()
                                ToolsState.swRunning = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Icon(
                            if (ToolsState.swRunning) Icons.Filled.Pause
                            else Icons.Filled.PlayArrow, null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (ToolsState.swRunning) "إيقاف مؤقت" else "بدء", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            if (ToolsState.swElapsed() > 0)
                                ToolsState.laps.add(0, ToolsState.swText())
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary.copy(alpha = 0.35f)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) { Text("لفة", maxLines = 1) }
                    Button(
                        onClick = {
                            ToolsState.swRunning = false
                            ToolsState.swAccum = 0
                            ToolsState.swTargetMs = 0
                            ToolsState.swTargetFired = false
                            ToolsState.laps.clear()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary.copy(alpha = 0.35f)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(50.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Icon(Icons.Filled.Stop, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تصفير", maxLines = 1, softWrap = false)
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (ToolsState.swTargetMs > 0)
                    Text("هدفك: ${ToolsState.fmtDuration(ToolsState.swTargetMs)} — بنبّهك إذا وصلته",
                        style = MaterialTheme.typography.bodyMedium, color = palette.accent,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                CustomDurationRow(palette, "حط هدفًا بمدتي وابدأ") { total ->
                    ToolsState.swTargetMs = total
                    ToolsState.swTargetFired = false
                    ToolsState.swAccum = 0
                    ToolsState.laps.clear()
                    ToolsState.swStart = SystemClock.elapsedRealtime()
                    ToolsState.swRunning = true
                    Toast.makeText(ctx, "بدأت ساعة الإيقاف، هدفك ${ToolsState.fmtDuration(total)}",
                        Toast.LENGTH_SHORT).show()
                }
                ToolsState.laps.forEachIndexed { i, lap ->
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("لفة ${ToolsState.laps.size - i}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onSkyMuted, modifier = Modifier.weight(1f))
                        Text(lap, style = MaterialTheme.typography.titleMedium,
                            color = palette.onSky)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

/** حلقة ساعة الإيقاف وحدها تنبض كل 50ms أثناء التشغيل فقط، وتدور كل دقيقة. */
@Composable
private fun StopwatchDial(palette: Palette) {
    var tick by remember { mutableLongStateOf(0L) }
    androidx.compose.runtime.LaunchedEffect(ToolsState.swRunning) {
        while (ToolsState.swRunning) {
            tick = SystemClock.elapsedRealtime()
            kotlinx.coroutines.delay(50)
        }
    }
    @Suppress("UNUSED_EXPRESSION") tick
    val ctx = LocalContext.current
    if (ToolsState.swTargetMs > 0 && !ToolsState.swTargetFired &&
        ToolsState.swElapsed() >= ToolsState.swTargetMs) {
        ToolsState.swTargetFired = true
        Effects.previewMelody(ctx, Melody.BELL)
        Effects.previewVibrate(ctx, VibratePattern.STRONG)
        Notify.info(ctx, "وصلت هدفك", "ساعة الإيقاف وصلت ${ToolsState.fmtDuration(ToolsState.swTargetMs)} يا بطل")
        Toast.makeText(ctx, "وصلت هدفك يا بطل!", Toast.LENGTH_LONG).show()
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        RingDial(palette,
            progress = if (ToolsState.swTargetMs > 0)
                (ToolsState.swElapsed().toFloat() / ToolsState.swTargetMs).coerceIn(0f, 1f)
                else (ToolsState.swElapsed() % 60000L) / 60000f,
            label = ToolsState.swText(),
            sub = if (ToolsState.swRunning) "الحلقة تدور كل دقيقة" else "")
    }
}

/** ساعة عقارب مرسومة للوقت الحالي (شكل الساعة من الإعدادات). */
@Composable
fun AnalogClockNow(palette: Palette, nowMs: Long, size: androidx.compose.ui.unit.Dp = 150.dp) {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val sec = cal.get(Calendar.SECOND)
    val min = cal.get(Calendar.MINUTE)
    val hour = cal.get(Calendar.HOUR)
    Canvas(Modifier.size(size)) {
        val r = this.size.minDimension / 2
        drawCircle(palette.card, r)
        drawCircle(palette.primary, r, style = Stroke(4f))
        for (i in 0 until 12) {
            val a = i * PI / 6
            val inner = if (i % 3 == 0) r * 0.80f else r * 0.88f
            drawLine(
                palette.onSkyMuted,
                Offset(center.x + sin(a).toFloat() * inner, center.y - cos(a).toFloat() * inner),
                Offset(center.x + sin(a).toFloat() * r * 0.94f, center.y - cos(a).toFloat() * r * 0.94f),
                strokeWidth = if (i % 3 == 0) 4f else 2.5f, cap = StrokeCap.Round
            )
        }
        fun hand(angleRad: Double, len: Float, color: Color, width: Float) {
            drawLine(
                color, center,
                Offset(center.x + sin(angleRad).toFloat() * len,
                    center.y - cos(angleRad).toFloat() * len),
                strokeWidth = width, cap = StrokeCap.Round
            )
        }
        hand((hour + min / 60.0) * PI / 6, r * 0.52f, palette.onSky, 7f)
        hand((min + sec / 60.0) * PI / 30, r * 0.76f, palette.onSky, 5f)
        hand(sec * PI / 30, r * 0.84f, palette.accent, 2.5f)
        drawCircle(palette.accent, 6f, center)
    }
}

fun clockWords(nowMs: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val hoursAr = listOf(
        "الثانية عشرة", "الواحدة", "الثانية", "الثالثة", "الرابعة", "الخامسة",
        "السادسة", "السابعة", "الثامنة", "التاسعة", "العاشرة", "الحادية عشرة"
    )
    val m = cal.get(Calendar.MINUTE)
    return "الساعة ${hoursAr[cal.get(Calendar.HOUR)]}" +
        if (m == 0) " تمامًا" else " و$m دقيقة"
}

// ===== إدارة الأذكار والموقع والمواقيت =====

@Composable
fun AdhkarManagerCard(palette: Palette) {
    val ctx = LocalContext.current
    var mode by remember { mutableStateOf("morning") }
    var version by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    var expandedId by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var newText by remember { mutableStateOf("") }
    var newCount by remember { mutableIntStateOf(1) }
    @Suppress("UNUSED_EXPRESSION") version
    val all = AdhkarStore.list(ctx, mode)
    val items = if (query.isBlank()) all else all.filter {
        it.title(mode).contains(query.trim()) || it.text(mode).contains(query.trim())
    }
    SoftCard(palette) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                CardHead(palette, Icons.Filled.Spa, "أذكار الصباح والمساء", AdhkarStore.SOURCE)
            }
            IconButton(onClick = { editing = !editing }) {
                Icon(if (editing) Icons.Filled.Done else Icons.Filled.Edit,
                    if (editing) "إنهاء التعديل" else "تعديل القائمة",
                    tint = palette.accent, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        WrapChips(palette, listOf("الصباح", "المساء"),
            selected = { (it == 0) == (mode == "morning") }) { i ->
            mode = if (i == 0) "morning" else "evening"; expandedId = null
        }
        Spacer(Modifier.height(8.dp))
        WrapChips(palette, listOf("المجموعة الكاملة", "مختصرة"),
            selected = { (it == 1) == AdhkarStore.isShort(ctx) }) { i ->
            AdhkarStore.setShort(ctx, i == 1); version++
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = query, onValueChange = { query = it },
            placeholder = { Text("ابحث في الأذكار…") }, singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = palette.onSkyMuted) },
            trailingIcon = if (query.isEmpty()) null else ({
                IconButton(onClick = { query = "" }) {
                    Icon(Icons.Filled.Close, "مسح البحث", tint = palette.onSkyMuted)
                }
            }),
            shape = RoundedCornerShape(16.dp), colors = fieldColors(palette),
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Text("${items.size} ذكرًا • اضغط الذكر لعرضه كاملًا",
            style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
        items.forEachIndexed { index, item ->
            val expanded = expandedId == item.id
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(palette.primary.copy(alpha = 0.10f))
                .bounceClick { expandedId = if (expanded) null else item.id }
                .padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(30.dp).clip(CircleShape)
                        .background(palette.primary.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center) {
                        Text("${index + 1}", style = MaterialTheme.typography.labelLarge,
                            color = palette.accent)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(item.title(mode) + if (item.custom) " (خاص)" else "",
                        style = MaterialTheme.typography.titleMedium, color = palette.onSky,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.clip(RoundedCornerShape(50))
                        .background(palette.accent.copy(alpha = 0.18f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("×${item.repeat}", style = MaterialTheme.typography.labelLarge,
                            color = palette.accent)
                    }
                    Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        if (expanded) "طي الذكر" else "عرض الذكر كاملًا",
                        tint = palette.onSkyMuted, modifier = Modifier.size(20.dp))
                }
                if (expanded) {
                    Spacer(Modifier.height(10.dp))
                    Text(item.text(mode), style = MaterialTheme.typography.bodyLarge,
                        color = palette.onSky)
                }
                if (editing) {
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { AdhkarStore.move(ctx, mode, item.id, -1); version++ },
                            enabled = index > 0) {
                            Icon(Icons.Filled.KeyboardArrowUp, "تقديم",
                                tint = palette.onSkyMuted, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { AdhkarStore.move(ctx, mode, item.id, 1); version++ },
                            enabled = index < items.lastIndex) {
                            Icon(Icons.Filled.KeyboardArrowDown, "تأخير",
                                tint = palette.onSkyMuted, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = {
                            AdhkarStore.setCount(ctx, mode, item.id,
                                (item.repeat - 1).coerceAtLeast(1)); version++
                        }) {
                            Icon(Icons.Filled.Remove, "إنقاص العدد",
                                tint = palette.accent, modifier = Modifier.size(20.dp))
                        }
                        Text("العدد ${item.repeat}",
                            style = MaterialTheme.typography.labelLarge, color = palette.accent)
                        IconButton(onClick = {
                            AdhkarStore.setCount(ctx, mode, item.id, item.repeat + 1); version++
                        }) {
                            Icon(Icons.Filled.Add, "زيادة العدد",
                                tint = palette.accent, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = {
                            if (item.custom) AdhkarStore.deleteCustom(ctx, item.id)
                            else AdhkarStore.hide(ctx, item.id)
                            version++
                        }) {
                            Icon(Icons.Filled.Delete, "حذف من قائمتك",
                                tint = Color(0xFFFF6B6B), modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
        if (items.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("لا نتائج، جرّب كلمة أخرى.",
                style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
        }
        if (editing) {
            Spacer(Modifier.height(12.dp))
            if (AdhkarStore.hiddenCount(ctx) > 0) {
                PrimaryBtn(palette, "استرجاع المحذوفة (${AdhkarStore.hiddenCount(ctx)})",
                    Icons.Filled.Refresh) { AdhkarStore.restoreHidden(ctx); version++ }
                Spacer(Modifier.height(10.dp))
            }
            OutlinedTextField(value = newText, onValueChange = { newText = it },
                placeholder = { Text("ذكر خاص تضيفه بنفسك…") },
                shape = RoundedCornerShape(16.dp), colors = fieldColors(palette),
                modifier = Modifier.fillMaxWidth())
            SliderRow(palette, "عدد الذكر الخاص", "$newCount", newCount, 1, 100) {
                newCount = it
            }
            PrimaryBtn(palette, "إضافة الذكر الخاص", Icons.Filled.Check) {
                if (newText.isNotBlank()) {
                    AdhkarStore.addCustom(ctx, newText.trim(), newCount, mode)
                    newText = ""; version++
                }
            }
        }
    }
}

@Composable
fun LiveInfoCard(palette: Palette, onWeatherRefresh: () -> Unit) {
    val ctx = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    var lat by remember { mutableStateOf(Store.str(ctx, "manual_lat")) }
    var lon by remember { mutableStateOf(Store.str(ctx, "manual_lon")) }
    @Suppress("UNUSED_EXPRESSION") version
    val weather = LiveData.cachedWeather(ctx)
    val today = PrayerTimes.cachedDay(ctx, 0)
    SoftCard(palette) {
        CardHead(palette, Icons.Filled.Waves, "الطقس ومواقيت الصلاة",
            "Open-Meteo وAladhan، بلا مفتاح")
        Spacer(Modifier.height(8.dp))
        Text((weather?.summary() ?: "الطقس غير محمّل بعد") + " • " + LiveData.hijriToday(),
            style = MaterialTheme.typography.titleMedium, color = palette.onSky)
        if (today.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(PrayerTimes.names.joinToString("  •  ") { (k, label) ->
                val t = today[k]
                if (t == null) label else {
                    val c = Calendar.getInstance().apply { timeInMillis = t }
                    "$label ${fmtTime(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))}"
                }
            }, style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
        }
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryBtn(palette, "تحديث الطقس والمواقيت", Icons.Filled.Refresh) {
                onWeatherRefresh()
                PrayerTimes.refresh(ctx) { version++ }
            }
            PrimaryBtn(palette, "استخدام الموقع التقريبي", Icons.Filled.Check) {
                if (ctx is android.app.Activity) ctx.requestPermissions(
                    arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), 8004)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = lat, onValueChange = { lat = it },
                placeholder = { Text("خط العرض") }, singleLine = true,
                shape = RoundedCornerShape(16.dp), colors = fieldColors(palette),
                modifier = Modifier.weight(1f))
            OutlinedTextField(value = lon, onValueChange = { lon = it },
                placeholder = { Text("خط الطول") }, singleLine = true,
                shape = RoundedCornerShape(16.dp), colors = fieldColors(palette),
                modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        PrimaryBtn(palette, "حفظ الموقع اليدوي", Icons.Filled.Save) {
            Store.setStr(ctx, "manual_lat", lat.trim()); Store.setStr(ctx, "manual_lon", lon.trim())
            onWeatherRefresh(); PrayerTimes.refresh(ctx) { version++ }
            Toast.makeText(ctx, "حُفظ الموقع اليدوي", Toast.LENGTH_SHORT).show()
        }
        Text("بدون إذن أو موقع يدوي: الرياض افتراضيًا.",
            style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
    }
}

@Composable
fun CollapsibleCard(palette: Palette, icon: ImageVector, title: String, sub: String = "",
                    initiallyOpen: Boolean = false, content: @Composable () -> Unit) {
    var open by remember(title) { mutableStateOf(initiallyOpen) }
    SoftCard(palette) {
        Row(Modifier.fillMaxWidth().bounceClick { open = !open },
            verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(22.dp)) // يوازن سهم الطي حتى يبقى العنوان في النص
            Box(Modifier.weight(1f)) { CardHead(palette, icon, title, sub) }
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                if (open) "طي القسم" else "فتح القسم", tint = palette.accent,
                modifier = Modifier.size(22.dp))
        }
        if (open) { Spacer(Modifier.height(12.dp)); content() }
    }
}
