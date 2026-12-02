package com.minimalshell.launcher

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.animation.DecelerateInterpolator
import kotlin.math.abs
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
    private val modeToggleWrap = LinearLayout(context)
    private val weekModeBtn = TextView(context)
    private val monthModeBtn = TextView(context)
    private val addBtn = TextView(context)

    private val scrollView = ScrollView(context)
    private val scrollInner = LinearLayout(context)
    private val calendarContainer = LinearLayout(context)
    private val timelineContent = LinearLayout(context)

    private var isMonthMode = true
    private var selectedDayStartMillis = ScheduleParser.startOfDayMillis(System.currentTimeMillis())
    private var displayedYear: Int
    private var displayedMonth: Int

    private var insetLeftPx = 0
    private var insetTopPx = 0
    private var insetRightPx = 0
    private var insetBottomPx = 0

    // Cached render inputs so horizontal swipes on the calendar re-render smoothly
    private var lastTasks: List<TaskItem> = emptyList()
    private var lastTheme: LauncherTheme = Themes.NOTHING_DOT
    private var lastFontOverride: String = FontOverrides.THEME
    private var lastUse24h: Boolean = true
    private var touchStartedInCalendar = false
    private val calendarSwipeDetector: GestureDetector

    init {
        calendarSwipeDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null) return false
                val dx = e2.x - e1.x
                val dy = e2.y - e1.y
                if (abs(dx) > context.dp(44) && abs(dx) > abs(dy) * 1.25f && abs(velocityX) > 250f) {
                    val delta = if (dx < 0) 1 else -1
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    val todayStart = ScheduleParser.startOfDayMillis(System.currentTimeMillis())
                    if (isMonthMode) {
                        shiftMonth(delta, todayStart)
                    } else {
                        selectedDayStartMillis += delta * 7 * 86_400_000L
                        syncDisplayedMonth()
                    }
                    render(lastTasks, lastTheme, lastFontOverride, lastUse24h)
                    animateCalendarSlide(fromRight = delta > 0)
                    return true
                }
                return false
            }
        })

        val cal = Calendar.getInstance()
        displayedYear = cal.get(Calendar.YEAR)
        displayedMonth = cal.get(Calendar.MONTH)

        orientation = VERTICAL
        visibility = View.GONE
        setPadding(context.dp(20), context.dp(20), context.dp(20), context.dp(16))

        topBar.orientation = HORIZONTAL
        topBar.gravity = Gravity.CENTER_VERTICAL
        topBar.setPadding(0, 0, 0, context.dp(14))

        titleBtn.text = "<  Timeline"
        titleBtn.textSize = 19f
        titleBtn.layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        titleBtn.setOnClickListener { onClose() }

        modeToggleWrap.orientation = HORIZONTAL
        modeToggleWrap.gravity = Gravity.CENTER_VERTICAL
        modeToggleWrap.setPadding(context.dp(2), context.dp(2), context.dp(2), context.dp(2))

        weekModeBtn.text = "WK"
        weekModeBtn.textSize = 10.5f
        weekModeBtn.letterSpacing = 0.08f
        weekModeBtn.gravity = Gravity.CENTER
        weekModeBtn.setPadding(context.dp(9), context.dp(5), context.dp(9), context.dp(5))

        monthModeBtn.text = "MO"
        monthModeBtn.textSize = 10.5f
        monthModeBtn.letterSpacing = 0.08f
        monthModeBtn.gravity = Gravity.CENTER
        monthModeBtn.setPadding(context.dp(9), context.dp(5), context.dp(9), context.dp(5))

        modeToggleWrap.addView(weekModeBtn)
        modeToggleWrap.addView(monthModeBtn)

        addBtn.text = "+ Add"
        addBtn.textSize = 12f
        addBtn.gravity = Gravity.CENTER
        addBtn.setPadding(context.dp(11), context.dp(6), context.dp(11), context.dp(6))
        addBtn.setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onAddEvent(selectedDayStartMillis)
        }

        topBar.addView(titleBtn)
        topBar.addView(modeToggleWrap, LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { rightMargin = context.dp(8) })
        topBar.addView(addBtn)
        addView(topBar)

        scrollView.isVerticalScrollBarEnabled = false
        scrollView.isFillViewport = true

        scrollInner.orientation = VERTICAL
        calendarContainer.orientation = VERTICAL
        timelineContent.orientation = VERTICAL

        scrollInner.addView(calendarContainer, LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = context.dp(16) })
        scrollInner.addView(timelineContent, LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        scrollView.addView(scrollInner, LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        addView(scrollView, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
    }

    fun isTouchInsideCalendar(ev: MotionEvent): Boolean {
        if (calendarContainer.visibility != View.VISIBLE) return false
        val loc = IntArray(2)
        calendarContainer.getLocationOnScreen(loc)
        val x = ev.rawX
        val y = ev.rawY
        return x >= loc[0] && x <= loc[0] + calendarContainer.width &&
            y >= loc[1] && y <= loc[1] + calendarContainer.height
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            touchStartedInCalendar = isTouchInsideCalendar(ev)
        }
        if (touchStartedInCalendar && calendarSwipeDetector.onTouchEvent(ev)) {
            touchStartedInCalendar = false
            val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
            super.dispatchTouchEvent(cancel)
            cancel.recycle()
            return true
        }
        if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
            touchStartedInCalendar = false
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun animateCalendarSlide(fromRight: Boolean) {
        calendarContainer.animate().cancel()
        calendarContainer.translationX = (if (fromRight) context.dp(28) else -context.dp(28)).toFloat()
        calendarContainer.alpha = 0.65f
        calendarContainer.animate()
            .translationX(0f)
            .alpha(1f)
            .setDuration(140L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    fun resetToToday() {
        val now = System.currentTimeMillis()
        selectedDayStartMillis = ScheduleParser.startOfDayMillis(now)
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        displayedYear = cal.get(Calendar.YEAR)
        displayedMonth = cal.get(Calendar.MONTH)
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
        lastTasks = tasks
        lastTheme = theme
        lastFontOverride = fontOverride
        lastUse24h = use24h
        val now = System.currentTimeMillis()
        val todayStart = ScheduleParser.startOfDayMillis(now)

        background = if (BackgroundManager.hasCustomBackground(context)) {
            null
        } else {
            context.themeBackdropDrawable(theme)
        }
        val uiFont = theme.uiTypeface(context, fontOverride)
        val boldFont = theme.boldTypeface(context, fontOverride)
        val monoFont = theme.monoTypeface(context)
        val monoBold = theme.monoBoldTypeface(context)
        val radius = minOf(theme.cornerRadiusDp, 12)

        titleBtn.typeface = monoBold
        titleBtn.setTextColor(theme.textPrimary)

        modeToggleWrap.background = context.roundedDrawable(
            theme.surface, theme.border, minOf(theme.cornerRadiusDp, 8), 1
        )
        val pillR = minOf(theme.cornerRadiusDp, 6)
        weekModeBtn.typeface = if (!isMonthMode) monoBold else monoFont
        weekModeBtn.setTextColor(if (!isMonthMode) theme.accentText else theme.textSecondary)
        weekModeBtn.background = if (!isMonthMode) {
            context.roundedDrawable(theme.accent, Color.TRANSPARENT, pillR, 0)
        } else null
        weekModeBtn.setOnClickListener {
            if (isMonthMode) {
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                isMonthMode = false
                render(tasks, theme, fontOverride, use24h)
            }
        }

        monthModeBtn.typeface = if (isMonthMode) monoBold else monoFont
        monthModeBtn.setTextColor(if (isMonthMode) theme.accentText else theme.textSecondary)
        monthModeBtn.background = if (isMonthMode) {
            context.roundedDrawable(theme.accent, Color.TRANSPARENT, pillR, 0)
        } else null
        monthModeBtn.setOnClickListener {
            if (!isMonthMode) {
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                isMonthMode = true
                val selCal = Calendar.getInstance().apply { timeInMillis = selectedDayStartMillis }
                displayedYear = selCal.get(Calendar.YEAR)
                displayedMonth = selCal.get(Calendar.MONTH)
                render(tasks, theme, fontOverride, use24h)
            }
        }

        addBtn.typeface = monoBold
        addBtn.setTextColor(theme.accentText)
        addBtn.background = context.themeAccentDrawable(theme, minOf(radius, 10))

        // Index active & completed scheduled tasks by dayStart for O(1) dot lookup across any month
        val activeEventDays = HashSet<Long>()
        val doneOnlyEventDays = HashSet<Long>()
        tasks.forEach { task ->
            val sched = task.scheduledAt ?: return@forEach
            val dayKey = ScheduleParser.startOfDayMillis(sched)
            if (!task.done) activeEventDays.add(dayKey) else doneOnlyEventDays.add(dayKey)
        }

        // Render Week or Month calendar selector
        calendarContainer.removeAllViews()
        if (isMonthMode) {
            renderMonthCalendar(tasks, activeEventDays, doneOnlyEventDays, todayStart, theme, fontOverride, use24h, monoFont, monoBold)
        } else {
            renderWeekStrip(tasks, activeEventDays, doneOnlyEventDays, todayStart, theme, fontOverride, use24h, monoFont, monoBold)
        }

        // Render Selected Day's Timeline below
        renderSelectedDayTimeline(tasks, now, theme, uiFont, boldFont, monoFont, monoBold, use24h)
    }

    private fun renderMonthCalendar(
        tasks: List<TaskItem>,
        activeEventDays: Set<Long>,
        doneOnlyEventDays: Set<Long>,
        todayStart: Long,
        theme: LauncherTheme,
        fontOverride: String,
        use24h: Boolean,
        monoFont: Typeface,
        monoBold: Typeface
    ) {
        val radius = minOf(theme.cornerRadiusDp, 12)
        val calCard = LinearLayout(context).apply {
            orientation = VERTICAL
            background = context.roundedDrawable(theme.surface, theme.border, radius, 1)
            setPadding(context.dp(10), context.dp(10), context.dp(10), context.dp(10))
        }

        val monthCal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, displayedYear)
            set(Calendar.MONTH, displayedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val monthTitle = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
            .format(monthCal.time)
            .uppercase(Locale.US)

        val todayCal = Calendar.getInstance().apply { timeInMillis = todayStart }
        val isCurrentMonthAndDay = displayedYear == todayCal.get(Calendar.YEAR) &&
            displayedMonth == todayCal.get(Calendar.MONTH) &&
            ScheduleParser.isSameDay(selectedDayStartMillis, todayStart)

        // Month Header: ‹  MONTH YYYY  [Today]  ›
        val navRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, context.dp(10))
        }

        val prevBtn = TextView(context).apply {
            text = "‹"
            textSize = 20f
            gravity = Gravity.CENTER
            typeface = monoBold
            setTextColor(theme.textPrimary)
            background = context.themeTilePressDrawable(theme, minOf(radius, 8))
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                shiftMonth(-1, todayStart)
                render(tasks, theme, fontOverride, use24h)
            }
        }
        val nextBtn = TextView(context).apply {
            text = "›"
            textSize = 20f
            gravity = Gravity.CENTER
            typeface = monoBold
            setTextColor(theme.textPrimary)
            background = context.themeTilePressDrawable(theme, minOf(radius, 8))
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                shiftMonth(1, todayStart)
                render(tasks, theme, fontOverride, use24h)
            }
        }

        val centerBox = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                if (!isCurrentMonthAndDay) {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    resetToToday()
                    render(tasks, theme, fontOverride, use24h)
                }
            }
        }
        centerBox.addView(TextView(context).apply {
            text = monthTitle
            textSize = 12.5f
            letterSpacing = 0.12f
            typeface = monoBold
            setTextColor(theme.textPrimary)
        })
        if (!isCurrentMonthAndDay) {
            centerBox.addView(TextView(context).apply {
                text = "TODAY"
                textSize = 9.5f
                letterSpacing = 0.08f
                typeface = monoBold
                setTextColor(theme.accent)
                background = context.roundedDrawable(Color.TRANSPARENT, theme.accent, minOf(radius, 6), 1)
                setPadding(context.dp(6), context.dp(2), context.dp(6), context.dp(2))
            }, LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = context.dp(8)
            })
        }

        navRow.addView(prevBtn, LayoutParams(context.dp(36), context.dp(32)))
        navRow.addView(centerBox)
        navRow.addView(nextBtn, LayoutParams(context.dp(36), context.dp(32)))
        calCard.addView(navRow)

        // Weekday headers
        val weekdayRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            setPadding(0, 0, 0, context.dp(6))
        }
        listOf("SU", "MO", "TU", "WE", "TH", "FR", "SA").forEach { d ->
            weekdayRow.addView(TextView(context).apply {
                text = d
                textSize = 10f
                letterSpacing = 0.06f
                typeface = monoFont
                gravity = Gravity.CENTER
                setTextColor(theme.textSecondary)
                layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
        }
        calCard.addView(weekdayRow)

        // Month day cells
        val firstDow = monthCal.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sun
        val daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val totalSlots = ((firstDow + daysInMonth + 6) / 7) * 7
        val cellRadius = minOf(theme.cornerRadiusDp, 8)

        var slot = 0
        while (slot < totalSlots) {
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                setPadding(0, context.dp(1), 0, context.dp(1))
            }
            for (col in 0 until 7) {
                val dayNum = slot - firstDow + 1
                if (dayNum in 1..daysInMonth) {
                    val dayCal = Calendar.getInstance().apply {
                        clear()
                        set(Calendar.YEAR, displayedYear)
                        set(Calendar.MONTH, displayedMonth)
                        set(Calendar.DAY_OF_MONTH, dayNum)
                    }
                    val dayStart = dayCal.timeInMillis
                    val isSelected = ScheduleParser.isSameDay(dayStart, selectedDayStartMillis)
                    val isToday = ScheduleParser.isSameDay(dayStart, todayStart)
                    val hasActive = dayStart in activeEventDays
                    val hasDoneOnly = !hasActive && dayStart in doneOnlyEventDays

                    val cell = LinearLayout(context).apply {
                        orientation = VERTICAL
                        gravity = Gravity.CENTER
                        background = when {
                            isSelected -> context.roundedDrawable(theme.accent, Color.TRANSPARENT, cellRadius, 0)
                            isToday -> context.roundedDrawable(Color.TRANSPARENT, theme.accent, cellRadius, 1)
                            else -> context.themeTilePressDrawable(theme, cellRadius)
                        }
                        setPadding(0, context.dp(6), 0, context.dp(5))
                        layoutParams = LayoutParams(0, context.dp(38), 1f).apply {
                            leftMargin = context.dp(1)
                            rightMargin = context.dp(1)
                        }
                        setOnClickListener {
                            if (!isSelected) {
                                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                selectedDayStartMillis = dayStart
                                render(tasks, theme, fontOverride, use24h)
                            }
                        }
                    }

                    cell.addView(TextView(context).apply {
                        text = dayNum.toString()
                        textSize = 12.5f
                        gravity = Gravity.CENTER
                        typeface = if (isSelected || isToday) monoBold else monoFont
                        setTextColor(
                            when {
                                isSelected -> theme.accentText
                                isToday -> theme.accent
                                else -> theme.textPrimary
                            }
                        )
                    })

                    cell.addView(View(context).apply {
                        val dotColor = when {
                            isSelected -> theme.accentText
                            hasActive -> theme.accent
                            else -> theme.textSecondary
                        }
                        background = context.roundedDrawable(dotColor, Color.TRANSPARENT, 4, 0)
                        visibility = if (hasActive || hasDoneOnly) View.VISIBLE else View.INVISIBLE
                    }, LayoutParams(context.dp(4), context.dp(4)).apply { topMargin = context.dp(2) })

                    row.addView(cell)
                } else {
                    row.addView(View(context), LayoutParams(0, context.dp(38), 1f).apply {
                        leftMargin = context.dp(1)
                        rightMargin = context.dp(1)
                    })
                }
                slot++
            }
            calCard.addView(row)
        }

        calendarContainer.addView(calCard)
    }

    private fun shiftMonth(delta: Int, todayStart: Long) {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, displayedYear)
            set(Calendar.MONTH, displayedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        displayedYear = cal.get(Calendar.YEAR)
        displayedMonth = cal.get(Calendar.MONTH)

        val todayCal = Calendar.getInstance().apply { timeInMillis = todayStart }
        selectedDayStartMillis = if (displayedYear == todayCal.get(Calendar.YEAR) &&
            displayedMonth == todayCal.get(Calendar.MONTH)
        ) {
            todayStart
        } else {
            cal.timeInMillis
        }
    }

    private fun renderWeekStrip(
        tasks: List<TaskItem>,
        activeEventDays: Set<Long>,
        doneOnlyEventDays: Set<Long>,
        todayStart: Long,
        theme: LauncherTheme,
        fontOverride: String,
        use24h: Boolean,
        monoFont: Typeface,
        monoBold: Typeface
    ) {
        val radius = minOf(theme.cornerRadiusDp, 10)
        // Start week on Sunday containing selectedDayStartMillis
        val weekStartCal = Calendar.getInstance().apply {
            timeInMillis = selectedDayStartMillis
            val dow = get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
            add(Calendar.DAY_OF_YEAR, -dow)
        }
        val weekStart = ScheduleParser.startOfDayMillis(weekStartCal.timeInMillis)
        val weekEnd = weekStart + 6 * 86_400_000L

        val rangeFmt = SimpleDateFormat("MMM d", Locale.getDefault())
        val rangeLabel = "${rangeFmt.format(Date(weekStart))} – ${rangeFmt.format(Date(weekEnd))}".uppercase(Locale.US)
        val isTodayInSelected = ScheduleParser.isSameDay(selectedDayStartMillis, todayStart)

        val navRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, context.dp(8))
        }
        val prevWeekBtn = TextView(context).apply {
            text = "‹"
            textSize = 19f
            gravity = Gravity.CENTER
            typeface = monoBold
            setTextColor(theme.textPrimary)
            background = context.themeTilePressDrawable(theme, minOf(radius, 8))
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                selectedDayStartMillis -= 7 * 86_400_000L
                syncDisplayedMonth()
                render(tasks, theme, fontOverride, use24h)
            }
        }
        val nextWeekBtn = TextView(context).apply {
            text = "›"
            textSize = 19f
            gravity = Gravity.CENTER
            typeface = monoBold
            setTextColor(theme.textPrimary)
            background = context.themeTilePressDrawable(theme, minOf(radius, 8))
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                selectedDayStartMillis += 7 * 86_400_000L
                syncDisplayedMonth()
                render(tasks, theme, fontOverride, use24h)
            }
        }
        val centerBox = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                if (!isTodayInSelected) {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    resetToToday()
                    render(tasks, theme, fontOverride, use24h)
                }
            }
        }
        centerBox.addView(TextView(context).apply {
            text = rangeLabel
            textSize = 11.5f
            letterSpacing = 0.1f
            typeface = monoBold
            setTextColor(theme.textSecondary)
        })
        if (!isTodayInSelected) {
            centerBox.addView(TextView(context).apply {
                text = "TODAY"
                textSize = 9.5f
                typeface = monoBold
                setTextColor(theme.accent)
                background = context.roundedDrawable(Color.TRANSPARENT, theme.accent, minOf(radius, 6), 1)
                setPadding(context.dp(6), context.dp(2), context.dp(6), context.dp(2))
            }, LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = context.dp(8)
            })
        }
        navRow.addView(prevWeekBtn, LayoutParams(context.dp(34), context.dp(30)))
        navRow.addView(centerBox)
        navRow.addView(nextWeekBtn, LayoutParams(context.dp(34), context.dp(30)))
        calendarContainer.addView(navRow)

        val dayStrip = LinearLayout(context).apply {
            orientation = HORIZONTAL
            background = context.roundedDrawable(theme.surface, theme.border, minOf(theme.cornerRadiusDp, 8), 1)
            setPadding(context.dp(2), context.dp(2), context.dp(2), context.dp(2))
        }

        val dowFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val domFmt = SimpleDateFormat("d", Locale.getDefault())
        val cellR = minOf(theme.cornerRadiusDp, 6)

        for (offset in 0 until 7) {
            val dayStart = weekStart + offset * 86_400_000L
            val isSelected = ScheduleParser.isSameDay(dayStart, selectedDayStartMillis)
            val isToday = ScheduleParser.isSameDay(dayStart, todayStart)
            val hasActive = dayStart in activeEventDays
            val hasDoneOnly = !hasActive && dayStart in doneOnlyEventDays

            val dayCol = LinearLayout(context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER
                background = when {
                    isSelected -> context.roundedDrawable(theme.accent, Color.TRANSPARENT, cellR, 0)
                    isToday -> context.roundedDrawable(Color.TRANSPARENT, theme.accent, cellR, 1)
                    else -> null
                }
                setPadding(0, context.dp(8), 0, context.dp(7))
                layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    if (!isSelected) {
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        selectedDayStartMillis = dayStart
                        syncDisplayedMonth()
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
                setTextColor(
                    when {
                        isSelected -> theme.accentText
                        isToday -> theme.accent
                        else -> theme.textPrimary
                    }
                )
                setPadding(0, context.dp(2), 0, context.dp(3))
            })
            dayCol.addView(View(context).apply {
                val dotColor = when {
                    isSelected -> theme.accentText
                    hasActive -> theme.accent
                    else -> theme.textSecondary
                }
                background = context.roundedDrawable(dotColor, Color.TRANSPARENT, 4, 0)
                visibility = if (hasActive || hasDoneOnly) View.VISIBLE else View.INVISIBLE
            }, LayoutParams(context.dp(4), context.dp(4)))

            dayStrip.addView(dayCol)
        }
        calendarContainer.addView(dayStrip)
    }

    private fun syncDisplayedMonth() {
        val cal = Calendar.getInstance().apply { timeInMillis = selectedDayStartMillis }
        displayedYear = cal.get(Calendar.YEAR)
        displayedMonth = cal.get(Calendar.MONTH)
    }

    private fun renderSelectedDayTimeline(
        tasks: List<TaskItem>,
        now: Long,
        theme: LauncherTheme,
        uiFont: Typeface,
        boldFont: Typeface,
        monoFont: Typeface,
        monoBold: Typeface,
        use24h: Boolean
    ) {
        timelineContent.removeAllViews()

        val dayTasks = tasks.filter {
            it.scheduledAt != null && ScheduleParser.isSameDay(it.scheduledAt, selectedDayStartMillis)
        }
        val allDayItems = dayTasks.filter { it.allDay }.sortedBy { it.done }
        val timedItems = dayTasks.filterNot { it.allDay }.sortedBy { it.scheduledAt }

        val nowCal = Calendar.getInstance().apply { timeInMillis = now }
        val selCal = Calendar.getInstance().apply { timeInMillis = selectedDayStartMillis }
        val sameYear = nowCal.get(Calendar.YEAR) == selCal.get(Calendar.YEAR)
        val datePattern = if (sameYear) "EEEE, MMM d" else "EEE, MMM d, yyyy"
        val fullDateStr = SimpleDateFormat(datePattern, Locale.getDefault())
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
                setPadding(context.dp(12), context.dp(24), context.dp(12), context.dp(32))
            }
            emptyBox.addView(TextView(context).apply {
                text = "Clear schedule"
                textSize = 15.5f
                typeface = boldFont
                gravity = Gravity.CENTER
                setTextColor(theme.textPrimary)
            })
            emptyBox.addView(TextView(context).apply {
                text = "Tap + Add to plan for this day, or type \"- Meeting by 10am\" on Home."
                textSize = 12.5f * theme.effectiveUiTextScale(lastFontOverride)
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
        monoBold: Typeface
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
        uiFont: Typeface,
        monoFont: Typeface,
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
            textSize = 14.5f * theme.effectiveUiTextScale(lastFontOverride)
            typeface = uiFont
            setTextColor(if (task.done) theme.textSecondary else theme.textPrimary)
            if (task.done) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            setLineSpacing(context.dp(2).toFloat(), 1f)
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
