package com.example.data.football

import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.data.local.LeagueChannelMemory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LeagueChannelRankingTest {
    private val kickoff = 1_800_000_000_000L

    private val match = FootballFixture(
        eventId = "1", leagueSlug = "esp.1", leagueNameHe = "ליגה ספרדית",
        homeTeam = "Villarreal", awayTeam = "Rayo Vallecano", homeLogo = "", awayLogo = "",
        homeScore = "", awayScore = "", statusState = MatchStatusState.PRE, statusDetail = "",
        kickoffMs = kickoff
    )

    private fun channel(id: String, name: String) =
        CachedChannelEntity("u$id", "p", id, id.toInt(), name, "ספורט", "", "", "")

    private val sport1 = channel("1", "ספורט 1 FHD")
    private val sport2 = channel("2", "ספורט 2 FHD")
    private val sport3 = channel("3", "ספורט 3")

    private fun guide(vararg titles: Pair<String, String>) = titles.associate { (id, title) ->
        id to listOf(CachedEpgEntity(playlistId = "p", channelEpgId = id, title = title, description = "",
            startTimeMs = kickoff, endTimeMs = kickoff + 7_200_000L))
    }

    private fun resolve(epg: Map<String, List<CachedEpgEntity>>, remembered: List<String>, channels: List<CachedChannelEntity> = listOf(sport1, sport2, sport3)) =
        MatchStreamMatcher.resolveStreamsForFixture(match, channels, epg, emptySet(), nowMs = kickoff, rememberedIds = remembered)

    private fun MatchStreamResolution.ids() = candidates.map { it.channel.streamId }

    @Test
    fun `without a guide the picks come first, latest first, and nothing plays by itself`() {
        val r = resolve(emptyMap(), listOf("3", "2"))
        assertEquals(listOf("3", "2", "1"), r.ids())
        assertNull(r.directMatch)
        assertEquals(listOf("3"), r.candidates.filter { it.pickedLastTime }.map { it.channel.streamId })
    }

    @Test
    fun `many channels matching a broadcaster name do not push the pick away`() {
        val tnt = (10..29).map { channel("$it", "TNT Sports $it") }
        val r = MatchStreamMatcher.resolveStreamsForFixture(
            match.copy(broadcasts = listOf("TNT")), tnt + sport3, emptyMap(), emptySet(),
            nowMs = kickoff, rememberedIds = listOf("3")
        )
        assertEquals("3", r.ids().first())
        assertNull(r.directMatch)
    }

    @Test
    fun `a channel confirming both teams beats the pick`() {
        val r = resolve(guide("1" to "Villarreal - Rayo Vallecano", "3" to "Villarreal magazine"), listOf("3"))
        assertEquals("1", r.directMatch?.channel?.streamId)
        assertEquals(listOf("1", "3"), r.ids())
    }

    @Test
    fun `among equally confirmed channels the pick wins`() {
        val both = "Villarreal - Rayo Vallecano"
        val r = resolve(guide("1" to both, "3" to both), listOf("3"))
        assertEquals("3", r.directMatch?.channel?.streamId)
    }

    @Test
    fun `an unconfirmed pick never plays instead of the confirmed channel`() {
        val r = resolve(guide("1" to "Villarreal - Rayo Vallecano", "2" to "Barcelona - Girona"), listOf("2"))
        assertEquals(listOf("1"), r.ids())
    }

    @Test
    fun `a pick that is gone from the catalog is ignored`() {
        val r = resolve(emptyMap(), listOf("99", "3"))
        assertEquals("3", r.ids().first())
        assertTrue(r.candidates.none { it.pickedLastTime })
    }

    @Test
    fun `memory keeps the last three per league and survives storage`() {
        var memory = emptyMap<String, List<String>>()
        for (id in listOf("1", "2", "3", "2", "4")) memory = LeagueChannelMemory.remember(memory, "esp.1", id)
        memory = LeagueChannelMemory.remember(memory, "eng.1", "7")
        val read = LeagueChannelMemory.decode(LeagueChannelMemory.encode(memory))
        assertEquals(listOf("4", "2", "3"), read["esp.1"])
        assertEquals(listOf("7"), read["eng.1"])
        assertEquals(emptyMap<String, List<String>>(), LeagueChannelMemory.decode(""))
    }
}
