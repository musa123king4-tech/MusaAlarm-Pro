package com.musa.alarmpro

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.View
import android.view.animation.LinearInterpolator
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** خلفية متحركة مرسومة: نجوم/موجات/فقاعات/قلوب/مطر/ثلج/مدارات/قصاصات/شفق.
 *  الأنيميشن يعمل فقط وهي ملحقة بالنافذة ويتوقف عند الانفصال — لا تسرب. */
class AnimatedBackgroundView(ctx: Context) : View(ctx) {
    var theme: AlarmTheme = Themes.all[0]
    var style: BgStyle = BgStyle.STARS
    var animationsOn: Boolean = true
    var density: Int = 60
    private var phase = 0f
    private var animator: ValueAnimator? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private data class P(var x: Float, var y: Float, var s: Float, var v: Float, var a: Float, var hue: Int)
    private var parts: List<P> = emptyList()
    private val rnd = Random(42)

    private fun seed() {
        if (width == 0) return
        parts = List(density.coerceIn(10, 160)) {
            P(rnd.nextFloat() * width, rnd.nextFloat() * height,
                2f + rnd.nextFloat() * 7f, 0.3f + rnd.nextFloat() * 1.6f,
                rnd.nextFloat() * 360f, rnd.nextInt(3))
        }
    }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); seed() }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!animationsOn || style == BgStyle.NONE) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 60000; repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { phase = it.animatedValue as Float; invalidate() }
            start()
        }
    }
    override fun onDetachedFromWindow() {
        animator?.cancel(); animator = null
        super.onDetachedFromWindow()
    }
    fun refresh() {
        onDetachedFromWindow(); seed(); invalidate()
        if (isAttachedToWindow) onAttachedToWindow()
    }
    private fun colorFor(hue: Int, alpha: Int): Int {
        val base = when (hue % 3) { 0 -> theme.accent; 1 -> theme.accent2; else -> Color.WHITE }
        return Color.argb(alpha, Color.red(base), Color.green(base), Color.blue(base))
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        if (w == 0f) return
        paint.shader = LinearGradient(0f, 0f, w, h, theme.bg1, theme.bg2, Shader.TileMode.CLAMP)
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        if (parts.isEmpty()) seed()
        val t = phase * 60f
        when (style) {
            BgStyle.NONE -> {}
            BgStyle.STARS, BgStyle.SNOW, BgStyle.GALAXY -> parts.forEach { p ->
                val tw = 0.45f + 0.55f * kotlin.math.abs(sin((t * p.v + p.a).toDouble())).toFloat()
                paint.color = colorFor(p.hue, (120 * tw).toInt())
                val y = if (style == BgStyle.SNOW) (p.y + t * 18f * p.v) % h else p.y
                val x = if (style == BgStyle.SNOW) p.x + sin((t + p.a).toDouble()).toFloat() * 14f else p.x
                canvas.drawCircle(x, y, p.s * tw, paint)
                if (style == BgStyle.STARS && p.s > 6f) {
                    paint.strokeWidth = 1.6f; paint.style = Paint.Style.STROKE
                    val r = p.s * 3.2f * tw
                    canvas.drawLine(x - r, y, x + r, y, paint)
                    canvas.drawLine(x, y - r, x, y + r, paint)
                    paint.style = Paint.Style.FILL
                }
            }
            BgStyle.BUBBLES, BgStyle.CLOUDS -> parts.forEach { p ->
                val y = h - ((h - p.y + t * 26f * p.v) % (h + 60f)) + 30f
                paint.color = colorFor(p.hue, 44); paint.style = Paint.Style.STROKE; paint.strokeWidth = 2.4f
                canvas.drawCircle(p.x + sin((t * 1.4f + p.a).toDouble()).toFloat() * 12f, y, p.s * 2.6f, paint)
                paint.style = Paint.Style.FILL
            }
            BgStyle.HEARTS -> parts.forEach { p ->
                val y = h - ((h - p.y + t * 20f * p.v) % (h + 80f)) + 40f
                val x = p.x + sin((t + p.a).toDouble()).toFloat() * 16f
                val s = p.s * 2.2f
                paint.color = colorFor(p.hue, 92)
                val path = Path().apply {
                    moveTo(x, y + s * 0.9f)
                    cubicTo(x - s * 1.4f, y - s * 0.2f, x - s * 0.7f, y - s * 1.3f, x, y - s * 0.45f)
                    cubicTo(x + s * 0.7f, y - s * 1.3f, x + s * 1.4f, y - s * 0.2f, x, y + s * 0.9f)
                }
                canvas.drawPath(path, paint)
            }
            BgStyle.RAIN -> parts.forEach { p ->
                val y = (p.y + t * 260f * p.v) % h
                paint.color = colorFor(p.hue, 66); paint.strokeWidth = 2f; paint.style = Paint.Style.STROKE
                canvas.drawLine(p.x, y, p.x - 6f, y + 26f + p.s * 3f, paint)
                paint.style = Paint.Style.FILL
            }
            BgStyle.CONFETTI -> parts.forEach { p ->
                val y = (p.y + t * 42f * p.v) % h
                val x = p.x + sin((t * 2f + p.a).toDouble()).toFloat() * 20f
                paint.color = colorFor(p.hue, 120)
                canvas.save(); canvas.rotate((t * 90f * p.v + p.a) % 360f, x, y)
                canvas.drawRect(x - p.s, y - p.s / 2, x + p.s, y + p.s / 2, paint)
                canvas.restore()
            }
            BgStyle.WAVES, BgStyle.AURORA, BgStyle.GRID -> {
                for (layer in 0..3) {
                    paint.color = colorFor(layer, if (style == BgStyle.AURORA) 30 else 38)
                    val path = Path()
                    val baseY = h * (0.55f + layer * 0.11f)
                    path.moveTo(0f, h)
                    var x = 0f
                    while (x <= w) {
                        val y = baseY + sin((x / w * 4.2f + t * (0.7f + layer * 0.22f) + layer).toDouble()).toFloat() * (26f + layer * 9f)
                        path.lineTo(x, y); x += 18f
                    }
                    path.lineTo(w, h); path.close()
                    canvas.drawPath(path, paint)
                }
            }
            BgStyle.ORBITS -> {
                val cx = w / 2; val cy = h * 0.34f
                for (ring in 1..4) {
                    paint.color = colorFor(ring, 38); paint.style = Paint.Style.STROKE; paint.strokeWidth = 1.8f
                    canvas.drawCircle(cx, cy, ring * w * 0.11f, paint)
                    paint.style = Paint.Style.FILL
                    val ang = t * (0.5f / ring) + ring * 1.7f
                    val r = ring * w * 0.11f
                    paint.color = colorFor(ring, 230)
                    canvas.drawCircle(cx + cos(ang.toDouble()).toFloat() * r, cy + sin(ang.toDouble()).toFloat() * r, 6f + ring * 1.6f, paint)
                }
                paint.color = colorFor(2, 235)
                canvas.drawCircle(cx, cy, w * 0.045f, paint)
            }
        }
    }
}

