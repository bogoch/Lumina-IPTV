package com.example.data.iptv

import com.example.data.cloud.RemoteCommands
import com.example.data.football.FootballDirectory
import com.example.data.football.FootballFixture
import com.example.data.football.Highlightly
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
            .filter { it.isUpcoming && !it.calledOff && it.kickoffMs > nowMs && it.kickoffMs <= nowMs + horizonMs }
            .filter { FootballDirectory.matchesFollowedTeam(it, followedTeamKeys) }
            .distinctBy { it.eventId }
            .map { candidateOf(it) }
            .toList()
    }

    private fun candidateOf(fixture: FootballFixture) = Candidate(
        streamId = "fix_${fixture.eventId}",
        channelName = fixture.leagueNameHe,
        title = "${fixture.homeTeam} - ${fixture.awayTeam}",
        startMs = fixture.kickoffMs
    )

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

    /** A match reminder that no longer fits: [to] is its new time, or null when the match is off. */
    data class MatchChange(val record: ScheduledReminderRecord, val to: Candidate?)

    /** How far a kickoff may move and still be recognised in another source, by both teams. */
    private const val MOVED_MATCH_WINDOW_MS = 3 * 24 * 3_600_000L

    /**
     * Match reminders (set by hand or by the app) that [fresh] shows as postponed, cancelled or
     * moved. [fresh] must be data just read from the source, not a stale cache. A match that is
     * missing from it, live or finished changes nothing.
     */
    fun matchChanges(
        records: List<ScheduledReminderRecord>,
        fresh: List<FootballFixture>,
        nowMs: Long
    ): List<MatchChange> = records.filter { it.isFootballFixture }.mapNotNull { r ->
        val own = fresh.firstOrNull { "fix_${it.eventId}" == r.streamId }
        if (own != null && !own.calledOff) {
            val shift = kotlin.math.abs(own.kickoffMs - r.startTimeMs)
            // Already rang, and starts a few minutes later: no second ring for that.
            val rang = nowMs >= r.startTimeMs - MatchReminderManager.LEAD_TIME_MS
            return@mapNotNull when {
                !own.isUpcoming || own.kickoffMs <= nowMs || shift == 0L -> null
                rang && shift <= MatchIdentity.KICKOFF_TOLERANCE_MS -> null
                else -> MatchChange(r, candidateOf(own))
            }
        }
        val match = MatchIdentity.of(r)
        val sameInOtherSource =
            if (match == null) emptyList() else fresh.filter { it !== own && MatchIdentity.of(it).isSameMatch(match) }
        // Still on, by another source: only the reminder's own source can call it off.
        if (own == null && sameInOtherSource.any { !it.calledOff }) return@mapNotNull null
        // The new date under another id. Only from Highlightly: TheSportsDB is slow to hear about
        // changes, and two sources that disagree must not move the reminder back and forth.
        val replacement = match?.let { m ->
            fresh.firstOrNull {
                it.eventId.startsWith(Highlightly.ID_PREFIX) && it.isUpcoming && !it.calledOff && it.kickoffMs > nowMs &&
                    MatchIdentity.of(it).isSameTeams(m, MOVED_MATCH_WINDOW_MS)
            }
        }
        when {
            replacement != null -> MatchChange(r, candidateOf(replacement))
            own != null || sameInOtherSource.isNotEmpty() -> MatchChange(r, null)
            else -> null
        }
    }

    /**
     * A shared reminder whose entry is gone from the cloud, with none at the new time either, was
     * cancelled on another device: it must not come back at the new time. [cloudKeys] are all the
     * favourites entries; when there are none, they may just not be loaded. Once the old start has
     * passed, a missing entry says nothing: any device tidies up past ones.
     */
    fun cancelledElsewhere(
        key: String,
        newKey: String,
        synced: Set<String>,
        cloudKeys: Set<String>,
        startMs: Long,
        nowMs: Long
    ): Boolean =
        startMs >= nowMs && key in synced && cloudKeys.isNotEmpty() &&
            RemoteCommands.REMINDER_PREFIX + key !in cloudKeys && RemoteCommands.REMINDER_PREFIX + newKey !in cloudKeys

    /**
     * Reminders this device set by itself that another device has in the cloud too. From now on they
     * are shared: cancelling there cancels here.
     */
    fun newlyShared(scheduled: Set<String>, synced: Set<String>, cloudKeys: Set<String>, confirmed: Boolean): Set<String> =
        if (confirmed) cloudKeys.intersect(scheduled) - synced else emptySet()

    /**
     * The reminders in [synced] (known to have been in the account's cloud) that another device
     * cancelled: their entry is missing from [cloudKeys]. A wrong answer here silently loses a
     * reminder, so only a list the server [confirmed] counts, and an empty one only for entries
     * [seenThisRun]. An entry whose start has passed was tidied up, not cancelled.
     */
    fun cancelledInCloud(
        synced: Set<String>,
        cloudKeys: Set<String>,
        confirmed: Boolean,
        cloudIsEmpty: Boolean,
        seenThisRun: Set<String>,
        nowMs: Long
    ): Set<String> {
        if (!confirmed) return emptySet()
        return synced.filterTo(HashSet()) { key ->
            key !in cloudKeys && (key.substringAfterLast("::").toLongOrNull() ?: 0L) > nowMs &&
                (!cloudIsEmpty || key in seenThisRun)
        }
    }

    private const val CANCELLED_PREFIX = "cancelled::"

    /**
     * Marks a match the viewer cancelled, so it stays cancelled when its kickoff moves. The match
     * itself is marked too: another source has another id, and often only a placeholder kickoff.
     */
    private fun cancelledMatchPrefix(streamId: String) = "$CANCELLED_PREFIX$streamId::"

    fun cancelledKeys(streamId: String, channelName: String, title: String, startMs: Long): List<String> =
        seenKeys(streamId, channelName, title, startMs) +
            listOfNotNull(
                "${cancelledMatchPrefix(streamId)}$startMs".takeIf { streamId.startsWith("fix_") },
                MatchIdentity.ofReminder(streamId, channelName, title, startMs)?.let { CANCELLED_PREFIX + it.seenKey }
            )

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
        val cancelledMatches = seen.filter { it.startsWith(CANCELLED_PREFIX) }
            .mapNotNull { MatchIdentity.fromSeenKey(it.removePrefix(CANCELLED_PREFIX)) }
        return candidates.filter { c ->
            if (c.key in seen || c.key in scheduled) return@filter false
            if (c.streamId.startsWith("fix_")) {
                // Its time in the reminder and here differ: matchChanges moves it, from fresh data only.
                if (existing.any { it.streamId == c.streamId }) return@filter false
                if (seen.any { it.startsWith(cancelledMatchPrefix(c.streamId)) }) return@filter false
                val match = MatchIdentity.ofReminder(c.streamId, c.channelName, c.title, c.startMs)
                    ?: return@filter true
                // Two sources that disagree about the kickoff are still one match.
                if (existing.any { MatchIdentity.of(it)?.isSameTeams(match, MOVED_MATCH_WINDOW_MS) == true }) return@filter false
                if (cancelledMatches.any { it.isSameTeams(match, MOVED_MATCH_WINDOW_MS) }) return@filter false
                return@filter matches.none { it.isSameMatch(match) }.also { isNew -> if (isNew) matches += match }
            }
            val programme = programmeKey(c.title, c.startMs)
            programme !in seen && programme !in programmes
        }
    }
}
