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
import androidx.compose.foundation.layout.Box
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
    val orbScale: Float = 1.0f
)

@Composable
fun rememberPalette(
    theme: AlarmTheme, phase: DayPhase,
    bgMode: BgMode = BgMode.WEATHER_TIME,
    weather: WeatherKind = WeatherKind.UNKNOWN,
    transparency: Float = 0.80f,
    appearance: AppearanceMode = AppearanceMode.SKY, orbScale: Float = 1.0f
): Palette = remember(theme.id, theme.accent, theme.accent2, phase, bgMode, weather, transparency, appearance, orbScale) {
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
        transparency = alpha, appearance = appearance, weather = weather, orbScale = orbScale.coerceIn(0.35f, 2.2f)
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
 * سماء هادئة: تدرّج حسب الوقت + شمس أو قمر مرسوم يتحرك ببطء شديد.
 * بلا نقاط أو جسيمات عشوائية فوق المحتوى.
 */
@Composable
fun SkyBackground(palette: Palette, animationsOn: Boolean, modifier: Modifier = Modifier) {
    // الشمس تتحرك بسلاسة مستمرة لا قفزًا كل 5 ثوانٍ: قيمة الأنيميشن تُقرأ داخل
    // مرحلة الرسم فقط، فلا إعادة تركيب للمحتوى ولا تقطيع للتمرير؛ يُعاد رسم
    // طبقة الخلفية وحدها وهي رسم خفيف.
    val drift = if (animationsOn) {
        val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "sun")
        transition.animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(
                    durationMillis = 90000,
                    easing = androidx.compose.animation.core.LinearEasing),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse),
            label = "sunDrift"
        )
    } else null
    val skyBrush = remember(palette.top, palette.bottom) {
        Brush.verticalGradient(listOf(palette.top, palette.bottom)) }
    Box(modifier.fillMaxSize().background(skyBrush)) {
        Canvas(Modifier.fillMaxSize()) {
            val t = drift?.value ?: 0.35f
            val w = size.width; val h = size.height
            // مسار قوسي هادئ للشمس/القمر أعلى الشاشة
            // الشمس/القمر خلف المحتوى دائمًا وفي جهة بعيدة عن ترويسة RTL حتى لا تزاحم التاريخ
            val cx = w * (0.14f + 0.22f * t)
            val cy = h * 0.16f - kotlin.math.sin(PI * t).toFloat() * h * 0.05f
            val r = w * 0.040f * palette.orbScale
            // هالة ناعمة
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(palette.orb.copy(alpha = 0.26f), Color.Transparent),
                    center = Offset(cx, cy), radius = r * 2.6f
                ),
                radius = r * 2.6f, center = Offset(cx, cy)
            )
            if (palette.phase.isSun) {
                drawCircle(palette.orb, r, Offset(cx, cy))
                drawCircle(Color.White.copy(alpha = 0.35f), r * 0.72f, Offset(cx - r * 0.18f, cy - r * 0.18f))
            } else {
                // هلال: دائرة بلون القمر تقصّها دائرة بلون السماء
                drawCircle(palette.orb, r, Offset(cx, cy))
                drawCircle(palette.top.copy(alpha = 0.96f), r * 0.86f, Offset(cx + r * 0.42f, cy - r * 0.22f))
            }
            // تلال ناعمة أسفل الشاشة تمنح عمقًا دون إزعاج
            val hill = palette.top.copy(alpha = 0.20f)
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, h)
                quadraticBezierTo(w * 0.25f, h * 0.94f, w * 0.55f, h * 0.97f)
                quadraticBezierTo(w * 0.82f, h * 1.0f, w, h * 0.95f)
                lineTo(w, h); close()
            }
            drawPath(path, hill)
            // طقس مرسوم خلف المحتوى فقط
            when (palette.weather) {
                WeatherKind.CLOUDY, WeatherKind.RAIN -> {
                    val cloud = Color.White.copy(alpha = if (palette.weather == WeatherKind.RAIN) 0.20f else 0.28f)
                    listOf(0.22f to 0.13f, 0.68f to 0.09f, 0.86f to 0.18f).forEach { (x, y) ->
                        drawCircle(cloud, w * 0.075f, Offset(w * x, h * y))
                        drawCircle(cloud, w * 0.055f, Offset(w * (x + 0.07f), h * (y + 0.012f)))
                    }
                    if (palette.weather == WeatherKind.RAIN) repeat(34) { i ->
                        val x = w * ((i * 37 % 100) / 100f); val y = h * (0.18f + (i * 53 % 55) / 100f)
                        drawLine(Color(0xFFBFE6FF).copy(alpha = 0.35f), Offset(x, y), Offset(x - w * 0.012f, y + h * 0.035f), 2.5f)
                    }
                }
                WeatherKind.DUST -> repeat(42) { i ->
                    val x = w * ((i * 41 % 100) / 100f); val y = h * ((i * 29 % 80) / 100f)
                    drawCircle(Color(0xFFFFD9A0).copy(alpha = 0.20f), 3f + (i % 4), Offset(x, y))
                }
                else -> {}
            }
            // تعتيم سفلي لتقوية تباين النصوص والأزرار
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = if (palette.dark) 0.42f else 0.05f)),
                    startY = h * 0.52f, endY = h
                ), size = size
            )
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
