package com.minimalshell.launcher

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ParsedSchedule(
    val cleanText: String,
    val scheduledAtMillis: Long?,
    val allDay: Boolean = false
)

object ScheduleParser {

    private val MONTHS = mapOf(
        "jan" to Calendar.JANUARY, "january" to Calendar.JANUARY,
        "feb" to Calendar.FEBRUARY, "february" to Calendar.FEBRUARY,
        "mar" to Calendar.MARCH, "march" to Calendar.MARCH,
        "apr" to Calendar.APRIL, "april" to Calendar.APRIL,
        "may" to Calendar.MAY,
        "jun" to Calendar.JUNE, "june" to Calendar.JUNE,
        "jul" to Calendar.JULY, "july" to Calendar.JULY,
        "aug" to Calendar.AUGUST, "august" to Calendar.AUGUST,
        "sep" to Calendar.SEPTEMBER, "sept" to Calendar.SEPTEMBER, "september" to Calendar.SEPTEMBER,
        "oct" to Calendar.OCTOBER, "october" to Calendar.OCTOBER,
        "nov" to Calendar.NOVEMBER, "november" to Calendar.NOVEMBER,
        "dec" to Calendar.DECEMBER, "december" to Calendar.DECEMBER
    )

    private val WEEKDAYS = mapOf(
        "sun" to Calendar.SUNDAY, "sunday" to Calendar.SUNDAY,
        "mon" to Calendar.MONDAY, "monday" to Calendar.MONDAY,
        "tue" to Calendar.TUESDAY, "tues" to Calendar.TUESDAY, "tuesday" to Calendar.TUESDAY,
        "wed" to Calendar.WEDNESDAY, "wednesday" to Calendar.WEDNESDAY,
        "thu" to Calendar.THURSDAY, "thur" to Calendar.THURSDAY, "thurs" to Calendar.THURSDAY, "thursday" to Calendar.THURSDAY,
        "fri" to Calendar.FRIDAY, "friday" to Calendar.FRIDAY,
        "sat" to Calendar.SATURDAY, "saturday" to Calendar.SATURDAY
    )

    private val RELATIVE_RE = Regex(
        """\bin\s+(?:(\d{1,2})\s*(?:h|hr|hrs|hour|hours)\b(?:\s*(?:and\s*)?)?)?(?:(\d{1,3})\s*(?:m|min|mins|minute|minutes)\b)?""",
        RegexOption.IGNORE_CASE
    )
    private val PERIOD_PM_RE = Regex("""\b(tonight|evening|night)\b""", RegexOption.IGNORE_CASE)
    private val PERIOD_AFTERNOON_RE = Regex("""\b(afternoon)\b""", RegexOption.IGNORE_CASE)
    private val PERIOD_AM_RE = Regex("""\b(morning)\b""", RegexOption.IGNORE_CASE)
    private val STRIP_PERIOD_RE = Regex("""\b(?:in\s+the\s+|this\s+)(morning|afternoon|evening)\b""", RegexOption.IGNORE_CASE)

    private val TOMORROW_RE = Regex("""\b(?:(?:by|on)\s+)?(tomorrow|tmrw|tmr)\b""", RegexOption.IGNORE_CASE)
    private val TODAY_RE = Regex("""\b(?:(?:by|on)\s+)?(today|tonight)\b""", RegexOption.IGNORE_CASE)
    private val WEEKDAY_RE = Regex(
        """\b(?:(?:on|by)\s+)?(this\s+|next\s+)?(monday|mon|tuesday|tues|tue|wednesday|wed|thursday|thurs|thur|thu|friday|fri|saturday|sat|sunday|sun)\b""",
        RegexOption.IGNORE_CASE
    )
    private val MONTH_DAY_RE = Regex(
        """\b(?:(?:on|by)\s+)?(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t|tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\s+(\d{1,2})(?:st|nd|rd|th)?\b""",
        RegexOption.IGNORE_CASE
    )
    private val DAY_MONTH_RE = Regex(
        """\b(?:(?:on|by)\s+)?(\d{1,2})(?:st|nd|rd|th)?\s+(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t|tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\b""",
        RegexOption.IGNORE_CASE
    )

