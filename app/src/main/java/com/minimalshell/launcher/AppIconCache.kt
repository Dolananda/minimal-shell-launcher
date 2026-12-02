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
    private val bundledEngine: BundledIconEngine,
    private val packManager: IconPackManager
) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newFixedThreadPool(2)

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
        customBuiltInIconKey: String?,
        sizeDp: Int,
        theme: LauncherTheme,
        builtInIconStyle: String,
        iconShape: String
    ) {
        val style = IconStyles.resolve(builtInIconStyle, theme)
        val key = "$epoch|app|$packageName|${externalPackPkg ?: "bundled"}|$tintExternal|$framedExternal|" +
            "${customExternalDrawable ?: ""}|${customBuiltInIconKey ?: ""}|$sizeDp|${theme.id}|${theme.iconFg}|${theme.iconTile}|${theme.iconBorder}|${theme.accent}|${style.id}|$iconShape"
        imageView.tag = key

        val existing = cache.get(key)
        if (existing != null && !existing.isRecycled) {
            imageView.setImageBitmap(existing)
            return
        }

        val px = context.dp(sizeDp).coerceAtLeast(24)
        val curEpoch = epoch
        imageView.setImageDrawable(null)

        executor.execute {
            if (curEpoch != epoch) return@execute

            val bmp: Bitmap = if (!externalPackPkg.isNullOrBlank()) {
                val pack = packManager.loadPackSync(externalPackPkg)
                val rendered = if (pack != null) {
                    val dName = packManager.resolveDrawableName(pack, packageName, activityName, customExternalDrawable)
                    if (dName != null) {
                        packManager.renderPackDrawable(pack, dName, px, theme, tintExternal, framedExternal)
                    } else null
                } else null
                rendered ?: bundledEngine.renderAppIcon(
                    packageName, originalLabel, displayLabel, customBuiltInIconKey, px, theme, style, iconShape
                )
            } else {
                bundledEngine.renderAppIcon(
                    packageName, originalLabel, displayLabel, customBuiltInIconKey, px, theme, style, iconShape
                )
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

    fun bindBundledPreview(
        imageView: ImageView,
        keyOrCategory: String,
        fallbackLabel: String,
        sizeDp: Int,
        theme: LauncherTheme,
        builtInIconStyle: String,
        iconShape: String
    ) {
        val style = IconStyles.resolve(builtInIconStyle, theme)
        val key = "$epoch|bp|$keyOrCategory|$sizeDp|${theme.id}|${theme.iconFg}|${theme.iconTile}|${theme.iconBorder}|${theme.accent}|${style.id}|$iconShape"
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
            val bmp = bundledEngine.renderByResourceOrCategory(
                keyOrCategory, fallbackLabel, px, theme, style, iconShape
            )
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
        val key = "$epoch|ext|$packPkg|$drawableName|$sizeDp|${theme.id}|${theme.iconFg}|${theme.iconTile}|${theme.iconBorder}|${theme.accent}|$tintExternal|$framedExternal"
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
}
