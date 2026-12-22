package com.example.data.iptv

import com.example.data.football.FootballFixture
import com.example.data.football.MatchStatusState
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoRemindersTest {
    private val now = 1_800_000_000_000L
    private val hour = 3_600_000L

    private fun fx(id: String, home: String, away: String, kickoff: Long, state: MatchStatusState = MatchStatusState.PRE) =
        FootballFixture(
            eventId = id, leagueSlug = "isr.1", leagueNameHe = "ליגת העל", homeTeam = home, awayTeam = away,
            homeLogo = "", awayLogo = "", homeScore = "", awayScore = "", statusState = state,
            statusDetail = "", kickoffMs = kickoff
        )

    private fun ch(id: String, name: String) = CachedChannelEntity(
        uid = "p_$id", playlistId = "p", streamId = id, number = 1, name = name,
        categoryName = "", logoUrl = "", streamUrl = "", epgChannelId = ""
    )

    private fun prog(ch: String, title: String, start: Long) =
        CachedEpgEntity(playlistId = "p", channelEpgId = ch, title = title, description = "", startTimeMs = start, endTimeMs = start + hour)

    @Test
    fun fixtureCandidatesKeepOnlyFollowedUpcomingWithinHorizon() {
        val list = listOf(
            fx("1", "Beitar Jerusalem", "Maccabi Haifa", now + 3 * hour),
            fx("2", "Hapoel Haifa", "Bnei Sakhnin", now + 3 * hour),
            fx("3", "Beitar Jerusalem", "Ashdod", now + 48 * hour),
            fx("4", "Beitar Jerusalem", "Netanya", now - hour, MatchStatusState.IN)
        )
        val result = AutoReminders.fixtureCandidates(list, setOf("beitar jerusalem"), now)
        assertEquals(listOf("fix_1"), result.map { it.streamId })
        assertEquals("Beitar Jerusalem - Maccabi Haifa", result.first().title)
    }

    @Test
    fun keywordsNormalizeQuotesAndCase() {
        assertEquals(listOf("ביתר", "derby"), AutoReminders.parseKeywords("בית\"ר, Derby ,, a"))
        assertEquals("ביתר ירושלים", AutoReminders.normalize("בית״ר   ירושלים"))
    }

    @Test
    fun keywordCandidatesPreferFavouritesAndDedupeSameProgramme() {
        val epg = mapOf(
            "a" to listOf(prog("a", "דרבי ירושלים", now + 2 * hour), prog("a", "חדשות", now + hour)),
            "b" to listOf(prog("b", "דרבי ירושלים", now + 2 * hour)),
            "c" to listOf(prog("c", "Derby old", now - hour))
        )
        val chans = listOf(ch("a", "ערוץ א"), ch("b", "ערוץ ב"), ch("c", "ערוץ ג"))
        val result = AutoReminders.keywordCandidates(epg, chans, listOf("דרבי", "derby"), now, favoriteStreamIds = setOf("b"))
        assertEquals(1, result.size)
        assertEquals("b", result.first().streamId)
    }

    @Test
    fun newOnlySkipsSeenAndScheduled() {
        val a = AutoReminders.Candidate("x", "c", "t", now + hour)
        val b = AutoReminders.Candidate("y", "c", "t", now + hour)
        val c = AutoReminders.Candidate("z", "c", "t", now + hour)
        val result = AutoReminders.newOnly(listOf(a, b, c), seen = setOf(a.key), scheduled = setOf(b.key))
        assertEquals(listOf(c), result)
        assertTrue(c.key.endsWith("::${now + hour}"))
    }

    @Test
    fun sameProgrammeOnAnotherChannelIsNotSetAgain() {
        val start = now + hour
        val onOtherFeed = AutoReminders.Candidate("b", "ערוץ ב", "דרבי ירושלים", start)
        val seen = AutoReminders.seenKeys("a", "ערוץ א", "דרבי   ירושלים", start).toSet()
        assertTrue("a::$start" in seen)
        // Set on channel a, then cancelled: stays cancelled.
        assertEquals(emptyList<AutoReminders.Candidate>(), AutoReminders.newOnly(listOf(onOtherFeed), seen, emptySet()))
        // Still scheduled on channel a (also one set by an older version, with no programme key).
        val existing = com.example.data.local.ScheduledReminderRecord("a::$start", "a", "ערוץ א", "דרבי ירושלים", start)
        assertEquals(
            emptyList<AutoReminders.Candidate>(),
            AutoReminders.newOnly(listOf(onOtherFeed), setOf("a::$start"), setOf("a::$start"), listOf(existing))
        )
        // Another programme, or another airing, is new.
        val rerun = onOtherFeed.copy(startMs = start + 5 * hour)
        val other = onOtherFeed.copy(title = "דרבי תל אביב")
        assertEquals(listOf(rerun, other), AutoReminders.newOnly(listOf(rerun, other), seen, setOf("a::$start"), listOf(existing)))
    }
}

