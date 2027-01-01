package com.musa.alarmpro

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

/**
 * نظام تصميم موحّد احترافي: هرمية بصرية واضحة، مسافات موحدة (شبكة 4dp)،
 * بطاقات بحدود خفيفة وظل، أزرار أساسية/ثانوية، شرائح تلتف على أسطر (لا قصّ أبدًا).
 */
class Ui(val ctx: Context, var theme: AlarmTheme) {
    fun dp(v: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics
    ).toInt()

    private fun alpha(color: Int, a: Int) =
        Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))

    /** لون نص ثانوي مقروء على بطاقة الثيم (فاتح أو داكن). */
    val muted: Int get() = alpha(theme.text, 178)
    val faint: Int get() = alpha(theme.text, 120)

    fun card(): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            cornerRadius = dp(20f).toFloat()
            setColor(theme.card)
            setStroke(dp(1f), alpha(theme.accent, 46))
        }
        elevation = dp(2f).toFloat()
        setPadding(dp(16f), dp(14f), dp(16f), dp(14f))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(dp(16f), dp(6f), dp(16f), dp(6f))
        }
    }

    /** بطاقة مميزة بتدرج خفيف للعناصر البارزة (الساعة/المنبه القادم). */
    fun heroCard(): LinearLayout = card().apply {
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(alpha(theme.accent, 64), theme.card, alpha(theme.accent2, 40))
        ).apply {
            cornerRadius = dp(24f).toFloat()
            setStroke(dp(1f), alpha(theme.accent, 90))
        }
        setPadding(dp(18f), dp(16f), dp(18f), dp(16f))
    }

    fun title(text: String, size: Float = 17f): TextView = TextView(ctx).apply {
        this.text = text; textSize = size; setTextColor(theme.text)
        setTypeface(typeface, Typeface.BOLD)
        includeFontPadding = false
        setLineSpacing(0f, 1.15f)
    }
    fun sub(text: String, size: Float = 13.5f): TextView = TextView(ctx).apply {
        this.text = text; textSize = size; setTextColor(muted)
        setLineSpacing(0f, 1.25f)
    }
    /** عنوان قسم صغير داخل بطاقة أو فوقها. */
    fun label(text: String): TextView = TextView(ctx).apply {
        this.text = text; textSize = 13f; setTextColor(theme.accent2)
        setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(10f), 0, dp(4f))
    }
    /** ترويسة صفحة: عنوان + وصف قصير. */
    fun pageHeader(titleText: String, desc: String): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(18f), dp(20f), dp(6f))
            addView(title(titleText, 24f))
            if (desc.isNotEmpty()) addView(sub(desc, 13.5f).apply {
                setPadding(0, dp(3f), 0, 0)
            })
        }
    fun section(text: String): TextView = title(text, 18f).apply {
        setPadding(dp(20f), dp(16f), dp(20f), dp(2f))
    }
    fun divider(): View = View(ctx).apply {
        setBackgroundColor(alpha(theme.text, 26))
        layoutParams = LinearLayout.LayoutParams(-1, dp(1f)).apply {
            setMargins(0, dp(10f), 0, dp(10f))
        }
    }
    /** شارة صغيرة (حالة/معلومة) بخلفية ملوّنة خفيفة. */
    fun badge(text: String, color: Int = theme.accent): TextView = TextView(ctx).apply {
        this.text = text; textSize = 12f; setTextColor(color)
        setTypeface(typeface, Typeface.BOLD)
        background = GradientDrawable().apply {
            cornerRadius = dp(20f).toFloat(); setColor(alpha(color, 34))
        }
        setPadding(dp(10f), dp(3f), dp(10f), dp(3f))
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
            setMargins(dp(3f), dp(3f), dp(3f), dp(3f))
        }
    }
    /** دائرة أيقونة متناسقة الحجم. */
    fun iconCircle(emoji: String, sizeDp: Float = 44f, textSp: Float = 20f): TextView =
        TextView(ctx).apply {
            text = emoji; textSize = textSp; gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                colors = intArrayOf(alpha(theme.accent, 90), alpha(theme.accent2, 70))
                orientation = GradientDrawable.Orientation.TL_BR
            }
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        }

    fun button(text: String, primary: Boolean = false, onClick: () -> Unit): Button =
        Button(ctx).apply {
            this.text = text; textSize = 15f; isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(if (primary) Color.WHITE else theme.text)
            minHeight = dp(48f)
            val bg = GradientDrawable().apply {
                cornerRadius = dp(14f).toFloat()
                if (primary) {
                    colors = intArrayOf(theme.accent, theme.accent2)
                    orientation = GradientDrawable.Orientation.LEFT_RIGHT
                } else {
                    setColor(alpha(theme.accent, 30))
                    setStroke(dp(1f), alpha(theme.accent, 70))
                }
            }
            background = RippleDrawable(
                ColorStateList.valueOf(alpha(theme.text, 40)), bg, null
            )
            setPadding(dp(14f), dp(8f), dp(14f), dp(8f))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(dp(3f), dp(4f), dp(3f), dp(4f))
            }
            setOnClickListener { Effects.buzz(ctx, 25); onClick() }
        }

    /** زر صغير داخل صف (تعديل/نسخ/حذف/إصلاح). */
    fun smallButton(text: String, primary: Boolean = false, onClick: () -> Unit): Button =
        button(text, primary, onClick).apply {
            textSize = 13.5f; minHeight = dp(40f)
            setPadding(dp(12f), dp(4f), dp(12f), dp(4f))
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                setMargins(dp(3f), dp(3f), dp(3f), dp(3f))
            }
        }

    fun chip(text: String, selected: Boolean, onClick: () -> Unit): Button = Button(ctx).apply {
        this.text = text; textSize = 13.5f; isAllCaps = false
        setTypeface(typeface, if (selected) Typeface.BOLD else Typeface.NORMAL)
        setTextColor(if (selected) Color.WHITE else theme.text)
        minHeight = dp(40f); minWidth = 0; minimumWidth = 0
        val bg = GradientDrawable().apply {
            cornerRadius = dp(20f).toFloat()
            if (selected) {
                colors = intArrayOf(theme.accent, theme.accent2)
                orientation = GradientDrawable.Orientation.LEFT_RIGHT
            } else {
                setColor(alpha(theme.accent, 22))
                setStroke(dp(1f), alpha(theme.accent, 80))
            }
        }
        background = RippleDrawable(ColorStateList.valueOf(alpha(theme.text, 40)), bg, null)
        setPadding(dp(14f), dp(6f), dp(14f), dp(6f))
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
            setMargins(dp(3f), dp(3f), dp(3f), dp(3f))
        }
        setOnClickListener { Effects.buzz(ctx, 20); onClick() }
    }

    /** شرائح تلتف على أسطر داخل عرض الشاشة — نص كامل، لا قصّ عند الحواف. */
    fun chipsWrap(options: List<Pair<String, Boolean>>, onPick: (Int) -> Unit): FlowLayout {
        val flow = FlowLayout(ctx)
        options.forEachIndexed { i, (label, sel) -> flow.addView(chip(label, sel) { onPick(i) }) }
        return flow
    }

    fun input(hintText: String, initial: String = ""): EditText = EditText(ctx).apply {
        hint = hintText; setText(initial); textSize = 15f
        setTextColor(theme.text); setHintTextColor(faint)
        background = GradientDrawable().apply {
            cornerRadius = dp(14f).toFloat()
            setColor(alpha(theme.text, 14))
            setStroke(dp(1f), alpha(theme.accent, 55))
        }
        setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(0, dp(4f), 0, dp(4f))
        }
    }

    fun tintSwitch(sw: Switch) {
        sw.thumbTintList = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(Color.WHITE, alpha(theme.text, 200))
        )
        sw.trackTintList = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(theme.accent, alpha(theme.text, 60))
        )
    }

    fun switchRow(label: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(7f), 0, dp(7f))
            minimumHeight = dp(48f)
        }
        val texts = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(title(label, 15.5f))
        if (desc.isNotEmpty()) texts.addView(sub(desc, 12.5f))
        row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        val sw = Switch(ctx).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, v -> Effects.buzz(ctx, 25); onChange(v) }
        }
        tintSwitch(sw)
        row.addView(sw)
        row.setOnClickListener { sw.isChecked = !sw.isChecked }
        return row
    }

    fun sliderRow(
        label: String, valueText: String, progress: Int, max: Int,
        onRelease: (() -> Unit)? = null, onChange: (Int) -> Unit
    ): LinearLayout {
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; setPadding(0, dp(7f), 0, dp(2f))
        }
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(title(label, 15f), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(badge(valueText, theme.accent2))
        box.addView(head)
        box.addView(SeekBar(ctx).apply {
            this.max = max; this.progress = progress
            progressTintList = ColorStateList.valueOf(theme.accent)
            thumbTintList = ColorStateList.valueOf(theme.accent2)
            progressBackgroundTintList = ColorStateList.valueOf(alpha(theme.text, 45))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) onChange(p)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) { onRelease?.invoke() }
            })
        })
        return box
    }

    /** دخول خفيف سريع: تلاشي + انزلاق بسيط، بتأخير متدرج محدود. */
    fun animateIn(view: View, delay: Long = 0) {
        if (!Store.bool(ctx, "animations", true)) return
        view.alpha = 0f; view.translationY = dp(14f).toFloat()
        view.animate().alpha(1f).translationY(0f)
            .setStartDelay(delay.coerceAtMost(240))
            .setDuration(340)
            .setInterpolator(DecelerateInterpolator(1.6f)).start()
    }
}

