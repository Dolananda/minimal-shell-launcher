package com.minimalshell.launcher

import android.content.Context
import android.graphics.Typeface
import java.io.File
import java.util.concurrent.ConcurrentHashMap

object FontManager {

    private val cache = ConcurrentHashMap<String, Typeface>()
    private const val CUSTOM_FONT_FILE = "user_custom_font.ttf"

    fun clearCustomFontCache() {
        cache.keys.filter { it.startsWith("custom") }.forEach { cache.remove(it) }
    }

    fun hasCustomFont(context: Context): Boolean {
        val f = File(context.filesDir, CUSTOM_FONT_FILE)
        return f.exists() && f.length() > 1024L
    }

    fun customFontFile(context: Context): File = File(context.filesDir, CUSTOM_FONT_FILE)

    fun uiTypeface(context: Context, theme: LauncherTheme, override: String): Typeface {
        if (override == FontOverrides.CUSTOM) {
            loadCustom(context, bold = false)?.let { return it }
        }
        val key = if (override == FontOverrides.THEME) theme.uiFontKey else override
        return loadByKey(context, key, role = FontRole.BODY)
    }

    fun boldTypeface(context: Context, theme: LauncherTheme, override: String): Typeface {
        if (override == FontOverrides.CUSTOM) {
            loadCustom(context, bold = true)?.let { return it }
        }
        val key = if (override == FontOverrides.THEME) theme.uiFontKey else override
        return loadByKey(context, key, role = FontRole.BOLD)
    }

    fun clockTypeface(context: Context, theme: LauncherTheme, override: String): Typeface {
        if (override == FontOverrides.CUSTOM) {
            loadCustom(context, bold = false)?.let { return it }
        }
        val key = if (override == FontOverrides.THEME) theme.clockFontKey else override
        return loadByKey(context, key, role = FontRole.CLOCK)
    }

    fun monoTypeface(context: Context, bold: Boolean = false): Typeface {
        val weight = if (bold) 700 else 400
        return loadVariableAsset(context, "fonts/jetbrains_mono.ttf", weight)
            ?: Typeface.create(Typeface.MONOSPACE, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    fun previewTypeface(context: Context, fontKey: String): Typeface =
        if (fontKey == FontOverrides.CUSTOM) {
            loadCustom(context, bold = false) ?: Typeface.SANS_SERIF
        } else {
            loadByKey(context, fontKey, role = FontRole.BODY)
        }

    private enum class FontRole { BODY, BOLD, CLOCK }

    private fun loadByKey(context: Context, key: String, role: FontRole): Typeface {
        return when (key) {
            FontOverrides.OUTFIT -> {
                val wght = when (role) {
                    FontRole.CLOCK -> 300
                    FontRole.BODY -> 400
                    FontRole.BOLD -> 650
                }
                loadVariableAsset(context, "fonts/outfit.ttf", wght)
                    ?: Typeface.create(
                        if (role == FontRole.CLOCK) "sans-serif-thin" else "sans-serif-light",
                        if (role == FontRole.BOLD) Typeface.BOLD else Typeface.NORMAL
                    )
            }
            FontOverrides.SPACE -> {
                val wght = when (role) {
                    FontRole.CLOCK -> 350
                    FontRole.BODY -> 400
                    FontRole.BOLD -> 700
                }
                loadVariableAsset(context, "fonts/space_grotesk.ttf", wght)
                    ?: Typeface.create("sans-serif-condensed", if (role == FontRole.BOLD) Typeface.BOLD else Typeface.NORMAL)
            }
            FontOverrides.PLAYFAIR -> {
                val wght = when (role) {
                    FontRole.CLOCK -> 500
                    FontRole.BODY -> 400
                    FontRole.BOLD -> 700
                }
                loadVariableAsset(context, "fonts/playfair.ttf", wght)
                    ?: Typeface.create("serif", if (role == FontRole.BOLD) Typeface.BOLD else Typeface.NORMAL)
            }
            FontOverrides.MONO -> {
                val wght = when (role) {
                    FontRole.CLOCK -> 600
                    FontRole.BODY -> 400
                    FontRole.BOLD -> 700
                }
                loadVariableAsset(context, "fonts/jetbrains_mono.ttf", wght)
                    ?: Typeface.create("monospace", if (role == FontRole.BODY) Typeface.NORMAL else Typeface.BOLD)
            }
            FontOverrides.CONDENSED -> {
                val asset = if (role == FontRole.BODY) "fonts/barlow_condensed.ttf" else "fonts/barlow_condensed_bold.ttf"
                loadStaticAsset(context, asset)
                    ?: loadStaticAsset(context, "fonts/barlow_condensed.ttf")
                    ?: Typeface.create("sans-serif-condensed", if (role == FontRole.BODY) Typeface.NORMAL else Typeface.BOLD)
            }
            FontOverrides.PIXEL -> {
                loadStaticAsset(context, "fonts/silkscreen.ttf")
                    ?: Typeface.MONOSPACE
            }
            else -> Typeface.create(Typeface.SANS_SERIF, if (role == FontRole.BOLD) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    private fun loadVariableAsset(context: Context, assetPath: String, weight: Int): Typeface? {
        val cacheKey = "$assetPath#$weight"
        cache[cacheKey]?.let { return it }
        val tf = runCatching {
            Typeface.Builder(context.assets, assetPath)
                .setFontVariationSettings("'wght' $weight")
                .build()
        }.getOrElse {
            runCatching { Typeface.createFromAsset(context.assets, assetPath) }.getOrNull()
        }
        if (tf != null) cache[cacheKey] = tf
        return tf
    }

    private fun loadStaticAsset(context: Context, assetPath: String): Typeface? {
        cache[assetPath]?.let { return it }
        val tf = runCatching { Typeface.createFromAsset(context.assets, assetPath) }.getOrNull()
        if (tf != null) cache[assetPath] = tf
        return tf
    }

    private fun loadCustom(context: Context, bold: Boolean): Typeface? {
        val key = if (bold) "custom#bold" else "custom#reg"
        cache[key]?.let { return it }
        val f = customFontFile(context)
        if (!f.exists() || f.length() < 1024L) return null
        val base = runCatching { Typeface.createFromFile(f) }.getOrNull() ?: return null
        val tf = if (bold) Typeface.create(base, Typeface.BOLD) else base
        cache[key] = tf
        return tf
    }
}
