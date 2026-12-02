package com.minimalshell.launcher

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class InsightsRange(val label: String) {
    TODAY("TODAY"),
    WEEK("WEEK"),
    MONTH("MONTH"),
    YEAR("YEAR")
}

data class TopAppUsage(
    val packageName: String,
    val label: String,
    val durationMs: Long
)

data class InsightsSnapshot(
    val range: InsightsRange,
    val hasUsagePermission: Boolean,
    val totalScreenMs: Long,
    val screenDeltaMs: Long?,
    val screenDeltaSuffix: String,
    val screenBuckets: LongArray,
    val axisLabels: List<String>,
    val essentialsMs: Long,
    val nonEssentialMs: Long,
    val topApps: List<TopAppUsage>,
    val totalPickups: Int,
    val pickupsDelta: Int?,
    val pickupBuckets: LongArray,
    val pausedImpulses: Int
)

private data class CachedDaySummary(
    val hourlyScreen: LongArray,
    val hourlyPickups: LongArray,
    val perPkg: Map<String, Long>,
    val totalScreenMs: Long,
    val totalPickups: Long
)

object InsightsEngine {

    private val ignoredPackages = setOf(
        "android",
        "com.android.systemui",
        "com.miui.home",
        "com.google.android.apps.nexuslauncher",
        "com.android.launcher3"
    )

    private val pastDayCache = ConcurrentHashMap<Long, CachedDaySummary>()

    fun clearCache() {
        pastDayCache.clear()
    }

    fun hasUsagePermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun compute(
        context: Context,
        storage: Storage,
        allApps: List<AppEntry>,
        range: InsightsRange
    ): InsightsSnapshot {
        val hasPerm = hasUsagePermission(context)
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        val pinned = storage.getPinnedPackages().toSet()
        val labelMap = allApps.associate { it.packageName to it.label }
        val ownPkg = context.packageName

        return when (range) {
            InsightsRange.TODAY -> computeToday(context, usm, hasPerm, storage, pinned, labelMap, ownPkg)
            InsightsRange.WEEK -> computeDays(context, usm, hasPerm, storage, pinned, labelMap, ownPkg, 7, range)
            InsightsRange.MONTH -> computeDays(context, usm, hasPerm, storage, pinned, labelMap, ownPkg, 30, range)
            InsightsRange.YEAR -> computeYear(context, usm, hasPerm, storage, pinned, labelMap, ownPkg)
        }
    }

    private fun getOrQueryPastDay(
        usm: UsageStatsManager,
        dayStart: Long,
        ownPkg: String
    ): CachedDaySummary {
        pastDayCache[dayStart]?.let { return it }

        val hourlyScreen = LongArray(24)
        val hourlyPickups = LongArray(24)
        val perPkg = mutableMapOf<String, Long>()
        collectDayEvents(usm, dayStart, dayStart + 86_400_000L, ownPkg, hourlyScreen, perPkg, hourlyPickups)

        val summary = CachedDaySummary(
            hourlyScreen = hourlyScreen,
            hourlyPickups = hourlyPickups,
            perPkg = perPkg,
            totalScreenMs = hourlyScreen.sum(),
            totalPickups = hourlyPickups.sum()
        )
        if (pastDayCache.size > 40) pastDayCache.clear()
        pastDayCache[dayStart] = summary
        return summary
    }

