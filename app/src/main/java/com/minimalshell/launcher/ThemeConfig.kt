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
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue

enum class BackdropStyle {
    NONE,
    DOT_MATRIX,
    SCANLINES,
    SOFT_GRADIENT,
    SWISS_BORDER
}

enum class BuiltInIconStyle(val id: String, val label: String) {
    ARCTICONS_LINE("arc_line", "Arcticons Line"),
    OUTLINE_TILE("outline_tile", "Outline Tile"),
    SOFT_FILL("soft_fill", "Soft Fill"),
    STICKER("sticker", "Sticker"),
    PIXEL_24("pixel_24", "Pixel 24×24"),
    MINIMAL_DOTS("dots", "Minimal Dots")
}

object IconStyles {
    const val THEME = "theme"

    val ALL: List<Pair<String, String>> = listOf(THEME to "Theme Default") +
        BuiltInIconStyle.values().map { it.id to it.label }

    fun resolve(styleId: String, theme: LauncherTheme): BuiltInIconStyle =
        BuiltInIconStyle.values().firstOrNull { it.id == styleId } ?: theme.defaultIconStyle
}

object IconShapes {
    const val THEME = "theme"
    const val SQUIRCLE = "squircle"
    const val CIRCLE = "circle"
    const val SQUARE = "square"

    val ALL = listOf(
        THEME to "Theme Shape",
        SQUIRCLE to "Squircle",
        CIRCLE to "Circle",
        SQUARE to "Sharp"
    )

    fun radiusFraction(shapeId: String, theme: LauncherTheme): Float = when (shapeId) {
        CIRCLE -> 0.50f
        SQUIRCLE -> 0.28f
        SQUARE -> 0.04f
        else -> (theme.tileRadiusDp / 48f).coerceIn(0f, 0.50f)
    }
}

object FontOverrides {
    const val THEME = "theme"
    const val OUTFIT = "outfit"
    const val SPACE = "space"
    const val PLAYFAIR = "playfair"
    const val MONO = "mono"
    const val CONDENSED = "condensed"
    const val PIXEL = "pixel"
    const val CUSTOM = "custom"

    val ALL = listOf(
        THEME to "Theme Default",
        OUTFIT to "Outfit",
        SPACE to "Space Grotesk",
        PLAYFAIR to "Playfair Serif",
        MONO to "JetBrains Mono",
        CONDENSED to "Barlow Condensed",
        PIXEL to "Silkscreen Pixel"
    )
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
    val defaultIconStyle: BuiltInIconStyle,
    val isLight: Boolean,
    val cornerRadiusDp: Int,
    val tileRadiusDp: Int,
    val clockFontKey: String,
    val uiFontKey: String,
    val clockLetterSpacing: Float,
    val backdropStyle: BackdropStyle
)

object Themes {

    val PHOSPHOR_CRT = LauncherTheme(
        id = "phosphor_crt",
        label = "Phosphor CRT",
        subtitle = "JetBrains Mono · Pixel 24×24",
        bg = Color.parseColor("#06110B"),
        bgSecondary = Color.parseColor("#0A1C12"),
        surface = Color.parseColor("#0D1F15"),
        border = Color.parseColor("#215236"),
        textPrimary = Color.parseColor("#8CF7B5"),
        textSecondary = Color.parseColor("#4D9468"),
        accent = Color.parseColor("#72F2A8"),
        accentText = Color.parseColor("#06110B"),
        iconFg = Color.parseColor("#8CF7B5"),
        iconTile = Color.parseColor("#0B1E14"),
        iconBorder = Color.parseColor("#2A6844"),
        defaultIconStyle = BuiltInIconStyle.PIXEL_24,
        isLight = false,
        cornerRadiusDp = 4,
        tileRadiusDp = 4,
        clockFontKey = FontOverrides.MONO,
        uiFontKey = FontOverrides.MONO,
        clockLetterSpacing = 0.03f,
        backdropStyle = BackdropStyle.SCANLINES
    )

