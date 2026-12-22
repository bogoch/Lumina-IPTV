package com.example.ui.player

import com.example.data.local.CachedEpgEntity
import com.example.viewmodel.EpgNowNext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the zap banner says about the channel being zapped to. */
class ZapBannerTest {

    private val min = 60_000L
    private val now = 1_000 * min
    private fun programme(title: String, start: Long, end: Long) =
        CachedEpgEntity(playlistId = "p", channelEpgId = "c", title = title, description = "", startTimeMs = start, endTimeMs = end)

    @Test
    fun showsNowWithMinutesLeftAndNext() {
        val guide = zapBannerGuide(
            EpgNowNext(programme("חדשות", now - 30 * min, now + 10 * min), programme("סרט", now + 10 * min, now + 90 * min)),
            now
        )
        assertEquals("חדשות", guide.now)
        assertEquals("עוד 10 דק'", guide.timeLeft)
        assertEquals(0.75f, guide.progress!!, 0.001f)
        assertTrue(guide.next.contains("סרט"))
    }

    @Test
    fun noGuide_saysSoInTheNowLine() {
        assertEquals(
            ZapBannerGuide("אין מידע בלוח השידורים", "", null, "", hasGuide = false),
            zapBannerGuide(EpgNowNext(null, null), now)
        )
    }

    @Test
    fun gapInTheGuide_showsOnlyWhatIsNext() {
        val guide = zapBannerGuide(EpgNowNext(null, programme("סרט", now + 5 * min, now + 90 * min)), now)
        assertEquals("", guide.now)
        assertTrue(guide.hasGuide)
        assertNull(guide.progress)
        assertTrue(guide.next.contains("סרט"))
    }
}
