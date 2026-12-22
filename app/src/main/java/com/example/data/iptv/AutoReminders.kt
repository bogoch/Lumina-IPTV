package com.example.data.iptv

import com.example.data.football.FootballDirectory
import com.example.data.football.FootballFixture
import com.example.data.football.MatchIdentity
import com.example.data.football.isFor
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.data.local.ScheduledReminderRecord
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
                if (!seenProgrammes.add(programmeKey(p.title, p.startTimeMs))) continue
                hits += Candidate(ch.streamId, ch.name, p.title, p.startTimeMs) to (ch.streamId in favoriteStreamIds)
            }
        }
        return hits
            .sortedWith(compareByDescending<Pair<Candidate, Boolean>> { it.second }.thenBy { it.first.startMs })
            .take(max)
            .map { it.first }
            .sortedBy { it.startMs }
    }

    /** Sets and cancels the alarms; the ViewModel gets the real one, tests a fake. */
    interface Alarms {
        fun canNotify(): Boolean
        fun schedule(candidate: Candidate): Boolean
        fun cancel(key: String)

        object None : Alarms {
            override fun canNotify() = false
            override fun schedule(candidate: Candidate) = false
            override fun cancel(key: String) = Unit
        }
    }

    /**
     * Auto reminders for matches whose kickoff moved: same match, another start time. Their old
     * alarm must go, or it rings at the old time. Only matches: a keyword hit can air twice, and
     * the keyword list is cut to 10, so a missing airing doesn't mean it moved.
     */
    fun superseded(
        candidates: List<Candidate>,
        existing: List<ScheduledReminderRecord>,
        autoSet: Set<String>
    ): List<String> {
        val byStreamAndTitle = candidates.filter { it.streamId.startsWith("fix_") }.groupBy { it.streamId to it.title }
        return existing
            .filter { it.key in autoSet }
            .filter { r ->
                val moved = byStreamAndTitle[r.streamId to r.programTitle] ?: return@filter false
                moved.none { it.startMs == r.startTimeMs }
            }
            .map { it.key }
    }

    /**
     * The same programme on any channel: title + start. '|' becomes '/' as in the saved reminder,
     * and only the first 100 letters count, because a title shared through the cloud is cut.
     */
    fun programmeKey(title: String, startMs: Long): String =
        "prog::${normalize(title.replace('|', '/')).take(100)}::$startMs"

    /** Reminder keys for the bells: the saved ones, plus each listed match reminded from another source. */
    fun keysWithMatchAliases(
        keys: Set<String>,
        records: List<ScheduledReminderRecord>,
        fixtures: List<FootballFixture>
    ): Set<String> {
        val matchReminders = records.filter { it.isFootballFixture }
        if (matchReminders.isEmpty()) return keys
        return keys + fixtures.filter { fx -> matchReminders.any { it.isFor(fx) } }
            .map { MatchReminderManager.reminderKey("fix_${it.eventId}", it.kickoffMs) }
    }

    /** What to remember about a reminder that was set or cancelled, so it is never set again by itself. */
    fun seenKeys(streamId: String, channelName: String, title: String, startMs: Long): List<String> {
        val key = MatchReminderManager.reminderKey(streamId, startMs)
        return if (streamId.startsWith("fix_")) {
            listOfNotNull(key, MatchIdentity.ofReminder(streamId, channelName, title, startMs)?.seenKey)
        } else listOf(key, programmeKey(title, startMs))
    }

    /**
     * Candidates not set before by the app and not already scheduled. A guide programme counts as
     * set when it was set on another channel too: a rescan may pick another feed of it. A match
     * counts as set when it was set from another source, which has another id for it.
     */
    fun newOnly(
        candidates: List<Candidate>,
        seen: Set<String>,
        scheduled: Set<String>,
        existing: List<ScheduledReminderRecord> = emptyList()
    ): List<Candidate> {
        val programmes = existing.filterNot { it.isFootballFixture }
            .mapTo(HashSet()) { programmeKey(it.programTitle, it.startTimeMs) }
        // Grows as candidates are accepted, so one list with the match twice sets it once.
        val matches = (existing.mapNotNull { MatchIdentity.of(it) } + seen.mapNotNull { MatchIdentity.fromSeenKey(it) })
            .toMutableList()
        return candidates.filter { c ->
            if (c.key in seen || c.key in scheduled) return@filter false
            if (c.streamId.startsWith("fix_")) {
                val match = MatchIdentity.ofReminder(c.streamId, c.channelName, c.title, c.startMs)
                    ?: return@filter true
                return@filter matches.none { it.isSameMatch(match) }.also { isNew -> if (isNew) matches += match }
            }
            val programme = programmeKey(c.title, c.startMs)
            programme !in seen && programme !in programmes
        }
    }
}