    val NOTHING_DOT = LauncherTheme(
        id = "nothing_dot",
        label = "Nothing Dot",
        subtitle = "Space Grotesk · Arcticons Line",
        bg = Color.parseColor("#080808"),
        bgSecondary = Color.parseColor("#111111"),
        surface = Color.parseColor("#141414"),
        border = Color.parseColor("#2B2B2B"),
        textPrimary = Color.parseColor("#F5F5F5"),
        textSecondary = Color.parseColor("#8A8A8A"),
        accent = Color.parseColor("#E83B28"),
        accentText = Color.parseColor("#FFFFFF"),
        iconFg = Color.parseColor("#F2F2F2"),
        iconTile = Color.parseColor("#151515"),
        iconBorder = Color.parseColor("#2E2E2E"),
        defaultIconStyle = BuiltInIconStyle.ARCTICONS_LINE,
        isLight = false,
        cornerRadiusDp = 16,
        tileRadiusDp = 14,
        clockFontKey = FontOverrides.SPACE,
        uiFontKey = FontOverrides.SPACE,
        clockLetterSpacing = 0.02f,
        backdropStyle = BackdropStyle.DOT_MATRIX
    )

    val EDITORIAL_INK = LauncherTheme(
        id = "editorial_ink",
        label = "Editorial Ink",
        subtitle = "Playfair Serif · Outline Tile",
        bg = Color.parseColor("#F4EFE6"),
        bgSecondary = Color.parseColor("#EAE1D3"),
        surface = Color.parseColor("#ECE5D8"),
        border = Color.parseColor("#C9BEA9"),
        textPrimary = Color.parseColor("#1C1814"),
        textSecondary = Color.parseColor("#6B6052"),
        accent = Color.parseColor("#C84B31"),
        accentText = Color.parseColor("#FAF6F0"),
        iconFg = Color.parseColor("#1C1814"),
        iconTile = Color.parseColor("#EDE6D9"),
        iconBorder = Color.parseColor("#BFB39B"),
        defaultIconStyle = BuiltInIconStyle.OUTLINE_TILE,
        isLight = true,
        cornerRadiusDp = 10,
        tileRadiusDp = 12,
        clockFontKey = FontOverrides.PLAYFAIR,
        uiFontKey = FontOverrides.PLAYFAIR,
        clockLetterSpacing = -0.02f,
        backdropStyle = BackdropStyle.SOFT_GRADIENT
    )

    val NORDIC_FROST = LauncherTheme(
        id = "nordic_frost",
        label = "Nordic Frost",
        subtitle = "Outfit · Soft Fill Badges",
        bg = Color.parseColor("#101720"),
        bgSecondary = Color.parseColor("#182433"),
        surface = Color.parseColor("#192330"),
        border = Color.parseColor("#2C3E54"),
        textPrimary = Color.parseColor("#E6F0FA"),
        textSecondary = Color.parseColor("#839AB5"),
        accent = Color.parseColor("#7DD3FC"),
        accentText = Color.parseColor("#0B1622"),
        iconFg = Color.parseColor("#D8EEFF"),
        iconTile = Color.parseColor("#1B2B3C"),
        iconBorder = Color.parseColor("#324B66"),
        defaultIconStyle = BuiltInIconStyle.SOFT_FILL,
        isLight = false,
        cornerRadiusDp = 18,
        tileRadiusDp = 16,
        clockFontKey = FontOverrides.OUTFIT,
        uiFontKey = FontOverrides.OUTFIT,
        clockLetterSpacing = 0.01f,
        backdropStyle = BackdropStyle.SOFT_GRADIENT
    )

