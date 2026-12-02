package com.minimalshell.launcher

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.ConcurrentHashMap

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
    private val trackedTimestamps = ConcurrentHashMap<String, Pair<String, Long>>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        isConnected = true
        refreshSnapshot()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        isConnected = false
        appLabelCache.clear()
        trackedTimestamps.clear()
        if (instance === this) instance = null
        runCatching {
            if (isPermissionGranted(applicationContext)) {
                requestRebind(ComponentName(applicationContext, NotificationHubService::class.java))
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isConnected = false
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
        val hasValidWhen = notifWhen in 1_577_836_800_000L..(now + 60_000L)
        val prev = trackedTimestamps[sbn.key]

        val chosen = when {
            prev != null && prev.first == contentSig -> {
                if (hasValidWhen && notifWhen < prev.second) notifWhen else prev.second
            }
            hasValidWhen -> notifWhen
            else -> sbn.postTime
        }
        trackedTimestamps[sbn.key] = contentSig to chosen
        return chosen
    }

    fun refreshNow() {
        refreshSnapshot()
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
        snapshot = list
        onChanged?.invoke()
    }

    companion object {
        @Volatile
        private var instance: NotificationHubService? = null

        @Volatile
        private var isConnected: Boolean = false

        @Volatile
        private var lastRebindAttemptMs: Long = 0L

        @Volatile
        private var lastComponentBounceMs: Long = 0L

        @Volatile
        private var snapshot: List<NotificationEntry> = emptyList()

        @Volatile
        var onChanged: (() -> Unit)? = null

        fun getEntries(mutedPackages: Set<String> = emptySet()): List<NotificationEntry> {
            val cur = snapshot
            return if (mutedPackages.isEmpty()) cur
            else cur.filterNot { it.packageName in mutedPackages }
        }

        fun count(mutedPackages: Set<String> = emptySet()): Int {
            val cur = snapshot
            return if (mutedPackages.isEmpty()) cur.size
            else cur.count { it.packageName !in mutedPackages }
        }

        fun dismiss(key: String) {
            runCatching { instance?.cancelNotification(key) }
        }

        fun clearAll(mutedPackages: Set<String> = emptySet()) {
            val keys = getEntries(mutedPackages).map { it.key }
            keys.forEach { key -> runCatching { instance?.cancelNotification(key) } }
        }

        fun ensureBound(context: Context, allowComponentBounce: Boolean = false) {
            val appCtx = context.applicationContext
            if (!isPermissionGranted(appCtx)) return

            val active = instance
            if (isConnected && active != null) {
                active.refreshNow()
                return
            }

            val now = System.currentTimeMillis()
            val cn = ComponentName(appCtx, NotificationHubService::class.java)

            if (now - lastRebindAttemptMs >= 4_000L) {
                lastRebindAttemptMs = now
                runCatching { requestRebind(cn) }
            }

            // Force rebind on OEM ROMs (MIUI/HyperOS/ColorOS) that drop notification listeners across APK updates
            if (allowComponentBounce && now - lastComponentBounceMs >= 25_000L) {
                lastComponentBounceMs = now
                runCatching {
                    val pm = appCtx.packageManager
                    pm.setComponentEnabledSetting(
                        cn,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                    pm.setComponentEnabledSetting(
                        cn,
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                        PackageManager.DONT_KILL_APP
                    )
                    requestRebind(cn)
                }
            }
        }

        fun isPermissionGranted(context: Context): Boolean {
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
                ?: return false
            val target = ComponentName(context, NotificationHubService::class.java)
            return flat.split(":").any { raw ->
                ComponentName.unflattenFromString(raw.trim()) == target
            }
        }
    }
}
