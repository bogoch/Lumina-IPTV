package com.example.data.iptv

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotificationAccessTest {
    /** A device that has only the settings screens in [available]. */
    private class Device(private val available: Set<String>) :
        ContextWrapper(ApplicationProvider.getApplicationContext<Application>()) {
        val opened = mutableListOf<String?>()
        override fun startActivity(intent: Intent) {
            if (intent.action !in available) throw ActivityNotFoundException()
            opened += intent.action
        }
    }

    @Test
    fun cancellingNeverNeedsThePermission() {
        assertFalse(NotificationAccess.mustAsk(reminderIsSet = true, granted = false, sdk = 34))
        assertTrue(NotificationAccess.mustAsk(reminderIsSet = false, granted = false, sdk = 33))
        assertFalse(NotificationAccess.mustAsk(reminderIsSet = false, granted = true, sdk = 34))
        assertFalse(NotificationAccess.mustAsk(reminderIsSet = false, granted = false, sdk = 30))
    }

    @Test
    fun opensTheClosestSettingsScreenTheDeviceHas() {
        val phone = Device(setOf(Settings.ACTION_APP_NOTIFICATION_SETTINGS, Settings.ACTION_SETTINGS))
        assertTrue(NotificationAccess.openSettings(phone))
        assertEquals(listOf<String?>(Settings.ACTION_APP_NOTIFICATION_SETTINGS), phone.opened)

        val tv = Device(setOf(Settings.ACTION_SETTINGS))
        assertTrue(NotificationAccess.openSettings(tv))
        assertEquals(listOf<String?>(Settings.ACTION_SETTINGS), tv.opened)

        assertFalse(NotificationAccess.openSettings(Device(emptySet())))
    }
}
