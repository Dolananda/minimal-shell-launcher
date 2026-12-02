package com.minimalshell.launcher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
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
    SOFT_GRADIENT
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

object BgContrastModes {
    const val AUTO = "auto"
    const val LIGHT_TEXT = "light_text"
    const val DARK_TEXT = "dark_text"

    val ALL = listOf(
        AUTO to "Auto",
        LIGHT_TEXT to "Light Text",
        DARK_TEXT to "Dark Text"
    )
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
    val backdropStyle: BackdropStyle,
    val liquidGlass: Boolean = false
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
        KYOTO_MATCHA,
        CYBER_AMBER,
        MIDNIGHT_ROSE
    )

    fun byId(id: String?): LauncherTheme = when (id) {
        "minimal_dark", "nordic_frost" -> NOTHING_DOT
        "paper_light", "bauhaus_swiss" -> EDITORIAL_INK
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

fun LauncherTheme.effectiveUiTextScale(fontOverride: String = FontOverrides.THEME): Float {
    val key = if (fontOverride == FontOverrides.THEME) uiFontKey else fontOverride
    return when (key) {
        FontOverrides.MONO -> 0.86f
        FontOverrides.PIXEL -> 0.80f
        else -> 1.0f
    }
}

fun LauncherTheme.effectiveClockTextScale(fontOverride: String = FontOverrides.THEME): Float {
    val key = if (fontOverride == FontOverrides.THEME) clockFontKey else fontOverride
    return when (key) {
        FontOverrides.MONO -> 0.88f
        FontOverrides.PIXEL -> 0.78f
        else -> 1.0f
    }
}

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
    if (theme.liquidGlass) {
        return StateListDrawable().apply {
            addState(
                intArrayOf(android.R.attr.state_pressed),
                liquidGlassDrawable(theme, radiusDp = radiusDp, selected = selected, pressed = true)
            )
            addState(
                intArrayOf(),
                liquidGlassDrawable(theme, radiusDp = radiusDp, selected = selected, pressed = false)
            )
        }
    }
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
            else -> {}
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}


fun Context.liquidGlassDrawable(
    theme: LauncherTheme,
    radiusDp: Int = minOf(theme.cornerRadiusDp, 14),
    selected: Boolean = false,
    pressed: Boolean = false
): Drawable = object : Drawable() {
    private val rPx = dp(radiusDp).toFloat()
    private val strokePx = if (selected) dp(2).coerceAtLeast(2).toFloat() else maxOf(1.5f, dp(1).toFloat())
    private val rect = RectF()
    private val innerRect = RectF()
    private val clipPath = Path()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokePx
    }
    private val innerRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }

    private fun rebuildShaders(w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        val isLight = theme.isLight

        val baseTint = if (pressed) {
            blendColors(theme.surface, theme.accent, if (isLight) 0.14f else 0.20f)
        } else {
            theme.surface
        }

        val topFill = if (isLight) {
            Color.argb(if (pressed) 168 else 132, 255, 255, 255)
        } else {
            val lift = blendColors(baseTint, Color.WHITE, 0.08f)
            Color.argb(if (pressed) 128 else 86, Color.red(lift), Color.green(lift), Color.blue(lift))
        }
        val botFill = if (isLight) {
            Color.argb(if (pressed) 152 else 112, Color.red(baseTint), Color.green(baseTint), Color.blue(baseTint))
        } else {
            Color.argb(if (pressed) 144 else 110, Color.red(baseTint), Color.green(baseTint), Color.blue(baseTint))
        }
        fillPaint.shader = LinearGradient(0f, 0f, 0f, h, topFill, botFill, Shader.TileMode.CLAMP)

        val sheenTop = if (isLight) Color.argb(74, 255, 255, 255) else Color.argb(32, 255, 255, 255)
        val sheenMid = if (isLight) Color.argb(14, 255, 255, 255) else Color.argb(6, 255, 255, 255)
        sheenPaint.shader = LinearGradient(
            0f, 0f, 0f, h * 0.48f,
            intArrayOf(sheenTop, sheenMid, Color.TRANSPARENT),
            floatArrayOf(0f, 0.50f, 1f),
            Shader.TileMode.CLAMP
        )

        val rimStart = when {
            selected -> theme.accent
            isLight -> Color.argb(190, 255, 255, 255)
            else -> Color.argb(118, 255, 255, 255)
        }
        val rimMid = when {
            selected -> Color.argb(95, Color.red(theme.accent), Color.green(theme.accent), Color.blue(theme.accent))
            isLight -> Color.argb(42, 145, 155, 170)
            else -> Color.argb(20, 255, 255, 255)
        }
        val rimEnd = when {
            selected -> theme.accent
            isLight -> Color.argb(135, 255, 255, 255)
            else -> Color.argb(66, 255, 255, 255)
        }
        rimPaint.shader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(rimStart, rimMid, rimEnd),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )

        innerRimPaint.shader = LinearGradient(
            0f, 0f, 0f, h,
            if (isLight) Color.argb(68, 255, 255, 255) else Color.argb(26, 255, 255, 255),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        val half = strokePx / 2f
        rect.set(bounds.left + half, bounds.top + half, bounds.right - half, bounds.bottom - half)
        val inset = strokePx + 1f
        innerRect.set(bounds.left + inset, bounds.top + inset, bounds.right - inset, bounds.bottom - inset)
        clipPath.reset()
        val clampedR = minOf(rPx, minOf(w, h) / 2f)
        clipPath.addRoundRect(rect, clampedR, clampedR, Path.Direction.CW)
        rebuildShaders(w, h)
    }

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val clampedR = minOf(rPx, minOf(w, h) / 2f)

        canvas.drawRoundRect(rect, clampedR, clampedR, fillPaint)

        val save = canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.48f, sheenPaint)
        canvas.restoreToCount(save)

        if (innerRect.width() > 4f && innerRect.height() > 4f) {
            val innerR = (clampedR - strokePx).coerceAtLeast(0f)
            canvas.drawRoundRect(innerRect, innerR, innerR, innerRimPaint)
        }
        canvas.drawRoundRect(rect, clampedR, clampedR, rimPaint)
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha
        sheenPaint.alpha = alpha
        rimPaint.alpha = alpha
        innerRimPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