/**
 * تخطيط يلفّ العناصر على أسطر داخل العرض المتاح (بديل التمرير الأفقي المقصوص).
 * يحترم RTL: يبدأ من جهة البداية ويلفّ عند الحافة.
 */
class FlowLayout(ctx: Context) : ViewGroup(ctx) {
    private val gapH = (6 * resources.displayMetrics.density).toInt()
    private val gapV = (2 * resources.displayMetrics.density).toInt()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val avail = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        var x = 0; var y = 0; var rowH = 0
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == GONE) continue
            measureChild(child, widthMeasureSpec, heightMeasureSpec)
            val cw = child.measuredWidth; val ch = child.measuredHeight
            if (x > 0 && x + cw > avail) { x = 0; y += rowH + gapV; rowH = 0 }
            x += cw + gapH
            rowH = maxOf(rowH, ch)
        }
        setMeasuredDimension(
            MeasureSpec.getSize(widthMeasureSpec),
            y + rowH + paddingTop + paddingBottom
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        val avail = (r - l) - paddingLeft - paddingRight
        var x = 0; var y = paddingTop; var rowH = 0
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == GONE) continue
            val cw = child.measuredWidth; val ch = child.measuredHeight
            if (x > 0 && x + cw > avail) { x = 0; y += rowH + gapV; rowH = 0 }
            val left = if (rtl) paddingLeft + avail - x - cw else paddingLeft + x
            child.layout(left, y, left + cw, y + ch)
            x += cw + gapH
            rowH = maxOf(rowH, ch)
        }
    }
}
