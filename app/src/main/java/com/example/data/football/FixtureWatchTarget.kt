package com.example.data.football

import com.example.data.local.CachedChannelEntity

/**
 * The channel the stats drawer may offer to switch to for the match it is showing. Only filled
 * when the EPG confirms the match on a channel, so the button never leads to a random channel.
 */
data class FixtureWatchTarget(
    val eventId: String,
    val channel: CachedChannelEntity,
    /** The full lookup, so switching keeps the same backups as the other "watch" buttons. */
    val resolution: MatchStreamResolution,
    val labelHe: String
)

object FixtureWatchTargets {

    /**
     * Picks the channel to offer for [resolution], or null when there is nothing to offer: no
     * EPG-confirmed channel, or the viewer is already on one of the confirmed channels.
     */
    fun from(resolution: MatchStreamResolution?, currentChannelId: String?): FixtureWatchTarget? {
        val direct = resolution?.directMatch ?: return null
        val confirmed = resolution.candidates.filter { it.isExactEpgMatch }.map { it.channel.streamId }
        if (currentChannelId != null && (currentChannelId == direct.channel.streamId || currentChannelId in confirmed)) {
            return null
        }
        return FixtureWatchTarget(
            eventId = resolution.fixture.eventId,
            channel = direct.channel,
            resolution = resolution,
            labelHe = resolution.exactBroadcasterLabelHe.ifBlank { direct.channel.name }
        )
    }
}
