package com.minimalshell.launcher

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.util.concurrent.Executors

class AppIconCache(
    private val context: Context,
    private val packManager: IconPackManager
) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newFixedThreadPool(2)

    // Cap at 4 MB so Redmi 10A / low-RAM phones stay snappy
    private val cache = object : LruCache<String, Bitmap>(4 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    @Volatile
    private var epoch = 0

    fun invalidate() {
        epoch++
        cache.evictAll()
    }

    fun shutdown() {
        executor.shutdownNow()
        cache.evictAll()
    }

    fun bindAppIcon(
        imageView: ImageView,
        packageName: String,
        activityName: String?,
        originalLabel: String,
        displayLabel: String,
        externalPackPkg: String?,
        tintExternal: Boolean,
        framedExternal: Boolean,
        customExternalDrawable: String?,
        customBuiltInIconId: String?,
        sizeDp: Int,
        theme: LauncherTheme,
        builtInIconStyle: String
    ) {
        val mode = IconStyles.resolve(builtInIconStyle, theme)
        val key = "$epoch|app|$packageName|${externalPackPkg ?: "builtin"}|$tintExternal|$framedExternal|" +
            "${customExternalDrawable ?: ""}|${customBuiltInIconId ?: ""}|$sizeDp|${theme.id}|${mode.name}"
        imageView.tag = key

        val existing = cache.get(key)
        if (existing != null && !existing.isRecycled) {
            imageView.setImageBitmap(existing)
            return
        }

        val px = context.dp(sizeDp).coerceAtLeast(24)

        // Pure built-in mode is instant (~0.3ms) so render synchronously without flicker
        if (externalPackPkg.isNullOrBlank()) {
            val resolvedId = customBuiltInIconId ?: CustomIconPack.autoIconId(packageName, originalLabel)
            val bmp = CustomIconPack.renderIcon(context, resolvedId, displayLabel, px, theme, mode)
            cache.put(key, bmp)
            imageView.setImageBitmap(bmp)
            return
        }

        // External pack path: decode & style off the main thread
        val curEpoch = epoch
        imageView.setImageDrawable(null)
        executor.execute {
            if (curEpoch != epoch) return@execute
            val pack = packManager.loadPackSync(externalPackPkg)
            val bmp: Bitmap = if (pack != null) {
                val drawableName = packManager.resolveDrawableName(
                    pack = pack,
                    packageName = packageName,
                    activityName = activityName,
                    overrideDrawableName = customExternalDrawable
                )
                val rendered = if (drawableName != null) {
                    packManager.renderPackDrawable(pack, drawableName, px, theme, tintExternal, framedExternal)
                } else null
                rendered ?: run {
                    val fallbackId = customBuiltInIconId ?: CustomIconPack.autoIconId(packageName, originalLabel)
                    CustomIconPack.renderIcon(context, fallbackId, displayLabel, px, theme, mode)
                }
            } else {
                val fallbackId = customBuiltInIconId ?: CustomIconPack.autoIconId(packageName, originalLabel)
                CustomIconPack.renderIcon(context, fallbackId, displayLabel, px, theme, mode)
            }

            if (curEpoch != epoch) {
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

    fun bindExternalDrawablePreview(
        imageView: ImageView,
        packPkg: String,
        drawableName: String,
        sizeDp: Int,
        theme: LauncherTheme,
        tintExternal: Boolean,
        framedExternal: Boolean
    ) {
        val key = "$epoch|ext|$packPkg|$drawableName|$sizeDp|${theme.id}|$tintExternal|$framedExternal"
        imageView.tag = key

        val existing = cache.get(key)
        if (existing != null && !existing.isRecycled) {
            imageView.setImageBitmap(existing)
            return
        }

        val curEpoch = epoch
        val px = context.dp(sizeDp).coerceAtLeast(24)
        imageView.setImageDrawable(null)
        executor.execute {
            if (curEpoch != epoch) return@execute
            val pack = packManager.loadPackSync(packPkg) ?: return@execute
            val bmp = packManager.renderPackDrawable(pack, drawableName, px, theme, tintExternal, framedExternal)
                ?: return@execute
            if (curEpoch != epoch) {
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

    fun bindIconById(
        imageView: ImageView,
        iconId: String?,
        fallbackLabel: String,
        sizeDp: Int,
        theme: LauncherTheme,
        iconStyle: String
    ) {
        val mode = IconStyles.resolve(iconStyle, theme)
        val fallbackKey = if (iconId == null) fallbackLabel.take(12) else ""
        val key = "$epoch|id|${iconId ?: "mono"}|$fallbackKey|$sizeDp|${theme.id}|${mode.name}"
        imageView.tag = key

        val existing = cache.get(key)
        if (existing != null && !existing.isRecycled) {
            imageView.setImageBitmap(existing)
            return
        }

        val px = context.dp(sizeDp).coerceAtLeast(24)
        val bmp = CustomIconPack.renderIcon(context, iconId, fallbackLabel, px, theme, mode)
        cache.put(key, bmp)
        imageView.setImageBitmap(bmp)
    }
}
