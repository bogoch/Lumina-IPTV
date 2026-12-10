package com.example.data.football

import org.junit.Assert.assertEquals
import org.junit.Test

/** Real ESPN positions from Hapoel Be'er Sheva - Juventus, 10 Dec 2026. */
class LineupLayoutTest {

    private fun p(name: String, pos: String, place: Int) =
        LineupPlayer(name = name, jersey = "$place", position = pos, isStarter = true, formationPlace = place)

    @Test
    fun fourThreeThree() {
        val xi = listOf(
            p("Wolff", "G", 1), p("Vitor", "CD-L", 6), p("Nachmias", "CD-R", 5), p("Amador", "LB", 3),
            p("Mizrahi", "RB", 2), p("Yehoshua", "CM", 4), p("Peretz", "LM", 8), p("Amankwah", "RM", 7),
            p("Zlatanovic", "F", 9), p("Ahmed", "LF", 11), p("Abu Rumi", "RF", 10)
        )
        val rows = LineupLayout.rows(xi, "4-3-3").map { row -> row.map { it.name } }
        assertEquals(
            listOf(
                listOf("Wolff"),
                listOf("Amador", "Vitor", "Nachmias", "Mizrahi"),
                listOf("Peretz", "Yehoshua", "Amankwah"),
                listOf("Ahmed", "Zlatanovic", "Abu Rumi")
            ),
            rows
        )
    }

    @Test
    fun threeFourTwoOne_splitsTheAttack() {
        val xi = listOf(
            p("Neto", "G", 1), p("Bremer", "CD", 5), p("Lucumi", "CD-L", 4), p("Gatti", "CD-R", 6),
            p("Sarr", "CM-L", 8), p("Luiz", "CM-R", 7), p("Cambiaso", "LM", 3), p("Celik", "RM", 2),
            p("Ekhator", "F", 9), p("Kolo Muani", "CF-L", 11), p("Gonzalez", "CF-R", 10)
        )
        val rows = LineupLayout.rows(xi, "3-4-2-1").map { row -> row.map { it.name } }
        assertEquals(
            listOf(
                listOf("Neto"),
                listOf("Lucumi", "Bremer", "Gatti"),
                listOf("Cambiaso", "Sarr", "Luiz", "Celik"),
                listOf("Kolo Muani", "Gonzalez"),
                listOf("Ekhator")
            ),
            rows
        )
    }

    @Test
    fun missingFormation_groupsByPosition() {
        val xi = listOf(p("A", "G", 1), p("B", "CD", 2), p("C", "CM", 3), p("D", "F", 4))
        assertEquals(4, LineupLayout.rows(xi, "").size)
    }
}
