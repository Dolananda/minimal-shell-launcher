package com.minimalshell.launcher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.abs

class InsightsView(
    context: Context,
    private val iconCache: AppIconCache,
    private val onClose: () -> Unit,
    private val onSelectRange: (InsightsRange) -> Unit,
    private val onRequestUsageAccess: () -> Unit
) : ScrollView(context) {

    private val rootCol = LinearLayout(context)
    private var currentRange = InsightsRange.TODAY
    private var currentTheme = Themes.PHOSPHOR_CRT
    private var currentFont = FontOverrides.THEME
    private var currentIconStyle = IconStyles.DUOTONE

    init {
        visibility = View.GONE
        isVerticalScrollBarEnabled = false
        rootCol.orientation = LinearLayout.VERTICAL
        rootCol.setPadding(context.dp(20), context.dp(22), context.dp(20), context.dp(32))
        addView(rootCol, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    fun renderLoading(theme: LauncherTheme, fontOverride: String, iconStyle: String, range: InsightsRange) {
        currentTheme = theme
        currentFont = fontOverride
        currentIconStyle = iconStyle
        currentRange = range
        background = context.themeBackdropDrawable(theme)
        rootCol.removeAllViews()
        addHeaderAndTabs()
        rootCol.addView(TextView(context).apply {
            text = "Loading insights..."
            textSize = 14f
            typeface = theme.monoTypeface()
            setTextColor(theme.textSecondary)
            setPadding(0, context.dp(24), 0, 0)
        })
    }

    fun render(
        snapshot: InsightsSnapshot,
        theme: LauncherTheme,
        fontOverride: String,
        iconStyle: String
    ) {
        currentTheme = theme
        currentFont = fontOverride
        currentIconStyle = iconStyle
        currentRange = snapshot.range
        background = context.themeBackdropDrawable(theme)
        rootCol.removeAllViews()

        addHeaderAndTabs()

        if (!snapshot.hasUsagePermission) {
            addPermissionCard()
        }

        // PHONE TIME section
        addPillTag("PHONE TIME")
        addBigMetricRow("SCREEN TIME", InsightsEngine.formatDuration(snapshot.totalScreenMs))
        addBarChart(snapshot.screenBuckets, snapshot.axisLabels)
        snapshot.screenDeltaMs?.let { delta ->
            addDeltaLine(
                isIncrease = delta >= 0L,
                text = if (abs(delta) < 60_000L) {
                    "● On pace with your usual"
                } else {
                    val dir = if (delta > 0L) "▲" else "▼"
                    val word = if (delta > 0L) "more" else "less"
                    "$dir ${InsightsEngine.formatDuration(abs(delta))} $word ${snapshot.screenDeltaSuffix}"
                }
            )
        }

        // WHERE IT WENT
        addSubLabel("WHERE IT WENT")
        val splitMax = maxOf(snapshot.essentialsMs, snapshot.nonEssentialMs, 1L)
        addHorizontalStatRow(
            iconPkg = null,
            label = "Essentials",
            fraction = snapshot.essentialsMs.toFloat() / splitMax.toFloat(),
            valueText = InsightsEngine.formatDuration(snapshot.essentialsMs)
        )
        addHorizontalStatRow(
            iconPkg = null,
            label = "Non-essential",
            fraction = snapshot.nonEssentialMs.toFloat() / splitMax.toFloat(),
            valueText = InsightsEngine.formatDuration(snapshot.nonEssentialMs)
        )

        // TOP APPS
        addSubLabel("TOP APPS")
        if (snapshot.topApps.isEmpty()) {
            rootCol.addView(TextView(context).apply {
                text = if (snapshot.hasUsagePermission) "No app activity recorded yet."
                else "Enable Usage Access above to see top apps."
                textSize = 13f
                typeface = theme.monoTypeface()
                setTextColor(theme.textSecondary)
                setPadding(0, context.dp(4), 0, context.dp(8))
            })
        } else {
            val topMax = snapshot.topApps.first().durationMs.coerceAtLeast(1L)
            snapshot.topApps.forEach { app ->
                addHorizontalStatRow(
                    iconPkg = app.packageName,
                    label = app.label,
                    fraction = app.durationMs.toFloat() / topMax.toFloat(),
                    valueText = InsightsEngine.formatDuration(app.durationMs)
                )
            }
        }

        // PICKUPS section
        addPillTag("PICKUPS", topMarginDp = 24)
        addBigMetricRow("UNLOCKS", snapshot.totalPickups.toString())
        addBarChart(snapshot.pickupBuckets, snapshot.axisLabels)
        snapshot.pickupsDelta?.let { delta ->
            addDeltaLine(
                isIncrease = delta >= 0,
                text = if (delta == 0) {
                    "● Same pickups as usual by now"
                } else {
                    val dir = if (delta > 0) "▲" else "▼"
                    val word = if (delta > 0) "more" else "fewer"
                    "$dir ${abs(delta)} $word than usual by now"
                }
            )
        }

        // PAUSED IMPULSES footer pill
        addPillTag("DIGITAL DETOX", topMarginDp = 24)
        addBigMetricRow("IMPULSES PAUSED", snapshot.pausedImpulses.toString())
    }

    private fun addHeaderAndTabs() {
        val header = TextView(context).apply {
            text = "<  Insights"
            textSize = 20f
            typeface = currentTheme.monoTypeface()
            setTextColor(currentTheme.textPrimary)
            setPadding(0, 0, context.dp(12), context.dp(16))
            setOnClickListener { onClose() }
        }
        rootCol.addView(header)

        // Segmented TODAY | WEEK | MONTH | YEAR bar matching reference screenshot
        val tabBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            background = context.roundedDrawable(
                Color.TRANSPARENT,
                currentTheme.border,
                radiusDp = minOf(currentTheme.cornerRadiusDp, 4),
                strokeDp = 1
            )
            setPadding(context.dp(1), context.dp(1), context.dp(1), context.dp(1))
        }

        InsightsRange.values().forEach { r ->
            val active = r == currentRange
            val tv = TextView(context).apply {
                text = r.label
                textSize = 11f
                letterSpacing = 0.08f
                gravity = Gravity.CENTER
                typeface = if (active) Typeface.create("monospace", Typeface.BOLD) else currentTheme.monoTypeface()
                setTextColor(if (active) currentTheme.accentText else currentTheme.textSecondary)
                setBackgroundColor(if (active) currentTheme.accent else Color.TRANSPARENT)
                setPadding(0, context.dp(10), 0, context.dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    if (r != currentRange) onSelectRange(r)
                }
            }
            tabBar.addView(tv)
        }

        rootCol.addView(tabBar, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = context.dp(20) })
    }

    private fun addPermissionCard() {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = context.roundedDrawable(
                currentTheme.surface,
                currentTheme.border,
                radiusDp = minOf(currentTheme.cornerRadiusDp, 10),
                strokeDp = 1
            )
            setPadding(context.dp(14), context.dp(12), context.dp(14), context.dp(12))
        }
        card.addView(TextView(context).apply {
            text = "Grant Usage Access to display real screen time, hourly charts, and top apps."
            textSize = 13f
            typeface = currentTheme.uiTypeface(currentFont)
            setTextColor(currentTheme.textPrimary)
            setPadding(0, 0, 0, context.dp(10))
        })
        card.addView(TextView(context).apply {
            text = "ENABLE USAGE ACCESS"
            textSize = 11f
            letterSpacing = 0.1f
            gravity = Gravity.CENTER
            typeface = Typeface.create("monospace", Typeface.BOLD)
            setTextColor(currentTheme.accentText)
            background = context.roundedDrawable(
                currentTheme.accent, Color.TRANSPARENT, minOf(currentTheme.cornerRadiusDp, 6), 0
            )
            setPadding(context.dp(12), context.dp(9), context.dp(12), context.dp(9))
            setOnClickListener { onRequestUsageAccess() }
        })
        rootCol.addView(card, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = context.dp(18) })
    }

    private fun addPillTag(text: String, topMarginDp: Int = 0) {
        val tv = TextView(context).apply {
            this.text = text
            textSize = 11f
            letterSpacing = 0.12f
            typeface = Typeface.create("monospace", Typeface.BOLD)
            setTextColor(currentTheme.accentText)
            background = context.roundedDrawable(
                currentTheme.accent, Color.TRANSPARENT, minOf(currentTheme.cornerRadiusDp, 3), 0
            )
            setPadding(context.dp(8), context.dp(4), context.dp(8), context.dp(4))
        }
        rootCol.addView(tv, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = context.dp(topMarginDp)
            bottomMargin = context.dp(12)
        })
    }

    private fun addBigMetricRow(label: String, value: String) {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
        }
        row.addView(TextView(context).apply {
            text = label
            textSize = 11f
            letterSpacing = 0.12f
            typeface = currentTheme.monoTypeface()
            setTextColor(currentTheme.textSecondary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        row.addView(TextView(context).apply {
            text = value
            textSize = 26f
            typeface = Typeface.create("monospace", Typeface.BOLD)
            setTextColor(currentTheme.textPrimary)
        })
        rootCol.addView(row, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = context.dp(8) })
    }

    private fun addBarChart(values: LongArray, axisLabels: List<String>) {
        val chart = VerticalBarChartView(context, values, axisLabels, currentTheme)
        rootCol.addView(chart, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, context.dp(96)
        ).apply { bottomMargin = context.dp(6) })
    }

    private fun addDeltaLine(isIncrease: Boolean, text: String) {
        val tv = TextView(context).apply {
            this.text = text
            textSize = 12f
            typeface = currentTheme.monoTypeface()
            setTextColor(if (isIncrease) currentTheme.textPrimary else currentTheme.accent)
            setPadding(0, context.dp(4), 0, context.dp(10))
        }
        rootCol.addView(tv)
    }

    private fun addSubLabel(title: String) {
        val tv = TextView(context).apply {
            text = title
            textSize = 11f
            letterSpacing = 0.12f
            typeface = currentTheme.monoTypeface()
            setTextColor(currentTheme.textSecondary)
            setPadding(0, context.dp(16), 0, context.dp(8))
        }
        rootCol.addView(tv)
    }

    private fun addHorizontalStatRow(
        iconPkg: String?,
        label: String,
        fraction: Float,
        valueText: String
    ) {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, context.dp(5), 0, context.dp(5))
        }

        if (iconPkg != null) {
            val iv = ImageView(context)
            val iconLp = LinearLayout.LayoutParams(context.dp(20), context.dp(20)).apply {
                rightMargin = context.dp(8)
            }
            row.addView(iv, iconLp)
            iconCache.bindIcon(iv, iconPkg, null, 20, currentTheme, currentIconStyle)
        }

        val nameView = TextView(context).apply {
            text = label
            textSize = 13f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            typeface = currentTheme.monoTypeface()
            setTextColor(currentTheme.textPrimary)
            layoutParams = LinearLayout.LayoutParams(
                context.dp(if (iconPkg != null) 94 else 122),
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = context.dp(8) }
        }
        row.addView(nameView)

        val barView = HorizontalBarView(context, fraction.coerceIn(0f, 1f), currentTheme)
        row.addView(barView, LinearLayout.LayoutParams(0, context.dp(10), 1f).apply {
            rightMargin = context.dp(10)
        })

        val valView = TextView(context).apply {
            text = valueText
            textSize = 12f
            gravity = Gravity.END
            typeface = currentTheme.monoTypeface()
            setTextColor(currentTheme.textPrimary)
            layoutParams = LinearLayout.LayoutParams(context.dp(52), ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        row.addView(valView)

        rootCol.addView(row)
    }

    private class VerticalBarChartView(
        context: Context,
        private val values: LongArray,
        private val axisLabels: List<String>,
        private val theme: LauncherTheme
    ) : View(context) {

        private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accent
            style = Paint.Style.FILL
        }
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.border
            strokeWidth = context.dp(1).toFloat()
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textSecondary
            textSize = context.dp(10).toFloat()
            typeface = Typeface.MONOSPACE
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val labelArea = context.dp(20).toFloat()
            val baselineY = h - labelArea
            val maxBarH = (baselineY - context.dp(6)).coerceAtLeast(10f)

            canvas.drawLine(0f, baselineY, w, baselineY, linePaint)

            if (values.isNotEmpty()) {
                val maxVal = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
                val count = values.size
                val gap = context.dp(if (count > 20) 2 else 4).toFloat()
                val slotW = w / count.toFloat()
                val barW = (slotW - gap).coerceAtLeast(2f)

                for (i in 0 until count) {
                    val v = values[i]
                    if (v <= 0L) continue
                    val ratio = (v.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                    val bh = (ratio * maxBarH).coerceAtLeast(context.dp(3).toFloat())
                    val left = i * slotW + gap / 2f
                    canvas.drawRect(left, baselineY - bh, left + barW, baselineY, barPaint)
                }
            }

            if (axisLabels.isNotEmpty()) {
                val yText = h - context.dp(4).toFloat()
                val n = axisLabels.size
                for (i in 0 until n) {
                    val lbl = axisLabels[i]
                    val tw = textPaint.measureText(lbl)
                    val x = when {
                        n == 1 -> 0f
                        i == 0 -> 0f
                        i == n - 1 -> (w - tw).coerceAtLeast(0f)
                        else -> (w * i.toFloat() / (n - 1).toFloat() - tw / 2f).coerceIn(0f, w - tw)
                    }
                    canvas.drawText(lbl, x, yText, textPaint)
                }
            }
        }
    }

    private class HorizontalBarView(
        context: Context,
        private val fraction: Float,
        private val theme: LauncherTheme
    ) : View(context) {

        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.border
            alpha = 100
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accent
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val r = context.dp(minOf(theme.cornerRadiusDp, 2)).toFloat()
            canvas.drawRoundRect(RectF(0f, 0f, w, h), r, r, trackPaint)
            if (fraction > 0f) {
                val fw = (w * fraction).coerceAtLeast(context.dp(4).toFloat())
                canvas.drawRoundRect(RectF(0f, 0f, fw, h), r, r, fillPaint)
            }
        }
    }
}
