package com.example.screenshots

import com.example.data.football.FootballFixture
import com.example.data.football.FootballMatchDetails
import com.example.data.football.LineupPlayer
import com.example.data.football.MatchStatRow
import com.example.data.football.MatchStatusState
import com.example.data.football.MatchTimelineEvent

/** Sample data for screenshot tests. Logos are left empty so no network is needed. */
object SampleFootball {
    private fun fixture(id: String, home: String, away: String, hs: String, aws: String, detail: String) =
        FootballFixture(
            eventId = id,
            leagueSlug = "isr.1",
            leagueNameHe = "ליגת העל",
            homeTeam = home,
            awayTeam = away,
            homeLogo = "",
            awayLogo = "",
            homeScore = hs,
            awayScore = aws,
            statusState = MatchStatusState.IN,
            statusDetail = detail,
            kickoffMs = 1_765_300_000_000L,
            venue = "בלומפילד"
        )

    val fixtures = listOf(
        fixture("1", "מכבי תל אביב", "הפועל באר שבע", "2", "1", "67'"),
        fixture("2", "מכבי חיפה", "בית\"ר ירושלים", "0", "0", "52'"),
        fixture("3", "Arsenal", "Chelsea", "1", "1", "80'"),
        fixture("4", "Real Madrid", "Barcelona", "3", "2", "88'")
    )

    val details = FootballMatchDetails(
        fixture = fixtures.first(),
        events = listOf(
            MatchTimelineEvent("12'", "GOAL", "ערן זהבי", "מכבי תל אביב", true),
            MatchTimelineEvent("29'", "YELLOW", "מיגל ויטור", "הפועל באר שבע", false),
            MatchTimelineEvent("41'", "GOAL", "דן ביטון", "הפועל באר שבע", false),
            MatchTimelineEvent("58'", "SUB", "גבי קניקובסקי", "מכבי תל אביב", true),
            MatchTimelineEvent("63'", "GOAL", "דור פרץ", "מכבי תל אביב", true)
        ),
        stats = listOf(
            MatchStatRow("החזקת כדור", "58%", "42%", 0.58f),
            MatchStatRow("בעיטות", "14", "9", 14f / 23f),
            MatchStatRow("בעיטות למסגרת", "6", "3", 6f / 9f),
            MatchStatRow("קרנות", "7", "2", 7f / 9f),
            MatchStatRow("עבירות", "11", "15", 11f / 26f),
            MatchStatRow("כרטיסים צהובים", "1", "3", 0.25f)
        ),
        homeFormation = "4-3-3",
        awayFormation = "4-2-3-1",
        homeStarters = (1..11).map { LineupPlayer("שחקן בית $it", "$it", "MF", true) },
        awayStarters = (1..11).map { LineupPlayer("שחקן חוץ $it", "$it", "MF", true) }
    )
}
