package com.example.viewmodel

import com.example.data.cloud.WatchProgress
import com.example.data.iptv.SeriesEpisode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The episode the series page offers first. */
class SeriesResumeTest {

    private fun season(num: Int, vararg episodes: Int) =
        num to episodes.map { SeriesEpisode("s${num}e$it", it, num, "פרק $it", "", "", "", "mp4", "http://new/s${num}e$it") }

    private val seasons = mapOf(season(1, 1, 2, 3), season(2, 1, 2), season(3, 1, 2, 3, 4))

    private fun seen(id: String, minutes: Int, playlistId: String = "p", type: String = "EPISODE") = WatchProgress(
        playlistId = playlistId, itemKey = id, contentType = type, streamUrl = "http://old/$id",
        positionMs = minutes * 60_000L, durationMs = 40 * 60_000L
    )
    private fun done(id: String) = seen(id, 40)

    /** [history] newest first, as the app keeps it. */
    private fun pick(vararg history: WatchProgress, of: Map<Int, List<SeriesEpisode>> = seasons) =
        SeriesResume.pick("p", of, history.toList(), history.filter { it.progressFraction >= 0.88f }.map { it.itemKey }.toSet())

    @Test
    fun nothingWatched_offersTheFirst() {
        assertEquals("נגן עונה 1 פרק 1", pick()!!.label)
        // Another provider's history, or a film with the same id, is not this series.
        assertEquals("נגן עונה 1 פרק 1", pick(seen("s3e4", 10, playlistId = "other"), seen("s3e4", 10, type = "MOVIE"))!!.label)
    }

    @Test
    fun episodeInProgress_goesOnWithTheCurrentLink() {
        val pick = pick(seen("s3e4", 10), done("s3e3"))!!
        assertEquals("המשך עונה 3 פרק 4", pick.label)
        assertEquals(3, pick.season)
        assertEquals("http://new/s3e4", pick.episode.streamUrl)
    }

    @Test
    fun lastOneFinished_offersTheNext() {
        assertEquals("המשך עונה 1 פרק 3", pick(done("s1e2"), done("s1e1"))!!.label)
        assertEquals("המשך עונה 2 פרק 1", pick(done("s1e3"))!!.label)
    }

    @Test
    fun anOldEpisodeLeftInTheMiddle_doesNotPullBack() {
        assertEquals("המשך עונה 2 פרק 2", pick(done("s2e1"), seen("s1e2", 10))!!.label)
    }

    @Test
    fun nextOneAlreadyWatched_isSkipped() {
        assertEquals("המשך עונה 2 פרק 1", pick(done("s1e1"), done("s1e2"), done("s1e3"))!!.label)
    }

    @Test
    fun lastEpisodeOfTheSeries_offersWhatWasSkipped() {
        assertEquals("המשך עונה 1 פרק 1", pick(done("s3e4"))!!.label)
    }

    @Test
    fun everythingWatched_offersTheFirstFromTheStart() {
        val all = seasons.values.flatten().map { done(it.id) }.reversed().toTypedArray()
        assertEquals("מההתחלה: עונה 1 פרק 1", pick(*all)!!.label)
        // Specials nobody watched don't change that.
        assertEquals("מההתחלה: עונה 1 פרק 1", pick(*all, of = seasons + season(0, 1, 2))!!.label)
    }

    @Test
    fun rewatching_offersTheOneAfterTheLastWatched() {
        val ids = seasons.values.flatten().map { it.id }
        fun rewatched(last: String) = (listOf(last) + (ids - last)).map { done(it) }.toTypedArray()
        assertEquals("מההתחלה: עונה 1 פרק 2", pick(*rewatched("s1e1"))!!.label)
        assertEquals("מההתחלה: עונה 2 פרק 1", pick(*rewatched("s1e3"))!!.label)
    }

    @Test
    fun specials_neverComeFirst() {
        val withSpecials = mapOf(season(0, 1, 2)) + seasons
        assertEquals("נגן עונה 1 פרק 1", pick(of = withSpecials)!!.label)
        assertEquals("המשך עונה 0 פרק 2", pick(seen("s0e2", 10), of = withSpecials)!!.label)
        assertEquals("המשך עונה 0 פרק 2", pick(done("s0e1"), of = withSpecials)!!.label)
        assertEquals("המשך עונה 1 פרק 1", pick(done("s0e2"), of = withSpecials)!!.label)
        assertEquals("נגן עונה 0 פרק 1", pick(of = mapOf(season(0, 1, 2)))!!.label)
    }

    @Test
    fun gapsAndUnsortedSeasons() {
        val odd = mapOf(season(7, 5, 9), season(2, 3, 8), season(4))
        assertEquals("נגן עונה 2 פרק 3", pick(of = odd)!!.label)
        assertEquals("המשך עונה 2 פרק 8", pick(done("s2e3"), of = odd)!!.label)
        assertEquals("המשך עונה 7 פרק 5", pick(done("s2e8"), of = odd)!!.label)
    }

    @Test
    fun shortLookOrAnEpisodeThatIsGone_doesNotCount() {
        assertEquals("נגן עונה 1 פרק 1", pick(seen("s2e1", 1))!!.label)
        assertEquals("המשך עונה 1 פרק 2", pick(seen("deleted", 10), done("s1e1"))!!.label)
    }

    @Test
    fun noEpisodes() {
        assertNull(pick(of = emptyMap()))
        assertNull(pick(of = mapOf(season(1))))
    }

    private fun lastEpisodes(known: Set<String>, vararg history: WatchProgress, of: Map<Int, List<SeriesEpisode>> = seasons) =
        SeriesResume.updateLastEpisodes(known, "p", of, history.toList())

    private val all = seasons.values.flatten().map { it.id }.reversed().map(::done).toTypedArray()

    @Test
    fun theFinaleIsKnownToHaveNothingAfterIt_untilANewSeasonComes() {
        val known = lastEpisodes(emptySet(), *all)
        assertEquals(setOf("p::s3e4"), known)
        assertEquals(emptySet<String>(), lastEpisodes(known, *all, of = seasons + season(4, 1)))
    }

    @Test
    fun anEpisodeWithOneAfterItIsNotTheLast() {
        assertEquals(emptySet<String>(), lastEpisodes(emptySet(), done("s1e1")))
        // Watching it all again from the start.
        assertEquals(emptySet<String>(), lastEpisodes(setOf("p::s3e4"), done("s1e1"), *all.filter { it.itemKey != "s1e1" }.toTypedArray()))
        // What is known about other series stays, as long as they are in the history.
        assertEquals(setOf("p::x9", "p::s3e4"), lastEpisodes(setOf("p::x9", "p::gone"), *all, done("x9")))
    }
}
