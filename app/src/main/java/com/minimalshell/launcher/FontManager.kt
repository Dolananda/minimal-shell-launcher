package com.minimalshell.launcher

import android.content.Context
import android.graphics.Typeface
import java.io.File
import java.util.concurrent.ConcurrentHashMap

object FontManager {

    private val cache = ConcurrentHashMap<String, Typeface>()
    private const val CUSTOM_FONT_FILE = "user_custom_font.ttf"

    fun clearCustomFontCache() {
        cache.remove("custom")
    }

    fun hasCustomFont(context: Context): Boolean {
        val f = File(context.filesDir, CUSTOM_FONT_FILE)
        return f.exists() && f.length() > 1024L
    }

    fun customFontFile(context: Context): File = File(context.filesDir, CUSTOM_FONT_FILE)

    fun uiTypeface(context: Context, theme: LauncherTheme, override: String): Typeface {
        if (override == FontOverrides.CUSTOM) {
            loadCustom(context)?.let { return it }
        }
        val key = if (override == FontOverrides.THEME) theme.uiFontKey else override
        return loadByKey(context, key, bold = false)
    }

    fun clockTypeface(context: Context, theme: LauncherTheme, override: String): Typeface {
        if (override == FontOverrides.CUSTOM) {
            loadCustom(context)?.let { return it }
        }
        val key = if (override == FontOverrides.THEME) theme.clockFontKey else override
        return loadByKey(context, key, bold = true)
    }

    fun monoTypeface(context: Context): Typeface =
        loadAsset(context, "fonts/jetbrains_mono.ttf") ?: Typeface.MONOSPACE

    fun previewTypeface(context: Context, fontKey: String): Typeface =
        if (fontKey == FontOverrides.CUSTOM) {
            loadCustom(context) ?: Typeface.SANS_SERIF
        } else {
            loadByKey(context, fontKey, bold = false)
        }

    private fun loadByKey(context: Context, key: String, bold: Boolean): Typeface {
        return when (key) {
            FontOverrides.OUTFIT -> {
                val asset = if (bold) "fonts/outfit_bold.ttf" else "fonts/outfit.ttf"
                loadAsset(context, asset)
                    ?: loadAsset(context, "fonts/outfit.ttf")
                    ?: Typeface.create("sans-serif-light", if (bold) Typeface.BOLD else Typeface.NORMAL)
            }
            FontOverrides.SPACE -> {
                val asset = if (bold) "fonts/space_grotesk_bold.ttf" else "fonts/space_grotesk.ttf"
                loadAsset(context, asset)
                    ?: loadAsset(context, "fonts/space_grotesk.ttf")
                    ?: Typeface.create("sans-serif-condensed", if (bold) Typeface.BOLD else Typeface.NORMAL)
            }
            FontOverrides.PLAYFAIR -> {
                loadAsset(context, "fonts/playfair.ttf")
                    ?: Typeface.create("serif", Typeface.NORMAL)
            }
            FontOverrides.MONO -> {
                loadAsset(context, "fonts/jetbrains_mono.ttf")
                    ?: Typeface.create("monospace", if (bold) Typeface.BOLD else Typeface.NORMAL)
            }
            FontOverrides.CONDENSED -> {
                val asset = if (bold) "fonts/barlow_condensed_bold.ttf" else "fonts/barlow_condensed.ttf"
                loadAsset(context, asset)
                    ?: loadAsset(context, "fonts/barlow_condensed.ttf")
                    ?: Typeface.create("sans-serif-condensed", if (bold) Typeface.BOLD else Typeface.NORMAL)
            }
            FontOverrides.PIXEL -> {
                loadAsset(context, "fonts/silkscreen.ttf")
                    ?: Typeface.MONOSPACE
            }
            else -> Typeface.SANS_SERIF
        }
    }

    private fun loadAsset(context: Context, assetPath: String): Typeface? {
        cache[assetPath]?.let { return it }
        val tf = runCatching { Typeface.createFromAsset(context.assets, assetPath) }.getOrNull()
        if (tf != null) cache[assetPath] = tf
        return tf
    }

    private fun loadCustom(context: Context): Typeface? {
        cache["custom"]?.let { return it }
        val f = customFontFile(context)
        if (!f.exists() || f.length() < 1024L) return null
        val tf = runCatching { Typeface.createFromFile(f) }.getOrNull()
        if (tf != null) cache["custom"] = tf
        return tf
    }
}
