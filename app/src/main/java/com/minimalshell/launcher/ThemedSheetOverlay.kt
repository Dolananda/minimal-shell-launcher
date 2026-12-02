package com.minimalshell.launcher

import android.content.Context
import android.graphics.Color
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

data class SheetAction(
    val label: String,
    val accent: Boolean = false,
    val onClick: () -> Unit
)

class ThemedSheetOverlay(context: Context) : FrameLayout(context) {

    private val scrim = View(context)
    private val sheetCard = LinearLayout(context)
    private var insetBottomPx = 0
    private var insetLeftPx = 0
    private var insetRightPx = 0
    private var activeInput: EditText? = null
    private var isShowing = false

    init {
        visibility = View.GONE
        isClickable = true
        isFocusable = true

        scrim.setBackgroundColor(Color.argb(175, 0, 0, 0))
        scrim.setOnClickListener { dismiss() }
        addView(scrim, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        sheetCard.orientation = LinearLayout.VERTICAL
        sheetCard.isClickable = true
        sheetCard.isFocusable = true
        val lp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
        addView(sheetCard, lp)
    }

    fun isVisible(): Boolean = isShowing && visibility == View.VISIBLE

    fun setSystemInsets(left: Int, right: Int, bottom: Int) {
        insetLeftPx = left
        insetRightPx = right
        insetBottomPx = bottom
        applySheetPadding()
    }

    private fun applySheetPadding() {
        sheetCard.setPadding(
            context.dp(18) + insetLeftPx,
            context.dp(12),
            context.dp(18) + insetRightPx,
            context.dp(18) + insetBottomPx
        )
    }

    fun showActionSheet(
        title: String,
        subtitle: String? = null,
        actions: List<SheetAction>,
        theme: LauncherTheme,
        fontOverride: String
    ) {
        prepareSheet(title, subtitle, theme, fontOverride)

        val rowRadius = minOf(theme.cornerRadiusDp, 12)
        actions.forEachIndexed { idx, action ->
            val tv = TextView(context).apply {
                text = action.label
                textSize = 15f * theme.effectiveUiTextScale(fontOverride)
                typeface = if (action.accent) {
                    theme.boldTypeface(context, fontOverride)
                } else {
                    theme.uiTypeface(context, fontOverride)
                }
                setTextColor(if (action.accent) theme.accent else theme.textPrimary)
                background = context.themeCardDrawable(theme, radiusDp = rowRadius)
                setPadding(context.dp(14), context.dp(13), context.dp(14), context.dp(13))
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    dismissImmediate()
                    action.onClick()
                }
            }
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = if (idx < actions.lastIndex) context.dp(8) else 0
            }
            sheetCard.addView(tv, lp)
        }