    private fun computeToday(
        context: Context,
        usm: UsageStatsManager?,
        hasPerm: Boolean,
        storage: Storage,
        pinned: Set<String>,
        labelMap: Map<String, String>,
        ownPkg: String
    ): InsightsSnapshot {
        val now = System.currentTimeMillis()
        val dayStart = startOfDay(now)
        val calNow = Calendar.getInstance().apply { timeInMillis = now }
        val currentHour = calNow.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
        val hourProgress = (calNow.get(Calendar.MINUTE) / 60f).coerceIn(0f, 1f)

        val screenBuckets = LongArray(24)
        val perPkg = mutableMapOf<String, Long>()
        val usmPickupBuckets = LongArray(24)

        if (hasPerm && usm != null) {
            collectDayEvents(usm, dayStart, now, ownPkg, screenBuckets, perPkg, usmPickupBuckets)
        }

        var screenDelta: Long? = null
        var pickupDelta: Int? = null
        if (hasPerm && usm != null) {
            var histScreenSum = 0L
            var histDays = 0
            var histPickupSum = 0L
            for (d in 1..7) {
                val pastStart = dayStart - d * 86_400_000L
                val past = getOrQueryPastDay(usm, pastStart, ownPkg)
                if (past.totalScreenMs > 0L) {
                    var upToNowScreen = 0L
                    var upToNowPickups = 0L
                    for (h in 0 until currentHour) {
                        upToNowScreen += past.hourlyScreen[h]
                        upToNowPickups += past.hourlyPickups[h]
                    }
                    upToNowScreen += (past.hourlyScreen[currentHour] * hourProgress).toLong()
                    upToNowPickups += (past.hourlyPickups[currentHour] * hourProgress).toLong()
                    histScreenSum += upToNowScreen
                    histPickupSum += upToNowPickups
                    histDays++
                }
            }
            if (histDays > 0) {
                screenDelta = screenBuckets.sum() - (histScreenSum / histDays)
                val usmPickupsNow = usmPickupBuckets.sum()
                if (usmPickupsNow > 0L || histPickupSum > 0L) {
                    pickupDelta = (usmPickupsNow - (histPickupSum / histDays)).toInt()
                }
            }
        }

        val localHourly = storage.getHourlyUnlocks(storage.dateKey(now))
        val pickupBuckets = LongArray(24) { h ->
            maxOf(usmPickupBuckets[h], localHourly[h].toLong())
        }
        val totalPickups = maxOf(pickupBuckets.sum().toInt(), storage.getUnlocksForDate(storage.dateKey(now)))
        val paused = storage.getAvoidedForDate(storage.dateKey(now))

        val (ess, nonEss, topApps) = summarizePackages(context, perPkg, pinned, labelMap)

        return InsightsSnapshot(
            range = InsightsRange.TODAY,
            hasUsagePermission = hasPerm,
            totalScreenMs = screenBuckets.sum(),
            screenDeltaMs = screenDelta,
            screenDeltaSuffix = "than usual by now",
            screenBuckets = screenBuckets,
            axisLabels = listOf("12a", "6a", "12p", "6p", "12a"),
            essentialsMs = ess,
            nonEssentialMs = nonEss,
            topApps = topApps,
            totalPickups = totalPickups,
            pickupsDelta = pickupDelta,
            pickupBuckets = pickupBuckets,
            pausedImpulses = paused
        )
    }

    private fun computeDays(
        context: Context,
        usm: UsageStatsManager?,
        hasPerm: Boolean,
        storage: Storage,
        pinned: Set<String>,
        labelMap: Map<String, String>,
        ownPkg: String,
        days: Int,
        range: InsightsRange
    ): InsightsSnapshot {
        val now = System.currentTimeMillis()
        val todayStart = startOfDay(now)
        val screenBuckets = LongArray(days)
        val pickupBuckets = LongArray(days)
        val perPkg = mutableMapOf<String, Long>()
        var pausedSum = 0

        for (i in 0 until days) {
            val dayOffset = days - 1 - i
            val s = todayStart - dayOffset * 86_400_000L
            val e = if (dayOffset == 0) now else s + 86_400_000L
            val dk = storage.dateKey(s)
            pausedSum += storage.getAvoidedForDate(dk)

            var dayPickups = storage.getUnlocksForDate(dk).toLong()
            if (hasPerm && usm != null) {
                if (dayOffset == 0) {
                    val hb = LongArray(24)
                    val up = LongArray(24)
                    collectDayEvents(usm, s, e, ownPkg, hb, perPkg, up)
                    screenBuckets[i] = hb.sum()
                    dayPickups = maxOf(dayPickups, up.sum())
                } else if (days <= 7 || dayOffset <= 2) {
                    val past = getOrQueryPastDay(usm, s, ownPkg)
                    screenBuckets[i] = past.totalScreenMs
                    dayPickups = maxOf(dayPickups, past.totalPickups)
                    past.perPkg.forEach { (pkg, dur) ->
                        perPkg[pkg] = (perPkg[pkg] ?: 0L) + dur
                    }
                } else {
                    val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, s, e).orEmpty()
                    var dayTotal = 0L
                    for (st in stats) {
                        val pkg = st.packageName
                        if (pkg == ownPkg || pkg in ignoredPackages) continue
                        val t = st.totalTimeInForeground
                        if (t > 0L) {
                            dayTotal += t
                            perPkg[pkg] = (perPkg[pkg] ?: 0L) + t
                        }
                    }
                    screenBuckets[i] = dayTotal
                }
            }
            pickupBuckets[i] = dayPickups
        }

