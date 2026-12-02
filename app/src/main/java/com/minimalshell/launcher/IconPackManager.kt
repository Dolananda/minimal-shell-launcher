package com.minimalshell.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class InstalledIconPack(
    val packageName: String,
    val label: String,
    val likelyMonochrome: Boolean
)

data class RecommendedIconPack(
    val name: String,
    val subtitle: String,
    val bestForThemes: String,
    val license: String,
    val url: String
)

class ParsedIconPack(
    val packageName: String,
    val resources: Resources,
    val componentMap: Map<String, String>,
    val componentMapLower: Map<String, String>,
    val packageFallbackMap: Map<String, String>,
    val calendarComponentMap: Map<String, String>,
    val calendarPackageMap: Map<String, String>,
    val allDrawableNames: List<String>
)

class IconPackManager(private val context: Context) {

    private val loadedPacks = ConcurrentHashMap<String, ParsedIconPack>()

    companion object {
        private val PACK_INTENT_ACTIONS = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.anddoes.launcher.THEME",
            "com.gau.go.launcherex.theme",
            "com.teslacoilsw.launcher.THEME",
            "com.fede.launcher.THEME_ICONPACK",
            "app.lawnchair.icons.THEMED_ICON"
        )

        private val MONO_HINTS = listOf(
            "arcticons", "lawnicons", "monocons", "whicons", "lines",
            "ameixa", "snow", "monochrome", "zwart", "flight", "rebus", "phosphor"
        )

        val RECOMMENDED_PACKS = listOf(
            RecommendedIconPack(
                name = "Arcticons",
                subtitle = "15,000+ handcrafted monotone line icons",
                bestForThemes = "Editorial Ink · Nordic Frost · Nothing Dot · Phosphor CRT",
                license = "GPL-3.0 / CC BY-SA 4.0",
                url = "https://github.com/Arcticons-Team/Arcticons/releases/latest"
            ),
            RecommendedIconPack(
                name = "Lawnicons",
                subtitle = "Monochrome outlined brand icons",
                bestForThemes = "Nothing Dot · Bauhaus Swiss · Midnight Rose",
                license = "Apache-2.0",
                url = "https://github.com/LawnchairLauncher/lawnicons/releases/latest"
            ),
            RecommendedIconPack(
                name = "Monocons",
                subtitle = "Solid monochrome brand silhouettes",
                bestForThemes = "Editorial Ink · Bauhaus Swiss · Cyber Amber",
                license = "Apache-2.0",
                url = "https://github.com/k4ustu3h/monocons-android/releases/latest"
            ),
            RecommendedIconPack(
                name = "Delta Icon Pack",
                subtitle = "Minimalistic soft pastel icons (disable tint)",
                bestForThemes = "Kyoto Matcha · Editorial Ink",
                license = "Apache-2.0",
                url = "https://f-droid.org/packages/website.leifs.delta/"
            ),
            RecommendedIconPack(
                name = "Appstract",
                subtitle = "590+ abstract geometric icons (disable tint)",
                bestForThemes = "Bauhaus Swiss · Nothing Dot",
                license = "Apache-2.0",
                url = "https://f-droid.org/packages/com.melonhead.appstract/"
            )
        )