fun Context.liquidGlassSheetDrawable(
    theme: LauncherTheme,
    topRadiusDp: Int = minOf(theme.cornerRadiusDp + 6, 22)
): Drawable = object : Drawable() {
    private val rPx = dp(topRadiusDp).toFloat()
    private val strokePx = maxOf(1.5f, dp(1).toFloat())
    private val rect = RectF()
    private val clipPath = Path()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokePx
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val half = strokePx / 2f
        rect.set(bounds.left + half, bounds.top + half, bounds.right - half, bounds.bottom + strokePx)
        val clampedR = minOf(rPx, w / 2f)
        clipPath.reset()
        clipPath.addRoundRect(
            rect,
            floatArrayOf(clampedR, clampedR, clampedR, clampedR, 0f, 0f, 0f, 0f),
            Path.Direction.CW
        )

        val isLight = theme.isLight
        val topFill = if (isLight) {
            Color.argb(218, 250, 251, 253)
        } else {
            val lift = blendColors(theme.bgSecondary, Color.WHITE, 0.08f)
            Color.argb(212, Color.red(lift), Color.green(lift), Color.blue(lift))
        }
        val botFill = if (isLight) {
            Color.argb(232, Color.red(theme.bg), Color.green(theme.bg), Color.blue(theme.bg))
        } else {
            Color.argb(230, Color.red(theme.bg), Color.green(theme.bg), Color.blue(theme.bg))
        }
        fillPaint.shader = LinearGradient(0f, 0f, 0f, h, topFill, botFill, Shader.TileMode.CLAMP)

        sheenPaint.shader = LinearGradient(
            0f, 0f, 0f, dp(42).toFloat(),
            if (isLight) Color.argb(72, 255, 255, 255) else Color.argb(30, 255, 255, 255),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )

        rimPaint.shader = LinearGradient(
            0f, 0f, w, h * 0.4f,
            intArrayOf(
                if (isLight) Color.argb(195, 255, 255, 255) else Color.argb(115, 255, 255, 255),
                if (isLight) Color.argb(65, 160, 170, 185) else Color.argb(32, 255, 255, 255),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun draw(canvas: Canvas) {
        if (bounds.width() <= 0 || bounds.height() <= 0) return
        canvas.drawPath(clipPath, fillPaint)
        val save = canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + dp(42).toFloat(), sheenPaint)
        canvas.restoreToCount(save)
        canvas.drawPath(clipPath, rimPaint)
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha
        sheenPaint.alpha = alpha
        rimPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

fun liquidGlassBackdropScrim(isLight: Boolean): GradientDrawable = GradientDrawable(
    GradientDrawable.Orientation.TOP_BOTTOM,
    if (isLight) {
        intArrayOf(
            Color.argb(88, 255, 255, 255),
            Color.argb(62, 240, 244, 250),
            Color.argb(78, 232, 238, 246)
        )
    } else {
        intArrayOf(
            Color.argb(24, 255, 255, 255),
            Color.argb(68, 10, 14, 20),
            Color.argb(96, 6, 8, 14)
        )
    }
)
