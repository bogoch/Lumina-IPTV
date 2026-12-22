package com.example.data.local

/** The last searches that led to a result, newest first. Kept on this device only. */
object RecentSearches {
    const val MAX = 6

    /** Shorter than this, the search screen doesn't search. */
    private const val MIN_LENGTH = 2

    private val SPACES = Regex("\\s+")

    /** [query] put first; the same words in other letter case or spacing are not kept twice. */
    fun add(recent: List<String>, query: String): List<String> {
        val clean = query.trim().replace(SPACES, " ")
        if (clean.length < MIN_LENGTH) return recent
        return (listOf(clean) + recent.filterNot { it.equals(clean, ignoreCase = true) }).take(MAX)
    }

    // A query has no line breaks (see [add]), so they separate the saved ones.
    fun encode(recent: List<String>): String = recent.joinToString("\n")

    fun decode(raw: String?): List<String> = raw.orEmpty().split("\n").filter { it.isNotBlank() }.take(MAX)
}
