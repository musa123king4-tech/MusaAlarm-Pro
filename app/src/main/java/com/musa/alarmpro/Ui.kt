package com.musa.alarmpro

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

/** عناصر واجهة موحّدة بأسلوب CameraRingPro: بطاقات داكنة أنيقة، أزرار ملوّنة، شرائح اختيار. */
class Ui(val ctx: Context, var theme: AlarmTheme) {
    fun dp(v: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics
    ).toInt()

    fun card(): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            cornerRadius = dp(24f).toFloat()
            setColor(theme.card)
            setStroke(dp(1.4f), Color.argb(90, Color.red(theme.accent), Color.green(theme.accent), Color.blue(theme.accent)))
        }
        setPadding(dp(18f), dp(16f), dp(18f), dp(16f))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(14f), dp(7f), dp(14f), dp(7f)) }
    }

    fun title(text: String, size: Float = 20f): TextView = TextView(ctx).apply {
        this.text = text; textSize = size; setTextColor(theme.text)
        setTypeface(typeface, Typeface.BOLD)
    }
    fun sub(text: String, size: Float = 14f): TextView = TextView(ctx).apply {
        this.text = text; textSize = size
        setTextColor(Color.argb(185, Color.red(theme.text), Color.green(theme.text), Color.blue(theme.text)))
    }
    fun section(text: String): TextView = title(text, 21f).apply {
        setTextColor(theme.accent2)
        setPadding(dp(20f), dp(20f), dp(20f), dp(4f))
    }

    fun button(text: String, primary: Boolean = false, onClick: () -> Unit): Button =
        Button(ctx).apply {
            this.text = text; textSize = 16f
            setTextColor(if (primary) Color.WHITE else theme.text)
            background = GradientDrawable().apply {
                cornerRadius = dp(18f).toFloat()
                if (primary) {
                    colors = intArrayOf(theme.accent, theme.accent2)
                    orientation = GradientDrawable.Orientation.LEFT_RIGHT
                } else setColor(Color.argb(70, Color.red(theme.accent), Color.green(theme.accent), Color.blue(theme.accent)))
            }
            setPadding(dp(14f), dp(10f), dp(14f), dp(10f))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(4f), dp(5f), dp(4f), dp(5f)) }
            setOnClickListener { Effects.buzz(ctx, 25); onClick() }
        }

    fun chip(text: String, selected: Boolean, onClick: () -> Unit): Button = Button(ctx).apply {
        this.text = text; textSize = 14.5f
        setTextColor(if (selected) Color.WHITE else theme.text)
        background = GradientDrawable().apply {
            cornerRadius = dp(30f).toFloat()
            if (selected) {
                colors = intArrayOf(theme.accent, theme.accent2)
                orientation = GradientDrawable.Orientation.LEFT_RIGHT
            } else {
                setColor(Color.TRANSPARENT)
                setStroke(dp(1.4f), Color.argb(140, Color.red(theme.accent), Color.green(theme.accent), Color.blue(theme.accent)))
            }
        }
        setPadding(dp(16f), dp(7f), dp(16f), dp(7f))
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(4f), dp(4f), dp(4f), dp(4f)) }
        setOnClickListener { Effects.buzz(ctx, 20); onClick() }
    }

    fun switchRow(label: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6f), 0, dp(6f))
        }
        val texts = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(title(label, 16.5f))
        if (desc.isNotEmpty()) texts.addView(sub(desc, 13f))
        row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(Switch(ctx).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, v -> Effects.buzz(ctx, 25); onChange(v) }
        })
        return row
    }

    fun sliderRow(
        label: String, valueText: String, progress: Int, max: Int,
        onRelease: (() -> Unit)? = null, onChange: (Int) -> Unit
    ): LinearLayout {
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(6f), 0, dp(2f)) }
        val head = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        head.addView(title(label, 16f), LinearLayout.LayoutParams(0, -2, 1f))
        val valueTv = TextView(ctx).apply {
            text = valueText; textSize = 16f; setTextColor(theme.accent2)
            setTypeface(typeface, Typeface.BOLD)
        }
        head.addView(valueTv)
        box.addView(head)
        box.addView(SeekBar(ctx).apply {
            this.max = max; this.progress = progress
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

    fun animateIn(view: View, delay: Long = 0) {
        if (!Store.bool(ctx, "animations", true)) return
        view.alpha = 0f; view.translationY = dp(36f).toFloat(); view.scaleX = 0.96f; view.scaleY = 0.96f
        view.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
            .setStartDelay(delay).setDuration(520)
            .setInterpolator(OvershootInterpolator(1.1f)).start()
    }
}
