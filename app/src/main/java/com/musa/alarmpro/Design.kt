package com.musa.alarmpro

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin


/** غيمة ناعمة حقيقية: قباب متداخلة بقاعدة مسطحة وطبقات شفافة، لا دوائر بيضاء. */
fun DrawScope.drawSoftCloud(cx: Float, cy: Float, scale: Float, color: Color, alpha: Float) {
    val u = scale
    // طبقة ظل ناعمة أسفل الغيمة
    drawOval(color.copy(alpha = alpha * 0.35f),
        topLeft = Offset(cx - u * 1.55f, cy - u * 0.28f), size = Size(u * 3.1f, u * 0.95f))
    // قباب الغيمة
    drawCircle(color.copy(alpha = alpha), u * 0.62f, Offset(cx - u * 0.85f, cy))
    drawCircle(color.copy(alpha = alpha), u * 0.85f, Offset(cx - u * 0.15f, cy - u * 0.38f))
    drawCircle(color.copy(alpha = alpha), u * 0.66f, Offset(cx + u * 0.62f, cy - u * 0.12f))
    drawCircle(color.copy(alpha = alpha * 0.9f), u * 0.48f, Offset(cx + u * 1.12f, cy + u * 0.08f))
    // قاعدة مسطحة تربط القباب
    drawRoundRect(color.copy(alpha = alpha),
        topLeft = Offset(cx - u * 1.45f, cy - u * 0.05f), size = Size(u * 2.9f, u * 0.62f),
        cornerRadius = CornerRadius(u * 0.31f, u * 0.31f))
    // لمعة علوية خفيفة
    drawCircle(Color.White.copy(alpha = alpha * 0.35f), u * 0.42f, Offset(cx - u * 0.35f, cy - u * 0.62f))
}

/** خط النظام العربي — ملفات الخط الثنائية لا تمر عبر أداة الرفع الحالية. */
val Tajawal = FontFamily.SansSerif

/** مرحلة اليوم: تدرّج السماء يتغير فجرًا وظهرًا ومغربًا وليلًا. */
enum class DayPhase(val label: String, val top: Color, val bottom: Color, val orb: Color, val isSun: Boolean, val dark: Boolean) {
    DAWN("فجر", Color(0xFF2B3A67), Color(0xFFF2A65A), Color(0xFFFFC46B), true, true),
    DAY("نهار", Color(0xFF7EC8E3), Color(0xFFE8F6FF), Color(0xFFFFD94D), true, false),
    DUSK("مغرب", Color(0xFF3B2A5D), Color(0xFFE76F51), Color(0xFFFF9E5E), true, true),
    NIGHT("ليل", Color(0xFF070B1E), Color(0xFF1B2450), Color(0xFFF4F1DE), false, true);

    companion object {
        fun now(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): DayPhase = when (hour) {
            in 4..6 -> DAWN
            in 7..16 -> DAY
            in 17..19 -> DUSK
            else -> NIGHT
        }
    }
}

/** ألوان التصميم: لون أساسي واحد ولون تمييز واحد من الثيم المختار + سماء الوقت. */
enum class AppearanceMode(val label: String) {
    SKY("سماء حية"), THEME("الثيم"), GLASS("زجاجي"), NEON("نيون"), MINIMAL("هادئ")
}
enum class BgMode(val label: String) { THEME("حسب الثيم"), WEATHER_TIME("حسب الطقس والوقت") }
enum class WeatherKind(val label: String) { CLEAR("صحو"), CLOUDY("غيوم"), RAIN("مطر"), DUST("غبار"), UNKNOWN("الطقس") }

data class Palette(
    val phase: DayPhase,
    val primary: Color,
    val accent: Color,
    val onSky: Color,
    val onSkyMuted: Color,
    val card: Color,
    val cardBorder: Color,
    val sheet: Color, // خلفية صلبة معتمة للأوراق والحوارات وشاشة الرنين — لا تتأثر بسلايدر الشفافية
    val top: Color,
    val bottom: Color,
    val orb: Color,
    val dark: Boolean,
    val transparency: Float,
    val appearance: AppearanceMode,
    val weather: WeatherKind,
    val orbScale: Float = 1.0f,
    val bgStyle: BgStyle = BgStyle.STARS,
    val customBgUri: String = "",
    val particleDensity: Int = 60
)

