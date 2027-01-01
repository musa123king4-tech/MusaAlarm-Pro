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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** خط Tajawal العربي (OFL) مضمّن كمورد. */
val Tajawal = FontFamily(
    Font(R.font.tajawal_regular, FontWeight.Normal),
    Font(R.font.tajawal_medium, FontWeight.Medium),
    Font(R.font.tajawal_bold, FontWeight.Bold),
    Font(R.font.tajawal_extrabold, FontWeight.ExtraBold)
)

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
data class Palette(
    val phase: DayPhase,
    val primary: Color,
    val accent: Color,
    val onSky: Color,
    val onSkyMuted: Color,
    val card: Color,
    val cardBorder: Color
)

@Composable
fun rememberPalette(theme: AlarmTheme, phase: DayPhase): Palette = remember(theme.id, theme.accent, theme.accent2, phase) {
    val onSky = if (phase.dark) Color.White else Color(0xFF14213D)
    Palette(
        phase = phase,
        primary = Color(theme.accent),
        accent = Color(theme.accent2),
        onSky = onSky,
        onSkyMuted = onSky.copy(alpha = 0.72f),
        card = if (phase.dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.72f),
        cardBorder = onSky.copy(alpha = 0.10f)
    )
}

@Composable
fun AlarmComposeTheme(palette: Palette, content: @Composable () -> Unit) {
    val scheme = if (palette.phase.dark) darkColorScheme(
        primary = palette.primary, secondary = palette.accent,
        onPrimary = Color.White, background = palette.phase.top,
        surface = palette.card, onSurface = palette.onSky,
        onBackground = palette.onSky
    ) else lightColorScheme(
        primary = palette.primary, secondary = palette.accent,
        onPrimary = Color.White, background = palette.phase.bottom,
        surface = palette.card, onSurface = palette.onSky,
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
    val transition = rememberInfiniteTransition(label = "sky")
    val drift by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(90000, easing = LinearEasing), RepeatMode.Reverse),
        label = "drift"
    )
    val t = if (animationsOn) drift else 0.35f
    Box(modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(palette.phase.top, palette.phase.bottom))
    )) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            // مسار قوسي هادئ للشمس/القمر أعلى الشاشة
            val ang = PI * (0.15 + 0.55 * t)
            val cx = w * 0.5f + cos(ang).toFloat() * w * 0.42f
            val cy = h * 0.30f - sin(ang).toFloat() * h * 0.20f
            val r = w * 0.085f
            // هالة ناعمة
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(palette.phase.orb.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(cx, cy), radius = r * 3.4f
                ),
                radius = r * 3.4f, center = Offset(cx, cy)
            )
            if (palette.phase.isSun) {
                drawCircle(palette.phase.orb, r, Offset(cx, cy))
                drawCircle(Color.White.copy(alpha = 0.35f), r * 0.72f, Offset(cx - r * 0.18f, cy - r * 0.18f))
            } else {
                // هلال: دائرة بلون القمر تقصّها دائرة بلون السماء
                drawCircle(palette.phase.orb, r, Offset(cx, cy))
                drawCircle(palette.phase.top.copy(alpha = 0.92f), r * 0.86f, Offset(cx + r * 0.42f, cy - r * 0.22f))
            }
            // تلال ناعمة أسفل الشاشة تمنح عمقًا دون إزعاج
            val hill = palette.phase.top.copy(alpha = 0.35f)
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, h)
                quadraticBezierTo(w * 0.25f, h * 0.86f, w * 0.55f, h * 0.93f)
                quadraticBezierTo(w * 0.82f, h * 0.99f, w, h * 0.90f)
                lineTo(w, h); close()
            }
            drawPath(path, hill)
        }
    }
}

/** ارتداد مرن عند اللمس (scale spring) لكل زر/بطاقة قابلة للضغط. */
fun Modifier.bounceClick(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "bounce"
    )
    this.graphicsLayer { scaleX = scale; scaleY = scale }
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
