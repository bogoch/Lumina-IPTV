package com.example.data.football

import com.example.data.iptv.SportsMatchDetector
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * Linking fixtures to channels, with the real guide of ONE on 12 Dec 2026 (La Liga round 16,
 * Levante - Alavés at 15:00 Israel time, 13:00 UTC). The fixtures screen showed no channel for it.
 */
class MatchStreamMatcherTest {

    private fun t(iso: String) = Instant.parse(iso).toEpochMilli()

    private fun fx(
        id: String,
        home: String,
        away: String,
        kickoff: String,
        homeFull: String = home,
        awayFull: String = away,
        league: String = "esp.1"
    ) = FootballFixture(
        eventId = id, leagueSlug = league, leagueNameHe = "ליגה ספרדית",
        homeTeam = home, awayTeam = away, homeLogo = "", awayLogo = "",
        homeScore = "0", awayScore = "0", statusState = MatchStatusState.IN, statusDetail = "",
        kickoffMs = t(kickoff), homeTeamFull = homeFull, awayTeamFull = awayFull
    )

    private fun prog(title: String, desc: String, start: String, end: String) =
        CachedEpgEntity(playlistId = "p", channelEpgId = "c", title = title, description = desc, startTimeMs = t(start), endTimeMs = t(end))

    private fun channel(streamId: String, name: String, category: String = "Israel") =
        CachedChannelEntity("u$streamId", "p", streamId, streamId.toInt(), name, category, "", "", "")

    private val levanteAlaves = fx("1", "Levante", "Alavés", "2026-12-12T13:00:00Z", awayFull = "Deportivo Alavés")
    private val villarrealRayo = fx("2", "Villarreal", "Rayo Vallecano", "2026-12-12T15:15:00Z")
    private val now = t("2026-12-12T13:40:00Z")

    private val oneGuide = listOf(
        prog(
            "מגזין הכנה למחזור בלה ליגה",
            "תכנית הכנה לקראת המחזור השישה עשר, עם כתבות, ראיונות וכל מה שצריך לדעת לקראת המשחקים.",
            "2026-12-12T12:20:00Z", "2026-12-12T12:54:00Z"
        ),
        prog(
            "ישיר! ל. ספרדית 2026/27",
            "ליגה ספרדית 2026/27, מחזור 16: לבאנטה מארחת את דפורטיבו אלאבס.",
            "2026-12-12T12:54:00Z", "2026-12-12T15:09:00Z"
        ),
        prog(
            "ישיר! ל. ספרדית 2026/27",
            "ליגה ספרדית 2026/27, מחזור 16: ויאריאל מארחת את ראיו וייקאנו.",
            "2026-12-12T15:09:00Z", "2026-12-12T17:15:00Z"
        )
    )

    // Provider name without the words "sport" / "ספורט" in it.
    private val one = channel("10", "IL | ONE", "ישראל")
    private val sport5 = channel("11", "IL: Sport 5 HD")
    private val sport5Guide = listOf(
        prog("ישיר! כדורסל: מכבי ת\"א - ריאל מדריד", "יורוליג, מחזור 15.", "2026-12-12T12:30:00Z", "2026-12-12T14:30:00Z")
    )
    private val epg = mapOf("10" to oneGuide, "11" to sport5Guide)

    @Test
    fun oneChannel_countsAsSportsChannel() {
        assertTrue(SportsMatchDetector.isSportsChannel(one))
        assertTrue(SportsMatchDetector.isSportsChannel(channel("12", "וואן HD", "ערוצי ספורט ישראל")))
        assertFalse(SportsMatchDetector.isSportsChannel(channel("13", "IL: ONE DOCO", "ישראל")))
    }

    @Test
    fun fixturesScreenLabel_findsLevanteAlavesOnOne() {
        val label = MatchStreamMatcher.detectExactBroadcasterLabel(levanteAlaves, listOf(sport5, one), epg, now)
        assertEquals("ONE (וואן)", label)
    }

    @Test
    fun watchButton_picksOne_evenWithMagazineBeforeTheMatch() {
        val res = MatchStreamMatcher.resolveStreamsForFixture(levanteAlaves, listOf(sport5, one), epg, emptySet(), nowMs = now)
        assertNotNull(res.directMatch)
        assertEquals("10", res.directMatch!!.channel.streamId)
        assertEquals("ONE (וואן)", res.exactBroadcasterLabelHe)
        assertEquals("זוהה בלוח השידורים", res.directMatch!!.matchReasonHe)
    }