        animateOpen()
    }

    fun showTextInputSheet(
        title: String,
        initialText: String,
        hint: String,
        theme: LauncherTheme,
        fontOverride: String,
        onSave: (String) -> Unit,
        onReset: (() -> Unit)? = null,
        multiLine: Boolean = false
    ) {
        prepareSheet(title, null, theme, fontOverride)

        val radius = minOf(theme.cornerRadiusDp, 12)
        val input = EditText(context).apply {
            setText(initialText)
            this.hint = hint
            textSize = 15.5f * theme.effectiveUiTextScale(fontOverride)
            if (multiLine) {
                isSingleLine = false
                minLines = 2
                maxLines = 6
                gravity = Gravity.TOP or Gravity.START
                inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            } else {
                isSingleLine = true
                imeOptions = EditorInfo.IME_ACTION_DONE
            }
            typeface = theme.uiTypeface(context, fontOverride)
            setTextColor(theme.textPrimary)
            setHintTextColor(theme.textSecondary)
            background = context.roundedDrawable(theme.surface, theme.accent, radius, 1)
            setPadding(context.dp(14), context.dp(12), context.dp(14), context.dp(12))
            setSelection(text.length)
            if (!multiLine) {
                setOnEditorActionListener { _, actionId, _ ->
                    if (actionId == EditorInfo.IME_ACTION_DONE) {
                        val value = text.toString()
                        dismissImmediate()
                        onSave(value)
                        true
                    } else false
                }
            }
        }
        activeInput = input
        sheetCard.addView(input, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = context.dp(14) })

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }

        if (onReset != null) {
            btnRow.addView(makeFooterBtn("Reset", theme, fontOverride, accent = false) {
                dismissImmediate()
                onReset()
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                rightMargin = context.dp(8)
            })
        }

        btnRow.addView(makeFooterBtn("Cancel", theme, fontOverride, accent = false) {
            dismiss()
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            rightMargin = context.dp(8)
        })

        btnRow.addView(makeFooterBtn("Save", theme, fontOverride, accent = true) {
            val value = input.text.toString()
            dismissImmediate()
            onSave(value)
        })

        sheetCard.addView(btnRow, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        animateOpen()
        postDelayed({
            if (isShowing) {
                input.requestFocus()
                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
            }
        }, 90L)
    }

    fun showCustomSheet(
        title: String,
        contentView: View,
        theme: LauncherTheme,
        fontOverride: String,
        neutralLabel: String? = null,
        onNeutral: (() -> Unit)? = null
    ) {
        prepareSheet(title, null, theme, fontOverride)

        sheetCard.addView(contentView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        val footer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, context.dp(12), 0, 0)
        }
        if (neutralLabel != null && onNeutral != null) {
            footer.addView(makeFooterBtn(neutralLabel, theme, fontOverride, accent = false) {
                dismissImmediate()
                onNeutral()
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                rightMargin = context.dp(8)
            })
        }
        footer.addView(makeFooterBtn("Close", theme, fontOverride, accent = false) {
            dismiss()
        })
        sheetCard.addView(footer, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        animateOpen()
    }

    fun dismiss() {
        if (!isShowing && visibility != View.VISIBLE) return
        isShowing = false
        hideSheetKeyboard()
        scrim.animate().cancel()
        sheetCard.animate().cancel()
        scrim.animate().alpha(0f).setDuration(110L).start()
        sheetCard.animate()
            .translationY(context.dp(32).toFloat())
            .alpha(0f)
            .setDuration(110L)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction {
                visibility = View.GONE
                sheetCard.removeAllViews()
                sheetCard.translationY = 0f
                sheetCard.alpha = 1f
            }
            .start()
    }

    fun dismissImmediate() {
        isShowing = false
        hideSheetKeyboard()
        scrim.animate().cancel()
        sheetCard.animate().cancel()
        visibility = View.GONE
        sheetCard.removeAllViews()
        sheetCard.translationY = 0f
        sheetCard.alpha = 1f
    }

    private fun prepareSheet(
        title: String,
        subtitle: String?,
        theme: LauncherTheme,
        fontOverride: String
    ) {
        activeInput = null
        scrim.animate().cancel()
        sheetCard.animate().cancel()
        sheetCard.removeAllViews()

        val topRadius = minOf(theme.cornerRadiusDp, 20)
        sheetCard.background = if (theme.liquidGlass) {
            context.liquidGlassSheetDrawable(theme, topRadiusDp = minOf(theme.cornerRadiusDp + 6, 22))
        } else {
            context.sheetBackgroundDrawable(
            fillColor = theme.bg,
            strokeColor = theme.border,
            topRadiusDp = topRadius,
            strokeDp = 1
        )
        }
        applySheetPadding()

        // Subtle drag handle pill at top center
        val handle = View(context).apply {
            background = context.roundedDrawable(theme.border, Color.TRANSPARENT, 4, 0)
        }
        sheetCard.addView(handle, LinearLayout.LayoutParams(context.dp(36), context.dp(4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = context.dp(14)
        })

        // Title row with close tap
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(context).apply {
            text = title
            textSize = 17f * theme.effectiveUiTextScale(fontOverride)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            typeface = theme.boldTypeface(context, fontOverride)
            setTextColor(theme.textPrimary)
        })
        if (!subtitle.isNullOrBlank()) {
            titleCol.addView(TextView(context).apply {
                text = subtitle
                textSize = 11.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                typeface = theme.monoTypeface(context)
                setTextColor(theme.textSecondary)
                setPadding(0, context.dp(2), 0, 0)
            })
        }
        headerRow.addView(titleCol)
        headerRow.addView(TextView(context).apply {
            text = "✕"
            textSize = 16f
            setTextColor(theme.textSecondary)
            setPadding(context.dp(12), context.dp(4), context.dp(2), context.dp(4))
            setOnClickListener { dismiss() }
        })

        sheetCard.addView(headerRow, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = context.dp(14) })
    }

    private fun makeFooterBtn(
        label: String,
        theme: LauncherTheme,
        fontOverride: String,
        accent: Boolean,
        onClick: () -> Unit
    ): TextView {
        val radius = minOf(theme.cornerRadiusDp, 10)
        return TextView(context).apply {
            text = label
            textSize = 13.5f
            gravity = Gravity.CENTER
            typeface = if (accent) theme.boldTypeface(context, fontOverride) else theme.uiTypeface(context, fontOverride)
            setTextColor(if (accent) theme.accentText else theme.textPrimary)
            background = if (accent) {
                context.themeAccentDrawable(theme, radius)
            } else {
                context.themeCardDrawable(theme, radius)
            }
            setPadding(context.dp(16), context.dp(10), context.dp(16), context.dp(10))
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onClick()
            }
        }
    }

    private fun animateOpen() {
        isShowing = true
        visibility = View.VISIBLE
        bringToFront()
        scrim.alpha = 0f
        sheetCard.alpha = 0f
        sheetCard.translationY = context.dp(36).toFloat()

        scrim.animate()
            .alpha(1f)
            .setDuration(140L)
            .start()
        sheetCard.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(150L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun hideSheetKeyboard() {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        activeInput?.let {
            imm.hideSoftInputFromWindow(it.windowToken, 0)
            it.clearFocus()
        } ?: imm.hideSoftInputFromWindow(windowToken, 0)
        activeInput = null
    }
}
