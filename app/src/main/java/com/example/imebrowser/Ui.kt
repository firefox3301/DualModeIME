package com.example.imebrowser

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Resources
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.TextView

/** Shared palette for the IME window and the setup screen. */
object Palette {
    const val INK = 0xFF0B0F14.toInt()
    const val BG = 0xFF0C1118.toInt()
    const val SURFACE = 0xFF141C26.toInt()
    const val SURFACE_2 = 0xFF1A2430.toInt()
    const val KEY = 0xFF232E3B.toInt()
    const val KEY_PRESSED = 0xFF34465A.toInt()
    const val KEY_ALT = 0xFF1A2330.toInt()
    const val TEXT = 0xFFF3F8FB.toInt()
    const val MUTED = 0xFF8CA0B0.toInt()
    const val DIM = 0xFF607484.toInt()
    const val ACCENT = 0xFF4DD0E1.toInt()
    const val ACCENT_DEEP = 0xFF0F8B9B.toInt()
    const val WARM = 0xFFFFCA6B.toInt()
    const val TOOLBAR = 0xFF0D151E.toInt()
    const val LIGHT_BG = 0xFFF4F7FB.toInt()
    const val LIGHT_SURFACE = 0xFFFFFFFF.toInt()
    const val LIGHT_TEXT = 0xFF14212C.toInt()
    const val LIGHT_MUTED = 0xFF647787.toInt()
    const val LIGHT_LINE = 0xFFE0E9F1.toInt()
}

/** Density conversion usable from any view builder or nested apply block. */
fun dp(value: Float): Int =
    (value * Resources.getSystem().displayMetrics.density + 0.5f).toInt()

/** Height of the system navigation bar, including the gesture area. */
fun navigationBarHeight(context: Context): Int {
    val id = context.resources.getIdentifier(
        "navigation_bar_height",
        "dimen",
        "android",
    )
    return if (id > 0) context.resources.getDimensionPixelSize(id) else 0
}

fun roundedDrawable(
    color: Int,
    radiusDp: Float,
    strokeColor: Int? = null,
    strokeWidthDp: Float = 1f,
): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.RECTANGLE
    setColor(color)
    cornerRadius = dp(radiusDp).toFloat()
    if (strokeColor != null) {
        setStroke(dp(strokeWidthDp), strokeColor)
    }
}

fun rippleDrawable(
    normalColor: Int,
    pressedColor: Int,
    radiusDp: Float,
    strokeColor: Int? = null,
): RippleDrawable {
    val content = roundedDrawable(normalColor, radiusDp, strokeColor)
    return RippleDrawable(ColorStateList.valueOf(pressedColor), content, null)
}

fun makeText(
    context: Context,
    text: String,
    sizeSp: Float,
    color: Int,
    bold: Boolean = false,
): TextView = TextView(context).apply {
    this.text = text
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    setTextColor(color)
    includeFontPadding = false
    gravity = Gravity.CENTER_VERTICAL
    typeface = Typeface.create(
        if (bold) "sans-serif-medium" else "sans-serif",
        Typeface.NORMAL,
    )
}

fun makeKey(
    context: Context,
    label: String,
    sizeSp: Float = 19f,
    normalColor: Int = Palette.KEY,
    pressedColor: Int = Palette.KEY_PRESSED,
    textColor: Int = Palette.TEXT,
    radiusDp: Float = 9f,
): TextView = TextView(context).apply {
    text = label
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    setTextColor(textColor)
    gravity = Gravity.CENTER
    includeFontPadding = false
    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    background = rippleDrawable(normalColor, pressedColor, radiusDp)
    isClickable = true
    isFocusable = false
    minWidth = 0
    minHeight = 0
    setPadding(dp(2f), 0, dp(2f), 0)
}

fun View.addPressScale() {
    setOnTouchListener { view, event ->
        when (event.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> view.animate()
                .scaleX(0.95f).scaleY(0.95f).setDuration(60).start()
            android.view.MotionEvent.ACTION_UP,
            android.view.MotionEvent.ACTION_CANCEL -> view.animate()
                .scaleX(1f).scaleY(1f).setDuration(90).start()
        }
        false
    }
}

