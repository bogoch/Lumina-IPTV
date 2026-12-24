package com.example.viewmodel

import com.example.data.football.FootballFixture
import com.example.data.football.MatchStatusState
import com.example.data.football.MatchStreamMatcher
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.data.local.MatchBroadcastMemory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveSearchTest {
    private val kickoff = 1_800_000_000_000L
    private val match = FootballFixture(
        eventId = "1", leagueSlug = "eng.1", leagueNameHe = "ליגה אנגלית",
        homeTeam = "Chelsea", awayTeam = "Aston Villa", homeLogo = "", awayLogo = "",
        homeScore = "2", awayScore = "1", statusState = MatchStatusState.POST, statusDetail = "",
        kickoffMs = kickoff
    )

    private fun channel(id: Int, name: String) =
        CachedChannelEntity("u$id", "p", "$id", id, name, "ספורט", "", "", "", tvArchive = true, tvArchiveDurationDays = 7)

    // Seven copies of one channel: more than the six channels that used to be asked in all.
    private val copies = listOf("4K", "FHD", "HD", "RAW", "SD", "HEVC", "גיבוי").mapIndexed { i, q -> channel(i + 1, "ספורט 1 $q") }
    private val sport2 = channel(20, "ספורט 2 HD")
    private val sport3 = channel(30, "ספורט 3 HD")

    private fun ranked(channels: List<CachedChannelEntity>) = MatchStreamMatcher.resolveStreamsForFixture(
        match, channels, emptyMap(), emptySet(), nowMs = kickoff, maxUnconfirmed = Int.MAX_VALUE
    ).candidates

    private fun guide(ch: CachedChannelEntity) = listOf(
        CachedEpgEntity(playlistId = "p", channelEpgId = ch.streamId, title = "x", description = "",
            startTimeMs = kickoff, endTimeMs = kickoff + 7_200_000L)
    )

    @Test
    fun `many copies of one channel leave room for the others`() {
        val groups = ArchiveSearch.channelGroups(ranked(copies + sport2 + sport3), aired = null)
        assertEquals(3, groups.size)
        assertEquals(copies.map { it.streamId }.toSet(), groups.first { it.size > 1 }.map { it.channel.streamId }.toSet())
    }

    @Test
    fun `the channel the guide named when the match was on is asked first`() {
        val groups = ArchiveSearch.channelGroups(ranked(copies + sport2 + sport3), aired = "ספורט 3")
        assertEquals("30", groups.first().single().channel.streamId)
    }

    @Test
    fun `a copy without an archive guide gives way to the next one`() = runBlocking {
        val group = ArchiveSearch.channelGroups(ranked(copies), aired = null).single()
        val second = group[1].channel
        val hit = ArchiveSearch.firstCopyWithGuide(group) { if (it == second) guide(it) else emptyList() }
        assertEquals(second, hit?.first?.channel)

        var asked = 0
        assertNull(ArchiveSearch.firstCopyWithGuide(group) { asked++; emptyList() })
        assertEquals(ArchiveSearch.MAX_COPIES, asked)
    }

    @Test
    fun `a match keeps its channel after the guide forgot it`() {
        val first = MatchBroadcastMemory.remember(emptyMap(), mapOf("1" to "ספורט 1", "2" to "ONE\t2"))
        val stored = MatchBroadcastMemory.decode(MatchBroadcastMemory.encode(first))
        assertEquals(mapOf("1" to "ספורט 1", "2" to "ONE 2"), stored)
        assertSame("nothing new, nothing written", stored, MatchBroadcastMemory.remember(stored, mapOf("1" to "ספורט 1")))
        assertEquals("ספורט 2", MatchBroadcastMemory.remember(stored, mapOf("1" to "ספורט 2"))["1"])
    }

    @Test
    fun `the oldest matches are forgotten first`() {
        val many = (1..MatchBroadcastMemory.MAX_MATCHES).associate { "$it" to "ספורט 1" }
        val full = MatchBroadcastMemory.remember(MatchBroadcastMemory.remember(emptyMap(), many), mapOf("new" to "ספורט 2"))
        assertEquals(MatchBroadcastMemory.MAX_MATCHES, full.size)
        assertTrue("1" !in full && "new" in full)
    }
}
