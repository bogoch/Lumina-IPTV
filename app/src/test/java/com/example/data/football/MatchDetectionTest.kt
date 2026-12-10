package com.example.data.football

import com.example.data.local.CachedEpgEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * Detection against real guide text and ESPN names from the evening of 10 Dec 2026
 * (Europa League night, Hapoel Be'er Sheva - Juventus on ספורט 1).
 */
class MatchDetectionTest {

    private fun t(iso: String) = Instant.parse(iso).toEpochMilli()

    private fun fx(
        id: String,
        home: String,
        away: String,
        homeFull: String = home,
        awayFull: String = away,
        kickoff: String = "2026-12-10T17:45:00Z",
        state: MatchStatusState = MatchStatusState.IN,
        league: String = "uefa.europa"
    ) = FootballFixture(
        eventId = id, leagueSlug = league, leagueNameHe = "הליגה האירופית",
        homeTeam = home, awayTeam = away, homeLogo = "", awayLogo = "",
        homeScore = "0", awayScore = "0", statusState = state, statusDetail = "",
        kickoffMs = t(kickoff), homeTeamFull = homeFull, awayTeamFull = awayFull
    )

    private fun prog(title: String, desc: String, start: String, end: String) =
        CachedEpgEntity(playlistId = "p", channelEpgId = "c", title = title, description = desc, startTimeMs = t(start), endTimeMs = t(end))

    private val beerShevaJuve = fx("1", "Hapoel Be'er", "Juventus")
    private val jagaPalace = fx("2", "Jagiellonia", "C Palace", homeFull = "Jagiellonia Bialystok", awayFull = "Crystal Palace")
    private val marseilleCelta = fx("3", "Marseille", "Celta Vigo")
    private val milanSunderland = fx("4", "Milan", "Sunderland", homeFull = "AC Milan", kickoff = "2026-12-10T20:00:00Z", state = MatchStatusState.PRE)
    private val brightonMonaco = fx("5", "Brighton", "Monaco", homeFull = "Brighton & Hove Albion", awayFull = "AS Monaco", kickoff = "2026-12-10T20:00:00Z", state = MatchStatusState.PRE, league = "uefa.europa.conf")
    private val bayernMilanFootball = fx("6", "Bayern", "Union Berlin", homeFull = "Bayern Munich", awayFull = "Union Berlin", league = "ger.1")
    private val fixtures = listOf(beerShevaJuve, jagaPalace, marseilleCelta, milanSunderland, brightonMonaco)

    private val sport1 = listOf(
        prog(
            "ישיר! הפועל ב''ש - יובנטוס",
            "שידור ישיר: כדורגל. הפועל באר שבע - יובנטוס, הליגה האירופית, מחזור 6, עונת 2026/27. האלופה תנסה להפתיע את האימפריה האיטלקית עם ניצחון ראשון בקמפיין.",
            "2026-12-10T17:20:00Z", "2026-12-10T20:10:00Z"
        ),
        prog(
            "ישיר! ברייטון - מונאקו",
            "שידור ישיר: כדורגל. ברייטון - מונאקו, הקונפרנס ליג, מחזור 5, עונת 2026/27.",
            "2026-12-10T20:10:00Z", "2026-12-10T22:00:00Z"
        )
    )

    @Test
    fun israeliGuide_abbreviatedTitle_findsBeerShevaJuventus() {
        val found = MatchDetection.detect(fixtures, sport1, "IL: Sport 1 FHD", t("2026-12-10T19:30:00Z"))
        assertEquals("1", found?.eventId)
    }

    @Test
    fun espnShortNames_areMatchedThroughFullNames() {
        val sport2 = listOf(
            prog(
                "ישיר! יאגלוניה ביאליסטוק - קריסטל פאלאס (חלאילי)",
                "שידור ישיר: כדורגל. יאגלוניה ביאליסטוק - קריסטל פאלאס, הליגה האירופית, מחזור 6.",
                "2026-12-10T17:35:00Z", "2026-12-10T19:50:00Z"
            )
        )
        assertEquals("2", MatchDetection.detect(fixtures, sport2, "ספורט 2 HD", t("2026-12-10T18:30:00Z"))?.eventId)
    }

    @Test
    fun guideWithoutDescription_titleIsEnough() {
        val sport3 = listOf(prog("ישיר! מארסיי - סלטה ויגו", "", "2026-12-10T17:35:00Z", "2026-12-10T19:50:00Z"))
        assertEquals("3", MatchDetection.detect(fixtures, sport3, "Sport 3", t("2026-12-10T18:00:00Z"))?.eventId)
    }

    @Test
    fun englishGuide_isMatchedToo() {
        val guide = listOf(prog("UEFA Europa League: Hapoel Beer Sheva v Juventus", "Live football.", "2026-12-10T17:30:00Z", "2026-12-10T19:45:00Z"))
        assertEquals("1", MatchDetection.detect(fixtures, guide, "UK: TNT Sports 2", t("2026-12-10T18:10:00Z"))?.eventId)
    }

    @Test
    fun nextMatchOnTheSameChannel_isPickedOnceItStarts() {
        val later = listOf(
            beerShevaJuve.copy(statusState = MatchStatusState.POST),
            brightonMonaco.copy(statusState = MatchStatusState.IN)
        )
        assertEquals("5", MatchDetection.detect(later, sport1, "Sport 1", t("2026-12-10T20:20:00Z"))?.eventId)
    }

    @Test
    fun matchOverrunningItsSlot_isStillDetected() {
        val guide = listOf(
            prog("ישיר! הפועל ב''ש - יובנטוס", "", "2026-12-10T17:20:00Z", "2026-12-10T19:30:00Z"),
            prog("יציע העיתונות", "סיכום אירועי היום בספורט הישראלי והעולמי.", "2026-12-10T19:30:00Z", "2026-12-10T20:30:00Z")
        )
        assertEquals("1", MatchDetection.detect(fixtures, guide, "Sport 1", t("2026-12-10T19:40:00Z"))?.eventId)
    }

    @Test
    fun replayOfAnotherJuventusMatch_isNotTakenForTheLiveOne() {
        val one2 = listOf(
            prog("ל. איטלקית 2026/27", "ליגה איטלקית 2026/27, מחזור 14: יובנטוס מארחת את אודינזה.", "2026-12-10T18:06:00Z", "2026-12-10T19:52:00Z")
        )
        assertNull(MatchDetection.detect(fixtures, one2, "ONE 2 HD", t("2026-12-10T18:30:00Z")))
    }

    @Test
    fun basketballWithAFootballClubName_isIgnored() {
        val gold = listOf(prog("ישיר! מילאנו - ב. מינכן", "שידור ישיר: כדורסל. מילאנו נגד באיירן מינכן, יורוליג, מחזור 16.", "2026-12-10T17:25:00Z", "2026-12-10T19:30:00Z"))
        assertNull(MatchDetection.detect(fixtures + bayernMilanFootball, gold, "5GOLD", t("2026-12-10T18:00:00Z")))
    }

    @Test
    fun nightReplay_afterTheMatchEnded_isNotDetected() {
        val replay = listOf(prog("הפועל ב''ש - יובנטוס", "שידור חוזר: כדורגל. הפועל באר שבע - יובנטוס, הליגה האירופית.", "2026-12-10T23:55:00Z", "2026-12-11T01:45:00Z"))
        val finished = listOf(beerShevaJuve.copy(statusState = MatchStatusState.POST))
        assertNull(MatchDetection.detect(finished, replay, "Sport 1", t("2026-12-11T00:30:00Z")))
    }

    @Test
    fun nonFootballProgram_findsNothing() {
        val guide = listOf(prog("ליגת העל לנשים מחזור 9", "", "2026-12-10T17:50:00Z", "2026-12-10T20:10:00Z"))
        assertTrue(MatchDetection.rank(fixtures, guide, "ספורט 5 פלוס", t("2026-12-10T18:00:00Z")).isEmpty())
    }

    @Test
    fun noGuide_findsNothing() {
        assertNull(MatchDetection.detect(fixtures, emptyList(), "ספורט 1", t("2026-12-10T18:00:00Z")))
    }
}
