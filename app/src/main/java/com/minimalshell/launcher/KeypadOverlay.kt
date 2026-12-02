package com.minimalshell.launcher

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.random.Random

class KeypadOverlay(context: Context) : FrameLayout(context) {

    private var targetCode = ""
    private var entered = StringBuilder()
    private var onVerified: (() -> Unit)? = null
    private var onCancelled: (() -> Unit)? = null

    private val card = LinearLayout(context)
    private val titleView = TextView(context)
    private val appView = TextView(context)
    private val codeDisplay = TextView(context)
    private val inputDots = TextView(context)
    private val keypadGrid = GridLayout(context)
    private val cancelHint = TextView(context)

    init {
        visibility = View.GONE
        isClickable = true
        isFocusable = true
        setBackgroundColor(Color.argb(235, 0, 0, 0))

        card.orientation = LinearLayout.VERTICAL
        card.gravity = Gravity.CENTER_HORIZONTAL
        card.setPadding(context.dp(20), context.dp(24), context.dp(20), context.dp(20))

        titleView.text = "SHORT PAUSE"
        titleView.textSize = 12f
        titleView.letterSpacing = 0.18f
        titleView.gravity = Gravity.CENTER

        appView.textSize = 17f
        appView.gravity = Gravity.CENTER
        appView.setPadding(0, context.dp(6), 0, context.dp(14))

        codeDisplay.textSize = 30f
        codeDisplay.typeface = FontManager.monoTypeface(context, bold = true)
        codeDisplay.letterSpacing = 0.25f
        codeDisplay.gravity = Gravity.CENTER
        codeDisplay.setPadding(context.dp(16), context.dp(10), context.dp(16), context.dp(10))

        inputDots.textSize = 20f
        inputDots.typeface = Typeface.MONOSPACE
        inputDots.letterSpacing = 0.35f
        inputDots.gravity = Gravity.CENTER
        inputDots.setPadding(0, context.dp(12), 0, context.dp(16))

        keypadGrid.columnCount = 3
        keypadGrid.rowCount = 4

        cancelHint.text = "Press ✕ or Back to stay focused"
        cancelHint.textSize = 12f
        cancelHint.gravity = Gravity.CENTER
        cancelHint.setPadding(0, context.dp(14), 0, 0)

        card.addView(titleView)
        card.addView(appView)
        card.addView(codeDisplay)
        card.addView(inputDots)
        card.addView(keypadGrid)
        card.addView(cancelHint)

        val cardParams = LayoutParams(context.dp(300), LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        addView(card, cardParams)
    }

    fun show(
        appName: String,
        theme: LauncherTheme,
        fontOverride: String,
        onSuccess: () -> Unit,
        onCancel: () -> Unit
    ) {
        onVerified = onSuccess
        onCancelled = onCancel
        entered.clear()
        targetCode = (0..3).joinToString("") { Random.nextInt(0, 10).toString() }

        applyTheme(theme, fontOverride)
        appView.text = "Enter code to open $appName"
        codeDisplay.text = targetCode
        updateDots()

        alpha = 0f
        card.scaleX = 0.95f
        card.scaleY = 0.95f
        visibility = View.VISIBLE
        bringToFront()
        animate().cancel()
        card.animate().cancel()
        animate().alpha(1f).setDuration(110L).start()
        card.animate().scaleX(1f).scaleY(1f).setDuration(120L).setInterpolator(DecelerateInterpolator()).start()
    }

    fun dismiss(countAsAvoided: Boolean) {
        if (visibility != View.VISIBLE) return
        visibility = View.GONE
        if (countAsAvoided) onCancelled?.invoke()
    }

    private fun applyTheme(theme: LauncherTheme, fontOverride: String) {
        val cardRadius = minOf(theme.cornerRadiusDp, 16)
        val keyRadius = minOf(theme.tileRadiusDp, 12)
        setBackgroundColor(if (theme.liquidGlass) Color.argb(192, 0, 0, 0) else Color.argb(235, 0, 0, 0))
        card.background = if (theme.liquidGlass) {
            context.liquidGlassDrawable(theme, radiusDp = cardRadius)
        } else {
            context.roundedDrawable(
                fillColor = theme.bg,
                strokeColor = theme.border,
                radiusDp = cardRadius,
                strokeDp = 1
            )
        }
        titleView.setTextColor(theme.accent)
        titleView.typeface = theme.monoBoldTypeface(context)
        appView.setTextColor(theme.textPrimary)
        appView.typeface = theme.uiTypeface(context, fontOverride)
        codeDisplay.setTextColor(theme.textPrimary)
        codeDisplay.background = if (theme.liquidGlass) {
            context.liquidGlassDrawable(theme, radiusDp = keyRadius)
        } else {
            context.roundedDrawable(
                fillColor = theme.surface,
                strokeColor = theme.border,
                radiusDp = keyRadius,
                strokeDp = 1
            )
        }
        inputDots.setTextColor(theme.accent)
        cancelHint.setTextColor(theme.textSecondary)
        cancelHint.typeface = theme.uiTypeface(context, fontOverride)

        keypadGrid.removeAllViews()
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "CLR", "0", "✕")

        keys.forEach { key ->
            val btn = TextView(context).apply {
                text = key
                textSize = if (key.length > 1) 14f else 22f
                typeface = Typeface.MONOSPACE
                gravity = Gravity.CENTER
                setTextColor(if (key == "✕") theme.accent else theme.textPrimary)
                background = context.themeCardDrawable(theme, radiusDp = keyRadius)
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    handleKey(key)
                }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = context.dp(76)
                height = context.dp(54)
                setMargins(context.dp(5), context.dp(5), context.dp(5), context.dp(5))
            }
            keypadGrid.addView(btn, lp)
        }
    }

    private fun handleKey(key: String) {
        when (key) {
            "CLR" -> {
                entered.clear()
                updateDots()
            }
            "✕" -> dismiss(countAsAvoided = true)
            else -> {
                if (entered.length < 4) {
                    entered.append(key)
                    updateDots()
                    if (entered.length == 4) {
                        if (entered.toString() == targetCode) {
                            visibility = View.GONE
                            onVerified?.invoke()
                        } else {
                            entered.clear()
                            inputDots.text = "RETRY"
                        }
                    }
                }
            }
        }
    }

    private fun updateDots() {
        val filled = "●".repeat(entered.length)
        val empty = "○".repeat(4 - entered.length)
        inputDots.text = filled + empty
    }
}
