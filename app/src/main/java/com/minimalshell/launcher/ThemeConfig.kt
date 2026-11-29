package com.minimalshell.launcher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue

enum class BackdropStyle {
    NONE,
    DOT_MATRIX,
    SCANLINES,
    SOFT_GRADIENT,
    SWISS_BORDER
}

enum class IconRenderMode {
    PIXEL,
    DOT_MATRIX,
    LINE
}

data class LauncherTheme(
    val id: String,
    val label: String,
    val subtitle: String,
    val bg: Int,
    val bgSecondary: Int,
    val surface: Int,
    val border: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val accent: Int,
    val accentText: Int,
    val iconFg: Int,
    val iconTile: Int,
    val iconBorder: Int,
    val iconRenderMode: IconRenderMode,
    val isLight: Boolean,
    val cornerRadiusDp: Int,
    val tileRadiusDp: Int,
    val clockFontFamily: String,
    val clockFontStyle: Int,
    val uiFontFamily: String,
    val uiFontStyle: Int,
    val clockLetterSpacing: Float,
    val backdropStyle: BackdropStyle
)

object Themes {

    val PHOSPHOR_CRT = LauncherTheme(
        id = "phosphor_crt",
        label = "Phosphor CRT",
        subtitle = "Terminal mint · 16px pixel icons",
        bg = Color.parseColor("#06110B"),
        bgSecondary = Color.parseColor("#0A1C12"),
        surface = Color.parseColor("#0D1F15"),
        border = Color.parseColor("#215236"),
        textPrimary = Color.parseColor("#8CF7B5"),
        textSecondary = Color.parseColor("#4D9468"),
        accent = Color.parseColor("#72F2A8"),
        accentText = Color.parseColor("#06110B"),
        iconFg = Color.parseColor("#8CF7B5"),
        iconTile = Color.parseColor("#0B1C12"),
        iconBorder = Color.parseColor("#2A6844"),
        iconRenderMode = IconRenderMode.PIXEL,
        isLight = false,
        cornerRadiusDp = 4,
        tileRadiusDp = 4,
        clockFontFamily = "monospace",
        clockFontStyle = Typeface.BOLD,
        uiFontFamily = "monospace",
        uiFontStyle = Typeface.NORMAL,
        clockLetterSpacing = 0.04f,
        backdropStyle = BackdropStyle.SCANLINES
    )

    val NOTHING_DOT = LauncherTheme(
        id = "nothing_dot",
        label = "Nothing Dot",
        subtitle = "Pitch black · crimson · dot-matrix icons",
        bg = Color.parseColor("#080808"),
        bgSecondary = Color.parseColor("#111111"),
        surface = Color.parseColor("#141414"),
        border = Color.parseColor("#2B2B2B"),
        textPrimary = Color.parseColor("#F5F5F5"),
        textSecondary = Color.parseColor("#8A8A8A"),
        accent = Color.parseColor("#E83B28"),
        accentText = Color.parseColor("#FFFFFF"),
        iconFg = Color.parseColor("#F2F2F2"),
        iconTile = Color.parseColor("#141414"),
        iconBorder = Color.parseColor("#2E2E2E"),
        iconRenderMode = IconRenderMode.DOT_MATRIX,
        isLight = false,
        cornerRadiusDp = 16,
        tileRadiusDp = 14,
        clockFontFamily = "sans-serif-condensed-light",
        clockFontStyle = Typeface.NORMAL,
        uiFontFamily = "sans-serif-condensed",
        uiFontStyle = Typeface.NORMAL,
        clockLetterSpacing = 0.06f,
        backdropStyle = BackdropStyle.DOT_MATRIX
    )