    @Test
    fun laterMatchOnSameChannel_isLinkedToItsOwnSlotOnly() {
        // At 13:40 the next slot (Villarreal - Rayo) is already in the guide; it must not be tied to Levante.
        val res = MatchStreamMatcher.resolveStreamsForFixture(villarrealRayo, listOf(one), epg, emptySet(), nowMs = now)
        assertEquals("10", res.directMatch?.channel?.streamId)
        val noMatch = fx("3", "Sevilla", "Getafe", "2026-12-12T13:00:00Z")
        assertNull(MatchStreamMatcher.detectExactBroadcasterLabel(noMatch, listOf(one), epg, now))
    }

    @Test
    fun hebrewSpellingVariant_matchesWhenBothTeamsAppear() {
        // The way the user wrote it: "לאבנטה" instead of "לבאנטה".
        val guide = mapOf("10" to listOf(prog("ישיר! לאבנטה - אלאבס", "", "2026-12-12T12:55:00Z", "2026-12-12T15:00:00Z")))
        assertEquals("ONE (וואן)", MatchStreamMatcher.detectExactBroadcasterLabel(levanteAlaves, listOf(one), guide, now))
    }

    @Test
    fun spellingVariantAlone_isNotEnough() {
        val terms = FixtureTeamTerms.of(levanteAlaves)
        assertEquals(MatchStreamMatcher.Evidence.NONE, terms.evidenceIn("ישיר! לאבנטה - ברצלונה ב"))
        assertEquals(MatchStreamMatcher.Evidence.ONE, terms.evidenceIn("ישיר! לבאנטה - קבוצה אחרת"))
        assertEquals(MatchStreamMatcher.Evidence.BOTH, terms.evidenceIn("Levante v Alaves"))
    }

    @Test
    fun shortNames_doNotMatchInsideLongerWords() {
        val lilleNice = fx("4", "Lille", "Nice", "2026-12-12T20:00:00Z", league = "fra.1")
        val terms = FixtureTeamTerms.of(lilleNice)
        assertEquals(MatchStreamMatcher.Evidence.NONE, terms.evidenceIn("סרט לילה: ניסים ונפלאות"))
        assertEquals(MatchStreamMatcher.Evidence.BOTH, terms.evidenceIn("ישיר! ליל - ניס"))
    }

    @Test
    fun skeleton_mergesCommonSpellings() {
        assertEquals(TeamNames.skeletonWord("לבאנטה"), TeamNames.skeletonWord("לאבנטה"))
        assertEquals(TeamNames.skeletonWord("ויאריאל"), TeamNames.skeletonWord("וייאריאל"))
        assertEquals(TeamNames.skeletonWord("ווסטהאם"), TeamNames.skeletonWord("וסטהאם"))
        assertEquals("levante", TeamNames.skeletonWord("levante"))
    }

    @Test
    fun switchSource_offersOnlyConfirmedAndSameChannelFeeds() {
        val oneFhd = channel("20", "וואן FHD", "ישראל")
        val sport1 = channel("21", "IL: Sport 1 HD")
        val sport3 = channel("22", "IL: Sport 3 HD")
        val all = listOf(one, oneFhd, sport1, sport3, sport5)
        // A Ligat Ha'Al match the guide doesn't confirm anywhere: the picker lists every sports channel.
        val sakhnin = fx("5", "Bnei Sakhnin", "Maccabi Netanya", "2026-12-12T13:00:00Z", league = "isr.1")
        val res = MatchStreamMatcher.resolveStreamsForFixture(sakhnin, all, epg, emptySet(), nowMs = now)
        assertNull(res.directMatch)
        assertTrue(res.candidates.size >= 4)
        assertFalse(MatchStreamMatcher.isConfirmedStream(res, one))
        val backups = MatchStreamMatcher.backupsForChosenStream(res, one, all).map { it.streamId }
        assertEquals(listOf("20"), backups)

        // Confirmed match: other confirmed channels stay available.
        val confirmed = MatchStreamMatcher.resolveStreamsForFixture(levanteAlaves, all, epg, emptySet(), nowMs = now)
        assertTrue(MatchStreamMatcher.isConfirmedStream(confirmed, one))
        assertEquals(listOf("20"), MatchStreamMatcher.backupsForChosenStream(confirmed, one, all).map { it.streamId })
    }

    // --- 12 Dec 2026 evening: Como - Bologna on ספורט 4, Real Betis - Racing Santander on ONE ---

