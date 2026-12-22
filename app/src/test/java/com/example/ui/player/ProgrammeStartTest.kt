package com.example.ui.player

import com.example.data.cloud.MediaContentType
import com.example.data.local.CachedEpgEntity
import com.example.viewmodel.EpgNowNext
import com.example.viewmodel.PlaybackRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** When the player says that a new programme started. */
class ProgrammeStartTest {

    private val min = 60_000L
    private val t0 = 10_000 * min
    private fun programme(title: String, start: Long, end: Long = start + 60 * min) =
        CachedEpgEntity(playlistId = "p", channelEpgId = "c", title = title, description = "", startTimeMs = start, endTimeMs = end)

    private val news = programme("חדשות", t0)
    private val film = programme("סרט", t0 + 60 * min)
    private val tracker = ProgrammeStartTracker()

    @Test
    fun openingAChannelSaysNothing_theNextProgrammeIsAnnouncedOnce() {
        assertNull(tracker.onGuide("a", news, t0))
        assertEquals("סרט", tracker.onGuide("a", film, film.startTimeMs))
        assertNull(tracker.onGuide("a", film, film.startTimeMs + min))
    }

    @Test
    fun zappingSaysNothing_evenRightAfterAProgrammeStarted() {
        tracker.onGuide("a", news, t0)
        assertNull(tracker.onGuide("b", film, film.startTimeMs))
        assertNull(tracker.onGuide("a", film, film.startTimeMs + 1_000))
    }

    @Test
    fun guideReloads_neverRepeatOrAnnounceTheProgrammeThatIsOn() {
        tracker.onGuide("a", news, t0)
        // The same programme comes back empty, renamed or moved.
        assertNull(tracker.onGuide("a", null, t0 + min))
        assertNull(tracker.onGuide("a", news.copy(id = 9, title = "חדשות הערב"), t0 + min))
        assertNull(tracker.onGuide("a", news.copy(startTimeMs = t0 + min), t0 + 2 * min))
        assertEquals("סרט", tracker.onGuide("a", film, film.startTimeMs))
        // A reload goes back to the old guide and then to the new one.
        assertNull(tracker.onGuide("a", news, film.startTimeMs + min))
        assertNull(tracker.onGuide("a", film, film.startTimeMs + min))
    }

    @Test
    fun guideThatArrivesLate_saysNothingAboutAProgrammeFromEarlier() {
        assertNull(tracker.onGuide("a", null, t0))
        assertNull(tracker.onGuide("a", news, t0 + min))
        assertNull(tracker.onGuide("a", film, film.startTimeMs + 10 * min))
    }

    @Test
    fun afterAGapInTheGuide_theNextProgrammeIsAnnounced() {
        tracker.onGuide("a", news, t0)
        assertNull(tracker.onGuide("a", null, t0 + 60 * min))
        assertEquals("סרט", tracker.onGuide("a", film.copy(startTimeMs = t0 + 70 * min), t0 + 70 * min))
    }

    @Test
    fun nowNextChangesWhenTheProgrammeEnds_orWhenTheNextOneStartsAfterAGap() {
        assertEquals(news.endTimeMs, EpgNowNext(news, film).nextChangeMs())
        assertEquals(film.startTimeMs, EpgNowNext(null, film).nextChangeMs())
        assertNull(EpgNowNext(null, null).nextChangeMs())
    }

    @Test
    fun nowNextIsFoundByStreamIdThenByGuideId_andNeverForAFilm() {
        val live = PlaybackRequest("p", "77", MediaContentType.LIVE, "ערוץ", "", "", "", epgChannelId = "guide")
        val byGuideId: (String) -> EpgNowNext = { if (it == "guide") EpgNowNext(news, film) else EpgNowNext(null, null) }
        assertEquals(news, nowNextFor(live, byGuideId).current)
        assertNull(nowNextFor(live.copy(contentType = MediaContentType.MOVIE), { EpgNowNext(news, film) }).current)
    }
}
