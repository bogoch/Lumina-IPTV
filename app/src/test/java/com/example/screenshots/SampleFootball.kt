package com.example.screenshots

import com.example.data.football.FootballFixture
import com.example.data.football.FootballMatchDetails
import com.example.data.football.LineupPlayer
import com.example.data.football.MatchStatRow
import com.example.data.football.MatchStatusState
import com.example.data.football.MatchTimelineEvent

/**
 * Sample data for screenshot tests, from the real Hapoel Be'er Sheva - Juventus match of
 * 10 Dec 2026 (ESPN). Logos are left empty so no network is needed.
 */
object SampleFootball {
    private fun fixture(
        id: String, home: String, away: String, hs: String, aws: String, detail: String,
        homeColor: String = "", awayColor: String = "", state: MatchStatusState = MatchStatusState.IN,
        league: String = "הליגה האירופית"
    ) = FootballFixture(
        eventId = id,
        leagueSlug = "uefa.europa",
        leagueNameHe = league,
        homeTeam = home,
        awayTeam = away,
        homeLogo = "",
        awayLogo = "",
        homeScore = hs,
        awayScore = aws,
        statusState = state,
        statusDetail = detail,
        kickoffMs = 1_765_300_000_000L,
        homeColor = homeColor,
        awayColor = awayColor
    )

    val main = fixture("1", "Hapoel Be'er", "Juventus", "0", "5", "82'", homeColor = "fd0000", awayColor = "000000")

    val fixtures = listOf(
        main,
        fixture("2", "Jagiellonia", "C Palace", "1", "2", "80'", homeColor = "ffe500", awayColor = "0a4af5"),
        fixture("3", "Marseille", "Celta Vigo", "2", "1", "81'", homeColor = "2faee0", awayColor = "8bc4ff"),
        fixture("4", "Milan", "Sunderland", "0", "0", "", homeColor = "d10000", awayColor = "e2001a", state = MatchStatusState.PRE),
        fixture("5", "Brighton", "Monaco", "0", "0", "", state = MatchStatusState.PRE, league = "הקונפרנס ליג")
    )

    private fun ev(min: String, sec: Int, type: String, player: String, home: Boolean, second: String = "") =
        MatchTimelineEvent(min, type, player, if (home) "Hapoel Be'er" else "Juventus", home, secondaryPlayer = second, clockSeconds = sec, period = if (sec >= 2700) 2 else 1)

    val events = listOf(
        ev("81'", 4811, "SUB", "João Victor", true, "Mohamad Abu Rumi"),
        ev("80'", 4763, "GOAL", "Randal Kolo Muani", false, "Jeff Ekhator"),
        ev("77'", 4570, "SUB", "Filippo Pagnucco", false, "Andrea Cambiaso"),
        ev("63'", 3764, "SUB", "Jérémie Boga", false, "Nico González"),
        ev("60'", 3584, "SUB", "Djibril Diop", true, "Miguel Vítor"),
        ev("57'", 3373, "YELLOW", "Miguel Vítor", true),
        ev("53'", 3128, "GOAL", "Jeff Ekhator", false, "Zeki Çelik"),
        ev("45'", 2700, "SUB", "Yonas Malede", true, "Eliel Peretz"),
        ev("32'", 1890, "GOAL", "Randal Kolo Muani", false, "Jeff Ekhator"),
        ev("7'", 366, "GOAL", "Nico González", false),
        ev("1'", 57, "GOAL", "Jeff Ekhator", false, "Randal Kolo Muani")
    )

    private fun p(name: String, short: String, jersey: String, pos: String, place: Int, goals: Int = 0, yellow: Int = 0, out: Boolean = false) =
        LineupPlayer(name, jersey, pos, true, shortName = short, formationPlace = place, goals = goals, yellowCards = yellow, subbedOut = out)

    private fun sub(name: String, jersey: String, minute: String = "") =
        LineupPlayer(name, jersey, "SUB", false, subbedIn = minute.isNotBlank(), subMinute = minute)

    val details = FootballMatchDetails(
        fixture = main,
        events = events,
        stats = listOf(
            MatchStatRow("החזקת כדור", "57%", "43%", 0.57f),
            MatchStatRow("בעיטות", "8", "17", 8f / 25f),
            MatchStatRow("בעיטות למסגרת", "0", "7", 0f),
            MatchStatRow("קרנות", "6", "3", 6f / 9f),
            MatchStatRow("הצלות", "2", "0", 1f),
            MatchStatRow("נבדלים", "2", "0", 1f),
            MatchStatRow("עבירות", "10", "7", 10f / 17f),
            MatchStatRow("כרטיסים צהובים", "1", "0", 1f),
            MatchStatRow("מסירות", "456", "344", 456f / 800f),
            MatchStatRow("דיוק מסירות", "84%", "80%", 84f / 164f)
        ),
        homeFormation = "4-3-3",
        awayFormation = "3-4-2-1",
        homeStarters = listOf(
            p("Marco Wolff", "M. Wolff", "34", "G", 1),
            p("Miguel Vítor", "M. Vítor", "4", "CD-L", 6, yellow = 1, out = true),
            p("Idan Nachmias", "I. Nachmias", "15", "CD-R", 5),
            p("Pedro Amador", "P. Amador", "5", "LB", 3, out = true),
            p("Guy Mizrahi", "G. Mizrahi", "2", "RB", 2),
            p("Niv Yehoshua", "N. Yehoshua", "28", "CM", 4),
            p("Eliel Peretz", "E. Peretz", "7", "LM", 8, out = true),
            p("Forson Amankwah", "F. Amankwah", "17", "RM", 7),
            p("Igor Zlatanovic", "I. Zlatanovic", "66", "F", 9, out = true),
            p("Zahi Ahmed", "Z. Ahmed", "9", "LF", 11),
            p("Mohamad Abu Rumi", "M. Abu Rumi", "45", "RF", 10, out = true)
        ),
        homeSubs = listOf(
            sub("Yonas Malede", "14", "45'"), sub("Matan Baltaksa", "3", "60'"), sub("Javon East", "20", "60'"),
            sub("João Victor", "70", "81'"), sub("Mohammad Knaan", "8"), sub("Itay Rotman", "12"), sub("Amir Ganah", "11")
        ),
        awayStarters = listOf(
            p("Neto", "Neto", "33", "G", 1),
            p("Bremer", "Bremer", "3", "CD", 5, out = true),
            p("Jhon Lucumí", "J. Lucumí", "26", "CD-L", 4),
            p("Federico Gatti", "F. Gatti", "4", "CD-R", 6),
            p("Pape Matar Sarr", "P. Sarr", "29", "CM-L", 8),
            p("Douglas Luiz", "D. Luiz", "12", "CM-R", 7),
            p("Andrea Cambiaso", "A. Cambiaso", "20", "LM", 3, out = true),
            p("Zeki Çelik", "Z. Çelik", "2", "RM", 2, out = true),
            p("Jeff Ekhator", "J. Ekhator", "18", "F", 9, goals = 2),
            p("Randal Kolo Muani", "R. Kolo Muani", "9", "CF-L", 11, goals = 2),
            p("Nico González", "N. González", "31", "CF-R", 10, goals = 1, out = true)
        ),
        awaySubs = listOf(sub("Lloyd Kelly", "6", "63'"), sub("Jérémie Boga", "13", "63'"), sub("Stefano Turco", "52", "76'"))
    )
}
