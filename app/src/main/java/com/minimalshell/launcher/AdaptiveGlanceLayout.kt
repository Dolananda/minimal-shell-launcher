package com.minimalshell.launcher

import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import kotlin.math.abs

class CardItemsScrollView(context: Context) : ScrollView(context) {

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f

    init {
        isVerticalScrollBarEnabled = false
        isVerticalFadingEdgeEnabled = true
        setFadingEdgeLength(context.dp(18))
        overScrollMode = View.OVER_SCROLL_NEVER
    }

    fun hasScrollableOverflow(): Boolean = canScrollVertically(1) || canScrollVertically(-1)

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                if (hasScrollableOverflow()) {
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - downX
                val dy = ev.y - downY
                if (abs(dy) > touchSlop && abs(dy) > abs(dx)) {
                    val canMove = if (dy < 0) canScrollVertically(1) else canScrollVertically(-1)
                    parent?.requestDisallowInterceptTouchEvent(canMove)
                } else if (abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.25f) {
                    parent?.requestDisallowInterceptTouchEvent(false)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                if (hasScrollableOverflow()) {
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - downX
                val dy = ev.y - downY
                if (abs(dy) > touchSlop && abs(dy) > abs(dx)) {
                    val canMove = if (dy < 0) canScrollVertically(1) else canScrollVertically(-1)
                    parent?.requestDisallowInterceptTouchEvent(canMove)
                } else if (abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.25f) {
                    parent?.requestDisallowInterceptTouchEvent(false)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return super.onTouchEvent(ev)
    }
}

/**
 * Deterministic sticky-header + scrollable-body card container.
 * Measures natural full height under UNSPECIFIED, and pins header + constrains inner ScrollView
 * cleanly under EXACTLY / AT_MOST without LinearLayout weight quirks.
 */
class GlanceCardView(
    context: Context,
    val headerView: View,
    val scrollView: CardItemsScrollView
) : ViewGroup(context) {

    init {
        addView(headerView)
        addView(scrollView)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val availWidth = MeasureSpec.getSize(widthMeasureSpec)
        val innerW = (availWidth - paddingLeft - paddingRight).coerceAtLeast(1)
        val wSpec = MeasureSpec.makeMeasureSpec(innerW, MeasureSpec.EXACTLY)
        val unspecH = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)

        headerView.measure(wSpec, unspecH)
        val headerH = headerView.measuredHeight
        val padV = paddingTop + paddingBottom

        val hMode = MeasureSpec.getMode(heightMeasureSpec)
        val hSize = MeasureSpec.getSize(heightMeasureSpec)

        if (hMode == MeasureSpec.EXACTLY) {
            val remH = (hSize - padV - headerH).coerceAtLeast(0)
            scrollView.measure(wSpec, MeasureSpec.makeMeasureSpec(remH, MeasureSpec.EXACTLY))
            setMeasuredDimension(availWidth, hSize)
        } else if (hMode == MeasureSpec.AT_MOST) {
            scrollView.measure(wSpec, unspecH)
            val naturalTotal = padV + headerH + scrollView.measuredHeight
            if (naturalTotal <= hSize) {
                setMeasuredDimension(availWidth, naturalTotal)
            } else {
                val remH = (hSize - padV - headerH).coerceAtLeast(0)
                scrollView.measure(wSpec, MeasureSpec.makeMeasureSpec(remH, MeasureSpec.EXACTLY))
                setMeasuredDimension(availWidth, hSize)
            }
        } else {
            scrollView.measure(wSpec, unspecH)
            setMeasuredDimension(availWidth, padV + headerH + scrollView.measuredHeight)
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val left = paddingLeft
        val right = (r - l) - paddingRight
        val top = paddingTop
        val headerBottom = top + headerView.measuredHeight
        headerView.layout(left, top, right, headerBottom)
        scrollView.layout(left, headerBottom, right, headerBottom + scrollView.measuredHeight)
    }
}

class AdaptiveGlanceLayout(context: Context) : LinearLayout(context) {

    private var upcomingCard: View? = null
    private var todoCard: GlanceCardView? = null
    private var notesCard: GlanceCardView? = null

    private var totalBudgetPx: Int = context.dp(260)
    private val cardGapPx: Int = context.dp(10)

    init {
        orientation = VERTICAL
    }

    fun getTodoScrollY(): Int = todoCard?.scrollView?.scrollY ?: 0
    fun getNotesScrollY(): Int = notesCard?.scrollView?.scrollY ?: 0

    fun setBudgetPx(budgetPx: Int) {
        val clamped = budgetPx.coerceAtLeast(context.dp(140))
        if (clamped != totalBudgetPx) {
            totalBudgetPx = clamped
            requestLayout()
        }
    }

    fun setCards(
        upcoming: View?,
        todo: GlanceCardView?,
        notes: GlanceCardView?,
        restoreTodoScrollY: Int = 0,
        restoreNotesScrollY: Int = 0
    ) {
        removeAllViews()
        upcomingCard = upcoming
        todoCard = todo
        notesCard = notes

        upcoming?.let {
            addView(it, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = cardGapPx
            })
        }
        todo?.let {
            addView(it, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = cardGapPx
            })
        }
        notes?.let {
            addView(it, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = cardGapPx
            })
        }

        if (restoreTodoScrollY > 0 && todo != null) {
            todo.scrollView.post { todo.scrollView.scrollTo(0, restoreTodoScrollY) }
        }
        if (restoreNotesScrollY > 0 && notes != null) {
            notes.scrollView.post { notes.scrollView.scrollTo(0, restoreNotesScrollY) }
        }
        requestLayout()
    }

