package com.minimalshell.launcher

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import android.widget.ImageView

class AppIconCache(private val context: Context) {

    // Small 2 MB memory-capped cache of procedurally rendered custom icons
    private val cache = object : LruCache<String, Bitmap>(2 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun invalidate() {
        cache.evictAll()
    }

    fun shutdown() {
        cache.evictAll()
    }

    fun bindAppIcon(
        imageView: ImageView,
        packageName: String,
        originalLabel: String,
        displayLabel: String,
        customIconId: String?,
        sizeDp: Int,
        theme: LauncherTheme,
        iconStyle: String
    ) {
        val resolvedId = customIconId ?: CustomIconPack.autoIconId(packageName, originalLabel)
        bindIconById(imageView, resolvedId, displayLabel, sizeDp, theme, iconStyle)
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
        val key = "${iconId ?: "mono"}|$fallbackKey|$sizeDp|${theme.id}|${mode.name}"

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
