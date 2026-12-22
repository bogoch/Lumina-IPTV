package com.example.data.iptv

import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CachedChannelEntity
import com.example.data.local.HiddenChannel
import com.example.data.local.HiddenChannelSet
import com.example.data.local.PreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HiddenChannelsTest {
    private fun channel(id: String, playlist: String = "p1") =
        CachedChannelEntity("$playlist-$id", playlist, id, 1, "ערוץ $id", "כללי", "", "http://s/$id", "")

    private val all = listOf(channel("1"), channel("2"), channel("3"))

    @Test
    fun onlyTheHiddenChannelLeavesTheList() {
        val set = HiddenChannelSet("p1", listOf(HiddenChannel("2", "ב")))
        assertEquals(listOf("1", "3"), set.visible(all)!!.map { it.streamId })
        assertEquals(listOf("2"), set.hiddenOf(all).map { it.streamId })
        assertSame("nothing hidden: no copy of 14k channels", all, HiddenChannelSet("p1").visible(all))
    }

    @Test
    fun theSameIdAtAnotherProviderIsAnotherChannel() {
        val set = HiddenChannelSet("p1", listOf(HiddenChannel("2", "ב")))
        assertTrue(set.hides(channel("2")))
        assertFalse(set.hides(channel("2", "p2")))
        // Right after switching provider: wait for its own set instead of showing the wrong list.
        assertNull(set.visible(listOf(channel("2", "p2"))))
    }

    @Test
    fun thePreviousChannelIsOfferedOnlyWhenShownAndOfThisProvider() {
        val set = HiddenChannelSet("p1", listOf(HiddenChannel("2", "ב")))
        assertTrue(set.shows(channel("1")))
        assertFalse(set.shows(channel("2")))
        assertFalse(set.shows(channel("1", "p2")))
        assertFalse(HiddenChannelSet(null).shows(channel("1")))
    }

    @Test
    fun namesSurviveStorage() {
        val ch = HiddenChannel("12", "ספורט 5 HD")
        assertEquals(ch, HiddenChannel.decode(ch.encode()))
        assertEquals("a b", HiddenChannel.decode(HiddenChannel("1", "a\tb").encode())!!.name)
        assertEquals(HiddenChannel("7", "7"), HiddenChannel.decode("7"))
        assertNull(HiddenChannel.decode(""))
    }

    @Test
    fun hidingIsKeptPerProviderAndCanBeTakenBack() = runBlocking {
        val prefs = PreferencesRepository(ApplicationProvider.getApplicationContext())
        prefs.hideChannel("h1", HiddenChannel("1", "א"))
        prefs.hideChannel("h1", HiddenChannel("2", "ב"))
        prefs.hideChannel("h1", HiddenChannel("2", "ב HD"))
        prefs.hideChannel("h2", HiddenChannel("1", "ג"))
        assertEquals(listOf("א", "ב HD"), prefs.hiddenChannels("h1").first().map { it.name })

        prefs.unhideChannel("h1", "1")
        assertEquals(listOf("2"), prefs.hiddenChannels("h1").first().map { it.streamId })
        prefs.unhideChannel("h1", null)
        assertEquals(emptyList<HiddenChannel>(), prefs.hiddenChannels("h1").first())
        assertEquals(1, prefs.hiddenChannels("h2").first().size)
        prefs.unhideChannel("h2", null)
    }
}
