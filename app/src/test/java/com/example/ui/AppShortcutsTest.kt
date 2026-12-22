package com.example.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.example.MainActivity
import com.example.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppShortcutsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val android = "http://schemas.android.com/apk/res/android"

    @Test
    fun onlyTheThreeActionsAreAccepted() {
        AppShortcut.entries.forEach { assertEquals(it, AppShortcut.from(Intent(it.action))) }
        assertNull(AppShortcut.from(null))
        assertNull(AppShortcut.from(Intent()))
        assertNull(AppShortcut.from(Intent(Intent.ACTION_MAIN)))
        assertNull(AppShortcut.from(Intent("com.example.action.SHORTCUT_")))
        assertNull(AppShortcut.from(Intent("com.example.action.shortcut_search")))
    }

    @Test
    fun openingFromTheRecentAppsDoesNotRunItAgain() {
        val intent = Intent(AppShortcut.LAST_CHANNEL.action).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)
        assertNull(AppShortcut.from(intent))
    }

    @Test
    fun aShortcutIsTakenOnce() {
        AppShortcutEvents.post(AppShortcut.SEARCH)
        assertEquals(AppShortcut.SEARCH, AppShortcutEvents.pending.value)
        AppShortcutEvents.consume()
        assertNull(AppShortcutEvents.pending.value)
    }

    /** The file names the app by hand, so a changed id, class or action would break it silently. */
    @Test
    fun theShortcutsFileMatchesTheApp() {
        val info = context.packageManager.getActivityInfo(
            ComponentName(context, MainActivity::class.java), PackageManager.GET_META_DATA
        )
        assertEquals(R.xml.shortcuts, info.metaData.getInt("android.app.shortcuts"))
        val actions = mutableListOf<String?>()
        val parser = context.resources.getXml(R.xml.shortcuts)
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG) continue
            if (parser.name == "shortcut") {
                assertNotNull(context.getDrawable(parser.getAttributeResourceValue(android, "icon", 0)))
            }
            if (parser.name == "intent") {
                assertEquals(context.packageName, parser.getAttributeValue(android, "targetPackage"))
                assertEquals(MainActivity::class.java.name, parser.getAttributeValue(android, "targetClass"))
                actions += parser.getAttributeValue(android, "action")
            }
        }
        assertEquals(AppShortcut.entries.map { it.action }, actions)
    }
}
