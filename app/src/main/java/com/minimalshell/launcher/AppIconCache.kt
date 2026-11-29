package com.minimalshell.launcher

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.util.concurrent.Executors

class AppIconCache(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newFixedThreadPool(2)

    // Cap cache at 4 MB so low-RAM devices stay lean
    private val cache = object : LruCache<String, Bitmap>(4 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    @Volatile
    private var styleEpoch = 0

    fun invalidate() {
        styleEpoch++
        cache.evictAll()
    }

    fun shutdown() {
        executor.shutdownNow()
        cache.evictAll()
    }

    fun bindIcon(
        imageView: ImageView,
        packageName: String,
        activityName: String?,
        sizeDp: Int,
        theme: LauncherTheme,
        iconStyle: String
    ) {
        val key = "${styleEpoch}|${packageName}|${sizeDp}|${theme.id}|${iconStyle}"
        imageView.tag = key

        val cached = cache.get(key)
        if (cached != null && !cached.isRecycled) {
            imageView.setImageBitmap(cached)
            return
        }

        imageView.setImageDrawable(null)
        val epoch = styleEpoch
        val px = context.dp(sizeDp).coerceAtLeast(24)

        executor.execute {
            if (epoch != styleEpoch) return@execute
            val bmp = loadStyledBitmap(packageName, activityName, px, theme, iconStyle) ?: return@execute
            if (epoch != styleEpoch) {
                bmp.recycle()
                return@execute
            }
            cache.put(key, bmp)
            mainHandler.post {
                if (imageView.tag == key && !bmp.isRecycled) {
                    imageView.setImageBitmap(bmp)
                }
            }
        }
    }

    private fun loadStyledBitmap(
        packageName: String,
        activityName: String?,
        sizePx: Int,
        theme: LauncherTheme,
        iconStyle: String
    ): Bitmap? {
        val pm = context.packageManager
        val drawable: Drawable = runCatching {
            if (!activityName.isNullOrBlank()) {
                pm.getActivityIcon(ComponentName(packageName, activityName))
            } else {
                pm.getApplicationIcon(packageName)
            }
        }.getOrElse {
            runCatching { pm.getApplicationIcon(packageName) }.getOrNull() ?: return null
        }

        // Render source icon cleanly into an offscreen bitmap
        val raw = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val rawCanvas = Canvas(raw)
        if (drawable is AdaptiveIconDrawable) {
            // Adaptive icons carry extra 18% safe-zone inset on each side; scale slightly to fill cleanly
            val inset = (-sizePx * 0.08f).toInt()
            drawable.setBounds(inset, inset, sizePx - inset, sizePx - inset)
        } else {
            val pad = (sizePx * 0.06f).toInt()
            drawable.setBounds(pad, pad, sizePx - pad, sizePx - pad)
        }
        drawable.draw(rawCanvas)

        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val outCanvas = Canvas(out)

        // Clip to uniform theme geometry
        val radiusPx = (sizePx * (theme.tileRadiusDp / 48f)).coerceIn(0f, sizePx * 0.42f)
        val clipPath = Path().apply {
            addRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), radiusPx, radiusPx, Path.Direction.CW)
        }
        outCanvas.save()
        outCanvas.clipPath(clipPath)

        // Subtle tile fill behind transparent legacy icons
        val tileBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (iconStyle == IconStyles.DUOTONE) theme.iconDark else theme.surface
        }
        outCanvas.drawRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), tileBgPaint)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        when (iconStyle) {
            IconStyles.DUOTONE -> {
                paint.colorFilter = ColorMatrixColorFilter(
                    buildDuotoneMatrix(theme.iconDark, theme.iconLight)
                )
            }
            IconStyles.MUTED -> {
                val cm = ColorMatrix()
                cm.setSaturation(0.28f)
                paint.colorFilter = ColorMatrixColorFilter(cm)
            }
            else -> {
                // Original colors inside uniform minimalist clip
            }
        }
        outCanvas.drawBitmap(raw, 0f, 0f, paint)
        outCanvas.restore()
        raw.recycle()

        // Crisp 1px theme border for consistent polish
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = context.dp(1).toFloat()
            color = theme.border
            alpha = if (theme.isLight) 170 else 190
        }
        val half = borderPaint.strokeWidth / 2f
        outCanvas.drawRoundRect(
            RectF(half, half, sizePx - half, sizePx - half),
            radiusPx,
            radiusPx,
            borderPaint
        )

        return out
    }

    private fun buildDuotoneMatrix(darkColor: Int, lightColor: Int): ColorMatrix {
        val contrast = 1.35f
        val shift = -0.5f * (contrast - 1f) // -0.175

        val r0 = Color.red(darkColor).toFloat()
        val g0 = Color.green(darkColor).toFloat()
        val b0 = Color.blue(darkColor).toFloat()

        val dr = (Color.red(lightColor) - r0) / 255f
        val dg = (Color.green(lightColor) - g0) / 255f
        val db = (Color.blue(lightColor) - b0) / 255f

        val lr = 0.299f * contrast
        val lg = 0.587f * contrast
        val lb = 0.114f * contrast

        val offR = r0 + (Color.red(lightColor) - r0) * shift
        val offG = g0 + (Color.green(lightColor) - g0) * shift
        val offB = b0 + (Color.blue(lightColor) - b0) * shift

        return ColorMatrix(
            floatArrayOf(
                dr * lr, dr * lg, dr * lb, 0f, offR,
                dg * lr, dg * lg, dg * lb, 0f, offG,
                db * lr, db * lg, db * lb, 0f, offB,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }
}
