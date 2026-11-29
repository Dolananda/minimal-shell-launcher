package com.minimalshell.launcher

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class TimelineView(
    context: Context,
    private val onClose: () -> Unit,
    private val onAddEvent: (selectedDayMillis: Long) -> Unit,
    private val onToggleTask: (TaskItem) -> Unit,
    private val onLongPressTask: (TaskItem) -> Unit
) : LinearLayout(context) {

    private val topBar = LinearLayout(context)
    private val titleBtn = TextView(context)
    private val addBtn = TextView(context)
    private val dayStrip = LinearLayout(context)
    private val scrollView = ScrollView(context)
    private val timelineContent = LinearLayout(context)

    private var selectedDayStartMillis = ScheduleParser.startOfDayMillis(System.currentTimeMillis())
    private var insetLeftPx = 0
    private var insetTopPx = 0
    private var insetRightPx = 0
    private var insetBottomPx = 0

    init {
        orientation = VERTICAL
        visibility = View.GONE
        setPadding(context.dp(20), context.dp(20), context.dp(20), context.dp(16))

        topBar.orientation = HORIZONTAL
        topBar.gravity = Gravity.CENTER_VERTICAL
        topBar.setPadding(0, 0, 0, context.dp(14))

        titleBtn.text = "<  Timeline"
        titleBtn.textSize = 20f
        titleBtn.layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        titleBtn.setOnClickListener { onClose() }

        addBtn.text = "+ Add"
        addBtn.textSize = 12.5f
        addBtn.gravity = Gravity.CENTER
        addBtn.setPadding(context.dp(12), context.dp(6), context.dp(12), context.dp(6))
        addBtn.setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onAddEvent(selectedDayStartMillis)
        }

        topBar.addView(titleBtn)
        topBar.addView(addBtn)
        addView(topBar)

        dayStrip.orientation = HORIZONTAL
        addView(dayStrip, LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = context.dp(16) })

        scrollView.isVerticalScrollBarEnabled = false
        scrollView.isFillViewport = true
        timelineContent.orientation = VERTICAL
        scrollView.addView(timelineContent, LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        addView(scrollView, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
    }

    fun resetToToday() {
        selectedDayStartMillis = ScheduleParser.startOfDayMillis(System.currentTimeMillis())
    }

    fun setSystemInsets(left: Int, top: Int, right: Int, bottom: Int) {
        insetLeftPx = left
        insetTopPx = top
        insetRightPx = right
        insetBottomPx = bottom
        setPadding(
            context.dp(20) + insetLeftPx,
            context.dp(16) + insetTopPx,
            context.dp(20) + insetRightPx,
            context.dp(16) + insetBottomPx
        )
    }

    fun render(
        tasks: List<TaskItem>,
        theme: LauncherTheme,
        fontOverride: String,
        use24h: Boolean
    ) {
        val now = System.currentTimeMillis()
        val todayStart = ScheduleParser.startOfDayMillis(now)
        if (selectedDayStartMillis < todayStart) {
            selectedDayStartMillis = todayStart
        }

        background = context.themeBackdropDrawable(theme)
        val uiFont = theme.uiTypeface(context, fontOverride)
        val boldFont = theme.boldTypeface(context, fontOverride)
        val monoFont = theme.monoTypeface(context)
        val monoBold = theme.monoBoldTypeface(context)
        val radius = minOf(theme.cornerRadiusDp, 12)

        titleBtn.typeface = monoBold
        titleBtn.setTextColor(theme.textPrimary)

        addBtn.typeface = monoBold
        addBtn.setTextColor(theme.accentText)
        addBtn.background = context.themeAccentDrawable(theme, minOf(radius, 10))

        // Build 7-day strip (Today + next 6 days)
        dayStrip.removeAllViews()
        dayStrip.background = context.roundedDrawable(
            Color.TRANSPARENT, theme.border, minOf(theme.cornerRadiusDp, 6), 1
        )
        dayStrip.setPadding(context.dp(2), context.dp(2), context.dp(2), context.dp(2))

        val scheduledTasks = tasks.filter { it.scheduledAt != null }
        val dowFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val domFmt = SimpleDateFormat("d", Locale.getDefault())

        for (offset in 0 until 7) {
            val dayStart = todayStart + offset * 86_400_000L
            val isSelected = ScheduleParser.isSameDay(dayStart, selectedDayStartMillis)
            val hasEvents = scheduledTasks.any {
                !it.done && it.scheduledAt != null && ScheduleParser.isSameDay(it.scheduledAt, dayStart)
            }

            val dayCol = LinearLayout(context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(if (isSelected) theme.accent else Color.TRANSPARENT)
                setPadding(0, context.dp(8), 0, context.dp(7))
                layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    if (!isSelected) {
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        selectedDayStartMillis = dayStart
                        render(tasks, theme, fontOverride, use24h)
                    }
                }
            }

            dayCol.addView(TextView(context).apply {
                text = dowFmt.format(Date(dayStart)).take(2).uppercase(Locale.US)
                textSize = 10f
                typeface = monoFont
                gravity = Gravity.CENTER
                setTextColor(if (isSelected) theme.accentText else theme.textSecondary)
            })
            dayCol.addView(TextView(context).apply {
                text = domFmt.format(Date(dayStart))
                textSize = 14f
                typeface = monoBold
                gravity = Gravity.CENTER
                setTextColor(if (isSelected) theme.accentText else theme.textPrimary)
                setPadding(0, context.dp(2), 0, context.dp(3))
            })
            dayCol.addView(View(context).apply {
                background = context.roundedDrawable(
                    if (isSelected) theme.accentText else theme.accent,
                    Color.TRANSPARENT,
                    4,
                    0
                )
                visibility = if (hasEvents) View.VISIBLE else View.INVISIBLE
            }, LayoutParams(context.dp(4), context.dp(4)))

            dayStrip.addView(dayCol)
        }

        // Day content
        timelineContent.removeAllViews()

        val dayTasks = scheduledTasks
            .filter { it.scheduledAt != null && ScheduleParser.isSameDay(it.scheduledAt, selectedDayStartMillis) }
        val allDayItems = dayTasks.filter { it.allDay }.sortedBy { it.done }
        val timedItems = dayTasks.filterNot { it.allDay }.sortedBy { it.scheduledAt }

        val fullDateStr = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
            .format(Date(selectedDayStartMillis))
            .uppercase(Locale.US)
        val isSelectedToday = ScheduleParser.isSameDay(selectedDayStartMillis, now)

        timelineContent.addView(TextView(context).apply {
            text = if (isSelectedToday) "TODAY  ·  $fullDateStr" else fullDateStr
            textSize = 11f
            letterSpacing = 0.14f
            typeface = monoBold
            setTextColor(theme.textSecondary)
            setPadding(context.dp(2), 0, 0, context.dp(12))
        })

        if (allDayItems.isEmpty() && timedItems.isEmpty()) {
            val emptyBox = LinearLayout(context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                setPadding(context.dp(12), context.dp(32), context.dp(12), context.dp(48))
            }
            emptyBox.addView(TextView(context).apply {
                text = "Clear schedule"
                textSize = 16f
                typeface = boldFont
                gravity = Gravity.CENTER
                setTextColor(theme.textPrimary)
            })
            emptyBox.addView(TextView(context).apply {
                text = "Type \"- Be at that place by 10am\" on Home or tap + Add above."
                textSize = 12.5f
                typeface = uiFont
                gravity = Gravity.CENTER
                setTextColor(theme.textSecondary)
                setPadding(0, context.dp(6), 0, 0)
            })
            timelineContent.addView(emptyBox)
            return
        }

        if (allDayItems.isNotEmpty()) {
            timelineContent.addView(TextView(context).apply {
                text = "ALL DAY"
                textSize = 10.5f
                letterSpacing = 0.12f
                typeface = monoBold
                setTextColor(theme.accent)
                setPadding(context.dp(2), 0, 0, context.dp(6))
            })
            allDayItems.forEach { task ->
                timelineContent.addView(buildEventCard(task, theme, uiFont, monoFont, isNow = false, nowMillis = now))
            }
        }

        if (timedItems.isNotEmpty()) {
            var nowLineInserted = !isSelectedToday

            timedItems.forEachIndexed { idx, task ->
                val sched = task.scheduledAt ?: return@forEachIndexed
                if (!nowLineInserted && sched > now) {
                    timelineContent.addView(buildNowDivider(now, use24h, theme, monoBold))
                    nowLineInserted = true
                }

                val isDueNow = !task.done && isSelectedToday && (sched - now) in (-15 * 60_000L)..(20 * 60_000L)
                val row = LinearLayout(context).apply {
                    orientation = HORIZONTAL
                    gravity = Gravity.TOP
                    setPadding(0, 0, 0, context.dp(10))
                }

                // Left time column
                row.addView(TextView(context).apply {
                    text = ScheduleParser.formatTimeOnly(sched, use24h)
                    textSize = 12f
                    typeface = if (isDueNow) monoBold else monoFont
                    setTextColor(
                        when {
                            task.done -> theme.textSecondary
                            isDueNow -> theme.accent
                            else -> theme.textPrimary
                        }
                    )
                    layoutParams = LayoutParams(context.dp(64), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = context.dp(12)
                    }
                })

                // Center vertical timeline node + rail
                val railCol = LinearLayout(context).apply {
                    orientation = VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    layoutParams = LayoutParams(context.dp(20), ViewGroup.LayoutParams.MATCH_PARENT).apply {
                        rightMargin = context.dp(6)
                    }
                }
                val nodeSize = context.dp(if (isDueNow) 10 else 8)
                railCol.addView(View(context).apply {
                    background = context.roundedDrawable(
                        fillColor = when {
                            task.done -> theme.border
                            isDueNow -> theme.accent
                            else -> theme.textPrimary
                        },
                        strokeColor = Color.TRANSPARENT,
                        radiusDp = 8,
                        strokeDp = 0
                    )
                }, LayoutParams(nodeSize, nodeSize).apply { topMargin = context.dp(15) })

                if (idx < timedItems.lastIndex) {
                    railCol.addView(View(context).apply {
                        setBackgroundColor(theme.border)
                    }, LayoutParams(context.dp(1), 0, 1f).apply { topMargin = context.dp(4) })
                }
                row.addView(railCol)

                // Right event card
                val card = buildEventCard(task, theme, uiFont, monoFont, isNow = isDueNow, nowMillis = now)
                card.layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                row.addView(card)

                timelineContent.addView(row)
            }

            if (!nowLineInserted) {
                timelineContent.addView(buildNowDivider(now, use24h, theme, monoBold))
            }
        }
    }

    private fun buildNowDivider(
        nowMillis: Long,
        use24h: Boolean,
        theme: LauncherTheme,
        monoBold: android.graphics.Typeface
    ): View {
        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, context.dp(4), 0, context.dp(12))
        }
        row.addView(TextView(context).apply {
            text = "NOW ${ScheduleParser.formatTimeOnly(nowMillis, use24h)}"
            textSize = 10f
            letterSpacing = 0.08f
            typeface = monoBold
            setTextColor(theme.accentText)
            background = context.roundedDrawable(theme.accent, Color.TRANSPARENT, minOf(theme.cornerRadiusDp, 4), 0)
            setPadding(context.dp(6), context.dp(2), context.dp(6), context.dp(2))
        })
        row.addView(View(context).apply {
            setBackgroundColor(theme.accent)
        }, LayoutParams(0, context.dp(2), 1f).apply { leftMargin = context.dp(8) })
        return row
    }

    private fun buildEventCard(
        task: TaskItem,
        theme: LauncherTheme,
        uiFont: android.graphics.Typeface,
        monoFont: android.graphics.Typeface,
        isNow: Boolean,
        nowMillis: Long
    ): LinearLayout {
        val card = LinearLayout(context).apply {
            orientation = VERTICAL
            background = context.themeCardDrawable(
                theme,
                radiusDp = minOf(theme.cornerRadiusDp, 12),
                selected = isNow
            )
            setPadding(context.dp(13), context.dp(10), context.dp(13), context.dp(10))
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onToggleTask(task)
            }
            setOnLongClickListener {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                onLongPressTask(task)
                true
            }
        }
        card.layoutParams = LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = context.dp(8) }

        val titleRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(TextView(context).apply {
            text = (if (task.done) "☑  " else "☐  ") + task.text
            textSize = 14.5f
            typeface = uiFont
            setTextColor(if (task.done) theme.textSecondary else theme.textPrimary)
            if (task.done) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        card.addView(titleRow)

        val sched = task.scheduledAt
        if (sched != null && !task.allDay && !task.done && ScheduleParser.isSameDay(sched, nowMillis)) {
            card.addView(TextView(context).apply {
                text = ScheduleParser.formatCountdown(sched, nowMillis)
                textSize = 11f
                typeface = monoFont
                setTextColor(if (isNow) theme.accent else theme.textSecondary)
                setPadding(context.dp(22), context.dp(3), 0, 0)
            })
        }

        return card
    }
}