    val KYOTO_MATCHA = LauncherTheme(
        id = "kyoto_matcha",
        label = "Kyoto Matcha",
        subtitle = "Playfair · Sticker Badges",
        bg = Color.parseColor("#E5E9DB"),
        bgSecondary = Color.parseColor("#D6DEC7"),
        surface = Color.parseColor("#DCE2CE"),
        border = Color.parseColor("#9BA889"),
        textPrimary = Color.parseColor("#1E2E20"),
        textSecondary = Color.parseColor("#4B5E4D"),
        accent = Color.parseColor("#346140"),
        accentText = Color.parseColor("#F1F4EA"),
        iconFg = Color.parseColor("#1E2E20"),
        iconTile = Color.parseColor("#D3DCC3"),
        iconBorder = Color.parseColor("#859673"),
        defaultIconStyle = BuiltInIconStyle.STICKER,
        isLight = true,
        cornerRadiusDp = 14,
        tileRadiusDp = 14,
        clockFontKey = FontOverrides.PLAYFAIR,
        uiFontKey = FontOverrides.OUTFIT,
        clockLetterSpacing = 0.0f,
        backdropStyle = BackdropStyle.SOFT_GRADIENT
    )

    val CYBER_AMBER = LauncherTheme(
        id = "cyber_amber",
        label = "Cyber Amber",
        subtitle = "JetBrains Mono · Pixel 24×24",
        bg = Color.parseColor("#0F0B04"),
        bgSecondary = Color.parseColor("#1A1206"),
        surface = Color.parseColor("#1A1307"),
        border = Color.parseColor("#543A0E"),
        textPrimary = Color.parseColor("#FFB423"),
        textSecondary = Color.parseColor("#A87312"),
        accent = Color.parseColor("#FFB423"),
        accentText = Color.parseColor("#0F0B04"),
        iconFg = Color.parseColor("#FFB423"),
        iconTile = Color.parseColor("#181105"),
        iconBorder = Color.parseColor("#63440F"),
        defaultIconStyle = BuiltInIconStyle.PIXEL_24,
        isLight = false,
        cornerRadiusDp = 2,
        tileRadiusDp = 3,
        clockFontKey = FontOverrides.MONO,
        uiFontKey = FontOverrides.MONO,
        clockLetterSpacing = 0.04f,
        backdropStyle = BackdropStyle.SCANLINES
    )

    val BAUHAUS_SWISS = LauncherTheme(
        id = "bauhaus_swiss",
        label = "Bauhaus Swiss",
        subtitle = "Barlow Condensed · Sharp Tile",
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
        defaultIconStyle = BuiltInIconStyle.OUTLINE_TILE,
        isLight = true,
        cornerRadiusDp = 0,
        tileRadiusDp = 0,
        clockFontKey = FontOverrides.CONDENSED,
        uiFontKey = FontOverrides.CONDENSED,
        clockLetterSpacing = 0.01f,
        backdropStyle = BackdropStyle.SWISS_BORDER
    )

    val MIDNIGHT_ROSE = LauncherTheme(
        id = "midnight_rose",
        label = "Midnight Rose",
        subtitle = "Outfit · Soft Rose Fill",
        bg = Color.parseColor("#120D14"),
        bgSecondary = Color.parseColor("#1D1421"),
        surface = Color.parseColor("#1E1622"),
        border = Color.parseColor("#3D2B42"),
        textPrimary = Color.parseColor("#F5E6EA"),
        textSecondary = Color.parseColor("#A58999"),
        accent = Color.parseColor("#E8929E"),
        accentText = Color.parseColor("#180E14"),
        iconFg = Color.parseColor("#F5DCE1"),
        iconTile = Color.parseColor("#211726"),
        iconBorder = Color.parseColor("#4B3552"),
        defaultIconStyle = BuiltInIconStyle.SOFT_FILL,
        isLight = false,
        cornerRadiusDp = 20,
        tileRadiusDp = 24,
        clockFontKey = FontOverrides.OUTFIT,
        uiFontKey = FontOverrides.OUTFIT,
        clockLetterSpacing = 0.01f,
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
        else -> ALL.firstOrNull { it.id == id } ?: NOTHING_DOT
    }
}

fun LauncherTheme.uiTypeface(context: Context, override: String = FontOverrides.THEME): Typeface =
    FontManager.uiTypeface(context, this, override)

fun LauncherTheme.boldTypeface(context: Context, override: String = FontOverrides.THEME): Typeface =
    FontManager.boldTypeface(context, this, override)

