package com.example.data.local

/**
 * The channels the viewer picked by hand for a match, per league, the latest first. Kept per
 * provider on this device only. Stored as one line per league: "slug<TAB>id<TAB>id".
 */
object LeagueChannelMemory {
    const val PER_LEAGUE = 3

    fun decode(raw: String): Map<String, List<String>> = raw.lineSequence()
        .map { it.split('\t') }
        .filter { it.size > 1 && it[0].isNotBlank() }
        .associate { it[0] to it.drop(1).take(PER_LEAGUE) }

    fun encode(memory: Map<String, List<String>>): String =
        memory.entries.joinToString("\n") { (league, ids) -> (listOf(league) + ids).joinToString("\t") }

    fun remember(memory: Map<String, List<String>>, league: String, streamId: String): Map<String, List<String>> =
        memory + (league to (listOf(streamId) + memory[league].orEmpty()).distinct().take(PER_LEAGUE))
}