/** The Israeli league comes from TheSportsDB in the background and from Highlightly in the hub. */
class MatchReminderDedupeTest {
    private val now = 1_800_000_000_000L
    private val kickoff = now + 3 * 3_600_000L
    private val followed = setOf("beitar jerusalem", "hapoel beer sheva")

    private fun fx(id: String, home: String, away: String, start: Long = kickoff) = FootballFixture(
        eventId = id, leagueSlug = "isr.1", leagueNameHe = "ליגת העל", homeTeam = home, awayTeam = away,
        homeLogo = "", awayLogo = "", homeScore = "", awayScore = "", statusState = MatchStatusState.PRE,
        statusDetail = "", kickoffMs = start
    )

    private fun candidates(vararg f: FootballFixture) = AutoReminders.fixtureCandidates(f.toList(), followed, now)

    private fun AutoReminders.Candidate.record() =
        com.example.data.local.ScheduledReminderRecord(key, streamId, channelName, title, startMs)

    private val tsdb = fx("tsdb_1", "Hapoel Be'er Sheva", "Beitar Jerusalem")
    private val highlightly = fx("hl_9", "Hapoel Beer Sheva", "Beitar Jerusalem FC", kickoff + 5 * 60_000L)

    @Test
    fun matchFromAnotherSourceIsNotRemindedTwice() {
        val set = candidates(tsdb).single()
        val again = candidates(highlightly)
        assertEquals(1, again.size)
        assertEquals(emptyList<Any>(), AutoReminders.newOnly(again, setOf(set.key), setOf(set.key), listOf(set.record())))
        // Cancelled by the viewer: the other source does not bring it back.
        val seen = AutoReminders.seenKeys(set.streamId, set.channelName, set.title, set.startMs).toSet()
        assertEquals(emptyList<Any>(), AutoReminders.newOnly(again, seen, emptySet()))
        // Both sources in one list.
        assertEquals(1, AutoReminders.newOnly(candidates(tsdb, highlightly), emptySet(), emptySet()).size)
    }

    @Test
    fun differentMatchesAtTheSameTimeStaySeparate() {
        val a = fx("tsdb_1", "Hapoel Beer Sheva", "Maccabi Haifa")
        val b = fx("tsdb_2", "Beitar Jerusalem", "Hapoel Haifa")
        assertEquals(2, AutoReminders.newOnly(candidates(a, b), emptySet(), emptySet()).size)
        // One team in common but the other two are different known clubs, or another kickoff.
        val set = candidates(a).single()
        val otherAway = candidates(fx("hl_3", "Hapoel Beer Sheva", "Beitar Jerusalem"))
        val later = candidates(fx("hl_4", "Hapoel Beer Sheva", "Maccabi Haifa", kickoff + 30 * 3_600_000L).copy(leagueNameHe = "גביע"))
        assertEquals(1, AutoReminders.newOnly(otherAway, setOf(set.key), setOf(set.key), listOf(set.record())).size)
        assertEquals(1, AutoReminders.newOnly(later, setOf(set.key), setOf(set.key), listOf(set.record())).size)
    }

