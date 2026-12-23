package com.example.data.local

/**
 * Which channel the guide showed for a match, by its Hebrew name ("ספורט 1"). The stored guide keeps
 * only a few hours of the past, so without this a match from yesterday has no channel. Kept per
 * provider on this device only. Stored as one line per match, the latest last: "eventId<TAB>name".
 */
object MatchBroadcastMemory {
    const val MAX_MATCHES = 200

    fun decode(raw: String): Map<String, String> = raw.lineSequence()
        .map { it.split('\t') }
        .filter { it.size == 2 && it[0].isNotBlank() && it[1].isNotBlank() }
        .associate { it[0] to it[1] }

    fun encode(memory: Map<String, String>): String =
        memory.entries.joinToString("\n") { (id, name) -> "$id\t$name" }

    fun remember(memory: Map<String, String>, shown: Map<String, String>): Map<String, String> {
        val new = shown.mapValues { it.value.replace(Regex("[\t\r\n]+"), " ").trim() }
            .filter { it.value.isNotEmpty() && memory[it.key] != it.value }
        if (new.isEmpty()) return memory
        val all = (memory - new.keys) + new
        return all.entries.drop((all.size - MAX_MATCHES).coerceAtLeast(0)).associate { it.key to it.value }
    }
}
