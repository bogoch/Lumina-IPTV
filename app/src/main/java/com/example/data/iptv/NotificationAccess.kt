package com.example.data.iptv

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/** The notification permission behind the reminder bell. */
object NotificationAccess {
    /** Asked for only when setting a reminder on Android 13+; cancelling one never needs it. */
    fun mustAsk(reminderIsSet: Boolean, granted: Boolean, sdk: Int = Build.VERSION.SDK_INT): Boolean =
        sdk >= Build.VERSION_CODES.TIRAMISU && !granted && !reminderIsSet

    /**
     * Opens the app's notification settings, or the closest screen the device has (many TVs lack
     * the first ones). False when none opened.
     */
    fun openSettings(context: Context): Boolean {
        val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        val screens = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) add(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
            add(appDetails)
            add(Intent(Settings.ACTION_SETTINGS))
        }
        return screens.any { screen ->
            runCatching { context.startActivity(screen.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        }
    }
}
