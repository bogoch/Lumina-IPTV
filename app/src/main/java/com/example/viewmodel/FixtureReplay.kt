package com.example.viewmodel

import com.example.data.football.FootballFixture
import com.example.data.football.MatchStreamResolution
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.data.football.homeNameHe
import com.example.data.football.awayNameHe

/** Choosing the archive channel and time range for "watch the match from kickoff". */
internal object FixtureReplay {
    /** Starts a little before kickoff so the whistle is not missed. */
    const val LEAD_IN_MS = 3L * 60_000L
    /** Two halves, half time, stoppage time and a bit of extra time. */
    const val REPLAY_LENGTH_MS = 135L * 60_000L

    /**
     * A channel whose guide confirms the match at kickoff and whose archive still reaches back to
     * it. Unconfirmed sports channels are never picked: the replay would show the wrong thing.
     */
    fun pickArchiveChannel(resolution: MatchStreamResolution, kickoffMs: Long, nowMs: Long): CachedChannelEntity? {
        val confirmed = listOfNotNull(resolution.directMatch) +
            resolution.candidates.filter { it.isExactEpgMatch }
        return confirmed
            .map { it.channel }
            .distinctBy { it.streamId }
            .firstOrNull { it.tvArchive && archiveReaches(it, kickoffMs, nowMs) }
    }

    /** Providers that don't say how long they keep are given one day. */
    fun archiveReaches(channel: CachedChannelEntity, kickoffMs: Long, nowMs: Long): Boolean {
        val days = channel.tvArchiveDurationDays.takeIf { it > 0 } ?: 1
        return kickoffMs - LEAD_IN_MS >= nowMs - days * 24L * 3_600_000L
    }

    fun replayProgram(playlistId: String, channel: CachedChannelEntity, fixture: FootballFixture): CachedEpgEntity {
        val start = fixture.kickoffMs - LEAD_IN_MS
        return CachedEpgEntity(
            playlistId = playlistId,
            channelEpgId = channel.epgChannelId,
            title = "${fixture.homeNameHe} - ${fixture.awayNameHe} (מההתחלה)",
            description = "",
            startTimeMs = start,
            endTimeMs = start + REPLAY_LENGTH_MS
        )
    }
}