fun LauncherTheme.clockTypeface(context: Context, override: String = FontOverrides.THEME): Typeface =
    FontManager.clockTypeface(context, this, override)

fun LauncherTheme.monoTypeface(context: Context): Typeface =
    FontManager.monoTypeface(context, bold = false)

fun LauncherTheme.monoBoldTypeface(context: Context): Typeface =
    FontManager.monoTypeface(context, bold = true)

fun blendColors(base: Int, mix: Int, ratio: Float): Int {
    val t = ratio.coerceIn(0f, 1f)
    val inv = 1f - t
    val a = (Color.alpha(base) * inv + Color.alpha(mix) * t).toInt().coerceIn(0, 255)
    val r = (Color.red(base) * inv + Color.red(mix) * t).toInt().coerceIn(0, 255)
    val g = (Color.green(base) * inv + Color.green(mix) * t).toInt().coerceIn(0, 255)
    val b = (Color.blue(base) * inv + Color.blue(mix) * t).toInt().coerceIn(0, 255)
    return Color.argb(a, r, g, b)
}

fun Context.pressableDrawable(
    fillColor: Int,
    strokeColor: Int = Color.TRANSPARENT,
    pressedFillColor: Int,
    pressedStrokeColor: Int = strokeColor,
    radiusDp: Int = 12,
    strokeDp: Int = 1
): StateListDrawable = StateListDrawable().apply {
    addState(
        intArrayOf(android.R.attr.state_pressed),
        roundedDrawable(pressedFillColor, pressedStrokeColor, radiusDp, strokeDp)
    )
    addState(
        intArrayOf(),
        roundedDrawable(fillColor, strokeColor, radiusDp, strokeDp)
    )
}

fun Context.themeCardDrawable(
    theme: LauncherTheme,
    radiusDp: Int = minOf(theme.cornerRadiusDp, 12),
    selected: Boolean = false,
    strokeDp: Int = if (selected) 2 else 1
): StateListDrawable {
    val pressedFill = blendColors(theme.surface, theme.accent, if (theme.isLight) 0.14f else 0.18f)
    val normalStroke = if (selected) theme.accent else theme.border
    return pressableDrawable(
        fillColor = theme.surface,
        strokeColor = normalStroke,
        pressedFillColor = pressedFill,
        pressedStrokeColor = theme.accent,
        radiusDp = radiusDp,
        strokeDp = strokeDp
    )
}

fun Context.themeAccentDrawable(
    theme: LauncherTheme,
    radiusDp: Int = minOf(theme.cornerRadiusDp, 12)
): StateListDrawable {
    val pressedFill = blendColors(theme.accent, theme.bg, 0.22f)
    return pressableDrawable(
        fillColor = theme.accent,
        strokeColor = Color.TRANSPARENT,
        pressedFillColor = pressedFill,
        pressedStrokeColor = Color.TRANSPARENT,
        radiusDp = radiusDp,
        strokeDp = 0
    )
}

fun Context.themeTilePressDrawable(
    theme: LauncherTheme,
    radiusDp: Int = minOf(theme.cornerRadiusDp, 14)
): StateListDrawable {
    val pressedFill = Color.argb(
        if (theme.isLight) 42 else 55,
        Color.red(theme.accent),
        Color.green(theme.accent),
        Color.blue(theme.accent)
    )
    return pressableDrawable(
        fillColor = Color.TRANSPARENT,
        strokeColor = Color.TRANSPARENT,
        pressedFillColor = pressedFill,
        pressedStrokeColor = theme.border,
        radiusDp = radiusDp,
        strokeDp = 1
    )
}

fun Context.sheetBackgroundDrawable(
    fillColor: Int,
    strokeColor: Int,
    topRadiusDp: Int,
    strokeDp: Int = 1
): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.RECTANGLE
    setColor(fillColor)
    val r = dp(topRadiusDp).toFloat()
    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
    if (strokeColor != Color.TRANSPARENT && strokeDp > 0) {
        setStroke(dp(strokeDp), strokeColor)
    }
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
