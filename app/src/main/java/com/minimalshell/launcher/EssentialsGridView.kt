package com.minimalshell.launcher

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

class EssentialsGridView(context: Context) : FrameLayout(context) {

    private var columns = 4
    private var cellWidth = 0
    private var cellHeight = 0
    private var isRearrangeMode = false
    private var lastRenderSignature = ""

    private var currentApps = mutableListOf<AppEntry>()
    private val cellViews = mutableListOf<LinearLayout>()
    private var dropSlotView: View? = null

    private var onAppClick: ((AppEntry, View) -> Unit)? = null
    private var onAppLongClick: ((AppEntry) -> Unit)? = null
    private var onOrderChanged: ((List<String>) -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var dragIndex = -1
    private var isDragging = false
    private var downX = 0f
    private var downY = 0f
    private var dragOffsetX = 0f
    private var dragOffsetY = 0f

    init {
        clipChildren = false
        clipToPadding = false
    }

    fun clearRenderCache() {
        lastRenderSignature = ""
    }

    fun isActivelyDragging(): Boolean = isDragging

    fun bind(
        apps: List<AppEntry>,
        cols: Int,
        theme: LauncherTheme,
        uiFont: Typeface,
        labelTextSizeSp: Float = 11.5f,
        iconCache: AppIconCache,
        extPack: String?,
        tintExt: Boolean,
        framedExt: Boolean,
        customExtIcons: Map<String, String>,
        customBuiltInIcons: Map<String, String>,
        builtInStyle: String,
        iconShape: String,
        rearrangeMode: Boolean,
        onClick: (AppEntry, View) -> Unit,
        onLongClick: (AppEntry) -> Unit,
        onReordered: (List<String>) -> Unit
    ) {
        onAppClick = onClick
        onAppLongClick = onLongClick
        onOrderChanged = onReordered

        val hasCustomBg = BackgroundManager.hasCustomBackground(context)
        val sig = buildString {
            append(cols).append('|')
            append(theme.id).append('|')
            append(theme.isLight).append('|')
            append(theme.textPrimary).append('|')
            append(theme.iconFg).append('|')
            append(theme.accent).append('|')
            append(hasCustomBg).append('|')
            append(rearrangeMode).append('|')
            append(builtInStyle).append('|')
            append(iconShape).append('|')
            append(extPack.orEmpty()).append('|')
            append(tintExt).append('|').append(framedExt).append('|')
            append(uiFont.hashCode()).append('|')
            append(labelTextSizeSp).append('|')
            apps.forEach { app ->
                append(app.packageName).append(':')
                append(app.label).append(':')
                append(customBuiltInIcons[app.packageName].orEmpty()).append(':')
                append(extPack?.let { customExtIcons["$it|${app.packageName}"] }.orEmpty()).append(';')
            }
        }

        if (sig == lastRenderSignature && !isDragging && cellViews.size == apps.size) {
            return
        }
        lastRenderSignature = sig

        cancelActiveDrag()
        columns = cols.coerceIn(3, 4)
        isRearrangeMode = rearrangeMode
        currentApps = apps.toMutableList()
        cellViews.clear()
        removeAllViews()

        if (apps.isEmpty()) {
            dropSlotView = null
            requestLayout()
            return
        }

        val iconSizeDp = if (columns == 3) 56 else 48
        cellHeight = context.dp(if (columns == 3) 102 else 92)

        val placeholder = View(context).apply {
            visibility = View.GONE
            background = context.roundedDrawable(
                fillColor = Color.argb(
                    if (theme.isLight) 28 else 42,
                    Color.red(theme.accent),
                    Color.green(theme.accent),
                    Color.blue(theme.accent)
                ),
                strokeColor = theme.accent,
                radiusDp = minOf(theme.cornerRadiusDp, 14),
                strokeDp = 1
            )
        }
        dropSlotView = placeholder
        addView(placeholder, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        val editStrokeColor = Color.argb(
            if (theme.isLight) 120 else 145,
            Color.red(theme.border),
            Color.green(theme.border),
            Color.blue(theme.border)
        )
        val editTileFill = Color.argb(
            if (theme.isLight) 18 else 26,
            Color.red(theme.textPrimary),
            Color.green(theme.textPrimary),
            Color.blue(theme.textPrimary)
        )

        apps.forEach { app ->
            val cell = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = if (rearrangeMode) {
                    context.roundedDrawable(
                        fillColor = editTileFill,
                        strokeColor = editStrokeColor,
                        radiusDp = minOf(theme.cornerRadiusDp, 14),
                        strokeDp = 1
                    )
                } else {
                    context.themeTilePressDrawable(theme)
                }
                setPadding(context.dp(4), context.dp(6), context.dp(4), context.dp(6))
                if (!rearrangeMode) {
                    setOnClickListener { onAppClick?.invoke(app, this) }
                    setOnLongClickListener {
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        onAppLongClick?.invoke(app)
                        true
                    }
                }
            }

            val iconView = ImageView(context).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            cell.addView(iconView, LinearLayout.LayoutParams(context.dp(iconSizeDp), context.dp(iconSizeDp)))
            iconCache.bindAppIcon(
                imageView = iconView,
                packageName = app.packageName,
                activityName = app.activityName,
                originalLabel = app.originalLabel,
                displayLabel = app.label,
                externalPackPkg = extPack,
                tintExternal = tintExt,
                framedExternal = framedExt,
                customExternalDrawable = extPack?.let { customExtIcons["$it|${app.packageName}"] },
                customBuiltInIconKey = customBuiltInIcons[app.packageName],
                sizeDp = iconSizeDp,
                theme = theme,
                builtInIconStyle = builtInStyle,
                iconShape = iconShape
            )

            val labelView = TextView(context).apply {
                text = app.label
                textSize = labelTextSizeSp
                typeface = uiFont
                setTextColor(theme.textPrimary)
                if (hasCustomBg && !theme.isLight) {
                    setShadowLayer(
                        context.dp(3).toFloat(),
                        0f,
                        context.dp(1).toFloat(),
                        Color.argb(190, 0, 0, 0)
                    )
                }
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(context.dp(2), context.dp(6), context.dp(2), 0)
            }
            cell.addView(labelView, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))

            cellViews.add(cell)
            addView(cell, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        }

        requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val availWidth = MeasureSpec.getSize(widthMeasureSpec)
        val innerW = (availWidth - paddingLeft - paddingRight).coerceAtLeast(1)
        cellWidth = innerW / columns

        val count = cellViews.size
        val rows = if (count == 0) 0 else (count + columns - 1) / columns
        val totalHeight = paddingTop + paddingBottom + rows * cellHeight

        val padH = context.dp(3)
        val padV = context.dp(3)
        val wSpec = MeasureSpec.makeMeasureSpec((cellWidth - padH * 2).coerceAtLeast(1), MeasureSpec.EXACTLY)
        val hSpec = MeasureSpec.makeMeasureSpec((cellHeight - padV * 2).coerceAtLeast(1), MeasureSpec.EXACTLY)

        dropSlotView?.measure(wSpec, hSpec)
        for (cell in cellViews) {
            cell.measure(wSpec, hSpec)
        }

        setMeasuredDimension(availWidth, totalHeight)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val padH = context.dp(3)
        val padV = context.dp(3)
        val childW = (cellWidth - padH * 2).coerceAtLeast(1)
        val childH = (cellHeight - padV * 2).coerceAtLeast(1)

        dropSlotView?.layout(
            paddingLeft + padH,
            paddingTop + padV,
            paddingLeft + padH + childW,
            paddingTop + padV + childH
        )

        for (i in cellViews.indices) {
            val cell = cellViews[i]
            cell.layout(
                paddingLeft + padH,
                paddingTop + padV,
                paddingLeft + padH + childW,
                paddingTop + padV + childH
            )
            if (!isDragging) {
                cell.animate().cancel()
                cell.translationX = slotX(i)
                cell.translationY = slotY(i)
                cell.scaleX = 1f
                cell.scaleY = 1f
                cell.alpha = 1f
                cell.elevation = 0f
            }
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        return isRearrangeMode && cellViews.isNotEmpty()
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!isRearrangeMode || cellViews.isEmpty() || cellWidth <= 0 || cellHeight <= 0) {
            return super.onTouchEvent(ev)
        }

        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val idx = indexAt(ev.x, ev.y)
                if (idx in cellViews.indices) {
                    dragIndex = idx
                    isDragging = false
                    downX = ev.x
                    downY = ev.y
                    val cell = cellViews[idx]
                    dragOffsetX = ev.x - cell.translationX
                    dragOffsetY = ev.y - cell.translationY
                    parent?.requestDisallowInterceptTouchEvent(true)
                    startDrag(idx)
                    return true
                }
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragIndex !in cellViews.indices) return false
                if (!isDragging && (abs(ev.x - downX) > touchSlop || abs(ev.y - downY) > touchSlop)) {
                    startDrag(dragIndex)
                }
                if (isDragging) {
                    val dragged = cellViews[dragIndex]
                    val maxX = ((columns - 1) * cellWidth).toFloat()
                    val rows = (cellViews.size + columns - 1) / columns
                    val maxY = (((rows - 1).coerceAtLeast(0)) * cellHeight).toFloat()

                    val targetX = (ev.x - dragOffsetX).coerceIn(-cellWidth * 0.25f, maxX + cellWidth * 0.25f)
                    val targetY = (ev.y - dragOffsetY).coerceIn(-cellHeight * 0.25f, maxY + cellHeight * 0.25f)
                    dragged.translationX = targetX
                    dragged.translationY = targetY

                    val centerX = targetX + cellWidth / 2f
                    val centerY = targetY + cellHeight / 2f
                    val hoverIdx = indexAt(centerX, centerY).coerceIn(0, cellViews.lastIndex)
                    if (hoverIdx != dragIndex) {
                        reorderLive(dragIndex, hoverIdx)
                    }
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragIndex in cellViews.indices) {
                    finishDrag()
                    return true
                }
            }
        }
        return super.onTouchEvent(ev)
    }

    private fun startDrag(idx: Int) {
        if (isDragging) return
        isDragging = true
        val cell = cellViews[idx]
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)

        dropSlotView?.apply {
            animate().cancel()
            translationX = slotX(idx)
            translationY = slotY(idx)
            alpha = 0f
            visibility = View.VISIBLE
            animate().alpha(1f).setDuration(120L).start()
        }

        cell.bringToFront()
        cell.animate().cancel()
        cell.elevation = context.dp(10).toFloat()
        cell.animate()
            .scaleX(1.12f)
            .scaleY(1.12f)
            .alpha(0.95f)
            .setDuration(120L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun reorderLive(from: Int, to: Int) {
        if (from == to || from !in cellViews.indices || to !in cellViews.indices) return

        val movedApp = currentApps.removeAt(from)
        currentApps.add(to, movedApp)

        val movedView = cellViews.removeAt(from)
        cellViews.add(to, movedView)
        dragIndex = to

        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)

        dropSlotView?.let { slot ->
            slot.animate().cancel()
            slot.animate()
                .translationX(slotX(to))
                .translationY(slotY(to))
                .setDuration(150L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }

        val interp = DecelerateInterpolator()
        for (i in cellViews.indices) {
            if (i == dragIndex) continue
            val v = cellViews[i]
            val tx = slotX(i)
            val ty = slotY(i)
            if (abs(v.translationX - tx) > 0.5f || abs(v.translationY - ty) > 0.5f) {
                v.animate().cancel()
                v.animate()
                    .translationX(tx)
                    .translationY(ty)
                    .setDuration(175L)
                    .setInterpolator(interp)
                    .start()
            }
        }
    }

    private fun finishDrag() {
        val idx = dragIndex
        val dragged = cellViews.getOrNull(idx)
        isDragging = false
        dragIndex = -1
        parent?.requestDisallowInterceptTouchEvent(false)

        dropSlotView?.let { slot ->
            slot.animate().cancel()
            slot.animate().alpha(0f).setDuration(120L).withEndAction {
                slot.visibility = View.GONE
            }.start()
        }

        if (dragged != null) {
            dragged.animate().cancel()
            dragged.animate()
                .translationX(slotX(idx))
                .translationY(slotY(idx))
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(160L)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction { dragged.elevation = 0f }
                .start()
        }

        val newOrder = currentApps.map { it.packageName }
        // Keep signature in sync so saving order doesn't force a flicker rebuild while animations settle
        lastRenderSignature = ""
        onOrderChanged?.invoke(newOrder)
    }

    private fun cancelActiveDrag() {
        isDragging = false
        dragIndex = -1
        parent?.requestDisallowInterceptTouchEvent(false)
        dropSlotView?.visibility = View.GONE
    }

    private fun slotX(index: Int): Float = ((index % columns) * cellWidth).toFloat()
    private fun slotY(index: Int): Float = ((index / columns) * cellHeight).toFloat()

    private fun indexAt(x: Float, y: Float): Int {
        if (cellWidth <= 0 || cellHeight <= 0 || cellViews.isEmpty()) return -1
        val col = ((x - paddingLeft) / cellWidth).toInt().coerceIn(0, columns - 1)
        val row = ((y - paddingTop) / cellHeight).toInt().coerceAtLeast(0)
        val idx = row * columns + col
        return if (idx in cellViews.indices) idx else cellViews.lastIndex
    }
}
