package com.minimalshell.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class BackgroundBundle(
    val homeBitmap: Bitmap?,
    val overlayBitmap: Bitmap?,
    val samplePixels: IntArray?
)

object BackgroundManager {

    private const val BG_FILE_NAME = "user_custom_bg.jpg"
    private const val MAX_STORED_DIM = 1920
    private const val SAMPLE_GRID = 24

    @Volatile private var cachedRadius: Int = -1
    @Volatile private var cachedLiquidGlass: Boolean = false
    @Volatile private var cachedHomeBitmap: Bitmap? = null
    @Volatile private var cachedOverlayBitmap: Bitmap? = null
    @Volatile private var cachedSamplePixels: IntArray? = null

    fun backgroundFile(context: Context): File = File(context.filesDir, BG_FILE_NAME)

    fun hasCustomBackground(context: Context): Boolean {
        val f = backgroundFile(context)
        return f.exists() && f.length() > 256L
    }

    @Synchronized
    fun clearCache() {
        cachedRadius = -1
        cachedLiquidGlass = false
        cachedHomeBitmap = null
        cachedOverlayBitmap = null
        cachedSamplePixels = null
    }

    @Synchronized
    fun clearBackground(context: Context) {
        backgroundFile(context).delete()
        clearCache()
    }

    /**
     * Imports an image from a system document URI, fixes EXIF orientation,
     * downscales it to display size, and saves it into app-private storage.
     * Call off the main thread.
     */
    fun importFromUri(context: Context, uri: Uri): Boolean {
        val resolver = context.contentResolver
        val dm = context.resources.displayMetrics
        val targetMax = max(dm.widthPixels, dm.heightPixels).coerceIn(1080, MAX_STORED_DIM)

        val orientation = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val readBoundsOk = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
        }.isSuccess
        if (!readBoundsOk || bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= targetMax && bounds.outHeight / (sample * 2) >= targetMax) {
            sample *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        }.getOrNull() ?: return false

        val oriented = applyExifOrientation(decoded, orientation)
        val finalBitmap = scaleDownIfNeeded(oriented, targetMax)
        val tmpFile = File(context.filesDir, "$BG_FILE_NAME.tmp")
        val targetFile = backgroundFile(context)