    @Test
    fun unknownSpellingOfOneTeamStillMatches() {
        val set = candidates(fx("tsdb_1", "Beitar Jerusalem", "Ironi Modiin")).single()
        val again = candidates(fx("hl_1", "Beitar Jerusalem", "Ironi Modi'in Maccabim"))
        assertEquals(emptyList<Any>(), AutoReminders.newOnly(again, emptySet(), emptySet(), listOf(set.record())))
    }

    @Test
    fun sourcesThatDisagreeOnTheKickoffGiveOneReminder() {
        val set = candidates(highlightly).single()
        val again = candidates(tsdb.copy(kickoffMs = kickoff - 3_600_000L))
        assertEquals(emptyList<Any>(), AutoReminders.newOnly(again, setOf(set.key), setOf(set.key), listOf(set.record())))
    }

    @Test
    fun cancelledMatchDoesNotComeBackFromASourceWithAPlaceholderKickoff() {
        val hl = candidates(highlightly.copy(kickoffMs = kickoff)).single()
        val seen = AutoReminders.cancelledKeys(hl.streamId, hl.channelName, hl.title, hl.startMs).toSet()
        val tsdbLater = candidates(tsdb.copy(kickoffMs = kickoff + 30 * 60_000L))
        assertEquals(1, tsdbLater.size)
        assertEquals(emptyList<Any>(), AutoReminders.newOnly(tsdbLater, seen, emptySet()))
        val other = candidates(fx("tsdb_2", "Beitar Jerusalem", "Maccabi Haifa", kickoff + 30 * 60_000L))
        assertEquals(other, AutoReminders.newOnly(other, seen, emptySet()))
    }

    @Test
    fun hubBellShowsAReminderSetFromTheOtherSource() {
        val record = candidates(tsdb).single().record()
        val other = fx("hl_5", "Beitar Jerusalem", "Maccabi Haifa", kickoff + 86_400_000L)
        val keys = AutoReminders.keysWithMatchAliases(setOf(record.key), listOf(record), listOf(highlightly, other))
        assertEquals(setOf(record.key, "fix_hl_9::${highlightly.kickoffMs}"), keys)
    }
}

/** Postponed, cancelled and moved matches. */
class MatchChangesTest {
    private val now = 1_800_000_000_000L
    private val hour = 3_600_000L
    private val kickoff = now + 3 * hour

    private fun fx(
        id: String, start: Long = kickoff, state: MatchStatusState = MatchStatusState.PRE, off: Boolean = false,
        home: String = "Beitar Jerusalem", away: String = "Maccabi Haifa"
    ) = FootballFixture(
        eventId = id, leagueSlug = "isr.1", leagueNameHe = "ליגת העל", homeTeam = home, awayTeam = away,
        homeLogo = "", awayLogo = "", homeScore = "", awayScore = "", statusState = state,
        statusDetail = "", kickoffMs = start, calledOff = off
    )

    private fun record(id: String, start: Long = kickoff) = com.example.data.local.ScheduledReminderRecord(
        "fix_$id::$start", "fix_$id", "ליגת העל", "Beitar Jerusalem - Maccabi Haifa", start
    )

    private fun change(r: com.example.data.local.ScheduledReminderRecord, vararg fresh: FootballFixture, at: Long = now) =
        AutoReminders.matchChanges(listOf(r), fresh.toList(), at).singleOrNull()

    @Test
    fun postponedMatchCancelsItsReminder() {
        val off = change(record("1"), fx("1", state = MatchStatusState.POST, off = true))
        assertEquals("fix_1::$kickoff", off?.record?.key)
        assertEquals(null, off?.to)
        // Known only from the other source.
        assertTrue(change(record("tsdb_1"), fx("hl_2", state = MatchStatusState.POST, off = true)) != null)
    }

    @Test
    fun missingLiveOrFinishedMatchChangesNothing() {
        assertEquals(null, change(record("1")))
        assertEquals(null, change(record("1"), fx("2", home = "Hapoel Haifa", away = "Bnei Sakhnin", state = MatchStatusState.POST, off = true)))
        assertEquals(null, change(record("1"), fx("1")))
        assertEquals(null, change(record("1"), fx("1", start = now - hour, state = MatchStatusState.IN)))
        assertEquals(null, change(record("1"), fx("1", start = now - 2 * hour, state = MatchStatusState.POST)))
    }