        var screenDelta: Long? = null
        if (hasPerm && usm != null && days == 7) {
            val prevStart = todayStart - 13 * 86_400_000L
            val prevEnd = todayStart - 6 * 86_400_000L
            val prevStats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, prevStart, prevEnd).orEmpty()
            val prevSum = prevStats
                .filter { it.packageName != ownPkg && it.packageName !in ignoredPackages }
                .sumOf { it.totalTimeInForeground }
            if (prevSum > 0L) {
                screenDelta = screenBuckets.sum() - prevSum
            }
        }

        val axisLabels = if (days == 7) {
            val fmt = SimpleDateFormat("EEEEE", Locale.getDefault())
            (0 until 7).map { i ->
                val t = todayStart - (6 - i) * 86_400_000L
                fmt.format(Date(t)).uppercase(Locale.US)
            }
        } else {
            val fmt = SimpleDateFormat("MMM d", Locale.getDefault())
            listOf(
                fmt.format(Date(todayStart - 29 * 86_400_000L)),
                fmt.format(Date(todayStart - 15 * 86_400_000L)),
                "Today"
            )
        }

        val (ess, nonEss, topApps) = summarizePackages(context, perPkg, pinned, labelMap)

        return InsightsSnapshot(
            range = range,
            hasUsagePermission = hasPerm,
            totalScreenMs = screenBuckets.sum(),
            screenDeltaMs = screenDelta,
            screenDeltaSuffix = "vs previous week",
            screenBuckets = screenBuckets,
            axisLabels = axisLabels,
            essentialsMs = ess,
            nonEssentialMs = nonEss,
            topApps = topApps,
            totalPickups = pickupBuckets.sum().toInt(),
            pickupsDelta = null,
            pickupBuckets = pickupBuckets,
            pausedImpulses = pausedSum
        )
    }

    private fun computeYear(
        context: Context,
        usm: UsageStatsManager?,
        hasPerm: Boolean,
        storage: Storage,
        pinned: Set<String>,
        labelMap: Map<String, String>,
        ownPkg: String
    ): InsightsSnapshot {
        val screenBuckets = LongArray(12)
        val pickupBuckets = LongArray(12)
        val perPkg = mutableMapOf<String, Long>()
        var pausedSum = 0

        val now = System.currentTimeMillis()
        val monthFmt = SimpleDateFormat("MMMMM", Locale.getDefault())
        val axisLabels = mutableListOf<String>()

        for (i in 0 until 12) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.MONTH, -(11 - i))
            }
            val start = cal.timeInMillis
            axisLabels.add(monthFmt.format(Date(start)).uppercase(Locale.US))
            val endCal = (cal.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
            val end = minOf(endCal.timeInMillis, now)

            if (hasPerm && usm != null) {
                val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_MONTHLY, start, end).orEmpty()
                var mTotal = 0L
                for (st in stats) {
                    val pkg = st.packageName
                    if (pkg == ownPkg || pkg in ignoredPackages) continue
                    val t = st.totalTimeInForeground
                    if (t > 0L) {
                        mTotal += t
                        perPkg[pkg] = (perPkg[pkg] ?: 0L) + t
                    }
                }
                screenBuckets[i] = mTotal
            }

            val iter = cal.clone() as Calendar
            var mPickups = 0L
            while (iter.timeInMillis < end) {
                val dk = storage.dateKey(iter.timeInMillis)
                mPickups += storage.getUnlocksForDate(dk)
                pausedSum += storage.getAvoidedForDate(dk)
                iter.add(Calendar.DAY_OF_MONTH, 1)
            }
            pickupBuckets[i] = mPickups
        }

        val (ess, nonEss, topApps) = summarizePackages(context, perPkg, pinned, labelMap)

        return InsightsSnapshot(
            range = InsightsRange.YEAR,
            hasUsagePermission = hasPerm,
            totalScreenMs = screenBuckets.sum(),
            screenDeltaMs = null,
            screenDeltaSuffix = "",
            screenBuckets = screenBuckets,
            axisLabels = axisLabels,
            essentialsMs = ess,
            nonEssentialMs = nonEss,
            topApps = topApps,
            totalPickups = pickupBuckets.sum().toInt(),
            pickupsDelta = null,
            pickupBuckets = pickupBuckets,
            pausedImpulses = pausedSum
        )
    }

    private fun collectDayEvents(
        usm: UsageStatsManager,
        start: Long,
        end: Long,
        ownPkg: String,
        hourlyScreen: LongArray,
        perPkg: MutableMap<String, Long>,
        hourlyPickups: LongArray
    ) {
        val events = runCatching { usm.queryEvents(start, end) }.getOrNull() ?: return
        val ev = UsageEvents.Event()
        val activeStarts = mutableMapOf<String, Long>()
        val cal = Calendar.getInstance()
        var lastInteractiveTs = 0L

        while (events.hasNextEvent()) {
            events.getNextEvent(ev)
            val ts = ev.timeStamp.coerceIn(start, end)
            val type = ev.eventType

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                if (type == UsageEvents.Event.KEYGUARD_HIDDEN ||
                    (type == UsageEvents.Event.SCREEN_INTERACTIVE && ts - lastInteractiveTs > 5_000L)
                ) {
                    if (type == UsageEvents.Event.KEYGUARD_HIDDEN || ts - lastInteractiveTs > 15_000L) {
                        val h = hourOf(cal, ts)
                        hourlyPickups[h]++
                        lastInteractiveTs = ts
                    }
                }
            }

            val pkg = ev.packageName ?: continue
            if (pkg == ownPkg || pkg in ignoredPackages) continue

            @Suppress("DEPRECATION")
            when (type) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    activeStarts[pkg] = ts
                }
                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    val s = activeStarts.remove(pkg) ?: continue
                    val dur = (ts - s).coerceIn(0L, 4 * 3_600_000L)
                    if (dur > 0L) {
                        perPkg[pkg] = (perPkg[pkg] ?: 0L) + dur
                        distributeToHours(cal, s, s + dur, hourlyScreen)
                    }
                }
            }
        }

        for ((pkg, s) in activeStarts) {
            val dur = (end - s).coerceIn(0L, 2 * 3_600_000L)
            if (dur > 0L) {
                perPkg[pkg] = (perPkg[pkg] ?: 0L) + dur
                distributeToHours(cal, s, s + dur, hourlyScreen)
            }
        }
    }

    private fun distributeToHours(cal: Calendar, start: Long, end: Long, buckets: LongArray) {
        var cur = start
        while (cur < end) {
            cal.timeInMillis = cur
            val h = cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.add(Calendar.HOUR_OF_DAY, 1)
            val nextHourBoundary = maxOf(cal.timeInMillis, cur + 1L)
            val segEnd = minOf(end, nextHourBoundary)
            buckets[h] += (segEnd - cur)
            cur = segEnd
        }
    }

    private fun hourOf(cal: Calendar, ts: Long): Int {
        cal.timeInMillis = ts
        return cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
    }

    private fun startOfDay(ts: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = ts
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun summarizePackages(
        context: Context,
        perPkg: Map<String, Long>,
        pinned: Set<String>,
        labelMap: Map<String, String>
    ): Triple<Long, Long, List<TopAppUsage>> {
        var ess = 0L
        var nonEss = 0L
        val pm = context.packageManager

        val list = perPkg.entries
            .filter { it.value >= 10_000L }
            .map { (pkg, dur) ->
                if (pkg in pinned) ess += dur else nonEss += dur
                val label = labelMap[pkg] ?: runCatching {
                    val ai = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(ai).toString()
                }.getOrElse { pkg.substringAfterLast('.') }
                TopAppUsage(pkg, label, dur)
            }
            .sortedByDescending { it.durationMs }
            .take(6)

        return Triple(ess, nonEss, list)
    }

    fun formatDuration(ms: Long): String {
        val totalMin = (ms / 60_000L).toInt()
        val h = totalMin / 60
        val m = totalMin % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            totalMin > 0 -> "${m}m"
            ms >= 10_000L -> "<1m"
            else -> "0m"
        }
    }
}
