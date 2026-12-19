package com.example.viewmodel

import com.example.data.football.FootballDirectory
import com.example.data.football.FootballFixture
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity

/** Matchday mode on Home: a followed team plays today. */
internal object Matchday {
    const val WINDOW_MS = 12L * 3_600_000L

    /** A followed team's live match, else its next match within [WINDOW_MS]. */
    fun pick(fixtures: List<FootballFixture>, followedTeamKeys: Set<String>, nowMs: Long): FootballFixture? {
        if (followedTeamKeys.isEmpty()) return null
        val mine = fixtures.filter { FootballDirectory.matchesFollowedTeam(it, followedTeamKeys) }
        return mine.firstOrNull { it.isLive }
            ?: mine.filter { it.isUpcoming && it.kickoffMs > nowMs && it.kickoffMs - nowMs <= WINDOW_MS }
                .minByOrNull { it.kickoffMs }
    }

    fun countdownText(kickoffMs: Long, nowMs: Long, isLive: Boolean): String {
        if (isLive || kickoffMs <= nowMs) return "חי עכשיו"
        val minutes = ((kickoffMs - nowMs + 59_999L) / 60_000L).toInt()
        return when {
            minutes <= 1 -> "בעוד דקה"
            minutes < 60 -> "בעוד $minutes דקות"
            else -> "בעוד %d:%02d שעות".format(minutes / 60, minutes % 60)
        }
    }

    /** The followed side's club colour (ARGB), or null when the source gave none. */
    fun teamColorArgb(fixture: FootballFixture, followedTeamKeys: Set<String>): Long? {
        val homeFollowed = FootballDirectory.matchesFollowedTeam(fixture.copy(awayTeam = ""), followedTeamKeys)
        val hex = (if (homeFollowed) fixture.homeColor else fixture.awayColor)
            .ifBlank { if (homeFollowed) fixture.awayColor else fixture.homeColor }
            .trim().removePrefix("#")
        if (hex.length != 6) return null
        val rgb = hex.toLongOrNull(16) ?: return null
        // Near-black and near-white clubs don't make a visible tint on a dark screen.
        val r = (rgb shr 16) and 0xFF
        val g = (rgb shr 8) and 0xFF
        val b = rgb and 0xFF
        val lum = (r * 299 + g * 587 + b * 114) / 1000
        if (lum < 40 || lum > 235) return null
        return 0xFF000000 or rgb
    }
}

/** "עכשיו בשבילך": what is on now on the channels the viewer actually watches. */
internal object NowForYou {
    data class Entry(val channel: CachedChannelEntity, val program: CachedEpgEntity)

    /**
     * [channels] in the viewer's order (favourites, then recent). Keeps those with a programme on
     * now, freshest start first (something that just started is worth switching to), one per
     * programme title so several feeds of one show don't fill the row.
     */
    fun pick(
        channels: List<CachedChannelEntity>,
        currentProgram: (CachedChannelEntity) -> CachedEpgEntity?,
        nowMs: Long,
        limit: Int = 12
    ): List<Entry> {
        val seenTitles = HashSet<String>()
        return channels
            .asSequence()
            .distinctBy { it.streamId }
            .mapNotNull { ch ->
                currentProgram(ch)
                    ?.takeIf { it.startTimeMs <= nowMs && it.endTimeMs > nowMs && it.title.isNotBlank() }
                    ?.let { Entry(ch, it) }
            }
            .filter { seenTitles.add(it.program.title.trim().lowercase()) }
            .toList()
            .sortedBy { nowMs - it.program.startTimeMs }
            .take(limit)
    }

    fun startedText(program: CachedEpgEntity, nowMs: Long): String {
        val mins = ((nowMs - program.startTimeMs) / 60_000L).toInt()
        return when {
            mins < 2 -> "התחיל עכשיו"
            mins < 60 -> "התחיל לפני $mins דק׳"
            else -> "נגמר בעוד ${((program.endTimeMs - nowMs) / 60_000L).coerceAtLeast(1)} דק׳"
        }
    }
}
