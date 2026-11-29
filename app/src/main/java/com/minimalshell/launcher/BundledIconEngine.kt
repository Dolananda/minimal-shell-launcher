package com.minimalshell.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import org.json.JSONObject
import java.util.Locale

class BundledIconEngine(private val context: Context) {

    private var packageToArcRes: Map<String, String> = emptyMap()
    private var bundledArcDrawables: List<String> = emptyList()
    @Volatile
    private var initialized = false

    fun ensureLoaded() {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            runCatching {
                context.assets.open("bundled_arcticons_map.json").bufferedReader(Charsets.UTF_8).use { reader ->
                    val root = JSONObject(reader.readText())
                    val pkgs = root.optJSONObject("packages")
                    val map = HashMap<String, String>(1024)
                    if (pkgs != null) {
                        val keys = pkgs.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            map[k] = pkgs.getString(k)
                        }
                    }
                    val drawArr = root.optJSONArray("drawables")
                    val list = ArrayList<String>(drawArr?.length() ?: 0)
                    if (drawArr != null) {
                        for (i in 0 until drawArr.length()) {
                            list.add(drawArr.getString(i))
                        }
                    }
                    packageToArcRes = map
                    bundledArcDrawables = list
                }
            }
            initialized = true
        }
    }

    fun getAllBundledArcticons(): List<String> {
        ensureLoaded()
        return bundledArcDrawables
    }

    fun hasBundledPack(): Boolean {
        ensureLoaded()
        return bundledArcDrawables.isNotEmpty()
    }

    fun renderAppIcon(
        packageName: String,
        originalLabel: String,
        displayLabel: String,
        customIconKey: String?,
        sizePx: Int,
        theme: LauncherTheme,
        style: BuiltInIconStyle,
        shapeId: String
    ): Bitmap {
        ensureLoaded()

        if (style == BuiltInIconStyle.MINIMAL_DOTS) {
            return renderMinimalDot(packageName, originalLabel, sizePx, theme)
        }

        val catId = CustomIconPack.autoIconId(packageName, originalLabel)
        val vectorDrawable = resolveVectorDrawable(packageName, catId, customIconKey, style)

        if (vectorDrawable == null) {
            // Clean fallback: monogram or legacy custom pack if built locally without bundle_assets.py
            val mode = when (style) {
                BuiltInIconStyle.PIXEL_24 -> IconRenderMode.PIXEL
                else -> IconRenderMode.LINE
            }
            val legacyCat = customIconKey?.takeIf { !it.startsWith("ic_") } ?: catId
            return CustomIconPack.renderIcon(context, legacyCat, displayLabel, sizePx, theme, mode, shapeId)
        }

        return renderStyledVector(vectorDrawable, sizePx, theme, style, shapeId)
    }

    fun renderByResourceOrCategory(
        key: String,
        fallbackLabel: String,
        sizePx: Int,
        theme: LauncherTheme,
        style: BuiltInIconStyle,
        shapeId: String
    ): Bitmap {
        ensureLoaded()
        if (style == BuiltInIconStyle.MINIMAL_DOTS) {
            return renderMinimalDot(key, fallbackLabel, sizePx, theme)
        }
        val drawable = when {
            key.startsWith("ic_") -> loadResDrawable(key)
            style == BuiltInIconStyle.PIXEL_24 -> loadResDrawable("ic_px_$key") ?: loadResDrawable("ic_lu_$key")
            else -> loadResDrawable("ic_lu_$key") ?: loadResDrawable("ic_px_$key")
        }
        if (drawable == null) {
            val mode = if (style == BuiltInIconStyle.PIXEL_24) IconRenderMode.PIXEL else IconRenderMode.LINE
            return CustomIconPack.renderIcon(context, key.removePrefix("ic_arc_").removePrefix("ic_px_").removePrefix("ic_lu_"), fallbackLabel, sizePx, theme, mode, shapeId)
        }
        return renderStyledVector(drawable, sizePx, theme, style, shapeId)
    }

    private fun resolveVectorDrawable(
        packageName: String,
        catId: String?,
        customIconKey: String?,
        style: BuiltInIconStyle
    ): Drawable? {
        // 1. User explicit override always wins
        if (!customIconKey.isNullOrBlank()) {
            if (customIconKey.startsWith("ic_")) {
                loadResDrawable(customIconKey)?.let { return it }
            } else {
                if (style == BuiltInIconStyle.PIXEL_24) {
                    loadResDrawable("ic_px_$customIconKey")?.let { return it }
                }
                loadResDrawable("ic_lu_$customIconKey")?.let { return it }
                loadResDrawable("ic_arc_$customIconKey")?.let { return it }
            }
        }

        // 2. Pixel 24x24 style prefers real Pixelarticons category vectors, then bundled Arcticons
        if (style == BuiltInIconStyle.PIXEL_24) {
            if (catId != null) {
                loadResDrawable("ic_px_$catId")?.let { return it }
            }
            packageToArcRes[packageName]?.let { resName ->
                loadResDrawable(resName)?.let { return it }
            }
            return null
        }

        // 3. Arcticons Line / Outline Tile / Soft Fill / Sticker:
        //    Exact Arcticons brand icon first, then studio Lucide category icon!
        packageToArcRes[packageName]?.let { resName ->
            loadResDrawable(resName)?.let { return it }
        }
        if (catId != null) {
            loadResDrawable("ic_lu_$catId")?.let { return it }
            loadResDrawable("ic_arc_$catId")?.let { return it }
        }
        return null
    }

    private fun loadResDrawable(resName: String): Drawable? {
        val id = context.resources.getIdentifier(resName, "drawable", context.packageName)
        if (id == 0) return null
        return runCatching { context.resources.getDrawable(id, null)?.mutate() }.getOrNull()
    }

    private fun renderStyledVector(
        drawable: Drawable,
        sizePx: Int,
        theme: LauncherTheme,
        iconStyle: BuiltInIconStyle,
        shapeId: String
    ): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val w = sizePx.toFloat()
        val radiusPx = w * IconShapes.radiusFraction(shapeId, theme)

        val glyphColor: Int
        val innerPad: Int

        when (iconStyle) {
            BuiltInIconStyle.ARCTICONS_LINE -> {
                // Floating crisp Arcticons stroke — zero box, pure calm minimalism
                glyphColor = theme.iconFg
                innerPad = (sizePx * 0.07f).toInt()
            }
            BuiltInIconStyle.OUTLINE_TILE -> {
                val strokeW = context.dp(if (theme.id == Themes.BAUHAUS_SWISS.id) 2 else 1).toFloat().coerceAtLeast(1f)
                val half = strokeW / 2f
                val tileRect = RectF(half, half, w - half, w - half)
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = theme.iconTile
                    style = Paint.Style.FILL
                }
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = theme.iconBorder
                    style = Paint.Style.STROKE
                    strokeWidth = strokeW
                }
                canvas.drawRoundRect(tileRect, radiusPx, radiusPx, bgPaint)
                canvas.drawRoundRect(tileRect, radiusPx, radiusPx, borderPaint)
                glyphColor = theme.iconFg
                innerPad = (sizePx * 0.19f).toInt()
            }
            BuiltInIconStyle.SOFT_FILL -> {
                // Niagara Material / Soft-Fill style: luminous soft accent-tinted container + crisp foreground glyph
                val softBg = blendColor(theme.surface, theme.accent, if (theme.isLight) 0.16f else 0.22f)
                val softBorder = blendColor(theme.border, theme.accent, 0.35f)
                val strokeW = context.dp(1).toFloat().coerceAtLeast(1f)
                val half = strokeW / 2f
                val tileRect = RectF(half, half, w - half, w - half)
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = softBg
                    style = Paint.Style.FILL
                }
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = softBorder
                    alpha = 140
                    style = Paint.Style.STROKE
                    strokeWidth = strokeW
                }
                canvas.drawRoundRect(tileRect, radiusPx, radiusPx, bgPaint)
                canvas.drawRoundRect(tileRect, radiusPx, radiusPx, borderPaint)
                glyphColor = if (theme.isLight) theme.textPrimary else theme.accent
                innerPad = (sizePx * 0.20f).toInt()
            }
            BuiltInIconStyle.STICKER -> {
                // Niagara Sticker style: bold solid badge with crisp outer sticker rim + high-contrast glyph
                val rimW = context.dp(2).toFloat().coerceAtLeast(2f)
                val outerRect = RectF(rimW / 2f, rimW / 2f, w - rimW / 2f, w - rimW / 2f)
                val outerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = theme.accent
                    style = Paint.Style.FILL
                }
                val outerRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (theme.isLight) theme.bg else theme.textPrimary
                    alpha = if (theme.isLight) 235 else 190
                    style = Paint.Style.STROKE
                    strokeWidth = rimW
                }
                canvas.drawRoundRect(outerRect, radiusPx, radiusPx, outerFill)
                canvas.drawRoundRect(outerRect, radiusPx, radiusPx, outerRim)
                glyphColor = theme.accentText
                innerPad = (sizePx * 0.22f).toInt()
            }
            BuiltInIconStyle.PIXEL_24 -> {
                val strokeW = context.dp(1).toFloat().coerceAtLeast(1f)
                val half = strokeW / 2f
                val tileRect = RectF(half, half, w - half, w - half)
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = theme.iconTile
                    style = Paint.Style.FILL
                }
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = theme.iconBorder
                    style = Paint.Style.STROKE
                    strokeWidth = strokeW
                }
                canvas.drawRoundRect(tileRect, radiusPx, radiusPx, bgPaint)
                canvas.drawRoundRect(tileRect, radiusPx, radiusPx, borderPaint)
                glyphColor = theme.iconFg
                innerPad = (sizePx * 0.20f).toInt()
            }
            BuiltInIconStyle.MINIMAL_DOTS -> {
                glyphColor = theme.iconFg
                innerPad = (sizePx * 0.20f).toInt()
            }
        }

        val drawSize = (sizePx - innerPad * 2).coerceAtLeast(14)
        val raw = Bitmap.createBitmap(drawSize, drawSize, Bitmap.Config.ARGB_8888)
        val rawCanvas = Canvas(raw)
        drawable.setBounds(0, 0, drawSize, drawSize)
        drawable.draw(rawCanvas)

        val paintFlags = if (iconStyle == BuiltInIconStyle.PIXEL_24) {
            0
        } else {
            Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG
        }
        val tintPaint = Paint(paintFlags).apply {
            colorFilter = PorterDuffColorFilter(glyphColor, PorterDuff.Mode.SRC_IN)
        }
        canvas.drawBitmap(raw, innerPad.toFloat(), innerPad.toFloat(), tintPaint)
        raw.recycle()
        return bmp
    }

    // Niagara "Dots" Anycon style: ultra-minimal geometric shapes per app category
    private fun renderMinimalDot(
        packageName: String,
        originalLabel: String,
        sizePx: Int,
        theme: LauncherTheme
    ): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val r = sizePx * 0.26f

        val cat = CustomIconPack.autoIconId(packageName, originalLabel)
        val shapeKind = when (cat) {
            "phone", "message", "chat", "mail", "contacts" -> 0 // Filled accent circle
            "camera", "gallery", "video", "music", "mic" -> 1   // Concentric ring + dot
            "maps", "compass", "train", "weather", "browser" -> 2 // Diamond
            "notes", "book", "calendar", "clock", "calculator", "files" -> 3 // Rounded square
            "pay", "bank", "store", "food" -> 4 // Horizontal pill
            "code", "settings", "shield", "lock", "bolt", "sync" -> 5 // Outlined square + center dot
            else -> absHash(packageName) % 6
        }

        val fillAccent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accent
            style = Paint.Style.FILL
        }
        val fillFg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.iconFg
            style = Paint.Style.FILL
        }
        val strokeFg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.iconFg
            style = Paint.Style.STROKE
            strokeWidth = (sizePx * 0.055f).coerceAtLeast(2f)
        }

        when (shapeKind) {
            0 -> canvas.drawCircle(cx, cy, r, fillAccent)
            1 -> {
                canvas.drawCircle(cx, cy, r, strokeFg)
                canvas.drawCircle(cx, cy, r * 0.36f, fillAccent)
            }
            2 -> {
                val path = Path().apply {
                    moveTo(cx, cy - r * 1.08f)
                    lineTo(cx + r * 1.08f, cy)
                    lineTo(cx, cy + r * 1.08f)
                    lineTo(cx - r * 1.08f, cy)
                    close()
                }
                canvas.drawPath(path, fillFg)
            }
            3 -> {
                val rr = RectF(cx - r * 0.92f, cy - r * 0.92f, cx + r * 0.92f, cy + r * 0.92f)
                canvas.drawRoundRect(rr, r * 0.35f, r * 0.35f, fillFg)
            }
            4 -> {
                val rr = RectF(cx - r * 1.15f, cy - r * 0.58f, cx + r * 1.15f, cy + r * 0.58f)
                canvas.drawRoundRect(rr, r * 0.58f, r * 0.58f, fillAccent)
            }
            else -> {
                val rr = RectF(cx - r * 0.92f, cy - r * 0.92f, cx + r * 0.92f, cy + r * 0.92f)
                canvas.drawRoundRect(rr, r * 0.25f, r * 0.25f, strokeFg)
                canvas.drawCircle(cx, cy, r * 0.28f, fillAccent)
            }
        }
        return bmp
    }

    private fun absHash(s: String): Int = s.hashCode() and 0x7fffffff

    private fun blendColor(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(c1) * inv + Color.red(c2) * ratio).toInt().coerceIn(0, 255)
        val g = (Color.green(c1) * inv + Color.green(c2) * ratio).toInt().coerceIn(0, 255)
        val b = (Color.blue(c1) * inv + Color.blue(c2) * ratio).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