@Composable
fun rememberPalette(
    theme: AlarmTheme, phase: DayPhase,
    bgMode: BgMode = BgMode.WEATHER_TIME,
    weather: WeatherKind = WeatherKind.UNKNOWN,
    transparency: Float = 0.80f,
    appearance: AppearanceMode = AppearanceMode.SKY, orbScale: Float = 1.0f,
    bgStyle: BgStyle = BgStyle.STARS, customBgUri: String = "", particleDensity: Int = 60
): Palette = remember(theme.id, theme.accent, theme.accent2, phase, bgMode, weather, transparency, appearance, orbScale, bgStyle, customBgUri, particleDensity) {
    val useSky = bgMode == BgMode.WEATHER_TIME || appearance == AppearanceMode.SKY
    var top = if (useSky) phase.top else Color(theme.bg1)
    var bottom = if (useSky) phase.bottom else Color(theme.bg2)
    if (useSky) when (weather) {
        WeatherKind.CLOUDY -> { top = Color(0xFF46566B); bottom = Color(0xFF8FA3B8) }
        WeatherKind.RAIN -> { top = Color(0xFF1D2B3A); bottom = Color(0xFF3E5C76) }
        WeatherKind.DUST -> { top = Color(0xFF6B4A2F); bottom = Color(0xFFC99A5B) }
        else -> {}
    }
    if (appearance == AppearanceMode.MINIMAL) { top = Color(theme.bg1); bottom = Color(theme.bg1) }
    val dark = appearance != AppearanceMode.MINIMAL && (if (useSky) phase.dark else theme.text == android.graphics.Color.WHITE)
    val onSky = if (dark) Color.White else Color(0xFF14213D)
    val alpha = transparency.coerceIn(0.40f, 0.95f)
    // نهارًا: بطاقات فاتحة شبه بيضاء بنص كحلي واضح — لا كحلي على رمادي
    val cardBase = when {
        !dark -> Color.White
        appearance == AppearanceMode.GLASS || appearance == AppearanceMode.SKY -> onSky
        else -> Color(theme.card)
    }
    Palette(
        phase = phase, primary = Color(theme.accent), accent = Color(theme.accent2),
        onSky = onSky, onSkyMuted = onSky.copy(alpha = 0.93f),
        card = cardBase.copy(alpha = if (appearance == AppearanceMode.NEON) 0.88f else alpha),
        cardBorder = if (appearance == AppearanceMode.NEON) Color(theme.accent).copy(alpha = 0.85f) else onSky.copy(alpha = if (dark) 0.38f else 0.22f),
        sheet = if (dark) Color(0xFF151D38) else Color(0xFFFFFFFF),
        top = top, bottom = bottom, orb = phase.orb, dark = dark,
        transparency = alpha, appearance = appearance, weather = weather, orbScale = orbScale.coerceIn(0.35f, 2.2f),
        bgStyle = bgStyle, customBgUri = customBgUri, particleDensity = particleDensity
    )
}

