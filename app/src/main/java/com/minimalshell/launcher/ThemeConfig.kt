package com.minimalshell.launcher

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue

data class LauncherTheme(
    val id: String,
    val label: String,
    val bg: Int,
    val surface: Int,
    val border: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val accent: Int,
    val accentText: Int,
    val isLight: Boolean,
    val monoStyle: Boolean
)

object Themes {
    val MINIMAL_DARK = LauncherTheme(
        id = "minimal_dark",
        label = "Minimal Dark (MP02)",
        bg = Color.parseColor("#0A0A0A"),
        surface = Color.parseColor("#161616"),
        border = Color.parseColor("#2A2A2A"),
        textPrimary = Color.parseColor("#F2F2F2"),
        textSecondary = Color.parseColor("#8A8A8A"),
        accent = Color.parseColor("#E84327"),
        accentText = Color.parseColor("#FFFFFF"),
        isLight = false,
        monoStyle = false
    )

    val PAPER_LIGHT = LauncherTheme(
        id = "paper_light",
        label = "Paper Light (E-Ink)",
        bg = Color.parseColor("#F5F4F0"),
        surface = Color.parseColor("#EAE8E1"),
        border = Color.parseColor("#C8C4B8"),
        textPrimary = Color.parseColor("#141414"),
        textSecondary = Color.parseColor("#5F5E58"),
        accent = Color.parseColor("#E84327"),
        accentText = Color.parseColor("#FFFFFF"),
        isLight = true,
        monoStyle = false
    )

    val RETRO_LCD = LauncherTheme(
        id = "retro_lcd",
        label = "Retro LCD (90s)",
        bg = Color.parseColor("#B8C5A5"),
        surface = Color.parseColor("#A7B693"),
        border = Color.parseColor("#6D7B5D"),
        textPrimary = Color.parseColor("#1A2216"),
        textSecondary = Color.parseColor("#3B4732"),
        accent = Color.parseColor("#1A2216"),
        accentText = Color.parseColor("#B8C5A5"),
        isLight = true,
        monoStyle = true
    )

    val AMBER_TERM = LauncherTheme(
        id = "amber_term",
        label = "Amber Terminal",
        bg = Color.parseColor("#120D05"),
        surface = Color.parseColor("#1E1608"),
        border = Color.parseColor("#47330F"),
        textPrimary = Color.parseColor("#FFB000"),
        textSecondary = Color.parseColor("#A37000"),
        accent = Color.parseColor("#FFB000"),
        accentText = Color.parseColor("#120D05"),
        isLight = false,
        monoStyle = true
    )

    val ALL = listOf(MINIMAL_DARK, PAPER_LIGHT, RETRO_LCD, AMBER_TERM)

    fun byId(id: String?): LauncherTheme = ALL.firstOrNull { it.id == id } ?: MINIMAL_DARK
}

fun Context.dp(value: Int): Int = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_DIP,
    value.toFloat(),
    resources.displayMetrics
).toInt()

fun Context.roundedDrawable(
    fillColor: Int,
    strokeColor: Int = Color.TRANSPARENT,
    radiusDp: Int = 12,
    strokeDp: Int = 1
): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.RECTANGLE
    setColor(fillColor)
    cornerRadius = dp(radiusDp).toFloat()
    if (strokeColor != Color.TRANSPARENT && strokeDp > 0) {
        setStroke(dp(strokeDp), strokeColor)
    }
}

fun LauncherTheme.primaryTypeface(): Typeface =
    if (monoStyle) Typeface.MONOSPACE else Typeface.SANS_SERIF