/** ساعة عقارب مرسومة بأنميشن ثوانٍ ناعمة، تتوقف عند الانفصال. */
class AnalogClockView(ctx: Context) : View(ctx) {
    var theme: AlarmTheme = Themes.all[0]
    var animationsOn: Boolean = true
    private var animator: ValueAnimator? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!animationsOn) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1000; repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { invalidate() }; start()
        }
    }
    override fun onDetachedFromWindow() { animator?.cancel(); animator = null; super.onDetachedFromWindow() }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f; val cy = height / 2f
        val r = minOf(cx, cy) - 8f
        if (r <= 0) return
        paint.style = Paint.Style.FILL; paint.color = theme.card
        canvas.drawCircle(cx, cy, r, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 3.5f; paint.color = theme.accent
        canvas.drawCircle(cx, cy, r, paint)
        for (i in 0 until 60) {
            val ang = i * PI / 30
            val big = i % 5 == 0
            val r1 = r - if (big) 20f else 11f
            paint.color = if (big) theme.accent2 else theme.text
            paint.alpha = if (big) 255 else 120
            paint.strokeWidth = if (big) 5f else 2.4f
            canvas.drawLine(
                cx + sin(ang).toFloat() * r1, cy - cos(ang).toFloat() * r1,
                cx + sin(ang).toFloat() * (r - 5f), cy - cos(ang).toFloat() * (r - 5f), paint
            )
        }
        paint.alpha = 255
        val cal = Calendar.getInstance()
        val sec = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f
        val min = cal.get(Calendar.MINUTE) + sec / 60f
        val hr = (cal.get(Calendar.HOUR) % 12) + min / 60f
        fun hand(frac: Float, len: Float, widthPx: Float, color: Int) {
            val ang = frac * 2 * PI
            paint.color = color; paint.strokeWidth = widthPx; paint.strokeCap = Paint.Cap.ROUND
            canvas.drawLine(cx, cy, cx + sin(ang).toFloat() * len, cy - cos(ang).toFloat() * len, paint)
        }
        hand(hr / 12f, r * 0.52f, 11f, theme.text)
        hand(min / 60f, r * 0.76f, 8f, theme.accent)
        hand(sec / 60f, r * 0.86f, 3.4f, theme.accent2)
        paint.style = Paint.Style.FILL; paint.color = theme.accent2
        canvas.drawCircle(cx, cy, 9f, paint)
    }
}

/** حلقة تقدم دائرية (جاهزية فحص المنبه / نمو الرفيق) مع نسبة في المنتصف. */
class ProgressRingView(ctx: Context) : View(ctx) {
    var theme: AlarmTheme = Themes.all[0]
    var fraction: Float = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    var centerText: String = ""
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f; val cy = height / 2f
        val stroke = width * 0.09f
        val r = minOf(cx, cy) - stroke
        if (r <= 0) return
        paint.style = Paint.Style.STROKE; paint.strokeWidth = stroke
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = Color.argb(46, Color.red(theme.text), Color.green(theme.text), Color.blue(theme.text))
        canvas.drawCircle(cx, cy, r, paint)
        paint.shader = android.graphics.SweepGradient(
            cx, cy, intArrayOf(theme.accent, theme.accent2, theme.accent), null
        )
        canvas.save(); canvas.rotate(-90f, cx, cy)
        canvas.drawArc(cx - r, cy - r, cx + r, cy + r, 0f, 360f * fraction, false, paint)
        canvas.restore()
        paint.shader = null
        if (centerText.isNotEmpty()) {
            paint.style = Paint.Style.FILL; paint.color = theme.text
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = width * 0.24f
            paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
            val fm = paint.fontMetrics
            canvas.drawText(centerText, cx, cy - (fm.ascent + fm.descent) / 2, paint)
        }
    }
}