@Composable
fun AlarmComposeTheme(palette: Palette, content: @Composable () -> Unit) {
    val scheme = if (palette.dark) darkColorScheme(
        primary = palette.primary, secondary = palette.accent,
        onPrimary = Color.White, background = palette.top,
        surface = palette.sheet, surfaceContainer = palette.sheet,
        surfaceContainerHigh = palette.sheet, onSurface = palette.onSky,
        onBackground = palette.onSky
    ) else lightColorScheme(
        primary = palette.primary, secondary = palette.accent,
        onPrimary = Color.White, background = palette.bottom,
        surface = palette.sheet, surfaceContainer = palette.sheet,
        surfaceContainerHigh = palette.sheet, onSurface = palette.onSky,
        onBackground = palette.onSky
    )
    val type = Typography(
        displayLarge = TextStyle(fontFamily = Tajawal, fontWeight = FontWeight.ExtraBold, fontSize = 64.sp),
        headlineLarge = TextStyle(fontFamily = Tajawal, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp),
        headlineMedium = TextStyle(fontFamily = Tajawal, fontWeight = FontWeight.Bold, fontSize = 24.sp),
        titleLarge = TextStyle(fontFamily = Tajawal, fontWeight = FontWeight.Bold, fontSize = 20.sp),
        titleMedium = TextStyle(fontFamily = Tajawal, fontWeight = FontWeight.Bold, fontSize = 16.sp),
        bodyLarge = TextStyle(fontFamily = Tajawal, fontWeight = FontWeight.Normal, fontSize = 16.sp),
        bodyMedium = TextStyle(fontFamily = Tajawal, fontWeight = FontWeight.Normal, fontSize = 14.sp),
        labelLarge = TextStyle(fontFamily = Tajawal, fontWeight = FontWeight.Bold, fontSize = 14.sp),
        labelMedium = TextStyle(fontFamily = Tajawal, fontWeight = FontWeight.Medium, fontSize = 12.sp)
    )
    MaterialTheme(colorScheme = scheme, typography = type, content = content)
}


/**
 * سماء حية بطبقات رخيصة الأداء:
 * - طبقة ثابتة (تلال/غيوم/جسيمات نمط الخلفية/تعتيم) تُرسم مرة ولا تُعاد مع الحركة.
 * - الشمس/القمر في طبقة صغيرة تتحرك بـoffset (مرحلة تخطيط) فلا يُعاد رسم الشاشة
 *   كاملة كل إطار — هذا كان سبب drop frames المتبقي أثناء التمرير السريع.
 * - المطر وحده يتحرك بخطوات 90ms، والطقس يخفض الشمس/القمر ويخفي الشمس عند الغيم الكثيف.
 * - صورة من جوال المستخدم إن اختارها خلفيةً، فوقها تعتيم خفيف للقراءة.
 */
