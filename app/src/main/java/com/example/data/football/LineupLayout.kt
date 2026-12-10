package com.example.data.football

/**
 * Places a starting XI on a pitch from ESPN's formation ("4-3-3") and position codes
 * ("G", "RB", "CD-L", "CM-R", "AM", "LF", "CF-R"...).
 */
object LineupLayout {

    /** Line from own goal outwards: 0 keeper, 1 defence ... 5 attack. */
    fun lineOf(position: String): Int {
        val p = position.uppercase()
        return when {
            p == "G" || p == "GK" -> 0
            p.startsWith("CD") || p == "D" || p == "LB" || p == "RB" || p.endsWith("WB") || p == "SW" -> 1
            p.startsWith("DM") -> 2
            p.startsWith("AM") -> 4
            p.startsWith("CM") || p == "M" || p == "LM" || p == "RM" -> 3
            p.startsWith("F") || p.startsWith("CF") || p == "LF" || p == "RF" || p == "LW" || p == "RW" || p == "ST" -> 5
            else -> 3
        }
    }

    /** Left to right from the team's own view: 0 wide left ... 4 wide right. */
    fun sideOf(position: String): Int {
        val p = position.uppercase()
        return when {
            p.endsWith("-L") -> 1
            p.endsWith("-R") -> 3
            p.startsWith("L") -> 0
            p.startsWith("R") -> 4
            else -> 2
        }
    }

    /**
     * Within a line, which players sit deeper when the line is split over two rows: central
     * midfielders behind wide midfielders ("4-2-3-1"), inside forwards behind a central striker
     * ("3-4-2-1").
     */
    private fun depthHint(position: String): Int {
        val side = sideOf(position)
        return when (lineOf(position)) {
            3 -> if (side == 0 || side == 4) 1 else 0
            5 -> if (side == 2) 1 else 0
            else -> 0
        }
    }

    /**
     * Rows of players from the keeper (first row) to the attack (last row), each ordered left to
     * right. Uses the formation's line sizes when they add up; otherwise groups by position.
     */
    fun rows(starters: List<LineupPlayer>, formation: String): List<List<LineupPlayer>> {
        if (starters.isEmpty()) return emptyList()
        val keeper = starters.firstOrNull { lineOf(it.position) == 0 }
            ?: starters.firstOrNull { it.formationPlace == 1 }
        val outfield = starters.filter { it !== keeper }
        val sizes = formation.split('-', ' ').mapNotNull { it.trim().toIntOrNull() }.filter { it > 0 }

        val ordered = outfield.sortedWith(
            compareBy<LineupPlayer> { lineOf(it.position) }
                .thenBy { depthHint(it.position) }
                .thenBy { it.formationPlace }
        )
        val lines: List<List<LineupPlayer>> = if (sizes.isNotEmpty() && sizes.sum() == ordered.size) {
            var i = 0
            sizes.map { n -> ordered.subList(i, i + n).also { i += n } }
        } else {
            ordered.groupBy { lineOf(it.position) }.toSortedMap().values.toList()
        }
        val sortedLines = lines.map { line ->
            line.sortedWith(compareBy<LineupPlayer> { sideOf(it.position) }.thenBy { it.formationPlace })
        }
        return listOfNotNull(keeper?.let { listOf(it) }) + sortedLines
    }
}
