package com.example.data.football

import com.example.data.local.CachedChannelEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FixtureWatchTargetTest {

    private val fixture = FootballFixture(
        eventId = "e1", leagueSlug = "isr.1", leagueNameHe = "ליגת העל",
        homeTeam = "Maccabi Haifa", awayTeam = "Hapoel Beer Sheva", homeLogo = "", awayLogo = "",
        homeScore = "0", awayScore = "0", statusState = MatchStatusState.IN, statusDetail = "", kickoffMs = 0L
    )

    private fun ch(id: String, name: String) = CachedChannelEntity(
        uid = "p_$id", playlistId = "p", streamId = id, number = id.toInt(), name = name,
        categoryName = "Sport", logoUrl = "", streamUrl = "", epgChannelId = ""
    )

    private fun cand(c: CachedChannelEntity, exact: Boolean) =
        RankedStreamCandidate(c, score = 100, matchReasonHe = "", qualityTag = "", isIsraeli = true, isExactEpgMatch = exact)

    private val sport5 = ch("5", "Sport 5 HD")
    private val sport5fhd = ch("6", "Sport 5 FHD")
    private val one = ch("7", "ONE HD")

    private fun confirmed() = MatchStreamResolution(
        fixture = fixture,
        directMatch = cand(sport5, true),
        candidates = listOf(cand(sport5, true), cand(sport5fhd, true)),
        exactBroadcasterLabelHe = "ספורט 5"
    )

    @Test
    fun offersConfirmedChannelWhenWatchingAnotherOne() {
        val t = FixtureWatchTargets.from(confirmed(), currentChannelId = one.streamId)!!
        assertEquals("e1", t.eventId)
        assertEquals("5", t.channel.streamId)
        assertEquals("ספורט 5", t.labelHe)
        assertEquals(listOf("5", "6"), t.resolution.candidates.map { it.channel.streamId })
    }

    @Test
    fun hiddenWhenAlreadyOnConfirmedChannelOrItsVariant() {
        assertNull(FixtureWatchTargets.from(confirmed(), currentChannelId = "5"))
        assertNull(FixtureWatchTargets.from(confirmed(), currentChannelId = "6"))
    }

    @Test
    fun hiddenWhenNoEpgConfirmedChannel() {
        val guessOnly = MatchStreamResolution(fixture, directMatch = null, candidates = listOf(cand(one, false)))
        assertNull(FixtureWatchTargets.from(guessOnly, currentChannelId = "5"))
        assertNull(FixtureWatchTargets.from(null, currentChannelId = "5"))
    }

    @Test
    fun fallsBackToChannelNameWhenNoLabel() {
        val r = confirmed().copy(exactBroadcasterLabelHe = "")
        assertEquals("Sport 5 HD", FixtureWatchTargets.from(r, currentChannelId = null)!!.labelHe)
    }
}
