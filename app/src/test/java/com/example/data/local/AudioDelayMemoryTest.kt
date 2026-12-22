package com.example.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.MediaContentType
import com.example.data.local.AudioDelayMemory.Entry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The audio sync offset is kept per live channel. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AudioDelayMemoryTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun eachChannelKeepsItsOwnOffsetAndZeroRemovesIt() = runBlocking {
        AudioDelayMemory.record(context, "p|1", 200)
        AudioDelayMemory.record(context, "p|1", 300)
        assertEquals(300, AudioDelayMemory.delayMs(context, "p|1"))
        assertEquals(0, AudioDelayMemory.delayMs(context, "p|2"))
        val prefs = context.getSharedPreferences("audio_delay_memory", Context.MODE_PRIVATE)
        assertEquals(300, Entry.decode(prefs.getString("p|1", "")!!)?.delayMs)

        AudioDelayMemory.record(context, "p|1", 0)
        assertEquals(0, AudioDelayMemory.delayMs(context, "p|1"))
        assertFalse(prefs.contains("p|1"))
    }

    @Test
    fun pastTheLimit_theOffsetSetLongestAgoGoes() {
        val full = (1..AudioDelayMemory.MAX_ENTRIES).associate { "p|$it" to Entry(100, 1_000L + it) }
        val after = AudioDelayMemory.updated(full, "p|new", 200, 5_000L)
        assertEquals(AudioDelayMemory.MAX_ENTRIES, after.size)
        assertFalse("p|1" in after)
        assertTrue("p|new" in after)
        // Even when the clock was wrong, the value just set stays.
        assertTrue("p|new" in AudioDelayMemory.updated(full, "p|new", 200, 0L))
    }

    @Test
    fun theArchiveOfAChannelIsTheSameChannel_filmsHaveNoKey() {
        assertEquals("p|77", AudioDelayMemory.key("p", MediaContentType.LIVE, "77", false))
        assertEquals("p|77", AudioDelayMemory.key("p", MediaContentType.LIVE, "catchup_77_1700000000000", true))
        assertNull(AudioDelayMemory.key("p", MediaContentType.MOVIE, "77", false))
        assertNull(AudioDelayMemory.key("p", MediaContentType.EPISODE, "77", false))
    }

    @Test
    fun brokenValuesAreIgnored() {
        assertNull(Entry.decode(""))
        assertNull(Entry.decode("abc|5"))
        assertNull(Entry.decode("0|5"))
        assertEquals(Entry(150, 0L), Entry.decode("150"))
    }
}