    val EDITORIAL_INK = LauncherTheme(
        id = "editorial_ink",
        label = "Editorial Ink",
        subtitle = "Warm parchment · serif · fine line icons",
        bg = Color.parseColor("#F4EFE6"),
        bgSecondary = Color.parseColor("#EAE1D3"),
        surface = Color.parseColor("#ECE5D8"),
        border = Color.parseColor("#C9BEA9"),
        textPrimary = Color.parseColor("#1C1814"),
        textSecondary = Color.parseColor("#6B6052"),
        accent = Color.parseColor("#C84B31"),
        accentText = Color.parseColor("#FAF6F0"),
        iconFg = Color.parseColor("#1C1814"),
        iconTile = Color.parseColor("#ECE5D8"),
        iconBorder = Color.parseColor("#BFB39B"),
        iconRenderMode = IconRenderMode.LINE,
        isLight = true,
        cornerRadiusDp = 8,
        tileRadiusDp = 10,
        clockFontFamily = "serif",
        clockFontStyle = Typeface.NORMAL,
        uiFontFamily = "serif",
        uiFontStyle = Typeface.NORMAL,
        clockLetterSpacing = -0.02f,
        backdropStyle = BackdropStyle.SOFT_GRADIENT
    )

    val NORDIC_FROST = LauncherTheme(
        id = "nordic_frost",
        label = "Nordic Frost",
        subtitle = "Arctic slate · cyan · clean line icons",
        bg = Color.parseColor("#101720"),
        bgSecondary = Color.parseColor("#182433"),
        surface = Color.parseColor("#192330"),
        border = Color.parseColor("#2C3E54"),
        textPrimary = Color.parseColor("#E6F0FA"),
        textSecondary = Color.parseColor("#839AB5"),
        accent = Color.parseColor("#7DD3FC"),
        accentText = Color.parseColor("#0B1622"),
        iconFg = Color.parseColor("#D8EEFF"),
        iconTile = Color.parseColor("#172330"),
        iconBorder = Color.parseColor("#2E435B"),
        iconRenderMode = IconRenderMode.LINE,
        isLight = false,
        cornerRadiusDp = 16,
        tileRadiusDp = 14,
        clockFontFamily = "sans-serif-thin",
        clockFontStyle = Typeface.NORMAL,
        uiFontFamily = "sans-serif-light",
        uiFontStyle = Typeface.NORMAL,
        clockLetterSpacing = 0.03f,
        backdropStyle = BackdropStyle.SOFT_GRADIENT
    )

    val KYOTO_MATCHA = LauncherTheme(
        id = "kyoto_matcha",
        label = "Kyoto Matcha",
        subtitle = "Washi sage · 90s LCD pixel icons",
        bg = Color.parseColor("#DCE2CE"),
        bgSecondary = Color.parseColor("#CED6BD"),
        surface = Color.parseColor("#D2DAC1"),
        border = Color.parseColor("#8E9C7B"),
        textPrimary = Color.parseColor("#1E2E20"),
        textSecondary = Color.parseColor("#4B5E4D"),
        accent = Color.parseColor("#2E5739"),
        accentText = Color.parseColor("#EDF1E4"),
        iconFg = Color.parseColor("#1E2E20"),
        iconTile = Color.parseColor("#CED6BD"),
        iconBorder = Color.parseColor("#7D8D6A"),
        iconRenderMode = IconRenderMode.PIXEL,
        isLight = true,
        cornerRadiusDp = 6,
        tileRadiusDp = 4,
        clockFontFamily = "serif",
        clockFontStyle = Typeface.ITALIC,
        uiFontFamily = "monospace",
        uiFontStyle = Typeface.NORMAL,
        clockLetterSpacing = 0.0f,
        backdropStyle = BackdropStyle.SOFT_GRADIENT
    )