@Composable
fun SkyBackground(palette: Palette, animationsOn: Boolean, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val skyBrush = remember(palette.top, palette.bottom) {
        Brush.verticalGradient(listOf(palette.top, palette.bottom)) }
    val customBitmap = remember(palette.customBgUri) {
        if (palette.customBgUri.isEmpty()) null else runCatching {
            val uri = Uri.parse(palette.customBgUri)
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            var sample = 1
            while (opts.outWidth / sample > 1080 || opts.outHeight / sample > 1920) sample *= 2
            val o2 = BitmapFactory.Options().apply { inSampleSize = sample }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) }
                ?.asImageBitmap()
        }.getOrNull()
    }
    // انجراف بخطوات 200ms: حركة الشمس على قوس 90 ثانية بطيئة جدًا، فلا حاجة
    // لإبطال التخطيط 60 مرة بالثانية أثناء التمرير — الخطوة هنا أقل من بكسل
    var driftT by remember { mutableFloatStateOf(0.35f) }
    if (animationsOn) LaunchedEffect(Unit) {
        var dir = 1f
        while (true) {
            delay(200)
            driftT += dir * (0.2f / 90f)
            if (driftT >= 1f) { driftT = 1f; dir = -1f }
            if (driftT <= 0f) { driftT = 0f; dir = 1f }
        }
    }
    // جسيمات نمط الخلفية: نقاط ثابتة محسوبة مرة، لا عشوائية أثناء الرسم
    val points = remember(palette.bgStyle, palette.particleDensity) {
        val n = palette.particleDensity.coerceIn(10, 110)
        List(n) { i ->
            val x = ((i * 37 + 13) % 100) / 100f
            val y = ((i * 53 + 7) % 82) / 100f
            Triple(x, y, 0.5f + ((i * 29) % 10) / 10f)
        }
    }
    BoxWithConstraints(modifier.fillMaxSize().background(skyBrush)) {
        if (customBitmap != null) {
            Image(customBitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(
                    palette.top.copy(alpha = 0.35f), palette.bottom.copy(alpha = 0.55f)))))
        }
        // ===== الشمس/القمر: طبقة صغيرة متحركة بالتخطيط فقط =====
        val density = LocalDensity.current
        val orbBoxDp = (170f * palette.orbScale).dp
        val orbAlpha = when (palette.weather) {
            WeatherKind.CLOUDY -> if (palette.phase.isSun) 0.30f else 0.75f
            WeatherKind.RAIN -> if (palette.phase.isSun) 0.45f else 0.85f
            WeatherKind.DUST -> 0.55f
            else -> 1f
        }
        val weatherDrop = when (palette.weather) {
            WeatherKind.RAIN -> 0.040f
            WeatherKind.CLOUDY -> 0.028f
            WeatherKind.DUST -> 0.015f
            else -> 0f
        }
        Box(
            Modifier.size(orbBoxDp).offset {
                val t = driftT
                val wPx = with(density) { maxWidth.toPx() }
                val hPx = with(density) { maxHeight.toPx() }
                val boxPx = with(density) { orbBoxDp.toPx() }
                val cx = wPx * (0.14f + 0.22f * t)
                val cy = hPx * (0.16f + weatherDrop) - sin(PI * t).toFloat() * hPx * 0.05f
                IntOffset((cx - boxPx / 2).toInt(), (cy - boxPx / 2).toInt())
            }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2; val cy = size.height / 2
                val r = size.minDimension * 0.115f
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(palette.orb.copy(alpha = 0.26f * orbAlpha), Color.Transparent),
                        center = Offset(cx, cy), radius = r * 2.6f),
                    radius = r * 2.6f, center = Offset(cx, cy))
                if (palette.phase.isSun) {
                    drawCircle(palette.orb.copy(alpha = orbAlpha), r, Offset(cx, cy))
                    drawCircle(Color.White.copy(alpha = 0.35f * orbAlpha), r * 0.72f,
                        Offset(cx - r * 0.18f, cy - r * 0.18f))
                } else {
                    // هلال حقيقي بمسار EvenOdd: لا دائرة سوداء فوق القمر أبدًا
                    val moonDisc = androidx.compose.ui.graphics.Path().apply {
                        addOval(androidx.compose.ui.geometry.Rect(cx - r, cy - r, cx + r, cy + r))
                    }
                    val shadowDisc = androidx.compose.ui.graphics.Path().apply {
                        addOval(androidx.compose.ui.geometry.Rect(
                            cx - r * 0.18f, cy - r * 1.12f, cx + r * 1.62f, cy + r * 0.72f))
                    }
                    // طرح حقيقي: EvenOdd كان يُبقي الجزء غير المتقاطع من الدائرة الثانية
                    // فيظهر قمر ثانٍ وبينهما سواد — هذا سبب الانقسام في لقطات موسى
                    val crescent = androidx.compose.ui.graphics.Path().apply {
                        op(moonDisc, shadowDisc, androidx.compose.ui.graphics.PathOperation.Difference)
                    }
                    drawPath(crescent, palette.orb.copy(alpha = orbAlpha))
                    // فوهات خفيفة على الجزء المضيء
                    val crater = Color(0xFFD8D2B8).copy(alpha = 0.55f * orbAlpha)
                    drawCircle(crater, r * 0.13f, Offset(cx - r * 0.62f, cy - r * 0.25f))
                    drawCircle(crater, r * 0.09f, Offset(cx - r * 0.45f, cy + r * 0.30f))
                    drawCircle(crater, r * 0.07f, Offset(cx - r * 0.78f, cy + r * 0.12f))
                }
            }
        }
        // ===== طبقة ثابتة: غيوم الطقس + جسيمات النمط + تلال + تعتيم =====
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            // جسيمات «الخلفية والساعة» — صارت مرسومة فعليًا وتتغير فورًا مع الاختيار
            val c = palette.accent
            when (palette.bgStyle) {
                BgStyle.STARS, BgStyle.GALAXY -> points.forEach { (x, y, s) ->
                    drawCircle(Color.White.copy(alpha = 0.25f + s * 0.4f),
                        1.2f + s * 2.2f, Offset(w * x, h * y))
                    if (palette.bgStyle == BgStyle.GALAXY && s > 1.2f)
                        drawCircle(c.copy(alpha = 0.35f), 5f + s * 4f, Offset(w * x, h * y))
                }
                BgStyle.SNOW -> points.forEach { (x, y, s) ->
                    drawCircle(Color.White.copy(alpha = 0.55f), 2f + s * 3f, Offset(w * x, h * y)) }
                BgStyle.BUBBLES -> points.take(28).forEach { (x, y, s) ->
                    drawCircle(c.copy(alpha = 0.35f), 6f + s * 12f, Offset(w * x, h * y),
                        style = Stroke(2f)) }
                BgStyle.HEARTS -> points.take(20).forEach { (x, y, s) ->
                    val cx = w * x; val cy = h * y; val r = 6f + s * 7f
                    val p = androidx.compose.ui.graphics.Path().apply {
                        moveTo(cx, cy + r * 1.1f)
                        cubicTo(cx - r * 1.6f, cy - r * 0.2f, cx - r * 0.7f, cy - r * 1.3f, cx, cy - r * 0.35f)
                        cubicTo(cx + r * 0.7f, cy - r * 1.3f, cx + r * 1.6f, cy - r * 0.2f, cx, cy + r * 1.1f)
                        close()
                    }
                    drawPath(p, c.copy(alpha = 0.30f))
                }
                BgStyle.CONFETTI -> points.take(40).forEach { (x, y, s) ->
                    drawRoundRect(c.copy(alpha = 0.35f),
                        topLeft = Offset(w * x, h * y),
                        size = androidx.compose.ui.geometry.Size(10f * s, 5f * s),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f)) }
                BgStyle.WAVES, BgStyle.AURORA -> for (row in 0..3) {
                    val p = androidx.compose.ui.graphics.Path().apply {
                        moveTo(0f, h * (0.30f + row * 0.16f))
                        quadraticBezierTo(w * 0.25f, h * (0.18f + row * 0.16f),
                            w * 0.5f, h * (0.30f + row * 0.16f))
                        quadraticBezierTo(w * 0.75f, h * (0.42f + row * 0.16f),
                            w, h * (0.30f + row * 0.16f))
                    }
                    drawPath(p, c.copy(alpha = 0.28f - row * 0.05f),
                        style = Stroke(if (palette.bgStyle == BgStyle.AURORA) 14f else 4f,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round))
                }
                BgStyle.ORBITS -> {
                    val cx = w * 0.78f; val cy = h * 0.24f
                    listOf(0.10f, 0.18f, 0.27f).forEachIndexed { i, f ->
                        drawCircle(c.copy(alpha = 0.35f - i * 0.08f), w * f, Offset(cx, cy),
                            style = Stroke(2f))
                        drawCircle(palette.primary.copy(alpha = 0.8f), 5f,
                            Offset(cx + w * f, cy))
                    }
                }
                BgStyle.CLOUDS -> {
                    val cloud = if (palette.dark) Color(0xFFC7D5EA) else Color.White
                    listOf(
                        Triple(0.22f, 0.14f, 1.15f), Triple(0.68f, 0.09f, 0.9f),
                        Triple(0.88f, 0.26f, 1.25f), Triple(0.38f, 0.34f, 0.8f),
                        Triple(0.12f, 0.52f, 1.0f), Triple(0.78f, 0.58f, 0.85f),
                        Triple(0.30f, 0.78f, 1.1f), Triple(0.90f, 0.86f, 0.95f)
                    ).forEach { (x, y, s) ->
                        drawSoftCloud(w * x, h * y, w * 0.085f * s, cloud, 0.34f)
                    }
                }
                BgStyle.GRID -> {
                    // شبكة نيون على كامل الشاشة بسطوع واضح — كانت نصف الشاشة السفلي
                    // بشفافية 0.16 خلف البطاقات فبدت غير موجودة
                    val glow = c.copy(alpha = 0.14f)
                    val gc = c.copy(alpha = 0.42f)
                    var gx = 0f
                    while (gx <= w) {
                        drawLine(glow, Offset(gx, 0f), Offset(gx, h), 7f)
                        drawLine(gc, Offset(gx, 0f), Offset(gx, h), 2.2f)
                        gx += w / 7
                    }
                    var gy = 0f
                    while (gy <= h) {
                        drawLine(glow, Offset(0f, gy), Offset(w, gy), 7f)
                        drawLine(gc, Offset(0f, gy), Offset(w, gy), 2.2f)
                        gy += h / 11
                    }
                    // نقاط تقاطع مضيئة
                    var px = 0f
                    while (px <= w) {
                        var py = 0f
                        while (py <= h) {
                            drawCircle(palette.primary.copy(alpha = 0.75f), 3.2f, Offset(px, py))
                            py += h / 11
                        }
                        px += w / 7
                    }
                }
                BgStyle.RAIN, BgStyle.NONE -> {}
            }
            // غيوم الطقس فوق الشمس/القمر
            when (palette.weather) {
                WeatherKind.CLOUDY, WeatherKind.RAIN -> {
                    val cloud = if (palette.dark) Color(0xFF9FB2C8) else Color.White
                    val a = if (palette.weather == WeatherKind.RAIN) 0.42f else 0.55f
                    listOf(0.16f to 0.10f, 0.42f to 0.07f, 0.70f to 0.12f, 0.92f to 0.08f)
                        .forEach { (x, y) ->
                            drawSoftCloud(w * x, h * y, w * 0.085f, cloud, a)
                        }
                }
                WeatherKind.DUST -> points.forEach { (x, y, s) ->
                    drawCircle(Color(0xFFFFD9A0).copy(alpha = 0.20f), 2f + s * 3f,
                        Offset(w * x, h * y)) }
                else -> {}
            }
            // تلال ناعمة أسفل الشاشة
            val hill = palette.top.copy(alpha = 0.20f)
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, h)
                quadraticBezierTo(w * 0.25f, h * 0.94f, w * 0.55f, h * 0.97f)
                quadraticBezierTo(w * 0.82f, h * 1.0f, w, h * 0.95f)
                lineTo(w, h); close()
            }
            drawPath(path, hill)
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = if (palette.dark) 0.42f else 0.05f)),
                    startY = h * 0.52f, endY = h),
                size = size)
        }
        // مطر متحرك بخطوات هادئة (فقط عند المطر)
        if (palette.weather == WeatherKind.RAIN || palette.bgStyle == BgStyle.RAIN) {
            var phase by androidx.compose.runtime.remember { mutableFloatStateOf(0f) }
            if (animationsOn) LaunchedEffect(Unit) {
                while (true) { delay(90); phase = (phase + 0.045f) % 1f }
            }
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val h = size.height
                val rainColor = Color(0xFFBFE6FF).copy(alpha = 0.38f)
                points.forEach { (x, y, s) ->
                    val yy = ((y + phase * (0.6f + s * 0.5f)) % 1f) * h
                    drawLine(rainColor, Offset(w * x, yy),
                        Offset(w * x - w * 0.012f, yy + h * 0.035f), 2.5f)
                }
            }
        }
    }
}