        val saved = runCatching {
            FileOutputStream(tmpFile).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                out.flush()
            }
            if (targetFile.exists()) targetFile.delete()
            tmpFile.renameTo(targetFile)
        }.getOrDefault(false)

        if (finalBitmap !== oriented) finalBitmap.recycle()
        if (oriented !== decoded) oriented.recycle()
        decoded.recycle()

        if (saved) {
            clearCache()
        } else {
            tmpFile.delete()
        }
        return saved
    }

    /**
     * Loads the home wallpaper (at user blurLevel 0..25), a deeply blurred overlay copy
     * for App Drawer / Notification Hub, and a 24x24 pixel grid for adaptive coloring.
     * Call off the main thread.
     */
    @Synchronized
    fun loadBundle(context: Context, blurLevel: Int, liquidGlass: Boolean = false): BackgroundBundle {
        val homeRadius = blurLevel.coerceIn(0, 25)
        if (!hasCustomBackground(context)) {
            clearCache()
            return BackgroundBundle(null, null, null)
        }

        val existingHome = cachedHomeBitmap
        val existingOverlay = cachedOverlayBitmap
        val existingSamples = cachedSamplePixels
        if (existingHome != null && !existingHome.isRecycled &&
            existingOverlay != null && !existingOverlay.isRecycled &&
            existingSamples != null &&
            cachedRadius == homeRadius &&
            cachedLiquidGlass == liquidGlass
        ) {
            return BackgroundBundle(existingHome, existingOverlay, existingSamples)
        }

        val file = backgroundFile(context)
        val base = runCatching {
            BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull() ?: return BackgroundBundle(null, null, null)

        val samples = existingSamples ?: extractSamplePixels(base)

        val downW = (base.width / 4).coerceAtLeast(32)
        val downH = (base.height / 4).coerceAtLeast(32)
        val blurPasses = if (liquidGlass) 4 else 3

        val overlayRadius = max(homeRadius + 14, 18).coerceIn(18, 25)
        val overlayBmp = if (existingOverlay != null && !existingOverlay.isRecycled &&
            homeRadius <= 4 && cachedLiquidGlass == liquidGlass
        ) {
            existingOverlay
        } else {
            val scaled = Bitmap.createScaledBitmap(base, downW, downH, true)
            val mutable = if (scaled === base || !scaled.isMutable) {
                scaled.copy(Bitmap.Config.ARGB_8888, true).also {
                    if (scaled !== base) scaled.recycle()
                }
            } else scaled
            val scaleFactor = if (liquidGlass) 0.72f else 0.65f
            val kernel = ((overlayRadius * scaleFactor).roundToInt()).coerceAtLeast(1)
            boxBlurInPlace(mutable, kernel, passes = blurPasses)
            if (liquidGlass) applyLiquidVibrancy(mutable)
            mutable
        }

        val homeBmp = if (homeRadius == 0) {
            base
        } else {
            // Progressive curve: 1/2-scale gentle steps for 1..10, seamless handoff to 1/4-scale for 11..25
            val (scaleDiv, kernel, passes) = when (homeRadius) {
                1 -> Triple(2, 1, 1)
                2 -> Triple(2, 1, 2)
                3 -> Triple(2, 1, 3)
                4 -> Triple(2, 2, 2)
                5 -> Triple(2, 2, 3)
                6 -> Triple(2, 3, 2)
                7 -> Triple(2, 3, 3)
                8 -> Triple(2, 4, 3)
                9 -> Triple(2, 5, 3)
                10 -> Triple(2, 6, 3)
                else -> Triple(4, (homeRadius - 8).coerceAtLeast(3), blurPasses)
            }
            val targetW = (base.width / scaleDiv).coerceAtLeast(32)
            val targetH = (base.height / scaleDiv).coerceAtLeast(32)
            val scaled = Bitmap.createScaledBitmap(base, targetW, targetH, true)
            val mutable = if (scaled === base || !scaled.isMutable) {
                scaled.copy(Bitmap.Config.ARGB_8888, true).also {
                    if (scaled !== base) scaled.recycle()
                }
            } else scaled
            if (mutable !== base) base.recycle()
            boxBlurInPlace(mutable, kernel, passes = passes)
            if (liquidGlass) applyLiquidVibrancy(mutable)
            mutable
        }

        cachedRadius = homeRadius
        cachedLiquidGlass = liquidGlass
        cachedHomeBitmap = homeBmp
        cachedOverlayBitmap = overlayBmp
        cachedSamplePixels = samples
        return BackgroundBundle(homeBmp, overlayBmp, samples)
    }

    private fun applyLiquidVibrancy(bitmap: Bitmap) {
        val sat = ColorMatrix().apply { setSaturation(1.36f) }
        val contrast = 1.06f
        val lift = 6f
        val tone = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, lift,
                0f, contrast, 0f, 0f, lift,
                0f, 0f, contrast, 0f, lift,
                0f, 0f, 0f, 1f, 0f
            )
        )
        sat.postConcat(tone)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(sat)
        }
        val copy = bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return
        Canvas(bitmap).drawBitmap(copy, 0f, 0f, paint)
        copy.recycle()
    }

    fun resolveThemeFromCache(
        baseTheme: LauncherTheme,
        opacityPercent: Int,
        contrastMode: String = BgContrastModes.AUTO
    ): LauncherTheme {
        if (contrastMode == BgContrastModes.LIGHT_TEXT) {
            return if (baseTheme.isLight) buildDarkVariant(baseTheme, 0.08) else baseTheme
        }
        if (contrastMode == BgContrastModes.DARK_TEXT) {
            return if (baseTheme.isLight) baseTheme else buildLightVariant(baseTheme, 0.85)
        }
        val samples = cachedSamplePixels ?: return baseTheme
        return resolveTheme(baseTheme, opacityPercent, samples, contrastMode)
    }

    /**
     * Composites the sampled wallpaper pixels over baseTheme.bg at the chosen opacity
     * and adapts text, icon, accent, and polarity using WCAG contrast math while
     * preserving each theme's color identity.
     */
    fun resolveTheme(
        baseTheme: LauncherTheme,
        opacityPercent: Int,
        samplePixels: IntArray?,
        contrastMode: String = BgContrastModes.AUTO
    ): LauncherTheme {
        if (contrastMode == BgContrastModes.LIGHT_TEXT) {
            return if (baseTheme.isLight) buildDarkVariant(baseTheme, 0.08) else baseTheme
        }
        if (contrastMode == BgContrastModes.DARK_TEXT) {
            return if (baseTheme.isLight) baseTheme else buildLightVariant(baseTheme, 0.85)
        }
        if (samplePixels == null || samplePixels.isEmpty() || opacityPercent <= 2) {
            return baseTheme
        }

        val alpha = opacityPercent.coerceIn(0, 100) / 100.0
        val inv = 1.0 - alpha
        val bgR = Color.red(baseTheme.bg)
        val bgG = Color.green(baseTheme.bg)
        val bgB = Color.blue(baseTheme.bg)

        // Focus on upper 75% where clock & pinned icons sit (bottom bar has opaque pills)
        val count = min(samplePixels.size, SAMPLE_GRID * 18).coerceAtLeast(1)
        var lumSum = 0.0
        var brightPixels = 0
        var darkPixels = 0
        for (i in 0 until count) {
            val px = samplePixels[i]
            val r = (Color.red(px) * alpha + bgR * inv).roundToInt().coerceIn(0, 255)
            val g = (Color.green(px) * alpha + bgG * inv).roundToInt().coerceIn(0, 255)
            val b = (Color.blue(px) * alpha + bgB * inv).roundToInt().coerceIn(0, 255)
            val lum = relativeLuminance(r, g, b)
            lumSum += lum
            if (lum >= 0.42) brightPixels++
            if (lum <= 0.16) darkPixels++
        }

        val avgLum = lumSum / count
        val brightFraction = brightPixels.toDouble() / count
        val darkFraction = darkPixels.toDouble() / count

        // Only switch dark themes to dark ink when the upper screen is consistently bright;
        // high-contrast split wallpapers stay light-ink with clean drop shadows.
        val wantLight = if (baseTheme.isLight) {
            !(avgLum <= 0.24 || (darkFraction >= 0.55 && avgLum <= 0.34))
        } else {
            avgLum >= 0.52 && brightFraction >= 0.72 && darkFraction <= 0.15
        }

        if (wantLight == baseTheme.isLight) {
            val textCR = contrastRatio(relativeLuminance(baseTheme.textPrimary), avgLum)
            val iconCR = contrastRatio(relativeLuminance(baseTheme.iconFg), avgLum)
            if (textCR >= 4.5 && iconCR >= 4.2) {
                return baseTheme
            }
            val targetInk = if (wantLight) Color.parseColor("#101010") else Color.parseColor("#FAFAFA")
            val boostedText = boostContrast(baseTheme.textPrimary, targetInk, avgLum, 4.8)
            val boostedSec = boostContrast(baseTheme.textSecondary, targetInk, avgLum, 3.6)
            val boostedIcon = boostContrast(baseTheme.iconFg, targetInk, avgLum, 4.6)
            val boostedAccent = adaptAccentForBackdrop(baseTheme.accent, wantLight, avgLum)
            val accentTxt = if (relativeLuminance(boostedAccent) > 0.34) {
                Color.parseColor("#0E0E0E")
            } else {
                Color.WHITE
            }
            return baseTheme.copy(
                textPrimary = boostedText,
                textSecondary = boostedSec,
                iconFg = boostedIcon,
                accent = boostedAccent,
                accentText = accentTxt
            )
        }

        return if (wantLight) {
            buildLightVariant(baseTheme, avgLum)
        } else {
            buildDarkVariant(baseTheme, avgLum)
        }
    }

    private fun buildLightVariant(base: LauncherTheme, avgLum: Double): LauncherTheme {
        val textHsv = FloatArray(3).also { Color.colorToHSV(base.textPrimary, it) }
        val accHsv = FloatArray(3).also { Color.colorToHSV(base.accent, it) }
        val tintedText = textHsv[1] >= 0.22f
        val subtleTint = !tintedText && textHsv[1] >= 0.04f

        val primaryInk: Int
        val secondaryInk: Int
        val bg: Int
        val bg2: Int
        val surface: Int
        val border: Int
        val iconTile: Int
        val iconBorder: Int

        when {
            tintedText -> {
                val h = textHsv[0]
                primaryInk = Color.HSVToColor(floatArrayOf(h, min(textHsv[1] * 1.15f, 0.82f), 0.16f))
                secondaryInk = Color.HSVToColor(floatArrayOf(h, min(textHsv[1] * 0.85f, 0.62f), 0.34f))
                bg = Color.HSVToColor(floatArrayOf(h, 0.06f, 0.96f))
                bg2 = Color.HSVToColor(floatArrayOf(h, 0.09f, 0.91f))
                surface = Color.HSVToColor(232, floatArrayOf(h, 0.08f, 0.93f))
                border = Color.HSVToColor(180, floatArrayOf(h, 0.30f, 0.62f))
                iconTile = Color.HSVToColor(224, floatArrayOf(h, 0.09f, 0.92f))
                iconBorder = Color.HSVToColor(190, floatArrayOf(h, 0.32f, 0.56f))
            }
            subtleTint -> {
                val h = accHsv[0]
                primaryInk = Color.HSVToColor(floatArrayOf(h, 0.32f, 0.15f))
                secondaryInk = Color.HSVToColor(floatArrayOf(h, 0.22f, 0.37f))
                bg = Color.HSVToColor(floatArrayOf(h, 0.05f, 0.96f))
                bg2 = Color.HSVToColor(floatArrayOf(h, 0.08f, 0.92f))
                surface = Color.HSVToColor(232, floatArrayOf(h, 0.07f, 0.94f))
                border = Color.HSVToColor(175, floatArrayOf(h, 0.18f, 0.66f))
                iconTile = Color.HSVToColor(224, floatArrayOf(h, 0.08f, 0.93f))
                iconBorder = Color.HSVToColor(185, floatArrayOf(h, 0.20f, 0.60f))
            }
            else -> {
                primaryInk = Color.parseColor("#111111")
                secondaryInk = Color.parseColor("#474747")
                bg = Color.parseColor("#F5F5F5")
                bg2 = Color.parseColor("#EBEBEB")
                surface = Color.argb(232, 242, 242, 242)
                border = Color.argb(175, 130, 130, 130)
                iconTile = Color.argb(224, 240, 240, 240)
                iconBorder = Color.argb(185, 118, 118, 118)
            }
        }

        val adaptedAccent = adaptAccentForBackdrop(base.accent, isLightBackdrop = true, backdropLum = max(avgLum, 0.80))
        val accentText = if (relativeLuminance(adaptedAccent) > 0.36) Color.parseColor("#111111") else Color.WHITE

        return base.copy(
            bg = bg,
            bgSecondary = bg2,
            surface = surface,
            border = border,
            textPrimary = primaryInk,
            textSecondary = secondaryInk,
            accent = adaptedAccent,
            accentText = accentText,
            iconFg = primaryInk,
            iconTile = iconTile,
            iconBorder = iconBorder,
            isLight = true
        )
    }

    private fun buildDarkVariant(base: LauncherTheme, avgLum: Double): LauncherTheme {
        val bgHsv = FloatArray(3).also { Color.colorToHSV(base.bg, it) }
        val h = bgHsv[0]
        val s = bgHsv[1]

        val darkBg = Color.HSVToColor(floatArrayOf(h, min(s * 1.5f, 0.24f), 0.08f))
        val darkBg2 = Color.HSVToColor(floatArrayOf(h, min(s * 1.5f, 0.24f), 0.13f))
        val darkSurface = Color.HSVToColor(228, floatArrayOf(h, min(s * 1.35f, 0.22f), 0.15f))
        val darkBorder = Color.HSVToColor(185, floatArrayOf(h, min(s * 1.2f, 0.26f), 0.36f))
        val iconTile = Color.HSVToColor(220, floatArrayOf(h, min(s * 1.35f, 0.22f), 0.16f))
        val iconBorder = Color.HSVToColor(195, floatArrayOf(h, min(s * 1.2f, 0.28f), 0.40f))
        val primaryInk = Color.HSVToColor(floatArrayOf(h, min(s * 0.55f, 0.09f), 0.96f))
        val secondaryInk = Color.HSVToColor(floatArrayOf(h, min(s * 0.70f, 0.14f), 0.74f))

        val adaptedAccent = adaptAccentForBackdrop(base.accent, isLightBackdrop = false, backdropLum = min(avgLum, 0.10))
        val accentText = if (relativeLuminance(adaptedAccent) > 0.34) Color.parseColor("#0E0E0E") else Color.WHITE

        return base.copy(
            bg = darkBg,
            bgSecondary = darkBg2,
            surface = darkSurface,
            border = darkBorder,
            textPrimary = primaryInk,
            textSecondary = secondaryInk,
            accent = adaptedAccent,
            accentText = accentText,
            iconFg = primaryInk,
            iconTile = iconTile,
            iconBorder = iconBorder,
            isLight = false
        )
    }

    private fun boostContrast(color: Int, target: Int, backdropLum: Double, minContrast: Double): Int {
        var current = color
        var ratio = 0.15f
        while (contrastRatio(relativeLuminance(current), backdropLum) < minContrast && ratio <= 0.90f) {
            current = blendColors(color, target, ratio)
            ratio += 0.12f
        }
        return current
    }

    private fun adaptAccentForBackdrop(accent: Int, isLightBackdrop: Boolean, backdropLum: Double): Int {
        if (contrastRatio(relativeLuminance(accent), backdropLum) >= 4.5) return accent
        val hsv = FloatArray(3)
        Color.colorToHSV(accent, hsv)
        if (isLightBackdrop) {
            hsv[1] = max(hsv[1], 0.55f).coerceAtMost(0.92f)
            while (hsv[2] > 0.22f) {
                hsv[2] -= 0.05f
                val candidate = Color.HSVToColor(hsv)
                if (contrastRatio(relativeLuminance(candidate), backdropLum) >= 4.6) {
                    return candidate
                }
            }
            return Color.HSVToColor(hsv)
        } else {
            while (hsv[2] < 0.98f) {
                hsv[2] = min(hsv[2] + 0.06f, 0.98f)
                val candidate = Color.HSVToColor(hsv)
                if (contrastRatio(relativeLuminance(candidate), backdropLum) >= 4.8) {
                    return candidate
                }
            }
            while (hsv[1] > 0.25f) {
                hsv[1] -= 0.08f
                val candidate = Color.HSVToColor(hsv)
                if (contrastRatio(relativeLuminance(candidate), backdropLum) >= 4.8) {
                    return candidate
                }
            }
            return Color.HSVToColor(hsv)
        }
    }

    private fun extractSamplePixels(bitmap: Bitmap): IntArray {
        val tiny = Bitmap.createScaledBitmap(bitmap, SAMPLE_GRID, SAMPLE_GRID, true)
        val out = IntArray(SAMPLE_GRID * SAMPLE_GRID)
        tiny.getPixels(out, 0, SAMPLE_GRID, 0, 0, SAMPLE_GRID, SAMPLE_GRID)
        if (tiny !== bitmap) tiny.recycle()
        return out
    }

    private fun relativeLuminance(color: Int): Double =
        relativeLuminance(Color.red(color), Color.green(color), Color.blue(color))

    private fun relativeLuminance(r: Int, g: Int, b: Int): Double {
        fun lin(c: Int): Double {
            val s = c / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
    }

    private fun contrastRatio(l1: Double, l2: Double): Double {
        val hi = max(l1, l2)
        val lo = min(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun applyExifOrientation(src: Bitmap, orientation: Int): Bitmap {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                m.postRotate(90f)
                m.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                m.postRotate(270f)
                m.preScale(-1f, 1f)
            }
            else -> return src
        }
        return runCatching {
            Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
        }.getOrDefault(src)
    }

    private fun scaleDownIfNeeded(src: Bitmap, maxEdge: Int): Bitmap {
        val longest = max(src.width, src.height)
        if (longest <= maxEdge) return src
        val ratio = maxEdge.toFloat() / longest.toFloat()
        val w = (src.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (src.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    /**
     * Pure-Kotlin separable sliding-window box blur (3 passes approximate Gaussian blur).
     */
    private fun boxBlurInPlace(bitmap: Bitmap, radius: Int, passes: Int) {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 1 || h <= 1 || radius < 1) return

        val pixels = IntArray(w * h)
        val scratch = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val window = radius * 2 + 1

        repeat(passes) {
            for (y in 0 until h) {
                val row = y * w
                val first = pixels[row]
                var rSum = ((first shr 16) and 0xFF) * (radius + 1)
                var gSum = ((first shr 8) and 0xFF) * (radius + 1)
                var bSum = (first and 0xFF) * (radius + 1)

                for (k in 1..radius) {
                    val c = pixels[row + min(k, w - 1)]
                    rSum += (c shr 16) and 0xFF
                    gSum += (c shr 8) and 0xFF
                    bSum += c and 0xFF
                }

                for (x in 0 until w) {
                    scratch[row + x] = (0xFF shl 24) or
                        ((rSum / window) shl 16) or
                        ((gSum / window) shl 8) or
                        (bSum / window)

                    val addIdx = min(x + radius + 1, w - 1)
                    val subIdx = max(x - radius, 0)
                    val addC = pixels[row + addIdx]
                    val subC = pixels[row + subIdx]

                    rSum += ((addC shr 16) and 0xFF) - ((subC shr 16) and 0xFF)
                    gSum += ((addC shr 8) and 0xFF) - ((subC shr 8) and 0xFF)
                    bSum += (addC and 0xFF) - (subC and 0xFF)
                }
            }

            for (x in 0 until w) {
                val top = scratch[x]
                var rSum = ((top shr 16) and 0xFF) * (radius + 1)
                var gSum = ((top shr 8) and 0xFF) * (radius + 1)
                var bSum = (top and 0xFF) * (radius + 1)

                for (k in 1..radius) {
                    val c = scratch[min(k, h - 1) * w + x]
                    rSum += (c shr 16) and 0xFF
                    gSum += (c shr 8) and 0xFF
                    bSum += c and 0xFF
                }

                for (y in 0 until h) {
                    pixels[y * w + x] = (0xFF shl 24) or
                        ((rSum / window) shl 16) or
                        ((gSum / window) shl 8) or
                        (bSum / window)

                    val addRow = min(y + radius + 1, h - 1) * w
                    val subRow = max(y - radius, 0) * w
                    val addC = scratch[addRow + x]
                    val subC = scratch[subRow + x]

                    rSum += ((addC shr 16) and 0xFF) - ((subC shr 16) and 0xFF)
                    gSum += ((addC shr 8) and 0xFF) - ((subC shr 8) and 0xFF)
                    bSum += (addC and 0xFF) - (subC and 0xFF)
                }
            }
        }

        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }
}