    val CYBER_AMBER = LauncherTheme(
        id = "cyber_amber",
        label = "Cyber Amber",
        subtitle = "Retro mainframe · amber pixel icons",
        bg = Color.parseColor("#0F0B04"),
        bgSecondary = Color.parseColor("#1A1206"),
        surface = Color.parseColor("#1A1307"),
        border = Color.parseColor("#543A0E"),
        textPrimary = Color.parseColor("#FFB423"),
        textSecondary = Color.parseColor("#A87312"),
        accent = Color.parseColor("#FFB423"),
        accentText = Color.parseColor("#0F0B04"),
        iconFg = Color.parseColor("#FFB423"),
        iconTile = Color.parseColor("#171005"),
        iconBorder = Color.parseColor("#63440F"),
        iconRenderMode = IconRenderMode.PIXEL,
        isLight = false,
        cornerRadiusDp = 2,
        tileRadiusDp = 2,
        clockFontFamily = "monospace",
        clockFontStyle = Typeface.BOLD,
        uiFontFamily = "monospace",
        uiFontStyle = Typeface.NORMAL,
        clockLetterSpacing = 0.05f,
        backdropStyle = BackdropStyle.SCANLINES
    )

    val BAUHAUS_SWISS = LauncherTheme(
        id = "bauhaus_swiss",
        label = "Bauhaus Swiss",
        subtitle = "Gallery white · cobalt · brutalist line",
        bg = Color.parseColor("#F8F8F6"),
        bgSecondary = Color.parseColor("#EFEFEB"),
        surface = Color.parseColor("#FFFFFF"),
        border = Color.parseColor("#181818"),
        textPrimary = Color.parseColor("#111111"),
        textSecondary = Color.parseColor("#575757"),
        accent = Color.parseColor("#1D4ED8"),
        accentText = Color.parseColor("#FFFFFF"),
        iconFg = Color.parseColor("#111111"),
        iconTile = Color.parseColor("#FFFFFF"),
        iconBorder = Color.parseColor("#181818"),
        iconRenderMode = IconRenderMode.LINE,
        isLight = true,
        cornerRadiusDp = 0,
        tileRadiusDp = 0,
        clockFontFamily = "sans-serif-black",
        clockFontStyle = Typeface.NORMAL,
        uiFontFamily = "sans-serif-condensed",
        uiFontStyle = Typeface.BOLD,
        clockLetterSpacing = -0.03f,
        backdropStyle = BackdropStyle.SWISS_BORDER
    )

    val MIDNIGHT_ROSE = LauncherTheme(
        id = "midnight_rose",
        label = "Midnight Rose",
        subtitle = "Obsidian plum · rose gold · fine line",
        bg = Color.parseColor("#120D14"),
        bgSecondary = Color.parseColor("#1D1421"),
        surface = Color.parseColor("#1E1622"),
        border = Color.parseColor("#3D2B42"),
        textPrimary = Color.parseColor("#F5E6EA"),
        textSecondary = Color.parseColor("#A58999"),
        accent = Color.parseColor("#E8929E"),
        accentText = Color.parseColor("#180E14"),
        iconFg = Color.parseColor("#F5DCE1"),
        iconTile = Color.parseColor("#1D1421"),
        iconBorder = Color.parseColor("#47324D"),
        iconRenderMode = IconRenderMode.LINE,
        isLight = false,
        cornerRadiusDp = 20,
        tileRadiusDp = 16,
        clockFontFamily = "sans-serif-light",
        clockFontStyle = Typeface.ITALIC,
        uiFontFamily = "sans-serif-light",
        uiFontStyle = Typeface.NORMAL,
        clockLetterSpacing = 0.02f,
        backdropStyle = BackdropStyle.SOFT_GRADIENT
    )

    val ALL = listOf(
        PHOSPHOR_CRT,
        NOTHING_DOT,
        EDITORIAL_INK,
        NORDIC_FROST,
        KYOTO_MATCHA,
        CYBER_AMBER,
        BAUHAUS_SWISS,
        MIDNIGHT_ROSE
    )

    fun byId(id: String?): LauncherTheme = when (id) {
        "minimal_dark" -> NOTHING_DOT
        "paper_light" -> EDITORIAL_INK
        "retro_lcd" -> KYOTO_MATCHA
        "amber_term" -> CYBER_AMBER
        else -> ALL.firstOrNull { it.id == id } ?: PHOSPHOR_CRT
    }
}

