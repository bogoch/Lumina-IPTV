package com.example.viewmodel

import com.example.data.cloud.MediaContentType
import com.example.data.cloud.WatchProgress
import com.example.data.local.CachedChannelEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContinueWatchingTest {

    private fun item(type: MediaContentType, pos: Long, dur: Long = 0L, key: String = "k$pos", pl: String = "pl") =
        WatchProgress(id = key, playlistId = pl, itemKey = key, contentType = type.name, positionMs = pos, durationMs = dur)

    @Test
    fun briefOpenOfAMovieIsNotSaved() {
        assertFalse(ContinueWatching.shouldSave(MediaContentType.MOVIE, 20_000L, existing = null))
        assertFalse(ContinueWatching.shouldSave(MediaContentType.EPISODE, 119_000L, existing = null))
        assertTrue(ContinueWatching.shouldSave(MediaContentType.MOVIE, 120_000L, existing = null))
    }

    @Test
    fun existingEntriesAndLiveChannelsAreAlwaysSaved() {
        assertTrue(ContinueWatching.shouldSave(MediaContentType.MOVIE, 5_000L, existing = item(MediaContentType.MOVIE, 600_000L, 6_000_000L)))
        assertTrue(ContinueWatching.shouldSave(MediaContentType.LIVE, 0L, existing = null))
    }

    @Test
    fun shortLookAtAFinishedItemKeepsItWatched() {
        val done = item(MediaContentType.MOVIE, 3_600_000L, 3_600_000L)
        assertFalse(ContinueWatching.shouldSave(MediaContentType.MOVIE, 15_000L, existing = done))
        assertTrue(ContinueWatching.shouldSave(MediaContentType.MOVIE, 120_000L, existing = done))
    }

    @Test
    fun finishedOrMarkedAsWatchedStartsFromTheBeginning() {
        // The positions "mark as watched" stores, also in records from older versions.
        assertEquals(0L, ContinueWatching.resumePositionMs(item(MediaContentType.MOVIE, 3_600_000L, 3_600_000L)))
        assertEquals(0L, ContinueWatching.resumePositionMs(item(MediaContentType.EPISODE, 2_700_000L, 2_700_000L)))
        assertEquals(0L, ContinueWatching.resumePositionMs(item(MediaContentType.EPISODE, 2_565_000L, 2_700_000L)))
        assertEquals(0L, ContinueWatching.resumePositionMs(null))
    }

    @Test
    fun unfinishedItemResumesWhereItStopped() {
        assertEquals(600_000L, ContinueWatching.resumePositionMs(item(MediaContentType.MOVIE, 600_000L, 6_000_000L)))
        // The length is not always known.
        assertEquals(600_000L, ContinueWatching.resumePositionMs(item(MediaContentType.EPISODE, 600_000L, 0L)))
    }

    @Test
    fun shortEpisodeLeftForTheNextOneIsFinished() {
        fun ep(remainingMs: Long, dur: Long) = item(MediaContentType.EPISODE, dur - remainingMs, dur)
        assertTrue(ContinueWatching.isFinished(ep(30_000L, 300_000L)))
        assertFalse(ContinueWatching.isFinished(ep(40_000L, 300_000L)))
        // A clip where that is still a real part of it, a movie, and an unknown length.
        assertFalse(ContinueWatching.isFinished(ep(30_000L, 120_000L)))
        assertFalse(ContinueWatching.isFinished(item(MediaContentType.MOVIE, 270_000L, 300_000L)))
        assertFalse(ContinueWatching.isFinished(item(MediaContentType.EPISODE, 270_000L, 0L)))
    }

    @Test
    fun launcherCardOpensTheActiveProvidersItemAndNeverAChannel() {
        val history = listOf(
            item(MediaContentType.LIVE, 0L, key = "9", pl = "p1"),
            item(MediaContentType.MOVIE, 600_000L, key = "9", pl = "p2"),
            item(MediaContentType.MOVIE, 700_000L, key = "9", pl = "p1")
        )
        assertEquals(700_000L, ContinueWatching.launcherItem(history, "9", "p1")?.positionMs)
        assertEquals("p2", ContinueWatching.launcherItem(history, "9", "p3")?.playlistId)
        assertEquals(null, ContinueWatching.launcherItem(history.take(1), "9", "p1"))
    }

    @Test
    fun rowHidesShortFinishedLiveAndOtherProviders() {
        val history = listOf(
            item(MediaContentType.MOVIE, 30_000L, key = "short"),
            item(MediaContentType.MOVIE, 600_000L, 6_000_000L, key = "half"),
            item(MediaContentType.MOVIE, 5_900_000L, 6_000_000L, key = "done"),
            item(MediaContentType.EPISODE, 1_500_000L, 2_600_000L, key = "ep"),
            item(MediaContentType.EPISODE, 2_500_000L, 2_600_000L, key = "epDone"),
            item(MediaContentType.EPISODE, 2_700_000L, 2_700_000L, key = "epMarked"),
            item(MediaContentType.LIVE, 999_999L, key = "live"),
            item(MediaContentType.MOVIE, 600_000L, key = "other", pl = "pl2"),
            item(MediaContentType.MOVIE, 600_000L, key = "__cast__:1")
        )
        assertEquals(listOf("half", "ep"), ContinueWatching.rowFor(history, "pl").map { it.itemKey })
    }

    private val channels = listOf("1", "2", "3").map { CachedChannelEntity("pl-$it", "pl", it, 1, it, "", "", "", "") }

    private fun autoPlay(lastId: String = "", lastPl: String = "", history: List<WatchProgress> = emptyList()) =
        ContinueWatching.autoPlayChannel(channels, lastId, lastPl, history)?.streamId

    @Test
    fun autoPlayDoesNotTakeAnotherProvidersChannelWithTheSameId() {
        assertEquals("2", autoPlay("2", "pl"))
        assertEquals("1", autoPlay("2", "pl2"))
        val history = listOf(item(MediaContentType.LIVE, 0L, key = "2", pl = "pl2"), item(MediaContentType.LIVE, 1L, key = "3"))
        assertEquals("3", autoPlay("2", "pl2", history))
    }

    @Test
    fun recordsWithoutAProviderStillMatch() {
        assertEquals("2", autoPlay("2", ""))
        assertEquals("3", autoPlay(history = listOf(item(MediaContentType.LIVE, 0L, key = "3", pl = ""))))
        assertEquals(null, ContinueWatching.autoPlayChannel(emptyList(), "2", "", emptyList()))
    }
}
