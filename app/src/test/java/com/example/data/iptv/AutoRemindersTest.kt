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
    fun supersededFindsAutoReminderWhoseStartMoved() {
        val old = com.example.data.local.ScheduledReminderRecord("fix_1::${now + hour}", "fix_1", "ליגה", "A - B", now + hour)
        val manual = com.example.data.local.ScheduledReminderRecord("fix_2::${now + hour}", "fix_2", "ליגה", "C - D", now + hour)
        val moved = AutoReminders.Candidate("fix_1", "ליגה", "A - B", now + 2 * hour)
        val manualMoved = AutoReminders.Candidate("fix_2", "ליגה", "C - D", now + 2 * hour)
        val result = AutoReminders.superseded(listOf(moved, manualMoved), listOf(old, manual), autoSet = setOf(old.key))
        assertEquals(listOf(old.key), result)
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
        val seen = AutoReminders.seenKeys("a", "דרבי   ירושלים", start).toSet()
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
