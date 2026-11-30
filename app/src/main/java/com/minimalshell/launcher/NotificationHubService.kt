package com.minimalshell.launcher

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

data class NotificationEntry(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val contentIntent: PendingIntent?
)

class NotificationHubService : NotificationListenerService() {

    private val appLabelCache = ConcurrentHashMap<String, String>()
    // Tracks (contentSignature -> originalTimestamp) per notification key so re-posted group items keep their true time
    private val trackedTimestamps = ConcurrentHashMap<String, Pair<String, Long>>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        refreshSnapshot()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        appLabelCache.clear()
        trackedTimestamps.clear()
        if (instance === this) instance = null
    }

    override fun onDestroy() {
        super.onDestroy()
        appLabelCache.clear()
        trackedTimestamps.clear()
        if (instance === this) instance = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshSnapshot()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn?.key?.let { trackedTimestamps.remove(it) }
        refreshSnapshot()
    }

    private fun resolveAppLabel(pkg: String): String {
        appLabelCache[pkg]?.let { return it }
        val resolved = runCatching {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrElse { pkg }
        appLabelCache[pkg] = resolved
        return resolved
    }

    private fun resolveTrueTimestamp(sbn: StatusBarNotification, contentSig: String, now: Long): Long {
        val notifWhen = sbn.notification.`when`
        // Valid real-world timestamp (after 2020-01-01 and not in the future)
        val hasValidWhen = notifWhen in 1_577_836_800_000L..(now + 60_000L)
        val prev = trackedTimestamps[sbn.key]

        val chosen = when {
            // Unchanged notification silently re-posted by a notification group update: preserve original time
            prev != null && prev.first == contentSig -> {
                if (hasValidWhen && notifWhen < prev.second) notifWhen else prev.second
            }
            // Genuine new or updated notification: prefer the app's own event timestamp (`when`) over re-post time
            hasValidWhen -> notifWhen
            else -> sbn.postTime
        }
        trackedTimestamps[sbn.key] = contentSig to chosen
        return chosen
    }

    private fun refreshSnapshot() {
        val current = runCatching { activeNotifications }.getOrNull() ?: return
        val now = System.currentTimeMillis()
        val activeKeys = HashSet<String>(current.size)

        val list = current
            .filter { sbn ->
                sbn.packageName != packageName &&
                    !sbn.isOngoing &&
                    (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0
            }
            .mapNotNull { sbn ->
                val extras = sbn.notification.extras
                val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                val text = (extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)
                    ?: extras?.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
                if (title.isEmpty() && text.isEmpty()) return@mapNotNull null

                activeKeys.add(sbn.key)
                val trueTime = resolveTrueTimestamp(sbn, "$title|$text", now)

                NotificationEntry(
                    key = sbn.key,
                    packageName = sbn.packageName,
                    appLabel = resolveAppLabel(sbn.packageName),
                    title = title,
                    text = text,
                    postTime = trueTime,
                    contentIntent = sbn.notification.contentIntent
                )
            }
            .sortedByDescending { it.postTime }

        trackedTimestamps.keys.retainAll(activeKeys)
        snapshot.clear()
        snapshot.addAll(list)
        onChanged?.invoke()
    }

    companion object {
        @Volatile
        private var instance: NotificationHubService? = null

        private val snapshot = CopyOnWriteArrayList<NotificationEntry>()

        @Volatile
        var onChanged: (() -> Unit)? = null

        fun getEntries(mutedPackages: Set<String> = emptySet()): List<NotificationEntry> =
            if (mutedPackages.isEmpty()) snapshot.toList()
            else snapshot.filterNot { it.packageName in mutedPackages }

        fun count(mutedPackages: Set<String> = emptySet()): Int =
            if (mutedPackages.isEmpty()) snapshot.size
            else snapshot.count { it.packageName !in mutedPackages }

        fun dismiss(key: String) {
            runCatching { instance?.cancelNotification(key) }
        }

        fun clearAll(mutedPackages: Set<String> = emptySet()) {
            val keys = getEntries(mutedPackages).map { it.key }
            keys.forEach { key -> runCatching { instance?.cancelNotification(key) } }
        }

        fun isPermissionGranted(context: Context): Boolean {
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
                ?: return false
            val cn = ComponentName(context, NotificationHubService::class.java).flattenToString()
            return flat.split(":").any { it.equals(cn, ignoreCase = true) }
        }
    }
}
