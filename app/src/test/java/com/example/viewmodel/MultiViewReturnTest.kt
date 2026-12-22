package com.example.viewmodel

import com.example.data.cloud.MediaContentType
import com.example.data.local.CachedChannelEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class MultiViewReturnTest {
    private val live = PlaybackRequest("p", "1", MediaContentType.LIVE, "ערוץ", "", "", "http://a")
    private val film = PlaybackRequest("p", "9", MediaContentType.MOVIE, "סרט", "", "", "http://b", startPositionMs = 10L)
    private val back = MultiViewReturn()

    @Test
    fun fromThePlayer_returnsToThatChannelOnce() {
        back.onOpen(live)
        back.onPosition(live, 90_000L)
        assertSame(live, back.take())
        assertNull(back.take())
    }

    @Test
    fun fromAMenu_returnsToTheMenu() {
        back.onOpen(live)
        back.onOpen(null)
        back.onPosition(live, 5L)
        assertNull(back.take())
    }

    @Test
    fun aFilmOrArchiveProgrammeGoesOnFromWhereItWas() {
        back.onOpen(film)
        back.onPosition(live, 1L)
        back.onPosition(film, 600_000L)
        assertEquals(600_000L, back.take()?.startPositionMs)
        back.onOpen(live.copy(itemKey = "catchup_1_5", isCatchup = true))
        back.onPosition(live.copy(itemKey = "catchup_1_5", isCatchup = true), 70_000L)
        assertEquals(70_000L, back.take()?.startPositionMs)
    }

    @Test
    fun onlyALiveChannelTakesTheFirstHalf() {
        val channel = CachedChannelEntity("u", "p", "1", 1, "ערוץ", "", "", "", "")
        val find = { id: String -> channel.takeIf { it.streamId == id } }
        assertSame(channel, live.liveChannel(find))
        // A film can have the same number as a channel.
        assertNull(film.copy(itemKey = "1").liveChannel(find))
        assertNull(live.copy(isCatchup = true).liveChannel(find))
        assertNull((null as PlaybackRequest?).liveChannel(find))
    }
}