        fun isLikelyMonochrome(packageName: String, label: String): Boolean {
            val combined = "${packageName.lowercase(Locale.US)} ${label.lowercase(Locale.US)}"
            return MONO_HINTS.any { combined.contains(it) }
        }
    }

    fun getInstalledPacks(): List<InstalledIconPack> {
        val pm = context.packageManager
        val found = LinkedHashMap<String, InstalledIconPack>()

        for (action in PACK_INTENT_ACTIONS) {
            val intent = Intent(action)
            @Suppress("DEPRECATION")
            val resolved = runCatching { pm.queryIntentActivities(intent, PackageManager.GET_META_DATA) }.getOrElse { emptyList() }
            for (ri in resolved) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || found.containsKey(pkg)) continue
                val label = runCatching {
                    val ai = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(ai).toString().trim()
                }.getOrElse { ri.loadLabel(pm).toString().trim() }
                found[pkg] = InstalledIconPack(
                    packageName = pkg,
                    label = label,
                    likelyMonochrome = isLikelyMonochrome(pkg, label)
                )
            }
        }

        return found.values.sortedBy { it.label.lowercase(Locale.US) }
    }

    fun invalidatePack(packageName: String? = null) {
        if (packageName == null) loadedPacks.clear() else loadedPacks.remove(packageName)
    }

    fun getCachedPack(packageName: String): ParsedIconPack? = loadedPacks[packageName]

    fun loadPackSync(packageName: String): ParsedIconPack? {
        loadedPacks[packageName]?.let { return it }
        val packRes = runCatching { context.packageManager.getResourcesForApplication(packageName) }.getOrNull()
            ?: return null

        val compMap = HashMap<String, String>(2048)
        val compMapLower = HashMap<String, String>(2048)
        val pkgMap = HashMap<String, String>(1024)
        val calCompMap = HashMap<String, String>(32)
        val calPkgMap = HashMap<String, String>(32)
        val drawableSet = LinkedHashSet<String>(2048)

        val parsed = parseFromResXml(packRes, packageName, compMap, compMapLower, pkgMap, calCompMap, calPkgMap, drawableSet) ||
            parseFromAssets(packRes, compMap, compMapLower, pkgMap, calCompMap, calPkgMap, drawableSet)

        if (!parsed && drawableSet.isEmpty()) return null

        val pack = ParsedIconPack(
            packageName = packageName,
            resources = packRes,
            componentMap = compMap,
            componentMapLower = compMapLower,
            packageFallbackMap = pkgMap,
            calendarComponentMap = calCompMap,
            calendarPackageMap = calPkgMap,
            allDrawableNames = drawableSet.sorted()
        )
        loadedPacks[packageName] = pack
        return pack
    }

    private fun parseFromResXml(
        packRes: Resources,
        packageName: String,
        compMap: MutableMap<String, String>,
        compMapLower: MutableMap<String, String>,
        pkgMap: MutableMap<String, String>,
        calCompMap: MutableMap<String, String>,
        calPkgMap: MutableMap<String, String>,
        drawableSet: MutableSet<String>
    ): Boolean {
        val xmlId = packRes.getIdentifier("appfilter", "xml", packageName)
        if (xmlId == 0) return false
        return runCatching {
            packRes.getXml(xmlId).use { parser ->
                parseAppFilter(parser, compMap, compMapLower, pkgMap, calCompMap, calPkgMap, drawableSet)
            }
            true
        }.getOrDefault(false)
    }

    private fun parseFromAssets(
        packRes: Resources,
        compMap: MutableMap<String, String>,
        compMapLower: MutableMap<String, String>,
        pkgMap: MutableMap<String, String>,
        calCompMap: MutableMap<String, String>,
        calPkgMap: MutableMap<String, String>,
        drawableSet: MutableSet<String>
    ): Boolean {
        val candidates = listOf("appfilter.xml", "xml/appfilter.xml")
        for (assetPath in candidates) {
            val ok = runCatching {
                packRes.assets.open(assetPath).use { stream ->
                    val parser = Xml.newPullParser()
                    parser.setInput(stream, "UTF-8")
                    parseAppFilter(parser, compMap, compMapLower, pkgMap, calCompMap, calPkgMap, drawableSet)
                }
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        return false
    }

    private fun parseAppFilter(
        parser: XmlPullParser,
        compMap: MutableMap<String, String>,
        compMapLower: MutableMap<String, String>,
        pkgMap: MutableMap<String, String>,
        calCompMap: MutableMap<String, String>,
        calPkgMap: MutableMap<String, String>,
        drawableSet: MutableSet<String>
    ) {
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                val tag = parser.name
                if (tag == "item" || tag == "calendar") {
                    val compAttr = parser.getAttributeValue(null, "component")
                    if (!compAttr.isNullOrBlank()) {
                        val inner = extractComponentInner(compAttr)
                        if (inner != null) {
                            val pkgOnly = inner.substringBefore('/')
                            if (tag == "item") {
                                val drawable = parser.getAttributeValue(null, "drawable")
                                if (!drawable.isNullOrBlank()) {
                                    compMap[inner] = drawable
                                    compMapLower[inner.lowercase(Locale.US)] = drawable
                                    if (!pkgMap.containsKey(pkgOnly)) {
                                        pkgMap[pkgOnly] = drawable
                                    }
                                    drawableSet.add(drawable)
                                }
                            } else {
                                val prefix = parser.getAttributeValue(null, "prefix")
                                if (!prefix.isNullOrBlank()) {
                                    calCompMap[inner] = prefix
                                    if (!calPkgMap.containsKey(pkgOnly)) {
                                        calPkgMap[pkgOnly] = prefix
                                    }
                                }
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
    }

    private fun extractComponentInner(raw: String): String? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start >= 0 && end > start + 1) {
            return raw.substring(start + 1, end).trim()
        }
        return if (raw.contains('/')) raw.trim() else null
    }

    fun resolveDrawableName(
        pack: ParsedIconPack,
        packageName: String,
        activityName: String?,
        overrideDrawableName: String?
    ): String? {
        if (!overrideDrawableName.isNullOrBlank()) return overrideDrawableName

        val day = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        if (!activityName.isNullOrBlank()) {
            val full = "$packageName/$activityName"
            val shortAct = if (activityName.startsWith(packageName)) {
                "$packageName/${activityName.removePrefix(packageName)}"
            } else null

            pack.calendarComponentMap[full]?.let { return "$it$day" }
            if (shortAct != null) pack.calendarComponentMap[shortAct]?.let { return "$it$day" }

            pack.componentMap[full]?.let { return it }
            if (shortAct != null) pack.componentMap[shortAct]?.let { return it }
            pack.componentMapLower[full.lowercase(Locale.US)]?.let { return it }
        }

        pack.calendarPackageMap[packageName]?.let { return "$it$day" }
        return pack.packageFallbackMap[packageName]
    }

    fun renderPackDrawable(
        pack: ParsedIconPack,
        drawableName: String,
        sizePx: Int,
        theme: LauncherTheme,
        tintToTheme: Boolean,
        framed: Boolean
    ): Bitmap? {
        val resId = pack.resources.getIdentifier(drawableName, "drawable", pack.packageName)
        if (resId == 0) return null
        val drawable = runCatching { pack.resources.getDrawable(resId, null) }.getOrNull() ?: return null
        return renderDrawableToBitmap(drawable, sizePx, theme, tintToTheme, framed)
    }

    private fun renderDrawableToBitmap(
        drawable: Drawable,
        sizePx: Int,
        theme: LauncherTheme,
        tintToTheme: Boolean,
        framed: Boolean
    ): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val outCanvas = Canvas(out)
        val w = sizePx.toFloat()
        val radiusPx = (w * (theme.tileRadiusDp / 48f)).coerceIn(0f, w * 0.42f)

        if (framed) {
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
            outCanvas.drawRoundRect(tileRect, radiusPx, radiusPx, bgPaint)
            outCanvas.drawRoundRect(tileRect, radiusPx, radiusPx, borderPaint)
        }

        val innerPad = if (framed) (sizePx * 0.14f).toInt() else (sizePx * 0.04f).toInt()
        val drawSize = (sizePx - innerPad * 2).coerceAtLeast(16)

        if (tintToTheme) {
            val glyphDrawable: Drawable = if (drawable is AdaptiveIconDrawable) {
                val mono = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    drawable.monochrome
                } else null
                mono ?: drawable.foreground ?: drawable
            } else {
                drawable
            }

            val raw = Bitmap.createBitmap(drawSize, drawSize, Bitmap.Config.ARGB_8888)
            try {
                val rawCanvas = Canvas(raw)
                if (drawable is AdaptiveIconDrawable && glyphDrawable !== drawable) {
                    // Compensate for the 18% adaptive safe-zone padding so the glyph fills crisply
                    val expand = (-drawSize * 0.22f).toInt()
                    glyphDrawable.setBounds(expand, expand, drawSize - expand, drawSize - expand)
                } else {
                    glyphDrawable.setBounds(0, 0, drawSize, drawSize)
                }
                runCatching { glyphDrawable.draw(rawCanvas) }

                if (!framed &&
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
                        outCanvas.drawBitmap(alphaMask, innerPad.toFloat(), innerPad.toFloat() + dy, shadowPaint)
                    } finally {
                        alphaMask.recycle()
                    }
                }

                val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = PorterDuffColorFilter(theme.iconFg, PorterDuff.Mode.SRC_IN)
                }
                outCanvas.drawBitmap(raw, innerPad.toFloat(), innerPad.toFloat(), tintPaint)
            } finally {
                raw.recycle()
            }
        } else {
            outCanvas.save()
            val clipRect = RectF(
                innerPad.toFloat(),
                innerPad.toFloat(),
                (sizePx - innerPad).toFloat(),
                (sizePx - innerPad).toFloat()
            )
            val clipPath = Path().apply {
                addRoundRect(clipRect, radiusPx, radiusPx, Path.Direction.CW)
            }
            outCanvas.clipPath(clipPath)
            if (drawable is AdaptiveIconDrawable) {
                val expand = (-drawSize * 0.08f).toInt()
                drawable.setBounds(
                    innerPad + expand,
                    innerPad + expand,
                    sizePx - innerPad - expand,
                    sizePx - innerPad - expand
                )
            } else {
                drawable.setBounds(innerPad, innerPad, sizePx - innerPad, sizePx - innerPad)
            }
            drawable.draw(outCanvas)
            outCanvas.restore()
        }

        return out
    }
}