/** ارتداد مرن عند اللمس (scale spring) لكل زر/بطاقة قابلة للضغط. */
fun Modifier.bounceClick(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "bounce"
    )
    // القراءة داخل graphicsLayer: لا إعادة تركيب أثناء الارتداد
    this.graphicsLayer { scaleX = scaleState.value; scaleY = scaleState.value }
        .clickable(interactionSource = interaction, indication = null, enabled = enabled) { onClick() }
}

/** تنسيق وقت موحّد: «4:45 ص» مع عزل اتجاه حتى لا ينقلب في RTL. */
fun fmtTime(hour: Int, minute: Int): String {
    val h12 = when { hour == 0 -> 12; hour > 12 -> hour - 12; else -> hour }
    val suffix = if (hour < 12) "ص" else "م"
    return "\u2066$h12:${String.format("%02d", minute)}\u2069 $suffix"
}
fun fmtRemaining(ms: Long): String {
    if (ms <= 0) return "الآن"
    val sec = ms / 1000
    return when {
        sec < 60 -> "بعد $sec ثانية"
        sec < 3600 -> "بعد ${sec / 60} دقيقة و${sec % 60} ثانية"
        sec < 86400 -> "بعد ${sec / 3600} ساعة و${(sec % 3600) / 60} دقيقة"
        else -> "بعد ${sec / 86400} يوم و${(sec % 86400) / 3600} ساعة"
    }
}
