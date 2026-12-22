package com.example.viewmodel

import com.example.data.cloud.MediaContentType
import com.example.data.iptv.SeriesEpisode
import com.example.data.local.CachedSeriesEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class NextEpisodeTest {

    private val series = CachedSeriesEntity("s", "pl", "7", "סדרה", "", "", "", "", "", "", "", "")

    private fun ep(id: String, season: Int, num: Int) =
        SeriesEpisode(id, num, season, "פרק $num", "", "", "", "mp4", "http://s/$id.mp4")

    private val seasons = mapOf(1 to listOf(ep("a", 1, 1), ep("b", 1, 2)), 2 to listOf(ep("c", 2, 1)))

    private fun playing(key: String, playlistId: String = "pl") = PlaybackRequest(
        playlistId = playlistId, itemKey = key, contentType = MediaContentType.EPISODE, title = "סדרה",
        subtitle = "", posterUrl = "", streamUrl = "http://s/$key.mp4", startPositionMs = 600_000L, seriesId = "7"
    )

    @Test
    fun findsTheNextEpisodeById() {
        assertEquals("b", NextEpisode.afterId(series, "a", seasons)?.episode?.id)
        assertEquals("c", NextEpisode.afterId(series, "b", seasons)?.episode?.id)
        assertNull(NextEpisode.afterId(series, "c", seasons))
        assertNull(NextEpisode.afterId(series, "gone", seasons))
        assertNull(NextEpisode.afterId(series, "a", emptyMap()))
    }

    @Test
    fun attachesOnlyToTheSameEpisodeAndChangesNothingElse() {
        val next = NextEpisode.afterId(series, "a", seasons)!!
        val active = playing("a")
        assertEquals(active.copy(nextEpisode = next), NextEpisode.attach(active, "pl", "a", next))

        val other = playing("b")
        assertSame(other, NextEpisode.attach(other, "pl", "a", next))
        val otherProvider = playing("a", playlistId = "pl2")
        assertSame(otherProvider, NextEpisode.attach(otherProvider, "pl", "a", next))
        assertNull(NextEpisode.attach(null, "pl", "a", next))
    }
}