    private val TIME_12H_RE = Regex(
        """(?:\b(?:at|by|before|around|from|till|until)\s+|@\s*)?(\d{1,2})(?:[:.](\d{2}))?\s*(a\.?m\.?|p\.?m\.?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val TIME_COLON_RE = Regex(
        """(?:\b(?:at|by|before|around|from|till|until)\s+|@\s*)?([01]?\d|2[0-3]):([0-5]\d)\b""",
        RegexOption.IGNORE_CASE
    )
    private val TIME_SPECIAL_RE = Regex(
        """(?:\b(?:at|by|before|around)\s+|@\s*)?(noon|midday|midnight)\b""",
        RegexOption.IGNORE_CASE
    )
    private val TIME_BARE_RE = Regex(
        """(?:\b(at|by|before|around)\s+|@\s*)(\d{1,2})\b(?!\s*(?:[:.]\d|%|rs\b|inr\b|usd\b|km\b|m\b|kg\b|g\b|gb\b|mb\b|min|hr|hour|day|week|month|year|x\d))""",
        RegexOption.IGNORE_CASE
    )

    fun parse(
        raw: String,
        nowMillis: Long = System.currentTimeMillis(),
        allowRollToTomorrow: Boolean = true
    ): ParsedSchedule {
        val text = raw.trim()
        if (text.isEmpty()) return ParsedSchedule("", null, false)

        val spans = mutableListOf<IntRange>()

        // 1. Relative time ("in 30m", "in 2 hours", "in 1h 15m")
        for (m in RELATIVE_RE.findAll(text)) {
            val hStr = m.groupValues[1]
            val mStr = m.groupValues[2]
            if (hStr.isNotEmpty() || mStr.isNotEmpty()) {
                val totalMins = (hStr.toIntOrNull() ?: 0) * 60 + (mStr.toIntOrNull() ?: 0)
                if (totalMins in 1..(7 * 1440)) {
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = nowMillis + totalMins * 60_000L
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val cleaned = stripSpans(text, listOf(m.range))
                    return ParsedSchedule(cleaned, cal.timeInMillis, false)
                }
            }
        }

        // 2. Period hint
        val periodHint = when {
            PERIOD_PM_RE.containsMatchIn(text) -> "pm"
            PERIOD_AFTERNOON_RE.containsMatchIn(text) -> "afternoon"
            PERIOD_AM_RE.containsMatchIn(text) -> "am"
            else -> null
        }

        // 3. Explicit date
        var explicitDateCal: Calendar? = null
        var explicitToday = false

        TOMORROW_RE.find(text)?.let { m ->
            explicitDateCal = startOfDayCal(nowMillis).apply { add(Calendar.DAY_OF_YEAR, 1) }
            spans.add(m.range)
        }

        if (explicitDateCal == null) {
            TODAY_RE.find(text)?.let { m ->
                explicitDateCal = startOfDayCal(nowMillis)
                explicitToday = true
                spans.add(m.range)
            }
        }

        if (explicitDateCal == null) {
            WEEKDAY_RE.find(text)?.let { m ->
                val mod = m.groupValues[1].trim().lowercase(Locale.US)
                val targetDow = WEEKDAYS[m.groupValues[2].lowercase(Locale.US)]
                if (targetDow != null) {
                    val base = startOfDayCal(nowMillis)
                    val curDow = base.get(Calendar.DAY_OF_WEEK)
                    var diff = (targetDow - curDow + 7) % 7
                    if (mod == "next") {
                        diff = if (diff == 0) 7 else if (diff <= 3) diff + 7 else diff
                    }
                    base.add(Calendar.DAY_OF_YEAR, diff)
                    explicitDateCal = base
                    spans.add(m.range)
                }
            }
        }

        if (explicitDateCal == null) {
            val mMd = MONTH_DAY_RE.find(text)
            val mDm = DAY_MONTH_RE.find(text)
            if (mMd != null) {
                val month = MONTHS[mMd.groupValues[1].lowercase(Locale.US)]
                val day = mMd.groupValues[2].toIntOrNull()
                if (month != null && day != null) {
                    safeFutureDate(nowMillis, month, day)?.let {
                        explicitDateCal = it
                        spans.add(mMd.range)
                    }
                }
            } else if (mDm != null) {
                val day = mDm.groupValues[1].toIntOrNull()
                val month = MONTHS[mDm.groupValues[2].lowercase(Locale.US)]
                if (month != null && day != null) {
                    safeFutureDate(nowMillis, month, day)?.let {
                        explicitDateCal = it
                        spans.add(mDm.range)
                    }
                }
            }
        }

        // 4. Explicit time
        var hour: Int? = null
        var minute = 0

        // A. 12-hour with am/pm ("by 10am", "6:30 pm", "7.30am")
        TIME_12H_RE.find(text)?.let { m ->
            val h = m.groupValues[1].toIntOrNull()
            val mi = if (m.groupValues[2].isNotEmpty()) m.groupValues[2].toIntOrNull() else 0
            val ap = m.groupValues[3].lowercase(Locale.US).replace(".", "")
            if (h != null && mi != null && h in 1..12 && mi in 0..59) {
                hour = if (ap == "am") (if (h == 12) 0 else h) else (if (h == 12) 12 else h + 12)
                minute = mi
                spans.add(m.range)
            }
        }

        // B. Colon time without am/pm ("14:30", "09:15", "at 6:30")
        if (hour == null) {
            TIME_COLON_RE.find(text)?.let { m ->
                val rawH = m.groupValues[1]
                val h = rawH.toIntOrNull()
                val mi = m.groupValues[2].toIntOrNull()
                if (h != null && mi != null && h in 0..23 && mi in 0..59) {
                    hour = if (h >= 13 || h == 0 || rawH.startsWith("0")) {
                        h
                    } else {
                        inferAmPmHour(h, mi, periodHint, explicitDateCal, nowMillis)
                    }
                    minute = mi
                    spans.add(m.range)
                }
            }
        }

        // C. Special words ("noon", "midnight")
        if (hour == null) {
            TIME_SPECIAL_RE.find(text)?.let { m ->
                val w = m.groupValues[1].lowercase(Locale.US)
                hour = if (w == "midnight") 0 else 12
                minute = 0
                spans.add(m.range)
            }
        }

        // D. Preposition + bare hour ("by 10", "at 6", "around 8")
        if (hour == null) {
            TIME_BARE_RE.find(text)?.let { m ->
                val h = m.groupValues[2].toIntOrNull()
                if (h != null && h in 13..23) {
                    hour = h
                    minute = 0
                    spans.add(m.range)
                } else if (h != null && h in 1..12) {
                    hour = inferAmPmHour(h, 0, periodHint, explicitDateCal, nowMillis)
                    minute = 0
                    spans.add(m.range)
                }
                Unit
            }
        }

        if (hour == null && explicitDateCal == null) {
            return ParsedSchedule(text, null, false)
        }

        if (hour != null) {
            STRIP_PERIOD_RE.find(text)?.let { spans.add(it.range) }
        }

        if (hour == null && explicitDateCal != null) {
            val allDayCal = (explicitDateCal!!.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return ParsedSchedule(stripSpans(text, spans), allDayCal.timeInMillis, true)
        }

        val target = ((explicitDateCal ?: startOfDayCal(nowMillis)).clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour!!)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Roll forward to tomorrow if no explicit date was given and the time already passed
        if (allowRollToTomorrow && explicitDateCal == null && !explicitToday && target.timeInMillis <= nowMillis - 60_000L) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }

        return ParsedSchedule(stripSpans(text, spans), target.timeInMillis, false)
    }

    fun startOfDayMillis(timeMillis: Long): Long = startOfDayCal(timeMillis).timeInMillis

    fun isSameDay(aMillis: Long, bMillis: Long): Boolean {
        val ca = Calendar.getInstance().apply { timeInMillis = aMillis }
        val cb = Calendar.getInstance().apply { timeInMillis = bMillis }
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
            ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
    }

    fun formatTimeOnly(timeMillis: Long, use24h: Boolean): String {
        val pattern = if (use24h) "HH:mm" else "h:mm a"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timeMillis))
    }

    fun formatShortBadge(
        timeMillis: Long,
        allDay: Boolean,
        use24h: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val todayStart = startOfDayMillis(nowMillis)
        val targetStart = startOfDayMillis(timeMillis)
        val dayDiff = ((targetStart - todayStart) / 86_400_000L).toInt()
        val timePart = formatTimeOnly(timeMillis, use24h)

        val nowCal = Calendar.getInstance().apply { this.timeInMillis = nowMillis }
        val targetCal = Calendar.getInstance().apply { this.timeInMillis = timeMillis }
        val sameYear = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR)
        val dayLabel = when {
            dayDiff == 0 -> if (allDay) "Today" else ""
            dayDiff == 1 -> "Tmrw"
            dayDiff == -1 -> "Yest"
            dayDiff in 2..6 -> SimpleDateFormat("EEE", Locale.getDefault()).format(Date(timeMillis))
            sameYear -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timeMillis))
            else -> SimpleDateFormat("MMM d, yy", Locale.getDefault()).format(Date(timeMillis))
        }

        return when {
            allDay -> dayLabel.ifEmpty { "Today" }
            dayLabel.isEmpty() -> timePart
            else -> "$dayLabel $timePart"
        }
    }

    fun formatPreviewLabel(
        timeMillis: Long,
        allDay: Boolean,
        use24h: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val todayStart = startOfDayMillis(nowMillis)
        val targetStart = startOfDayMillis(timeMillis)
        val dayDiff = ((targetStart - todayStart) / 86_400_000L).toInt()
        val nowCal = Calendar.getInstance().apply { this.timeInMillis = nowMillis }
        val targetCal = Calendar.getInstance().apply { this.timeInMillis = timeMillis }
        val sameYear = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR)
        val dayPart = when {
            dayDiff == 0 -> "Today"
            dayDiff == 1 -> "Tomorrow"
            dayDiff == -1 -> "Yesterday"
            dayDiff in 2..6 -> SimpleDateFormat("EEE", Locale.getDefault()).format(Date(timeMillis))
            sameYear -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timeMillis))
            else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timeMillis))
        }
        return if (allDay) "$dayPart (All day)" else "$dayPart ${formatTimeOnly(timeMillis, use24h)}"
    }

    fun formatCountdown(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diffMin = ((targetMillis - nowMillis) / 60_000L).toInt()
        return when {
            diffMin in -15..0 -> "NOW"
            diffMin < -15 -> {
                val ago = -diffMin
                if (ago >= 60) "${ago / 60}h ${ago % 60}m ago" else "${ago}m ago"
            }
            diffMin < 60 -> "in ${diffMin}m"
            else -> {
                val h = diffMin / 60
                val m = diffMin % 60
                if (m > 0) "in ${h}h ${m}m" else "in ${h}h"
            }
        }
    }

    private fun startOfDayCal(timeMillis: Long): Calendar = Calendar.getInstance().apply {
        this.timeInMillis = timeMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private fun inferAmPmHour(
        h: Int,
        mi: Int,
        periodHint: String?,
        explicitDateCal: Calendar?,
        nowMillis: Long
    ): Int {
        if (periodHint == "am") return if (h == 12) 0 else h
        if (periodHint == "pm") return if (h == 12) 12 else h + 12
        if (periodHint == "afternoon") return if (h == 12) 12 else if (h <= 6) h + 12 else h

        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val isToday = explicitDateCal == null || isSameDay(explicitDateCal.timeInMillis, nowMillis)
        val amH = if (h == 12) 0 else h
        val pmH = if (h == 12) 12 else h + 12

        if (isToday) {
            val amCal = startOfDayCal(nowMillis).apply {
                set(Calendar.HOUR_OF_DAY, amH)
                set(Calendar.MINUTE, mi)
            }
            val pmCal = startOfDayCal(nowMillis).apply {
                set(Calendar.HOUR_OF_DAY, pmH)
                set(Calendar.MINUTE, mi)
            }
            if (h in 1..6) {
                return if (nowCal.get(Calendar.HOUR_OF_DAY) < 6 && amCal.timeInMillis > nowMillis) amH else pmH
            }
            if (amCal.timeInMillis > nowMillis) return amH
            if (pmCal.timeInMillis > nowMillis) return pmH
            return amH
        }
        return if (h in 1..6) pmH else h
    }

    private fun safeFutureDate(nowMillis: Long, month: Int, day: Int): Calendar? {
        val todayStart = startOfDayCal(nowMillis)
        val baseYear = todayStart.get(Calendar.YEAR)
        for (year in baseYear..(baseYear + 1)) {
            val cal = Calendar.getInstance().apply {
                isLenient = false
                clear()
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val valid = runCatching {
                cal.timeInMillis
                true
            }.getOrDefault(false)
            if (valid && cal.timeInMillis >= todayStart.timeInMillis) {
                return cal
            }
        }
        return null
    }

    private fun stripSpans(text: String, rawSpans: List<IntRange>): String {
        if (rawSpans.isEmpty()) return text
        val sorted = rawSpans.sortedBy { it.first }
        val merged = mutableListOf<IntRange>()
        for (r in sorted) {
            if (merged.isNotEmpty() && r.first <= merged.last().last + 1) {
                val prev = merged.removeAt(merged.lastIndex)
                merged.add(prev.first..maxOf(prev.last, r.last))
            } else {
                merged.add(r)
            }
        }
        val sb = StringBuilder()
        var cur = 0
        for (r in merged) {
            if (r.first > cur) sb.append(text.substring(cur, r.first))
            sb.append(' ')
            cur = (r.last + 1).coerceAtMost(text.length)
        }
        if (cur < text.length) sb.append(text.substring(cur))

        var cleaned = sb.toString()
            .replace(Regex("""\s+"""), " ")
            .trim(' ', ',', '.', '-', '@')
        cleaned = cleaned
            .replace(Regex("""\s+(?:at|by|on|for|before|around)$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^(?:at|by|on|for|before|around)\s+""", RegexOption.IGNORE_CASE), "")
            .trim(' ', ',', '.', '-', '@')

        if (cleaned.length < 2) return text
        if (cleaned[0].isLowerCase()) {
            cleaned = cleaned[0].uppercaseChar() + cleaned.substring(1)
        }
        return cleaned
    }
}
