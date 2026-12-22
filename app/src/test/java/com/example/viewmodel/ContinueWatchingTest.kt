package com.example.viewmodel

import com.example.data.cloud.MediaContentType
import com.example.data.cloud.WatchProgress
import com.google.firebase.Timestamp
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
        assertEquals(listOf("half", "ep"), ContinueWatching.rowFor(history, "pl", now).map { it.item.itemKey })
    }

    private val now = 1_800_000_000_000L
    private val day = 24 * 3_600_000L

    /** An episode of a 100-minute series, seen [percent] of it, [daysAgo]. */
    private fun episode(key: String, percent: Int, series: String = "s", daysAgo: Int = 0) = WatchProgress(
        id = "id_$key", playlistId = "pl", itemKey = key, contentType = "EPISODE", seriesId = series,
        positionMs = percent * 60_000L, durationMs = 100 * 60_000L,
        updatedAt = Timestamp(java.util.Date(now - daysAgo * day))
    )
    private fun marked(key: String) = episode(key, 100).copy(
        positionMs = ContinueWatching.MARKED_EPISODE_MS, durationMs = ContinueWatching.MARKED_EPISODE_MS
    )
    private fun row(vararg history: WatchProgress, last: Set<String> = emptySet()) =
        ContinueWatching.rowFor(history.toList(), "pl", now, last).map { it.item.itemKey + if (it.isNext) "+" else "" }

    @Test
    fun aFinishedEpisodeOffersTheNextOne_fromTheSamePointAsTheSeriesPage() {
        assertEquals(listOf("e2"), row(episode("e2", 87), episode("e1", 100)))
        assertEquals(listOf("e2+"), row(episode("e2", 88), episode("e1", 100)))
        assertEquals(listOf("e2+"), row(episode("e2", 90), episode("e1", 100)))
        // The place in it is kept all the same: opened from the series page, it goes on from there.
        assertEquals(90 * 60_000L, ContinueWatching.resumePositionMs(episode("e2", 90)))
    }

    @Test
    fun oneCardPerSeries_byItsNewestEpisode() {
        assertEquals(listOf("e4+"), row(episode("e4", 95), episode("e3", 85), episode("e2", 40)))
        assertEquals(listOf("e3"), row(episode("e3", 50), episode("e4", 95), episode("e2", 40)))
        assertEquals(listOf("a2+", "b1"), row(episode("a2", 95, "a"), episode("b1", 30, "b"), episode("a1", 95, "a")))
        // Opened for a moment: neither in progress nor watched.
        assertEquals(listOf("e2+"), row(episode("e3", 1), episode("e2", 95)))
    }

    @Test
    fun noNextEpisode_whenMarkedByHandOldOrLast() {
        assertEquals(emptyList<String>(), row(marked("e3"), episode("e2", 95)))
        assertEquals(listOf("e2+"), row(episode("e2", 95, daysAgo = 14)))
        assertEquals(emptyList<String>(), row(episode("e2", 95, daysAgo = 15)))
        assertEquals(emptyList<String>(), row(episode("e2", 95), last = setOf(ContinueWatching.episodeKey("pl", "e2"))))
        assertEquals(emptyList<String>(), row(episode("e2", 95, series = "")))
    }

    @Test
    fun anEpisodeInProgressStays_whenTheNewerOneOffersNoNext() {
        assertEquals(listOf("e5"), row(marked("e1"), episode("e5", 50), episode("e4", 95)))
        assertEquals(listOf("e3"), row(episode("e4", 95), episode("e3", 50), last = setOf(ContinueWatching.episodeKey("pl", "e4"))))
    }

    /** What removing [item] leaves in the row, stored the way the ViewModel does it. */
    private fun rowAfterRemoving(item: WatchProgress, vararg history: WatchProgress): List<String> {
        val closed = ContinueWatching.toCloseOnRemove(history.toList(), item, now)
        val left = history.toList()
            .filter { it.id != item.id || ContinueWatching.isWatched(item) }
            .map { if (it.id == closed?.id) closed else it }
        return row(*left.toTypedArray())
    }

    @Test
    fun removingEitherCardLeavesNothingOfTheSeriesBehind() {
        val history = arrayOf(episode("e3", 95), episode("e2", 95), episode("e1", 95))
        assertEquals(emptyList<String>(), rowAfterRemoving(history[0], *history))
        val current = episode("e4", 30)
        assertEquals(emptyList<String>(), rowAfterRemoving(current, current, *history))
        val movie = item(MediaContentType.MOVIE, 600_000L, key = "m")
        assertEquals(null, ContinueWatching.toCloseOnRemove(listOf(movie, *history), movie, now))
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
    fun theLastChannelShortcutHasNoFirstChannelToFallBackOn() {
        assertEquals(null, ContinueWatching.lastChannel(channels, "", "", emptyList()))
        assertEquals(null, ContinueWatching.lastChannel(channels, "gone", "pl", emptyList()))
        assertEquals("2", ContinueWatching.lastChannel(channels, "2", "pl", emptyList())?.streamId)
    }

    @Test
    fun recordsWithoutAProviderStillMatch() {
        assertEquals("2", autoPlay("2", ""))
        assertEquals("3", autoPlay(history = listOf(item(MediaContentType.LIVE, 0L, key = "3", pl = ""))))
        assertEquals(null, ContinueWatching.autoPlayChannel(emptyList(), "2", "", emptyList()))
    }
}