    private val comoBologna = fx("6", "Como", "Bologna", "2026-12-12T19:45:00Z", league = "ita.1")
    private val betisRacing = fx("7", "Real Betis", "Racing Santander", "2026-12-12T20:00:00Z")
    private val evening = t("2026-12-12T20:30:00Z")
    private val sport4 = channel("30", "IL: Sport 4 HD")
    private val dazn = channel("31", "DAZN 1 IT", "Italy Sport")
    private val movistar = channel("32", "Movistar LaLiga HD", "Spain Sport")
    private val eveningEpg = mapOf(
        "30" to listOf(prog("ישיר! ל. איטלקית 2026/27", "ליגה איטלקית 2026/27, מחזור 15: קומו מארחת את בולוניה.", "2026-12-12T19:40:00Z", "2026-12-12T21:45:00Z")),
        "31" to listOf(prog("Serie A: Como v Bologna", "Live", "2026-12-12T19:30:00Z", "2026-12-12T21:45:00Z")),
        "32" to listOf(prog("LaLiga: Real Betis - Racing Santander", "Directo", "2026-12-12T19:55:00Z", "2026-12-12T22:00:00Z")),
        "10" to listOf(
            prog("ישיר! אולפן ל. ספרדית", "משדר מיוחד המסכם את המשחק בין מלאגה לברצלונה.", "2026-12-12T19:20:00Z", "2026-12-12T19:54:00Z"),
            prog("ישיר! ל. ספרדית 2026/27", "ליגה ספרדית 2026/27, מחזור 16: ריאל בטיס מארחת את ראסינג סנטנדר.", "2026-12-12T19:54:00Z", "2026-12-12T22:00:00Z")
        )
    )
    private val eveningChannels = listOf(dazn, movistar, sport4, one)

    @Test
    fun watchButton_opensTheIsraeliChannelTheLabelShows_foreignStaysAsAlternate() {
        assertEquals("ספורט 4", MatchStreamMatcher.detectExactBroadcasterLabel(comoBologna, eveningChannels, eveningEpg, evening))
        val res = MatchStreamMatcher.resolveStreamsForFixture(comoBologna, eveningChannels, eveningEpg, emptySet(), nowMs = evening)
        assertEquals("30", res.directMatch?.channel?.streamId)
        assertEquals("ספורט 4", res.exactBroadcasterLabelHe)
        assertTrue(res.candidates.any { it.channel.streamId == "31" })
        assertEquals(listOf("31"), MatchStreamMatcher.backupsForChosenStream(res, sport4, eveningChannels).map { it.streamId })
    }

    @Test
    fun betisOnOne_foundWithBothClubsInTheGuide_andOpensOne() {
        val terms = FixtureTeamTerms.of(betisRacing)
        assertEquals(MatchStreamMatcher.Evidence.BOTH, terms.evidenceIn("ליגה ספרדית 2026/27, מחזור 16: ריאל בטיס מארחת את ראסינג סנטנדר."))
        assertEquals("ONE (וואן)", MatchStreamMatcher.detectExactBroadcasterLabel(betisRacing, eveningChannels, eveningEpg, evening))
        val res = MatchStreamMatcher.resolveStreamsForFixture(betisRacing, eveningChannels, eveningEpg, emptySet(), nowMs = evening)
        assertEquals("10", res.directMatch?.channel?.streamId)
    }

    @Test
    fun oneClubNamedOnIsraeliChannel_stillBeatsForeignChannelNamingBoth() {
        // A club missing from the name table: the Israeli guide names only the home side.
        val betisUnknown = fx("8", "Real Betis", "Some New Club", "2026-12-12T20:00:00Z")
        assertEquals("ONE (וואן)", MatchStreamMatcher.detectExactBroadcasterLabel(betisUnknown, eveningChannels, eveningEpg, evening))
        val res = MatchStreamMatcher.resolveStreamsForFixture(betisUnknown, eveningChannels, eveningEpg, emptySet(), nowMs = evening)
        assertEquals("10", res.directMatch?.channel?.streamId)
    }

    @Test
    fun noGuideConfirmation_serieAPickerStillListsSport4() {
        val res = MatchStreamMatcher.resolveStreamsForFixture(comoBologna, eveningChannels, emptyMap(), emptySet(), nowMs = evening)
        assertNull(res.directMatch)
        assertEquals("30", res.candidates.first().channel.streamId)
    }

    @Test
    fun guideText_prefixedWordsStillMatch() {
        val terms = FixtureTeamTerms.of(comoBologna)
        assertEquals(MatchStreamMatcher.Evidence.BOTH, terms.evidenceIn("ישיר! הקומו נגד ובולוניה"))
        assertEquals(MatchStreamMatcher.Evidence.NONE, terms.evidenceIn("קומוניקט על בולונז"))
    }
}
