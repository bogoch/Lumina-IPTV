package com.example.data.iptv

import com.example.data.football.FootballDirectory
import com.example.data.football.FootballFixture
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import java.util.Locale

/**
 * Reminders the app sets by itself: the followed teams' matches, and guide programmes whose
 * title has one of the viewer's keywords ("דרבי", "ביתר"). Pure logic; the ViewModel schedules
 * the alarms and remembers which keys it already set, so a reminder the viewer cancelled is never
 * set again.
 */
object AutoReminders {
    data class Candidate(
        val streamId: String,
        val channelName: String,
        val title: String,
        val startMs: Long
    ) {
        val key: String get() = MatchReminderManager.reminderKey(streamId, startMs)
    }

    const val FIXTURE_HORIZON_MS = 36L * 3_600_000L
    const val KEYWORD_HORIZON_MS = 24L * 3_600_000L
    const val MAX_KEYWORD_REMINDERS = 10

    /** Upcoming matches of the followed teams, starting within [horizonMs]. */
    fun fixtureCandidates(
        fixtures: List<FootballFixture>,
        followedTeamKeys: Set<String>,
        nowMs: Long,
        horizonMs: Long = FIXTURE_HORIZON_MS
    ): List<Candidate> {
        if (followedTeamKeys.isEmpty()) return emptyList()
        return fixtures
            .asSequence()
            .filter { it.isUpcoming && it.kickoffMs > nowMs && it.kickoffMs <= nowMs + horizonMs }
            .filter { FootballDirectory.matchesFollowedTeam(it, followedTeamKeys) }
            .distinctBy { it.eventId }
            .map {
                Candidate(
                    streamId = "fix_${it.eventId}",
                    channelName = it.leagueNameHe,
                    title = "${it.homeTeam} - ${it.awayTeam}",
                    startMs = it.kickoffMs
                )
            }
            .toList()
    }

    /** "ביתר, דרבי\nמונדיאל" -> normalized words, at least 2 letters, no duplicates. */
    fun parseKeywords(raw: String): List<String> =
        raw.split(',', '\n', ';', '،')
            .map { normalize(it) }
            .filter { it.length >= 2 }
            .distinct()
            .take(20)

    /** Lower case, quotes and geresh removed, spaces collapsed: "בית\"ר" and "ביתר" match. */
    fun normalize(text: String): String =
        text.lowercase(Locale.ROOT)
            .replace(Regex("[\"'`׳״’]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

    /**
     * Guide programmes starting within [horizonMs] whose title has a keyword. Favourite channels
     * come first; the same programme on several feeds is reminded once (title + start time).
     */
    fun keywordCandidates(
        epgByChannelId: Map<String, List<CachedEpgEntity>>,
        channels: List<CachedChannelEntity>,
        keywords: List<String>,
        nowMs: Long,
        favoriteStreamIds: Set<String> = emptySet(),
        horizonMs: Long = KEYWORD_HORIZON_MS,
        max: Int = MAX_KEYWORD_REMINDERS
    ): List<Candidate> {
        if (keywords.isEmpty() || epgByChannelId.isEmpty()) return emptyList()
        val hits = ArrayList<Pair<Candidate, Boolean>>()
        val seenProgrammes = HashSet<String>()
        // Favourites first, so the reminder points at the channel the viewer actually uses.
        val ordered = channels.sortedByDescending { it.streamId in favoriteStreamIds }
        for (ch in ordered) {
            val programs = epgByChannelId[ch.streamId]
                ?: ch.epgChannelId.takeIf { it.isNotBlank() }?.let { epgByChannelId[it] }
                ?: continue
            for (p in programs) {
                if (p.startTimeMs <= nowMs || p.startTimeMs > nowMs + horizonMs) continue
                val title = normalize(p.title)
                if (keywords.none { title.contains(it) }) continue
                val programmeKey = "$title|${p.startTimeMs}"
                if (!seenProgrammes.add(programmeKey)) continue
                hits += Candidate(ch.streamId, ch.name, p.title, p.startTimeMs) to (ch.streamId in favoriteStreamIds)
            }
        }
        return hits
            .sortedWith(compareByDescending<Pair<Candidate, Boolean>> { it.second }.thenBy { it.first.startMs })
            .take(max)
            .map { it.first }
            .sortedBy { it.startMs }
    }

    /** Candidates not set before by the app and not already scheduled by the viewer. */
    fun newOnly(candidates: List<Candidate>, seen: Set<String>, scheduled: Set<String>): List<Candidate> =
        candidates.filter { it.key !in seen && it.key !in scheduled }
}
