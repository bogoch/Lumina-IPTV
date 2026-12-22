package com.example.data.local

/** A live channel the viewer hid on this device. [name] is what it was called when hidden. */
data class HiddenChannel(val streamId: String, val name: String) {
    internal fun encode(): String = "$streamId\t${name.replace('\t', ' ').replace('\n', ' ').trim()}"

    companion object {
        internal fun decode(raw: String): HiddenChannel? {
            val id = raw.substringBefore('\t')
            return if (id.isBlank()) null else HiddenChannel(id, raw.substringAfter('\t', "").ifBlank { id })
        }
    }
}

/** The channels hidden in one provider; [playlistId] is null when no provider is active. */
data class HiddenChannelSet(val playlistId: String?, val channels: List<HiddenChannel> = emptyList()) {
    private val ids: Set<String> = channels.mapTo(HashSet()) { it.streamId }

    operator fun contains(streamId: String): Boolean = streamId in ids

    /** For a channel that may come from another provider, where the same id is another channel. */
    fun hides(channel: CachedChannelEntity): Boolean = channel.playlistId == playlistId && channel.streamId in ids

    /** Whether [channel] is of this provider and not hidden. */
    fun shows(channel: CachedChannelEntity): Boolean = channel.playlistId == playlistId && channel.streamId !in ids

    /**
     * [all] (one provider's channels) without the hidden ones, or null while this set is still the
     * previous provider's: the right one is on its way, and until then nothing should be shown.
     */
    fun visible(all: List<CachedChannelEntity>): List<CachedChannelEntity>? = when {
        all.isEmpty() -> all
        all.first().playlistId != playlistId -> null
        ids.isEmpty() -> all
        else -> all.filter { it.streamId !in ids }
    }

    /** The hidden ones among [all] (one provider's channels). */
    fun hiddenOf(all: List<CachedChannelEntity>): List<CachedChannelEntity> =
        if (ids.isEmpty()) emptyList() else all.filter(::hides)
}