    @Test
    fun newKickoffMovesTheReminder() {
        assertEquals("fix_1::${kickoff + hour}", change(record("1"), fx("1", start = kickoff + hour))?.to?.key)
        // Highlightly has the new time under its own id; TheSportsDB is not trusted for that.
        assertEquals("fix_hl_2::${kickoff + hour}", change(record("tsdb_1"), fx("hl_2", start = kickoff + hour))?.to?.key)
        assertEquals(null, change(record("hl_2"), fx("tsdb_1", start = kickoff + hour)))
        // Postponed, and already listed at the new date.
        val both = change(record("hl_1"), fx("hl_1", state = MatchStatusState.POST, off = true), fx("hl_2", start = kickoff + 24 * hour))
        assertEquals("fix_hl_2::${kickoff + 24 * hour}", both?.to?.key)
    }

    @Test
    fun reminderThatRangFollowsOnlyARealDelay() {
        val afterRing = kickoff - 2 * 60_000L
        assertEquals(null, change(record("1"), fx("1", start = kickoff + 5 * 60_000L), at = afterRing))
        assertTrue(change(record("1"), fx("1", start = kickoff + hour), at = afterRing)?.to != null)
    }

    @Test
    fun matchTheViewerCancelledStaysCancelledWhenItMoves() {
        val moved = AutoReminders.fixtureCandidates(listOf(fx("1", start = kickoff + hour)), setOf("beitar jerusalem"), now)
        val r = record("1")
        val cancelled = AutoReminders.cancelledKeys(r.streamId, r.channelName, r.programTitle, r.startTimeMs).toSet()
        assertEquals(emptyList<Any>(), AutoReminders.newOnly(moved, cancelled, emptySet()))
        // Dropped only because it was postponed: the new date is reminded again.
        val dropped = AutoReminders.seenKeys(r.streamId, r.channelName, r.programTitle, r.startTimeMs).toSet()
        assertEquals(moved, AutoReminders.newOnly(moved, dropped, emptySet()))
        // Not yet moved: the old time is still scheduled, so no second reminder beside it.
        assertEquals(emptyList<Any>(), AutoReminders.newOnly(moved, emptySet(), setOf(r.key), listOf(r)))
    }

    @Test
    fun sharedReminderGoneFromTheCloudWasCancelledElsewhere() {
        val synced = setOf("fix_1::1")
        fun check(vararg cloud: String) = AutoReminders.cancelledElsewhere("fix_1::1", "fix_1::2", synced, cloud.toSet(), startMs = 1L, nowMs = 0L)
        assertTrue(check("some_favourite"))
        assertEquals(false, check("some_favourite", "rm::fix_1::1"))
        assertEquals(false, check("some_favourite", "rm::fix_1::2")) // moved there already
        assertEquals(false, check()) // not loaded
        assertEquals(false, AutoReminders.cancelledElsewhere("fix_1::1", "fix_1::2", emptySet(), setOf("some_favourite"), 1L, 0L))
        // The old start has passed: the entry was probably just tidied up.
        assertEquals(false, AutoReminders.cancelledElsewhere("fix_1::1", "fix_1::2", synced, setOf("some_favourite"), 1L, 2L))
    }
}

class M3uKeyMigrationTest {
    @Test
    fun mapsOnlyLegacyKeysWhoseLinkIsStillListed() {
        val plan = M3uKeyMigration.plan(
            saved = listOf("m3u_3" to "http://h/live/u/p/9.ts", "m3u_4" to "http://gone", "m3u_s9" to "http://h/live/u/p/9.ts"),
            newKeyByUrl = mapOf("http://h/live/u/p/9.ts" to "m3u_s9")
        )
        assertEquals(mapOf("m3u_3" to "m3u_s9"), plan)
    }
}
