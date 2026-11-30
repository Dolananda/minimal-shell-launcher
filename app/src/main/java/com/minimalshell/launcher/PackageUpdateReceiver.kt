package com.minimalshell.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class PackageUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            NotificationHubService.ensureBound(context.applicationContext, allowComponentBounce = true)
        }
    }
}