object FontOverrides {
    const val THEME = "theme"
    const val SANS = "sans"
    const val SERIF = "serif"
    const val CONDENSED = "condensed"
    const val MONO = "mono"

    val ALL = listOf(
        THEME to "Theme Default",
        SANS to "Clean Sans",
        SERIF to "Editorial Serif",
        CONDENSED to "Swiss Condensed",
        MONO to "Terminal Mono"
    )
}

object IconStyles {
    const val THEME = "theme"
    const val PIXEL = "pixel"
    const val DOT_MATRIX = "dot"
    const val LINE = "line"

    val ALL = listOf(
        THEME to "Theme Style",
        PIXEL to "Pixel 16×16",
        DOT_MATRIX to "Dot Matrix",
        LINE to "Minimal Line"
    )

    fun resolve(styleId: String, theme: LauncherTheme): IconRenderMode = when (styleId) {
        PIXEL -> IconRenderMode.PIXEL
        DOT_MATRIX -> IconRenderMode.DOT_MATRIX
        LINE -> IconRenderMode.LINE
        else -> theme.iconRenderMode
    }
}

fun LauncherTheme.uiTypeface(override: String = FontOverrides.THEME): Typeface = when (override) {
    FontOverrides.SANS -> Typeface.create("sans-serif-light", Typeface.NORMAL)
    FontOverrides.SERIF -> Typeface.create("serif", Typeface.NORMAL)
    FontOverrides.CONDENSED -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
    FontOverrides.MONO -> Typeface.MONOSPACE
    else -> Typeface.create(uiFontFamily, uiFontStyle)
}

fun LauncherTheme.clockTypeface(override: String = FontOverrides.THEME): Typeface = when (override) {
    FontOverrides.SANS -> Typeface.create("sans-serif-thin", Typeface.NORMAL)
    FontOverrides.SERIF -> Typeface.create("serif", Typeface.NORMAL)
    FontOverrides.CONDENSED -> Typeface.create("sans-serif-condensed-light", Typeface.NORMAL)
    FontOverrides.MONO -> Typeface.create("monospace", Typeface.BOLD)
    else -> Typeface.create(clockFontFamily, clockFontStyle)
}

fun LauncherTheme.monoTypeface(): Typeface = Typeface.MONOSPACE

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

fun Context.themeBackdropDrawable(theme: LauncherTheme): Drawable = object : Drawable() {
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val patternPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var cachedHeight = -1

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return

        if (theme.backdropStyle == BackdropStyle.SOFT_GRADIENT) {
            if (cachedHeight != b.height()) {
                cachedHeight = b.height()
                bgPaint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    theme.bg, theme.bgSecondary, Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(b, bgPaint)
        } else {
            bgPaint.shader = null
            bgPaint.color = theme.bg
            canvas.drawRect(b, bgPaint)
        }

        when (theme.backdropStyle) {
            BackdropStyle.DOT_MATRIX -> {
                patternPaint.color = theme.border
                patternPaint.alpha = 110
                val step = dp(20).toFloat()
                val r = dp(1).toFloat()
                var y = step
                while (y < h) {
                    var x = step
                    while (x < w) {
                        canvas.drawCircle(x, y, r, patternPaint)
                        x += step
                    }
                    y += step
                }
            }
            BackdropStyle.SCANLINES -> {
                patternPaint.color = theme.accent
                patternPaint.alpha = 14
                patternPaint.strokeWidth = 1f
                val step = dp(4).toFloat()
                var y = 0f
                while (y < h) {
                    canvas.drawLine(0f, y, w, y, patternPaint)
                    y += step
                }
            }
            BackdropStyle.SWISS_BORDER -> {
                patternPaint.color = theme.border
                patternPaint.style = Paint.Style.STROKE
                patternPaint.strokeWidth = dp(2).toFloat()
                val inset = dp(8).toFloat()
                canvas.drawRect(inset, inset, w - inset, h - inset, patternPaint)
            }
            else -> {}
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
