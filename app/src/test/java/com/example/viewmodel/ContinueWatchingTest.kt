package com.example.viewmodel

import com.example.data.cloud.MediaContentType
import com.example.data.cloud.WatchProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContinueWatchingTest {

    private fun item(type: MediaContentType, pos: Long, dur: Long = 0L, key: String = "k$pos", pl: String = "pl") =
        WatchProgress(id = key, playlistId = pl, itemKey = key, contentType = type.name, positionMs = pos, durationMs = dur)

    @Test
    fun briefOpenOfAMovieIsNotSaved() {
        assertFalse(ContinueWatching.shouldSave(MediaContentType.MOVIE, 20_000L, hasExistingEntry = false))
        assertFalse(ContinueWatching.shouldSave(MediaContentType.EPISODE, 119_000L, hasExistingEntry = false))
        assertTrue(ContinueWatching.shouldSave(MediaContentType.MOVIE, 120_000L, hasExistingEntry = false))
    }

    @Test
    fun existingEntriesAndLiveChannelsAreAlwaysSaved() {
        assertTrue(ContinueWatching.shouldSave(MediaContentType.MOVIE, 5_000L, hasExistingEntry = true))
        assertTrue(ContinueWatching.shouldSave(MediaContentType.LIVE, 0L, hasExistingEntry = false))
    }

    @Test
    fun rowHidesShortFinishedLiveAndOtherProviders() {
        val history = listOf(
            item(MediaContentType.MOVIE, 30_000L, key = "short"),
            item(MediaContentType.MOVIE, 600_000L, 6_000_000L, key = "half"),
            item(MediaContentType.MOVIE, 5_900_000L, 6_000_000L, key = "done"),
            item(MediaContentType.EPISODE, 2_500_000L, 2_600_000L, key = "ep"),
            item(MediaContentType.LIVE, 999_999L, key = "live"),
            item(MediaContentType.MOVIE, 600_000L, key = "other", pl = "pl2"),
            item(MediaContentType.MOVIE, 600_000L, key = "__cast__:1")
        )
        assertEquals(listOf("half", "ep"), ContinueWatching.rowFor(history, "pl").map { it.itemKey })
    }
}
