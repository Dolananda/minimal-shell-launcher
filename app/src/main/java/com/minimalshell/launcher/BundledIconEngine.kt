package com.minimalshell.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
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

        // 2. Pixel 24x24 style prefers real Pixelarticons category vectors, then bundled Arcticons, then generalized app icon
        if (style == BuiltInIconStyle.PIXEL_24) {
            if (catId != null) {
                loadResDrawable("ic_px_$catId")?.let { return it }
            }
            packageToArcRes[packageName]?.let { resName ->
                loadResDrawable(resName)?.let { return it }
            }
            return loadResDrawable("ic_px_grid") ?: loadResDrawable("ic_lu_grid")
        }

        // 3. Arcticons Line / Outline Tile / Soft Fill / Sticker:
        //    Exact Arcticons brand icon first, then studio Lucide category icon, then generalized app icon!
        packageToArcRes[packageName]?.let { resName ->
            loadResDrawable(resName)?.let { return it }
        }
        if (catId != null) {
            loadResDrawable("ic_lu_$catId")?.let { return it }
            loadResDrawable("ic_arc_$catId")?.let { return it }
        }
        return loadResDrawable("ic_lu_grid") ?: loadResDrawable("ic_px_grid")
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
        try {
            val rawCanvas = Canvas(raw)
            drawable.setBounds(0, 0, drawSize, drawSize)
            drawable.draw(rawCanvas)

            if (iconStyle == BuiltInIconStyle.ARCTICONS_LINE &&
                !theme.isLight &&
                sizePx >= context.dp(40) &&
                BackgroundManager.hasCustomBackground(context)
            ) {
                val blurR = context.dp(2).toFloat().coerceAtLeast(2f)
                val dy = context.dp(1).toFloat().coerceAtLeast(1f)
                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    color = Color.argb(150, 0, 0, 0)
                    maskFilter = BlurMaskFilter(blurR, BlurMaskFilter.Blur.NORMAL)
                }
                val alphaMask = raw.extractAlpha()
                try {
                    canvas.drawBitmap(alphaMask, innerPad.toFloat(), innerPad.toFloat() + dy, shadowPaint)
                } finally {
                    alphaMask.recycle()
                }
            }

            val paintFlags = if (iconStyle == BuiltInIconStyle.PIXEL_24) {
                0
            } else {
                Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG
            }
            val tintPaint = Paint(paintFlags).apply {
                colorFilter = PorterDuffColorFilter(glyphColor, PorterDuff.Mode.SRC_IN)
            }
            canvas.drawBitmap(raw, innerPad.toFloat(), innerPad.toFloat(), tintPaint)
        } finally {
            raw.recycle()
        }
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

        val useDotShadow = !theme.isLight &&
            sizePx >= context.dp(40) &&
            BackgroundManager.hasCustomBackground(context)
        val dotShadowR = context.dp(2).toFloat().coerceAtLeast(2f)
        val dotShadowDy = context.dp(1).toFloat().coerceAtLeast(1f)
        val dotShadowColor = Color.argb(155, 0, 0, 0)

        val fillAccent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accent
            style = Paint.Style.FILL
            if (useDotShadow) setShadowLayer(dotShadowR, 0f, dotShadowDy, dotShadowColor)
        }
        val fillFg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.iconFg
            style = Paint.Style.FILL
            if (useDotShadow) setShadowLayer(dotShadowR, 0f, dotShadowDy, dotShadowColor)
        }
        val strokeFg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.iconFg
            if (useDotShadow) setShadowLayer(dotShadowR, 0f, dotShadowDy, dotShadowColor)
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


    // Small inline header glyph ("todo", "notes", "calendar") matching the active icon theme style
    fun renderUiGlyph(
        kind: String,
        sizePx: Int,
        theme: LauncherTheme,
        iconStyle: BuiltInIconStyle,
        tintColor: Int
    ): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val w = sizePx.toFloat()

        if (iconStyle == BuiltInIconStyle.MINIMAL_DOTS) {
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.FILL
            }
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.STROKE
                strokeWidth = (w * 0.12f).coerceAtLeast(1.8f)
            }
            val cx = w / 2f
            val cy = w / 2f
            val r = w * 0.34f
            when (kind) {
                "todo" -> {
                    canvas.drawRoundRect(RectF(cx - r, cy - r, cx + r, cy + r), r * 0.35f, r * 0.35f, stroke)
                    val checkPath = Path().apply {
                        moveTo(w * 0.31f, w * 0.52f)
                        lineTo(w * 0.45f, w * 0.65f)
                        lineTo(w * 0.70f, w * 0.38f)
                    }
                    canvas.drawPath(checkPath, stroke)
                }
                "notes" -> {
                    canvas.drawRoundRect(RectF(cx - r, cy - r, cx + r, cy + r), r * 0.35f, r * 0.35f, fill)
                }
                "trash" -> {
                    canvas.drawLine(w * 0.20f, w * 0.28f, w * 0.80f, w * 0.28f, stroke)
                    canvas.drawLine(w * 0.38f, w * 0.16f, w * 0.62f, w * 0.16f, stroke)
                    canvas.drawRoundRect(RectF(w * 0.27f, w * 0.28f, w * 0.73f, w * 0.84f), w * 0.08f, w * 0.08f, stroke)
                    canvas.drawLine(w * 0.43f, w * 0.44f, w * 0.43f, w * 0.70f, stroke)
                    canvas.drawLine(w * 0.57f, w * 0.44f, w * 0.57f, w * 0.70f, stroke)
                }
                "ellipsis" -> {
                    val dotR = (w * 0.105f).coerceAtLeast(1.4f)
                    canvas.drawCircle(w * 0.20f, cy, dotR, fill)
                    canvas.drawCircle(w * 0.50f, cy, dotR, fill)
                    canvas.drawCircle(w * 0.80f, cy, dotR, fill)
                }
                "collapse_left" -> {
                    canvas.drawLine(w * 0.80f, cy, w * 0.24f, cy, stroke)
                    val arrowPath = Path().apply {
                        moveTo(w * 0.48f, w * 0.25f)
                        lineTo(w * 0.22f, cy)
                        lineTo(w * 0.48f, w * 0.75f)
                    }
                    canvas.drawPath(arrowPath, stroke)
                }
                else -> {
                    canvas.drawCircle(cx, cy, r, stroke)
                    canvas.drawCircle(cx, cy, r * 0.38f, fill)
                }
            }
            return bmp
        }

        val resName = if (iconStyle == BuiltInIconStyle.PIXEL_24) "ic_px_$kind" else "ic_lu_$kind"
        val drawable = loadResDrawable(resName)
        if (drawable != null) {
            val raw = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val rawCanvas = Canvas(raw)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(rawCanvas)
            val flags = if (iconStyle == BuiltInIconStyle.PIXEL_24) 0 else (Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val paint = Paint(flags).apply {
                colorFilter = PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_IN)
            }
            canvas.drawBitmap(raw, 0f, 0f, paint)
            raw.recycle()
            return bmp
        }

        // Crisp procedural fallback matched to PIXEL_24 vs vector styles
        if (iconStyle == BuiltInIconStyle.PIXEL_24) {
            val sprite = when (kind) {
                "todo" -> intArrayOf(
                    0x0000, 0x3FFC, 0x2004, 0x2004,
                    0x2014, 0x2034, 0x2064, 0x26C4,
                    0x2384, 0x2104, 0x2004, 0x3FFC,
                    0x0000, 0x0000, 0x0000, 0x0000
                )
                "notes" -> intArrayOf(
                    0x0000, 0x3FF0, 0x2018, 0x200C,
                    0x27C4, 0x2004, 0x2FE4, 0x2004,
                    0x2FE4, 0x2004, 0x2784, 0x2004,
                    0x3FFC, 0x0000, 0x0000, 0x0000
                )
                "trash" -> intArrayOf(
                    0x0000, 0x03C0, 0x03C0, 0x3FFC,
                    0x3FFC, 0x1008, 0x1248, 0x1248,
                    0x1248, 0x1248, 0x1248, 0x1008,
                    0x1FF8, 0x1FF8, 0x0000, 0x0000
                )
                "ellipsis" -> intArrayOf(
                    0x0000, 0x0000, 0x0000, 0x0000,
                    0x0000, 0x0000, 0x0000, 0x318C,
                    0x318C, 0x0000, 0x0000, 0x0000,
                    0x0000, 0x0000, 0x0000, 0x0000
                )
                "collapse_left" -> intArrayOf(
                    0x0000, 0x0000, 0x0000, 0x0000,
                    0x0600, 0x0C00, 0x1800, 0x3FFC,
                    0x3FFC, 0x1800, 0x0C00, 0x0600,
                    0x0000, 0x0000, 0x0000, 0x0000
                )
                else -> intArrayOf(
                    0x0000, 0x1818, 0x1818, 0x7FFE,
                    0x7FFE, 0x4002, 0x4DB2, 0x4DB2,
                    0x4002, 0x4DB2, 0x4DB2, 0x4002,
                    0x7FFE, 0x0000, 0x0000, 0x0000
                )
            }
            val cell = w / 16f
            val pxPaint = Paint().apply {
                color = tintColor
                style = Paint.Style.FILL
                isAntiAlias = false
            }
            for (y in 0 until 16) {
                val mask = sprite[y]
                if (mask == 0) continue
                for (x in 0 until 16) {
                    if ((mask and (1 shl (15 - x))) != 0) {
                        canvas.drawRect(x * cell, y * cell, (x + 1) * cell + 0.25f, (y + 1) * cell + 0.25f, pxPaint)
                    }
                }
            }
        } else {
            val strokeW = (w * 0.11f).coerceAtLeast(1.6f)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                strokeCap = if (theme.cornerRadiusDp == 0) Paint.Cap.SQUARE else Paint.Cap.ROUND
                strokeJoin = if (theme.cornerRadiusDp == 0) Paint.Join.MITER else Paint.Join.ROUND
            }
            val pad = w * 0.12f
            val r = if (theme.cornerRadiusDp == 0) 0f else w * 0.14f
            when (kind) {
                "todo" -> {
                    canvas.drawRoundRect(RectF(pad, pad, w - pad, w - pad), r, r, p)
                    val path = Path().apply {
                        moveTo(w * 0.28f, w * 0.52f)
                        lineTo(w * 0.44f, w * 0.67f)
                        lineTo(w * 0.72f, w * 0.36f)
                    }
                    canvas.drawPath(path, p)
                }
                "notes" -> {
                    canvas.drawRoundRect(RectF(pad * 1.2f, pad, w - pad * 1.2f, w - pad), r, r, p)
                    canvas.drawLine(w * 0.30f, w * 0.38f, w * 0.70f, w * 0.38f, p)
                    canvas.drawLine(w * 0.30f, w * 0.56f, w * 0.70f, w * 0.56f, p)
                    canvas.drawLine(w * 0.30f, w * 0.73f, w * 0.56f, w * 0.73f, p)
                }
                "trash" -> {
                    canvas.drawLine(w * 0.16f, w * 0.28f, w * 0.84f, w * 0.28f, p)
                    canvas.drawRoundRect(RectF(w * 0.36f, w * 0.12f, w * 0.64f, w * 0.28f), r * 0.5f, r * 0.5f, p)
                    canvas.drawRoundRect(RectF(w * 0.24f, w * 0.28f, w * 0.76f, w * 0.86f), r, r, p)
                    canvas.drawLine(w * 0.42f, w * 0.44f, w * 0.42f, w * 0.70f, p)
                    canvas.drawLine(w * 0.58f, w * 0.44f, w * 0.58f, w * 0.70f, p)
                }
                "ellipsis" -> {
                    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = tintColor
                        style = Paint.Style.FILL
                    }
                    val dotR = (w * 0.105f).coerceAtLeast(1.5f)
                    val cy = w * 0.50f
                    canvas.drawCircle(w * 0.20f, cy, dotR, dotPaint)
                    canvas.drawCircle(w * 0.50f, cy, dotR, dotPaint)
                    canvas.drawCircle(w * 0.80f, cy, dotR, dotPaint)
                }
                "collapse_left" -> {
                    val cy = w * 0.50f
                    canvas.drawLine(w * 0.80f, cy, w * 0.24f, cy, p)
                    val arrowPath = Path().apply {
                        moveTo(w * 0.48f, w * 0.25f)
                        lineTo(w * 0.22f, cy)
                        lineTo(w * 0.48f, w * 0.75f)
                    }
                    canvas.drawPath(arrowPath, p)
                }
                else -> {
                    canvas.drawRoundRect(RectF(pad, w * 0.22f, w - pad, w - pad), r, r, p)
                    canvas.drawLine(pad, w * 0.44f, w - pad, w * 0.44f, p)
                    canvas.drawLine(w * 0.34f, w * 0.10f, w * 0.34f, w * 0.28f, p)
                    canvas.drawLine(w * 0.66f, w * 0.10f, w * 0.66f, w * 0.28f, p)
                }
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
