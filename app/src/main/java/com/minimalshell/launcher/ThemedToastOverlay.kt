package com.minimalshell.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class ThemedToastOverlay(context: Context) : FrameLayout(context) {

    private val handler = Handler(Looper.getMainLooper())
    private val pill = LinearLayout(context)
    private val iconView = ImageView(context)
    private val dotView = View(context)
    private val msgText = TextView(context)
    private val actionBtn = TextView(context)

    private var insetLeftPx = 0
    private var insetRightPx = 0
    private var insetBottomPx = 0
    private var currentAction: (() -> Unit)? = null

    private val hideRunnable = Runnable { hide() }

    init {
        isClickable = false
        isFocusable = false
        visibility = View.GONE

        pill.orientation = LinearLayout.HORIZONTAL
        pill.gravity = Gravity.CENTER_VERTICAL
        pill.elevation = context.dp(8).toFloat()
        pill.setPadding(context.dp(14), context.dp(11), context.dp(14), context.dp(11))

        iconView.scaleType = ImageView.ScaleType.FIT_CENTER
        iconView.visibility = View.GONE
        pill.addView(iconView, LinearLayout.LayoutParams(context.dp(16), context.dp(16)).apply {
            rightMargin = context.dp(10)
        })

        pill.addView(dotView, LinearLayout.LayoutParams(context.dp(7), context.dp(7)).apply {
            rightMargin = context.dp(10)
        })

        msgText.textSize = 13.5f
        msgText.maxLines = 2
        msgText.ellipsize = TextUtils.TruncateAt.END
        pill.addView(msgText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        actionBtn.textSize = 12f
        actionBtn.letterSpacing = 0.08f
        actionBtn.visibility = View.GONE
        actionBtn.setPadding(context.dp(12), context.dp(4), context.dp(2), context.dp(4))
        actionBtn.setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val act = currentAction
            currentAction = null
            hide()
            act?.invoke()
        }
        pill.addView(actionBtn, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { leftMargin = context.dp(8) })

        val lp = LayoutParams(
            LayoutParams.MATCH_PARENT,
            LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        )
        addView(pill, lp)
        applyMargins(extraBottomDp = 82)
    }

    fun setSystemInsets(left: Int, right: Int, bottom: Int) {
        insetLeftPx = left
        insetRightPx = right
        insetBottomPx = bottom
        applyMargins(extraBottomDp = 82)
    }

    private fun applyMargins(extraBottomDp: Int) {
        val lp = pill.layoutParams as LayoutParams
        lp.leftMargin = context.dp(20) + insetLeftPx
        lp.rightMargin = context.dp(20) + insetRightPx
        lp.bottomMargin = context.dp(extraBottomDp) + insetBottomPx
        pill.layoutParams = lp
    }

    fun show(
        message: String,
        theme: LauncherTheme,
        fontOverride: String,
        durationMs: Long = 2200L,
        aboveCommandBar: Boolean = true,
        iconBitmap: Bitmap? = null,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null
    ) {
        handler.removeCallbacks(hideRunnable)
        pill.animate().cancel()

        val radius = minOf(theme.cornerRadiusDp, 14)
        pill.background = if (theme.liquidGlass) {
            context.liquidGlassDrawable(theme, radiusDp = radius, selected = true)
        } else {
            context.roundedDrawable(
                fillColor = theme.surface,
                strokeColor = theme.accent,
                radiusDp = radius,
                strokeDp = 1
            )
        }

        if (iconBitmap != null) {
            dotView.visibility = View.GONE
            iconView.setImageBitmap(iconBitmap)
            iconView.visibility = View.VISIBLE
        } else {
            iconView.visibility = View.GONE
            dotView.background = context.roundedDrawable(
                fillColor = theme.accent,
                strokeColor = Color.TRANSPARENT,
                radiusDp = if (theme.cornerRadiusDp == 0) 0 else 4,
                strokeDp = 0
            )
            dotView.visibility = View.VISIBLE
        }

        msgText.text = message
        msgText.textSize = 13.5f * theme.effectiveUiTextScale(fontOverride)
        msgText.setTextColor(theme.textPrimary)
        msgText.typeface = theme.uiTypeface(context, fontOverride)

        currentAction = onAction
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            actionBtn.text = actionLabel
            actionBtn.setTextColor(theme.accent)
            actionBtn.typeface = theme.monoBoldTypeface(context)
            actionBtn.visibility = View.VISIBLE
        } else {
            actionBtn.visibility = View.GONE
        }

        applyMargins(extraBottomDp = if (aboveCommandBar) 82 else 22)

        visibility = View.VISIBLE
        bringToFront()
        pill.alpha = 0f
        pill.translationY = context.dp(16).toFloat()
        pill.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(130L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        val effectiveDuration = if (onAction != null) maxOf(durationMs, 3600L) else durationMs
        handler.postDelayed(hideRunnable, effectiveDuration)
    }

    fun hide() {
        handler.removeCallbacks(hideRunnable)
        if (visibility != View.VISIBLE) return
        currentAction = null
        pill.animate().cancel()
        pill.animate()
            .alpha(0f)
            .translationY(context.dp(10).toFloat())
            .setDuration(140L)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction {
                visibility = View.GONE
                pill.translationY = 0f
                pill.alpha = 1f
            }
            .start()
    }
}