    fun isTouchInsideScrollableCard(ev: MotionEvent): Boolean {
        val tScroll = todoCard?.scrollView
        if (tScroll != null && tScroll.hasScrollableOverflow() && isPointInView(tScroll, ev)) {
            return true
        }
        val nScroll = notesCard?.scrollView
        if (nScroll != null && nScroll.hasScrollableOverflow() && isPointInView(nScroll, ev)) {
            return true
        }
        return false
    }

    private fun isPointInView(view: View, ev: MotionEvent): Boolean {
        if (view.visibility != View.VISIBLE) return false
        val loc = IntArray(2)
        view.getLocationOnScreen(loc)
        val x = ev.rawX
        val y = ev.rawY
        return x >= loc[0] && x <= loc[0] + view.width && y >= loc[1] && y <= loc[1] + view.height
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val availWidth = MeasureSpec.getSize(widthMeasureSpec)
        val innerW = (availWidth - paddingLeft - paddingRight).coerceAtLeast(1)
        val childWSpec = MeasureSpec.makeMeasureSpec(innerW, MeasureSpec.EXACTLY)
        val unspecH = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)

        var usedForUpcoming = 0
        val up = upcomingCard?.takeIf { it.visibility != View.GONE }
        if (up != null) {
            up.measure(childWSpec, unspecH)
            usedForUpcoming = up.measuredHeight + cardGapPx
        }

        val tCard = todoCard?.takeIf { it.visibility != View.GONE }
        val nCard = notesCard?.takeIf { it.visibility != View.GONE }

        val minUsable = if (tCard != null && nCard != null) context.dp(152) else context.dp(96)
        val cardsBudget = (totalBudgetPx - usedForUpcoming).coerceAtLeast(minUsable)

        if (tCard != null && nCard == null) {
            tCard.measure(childWSpec, unspecH)
            val naturalT = tCard.measuredHeight
            val targetT = minOf(naturalT, cardsBudget)
            if (targetT < naturalT) {
                tCard.measure(childWSpec, MeasureSpec.makeMeasureSpec(targetT, MeasureSpec.EXACTLY))
            }
        } else if (tCard == null && nCard != null) {
            nCard.measure(childWSpec, unspecH)
            val naturalN = nCard.measuredHeight
            val targetN = minOf(naturalN, cardsBudget)
            if (targetN < naturalN) {
                nCard.measure(childWSpec, MeasureSpec.makeMeasureSpec(targetN, MeasureSpec.EXACTLY))
            }
        } else if (tCard != null && nCard != null) {
            tCard.measure(childWSpec, unspecH)
            nCard.measure(childWSpec, unspecH)
            val dT = tCard.measuredHeight
            val dN = nCard.measuredHeight
            val usable = (cardsBudget - cardGapPx).coerceAtLeast(context.dp(140))
            val half = usable / 2

            // Shrink-until-equal budgeting:
            // If one box grows while the other is full, the full box shrinks smoothly until both reach 50/50.
            val (hT, hN) = when {
                dT + dN <= usable -> dT to dN
                dT <= half -> dT to (usable - dT)
                dN <= half -> (usable - dN) to dN
                else -> half to (usable - half)
            }

            if (hT < dT) {
                tCard.measure(childWSpec, MeasureSpec.makeMeasureSpec(hT, MeasureSpec.EXACTLY))
            }
            if (hN < dN) {
                nCard.measure(childWSpec, MeasureSpec.makeMeasureSpec(hN, MeasureSpec.EXACTLY))
            }
        }

        var totalH = paddingTop + paddingBottom
        if (up != null) totalH += up.measuredHeight + cardGapPx
        if (tCard != null) totalH += tCard.measuredHeight + cardGapPx
        if (nCard != null) totalH += nCard.measuredHeight + cardGapPx

        setMeasuredDimension(availWidth, totalH)
    }
}
