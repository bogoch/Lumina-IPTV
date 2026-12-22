package com.example.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentSearchesTest {
    private fun after(vararg queries: String) = queries.fold(emptyList<String>()) { list, q -> RecentSearches.add(list, q) }

    @Test
    fun newestFirst_sixAtMost() {
        assertEquals(listOf("q7", "q6", "q5", "q4", "q3", "q2"), after("q1", "q2", "q3", "q4", "q5", "q6", "q7"))
    }

    @Test
    fun theSameSearchIsKeptOnce_asTypedLast() {
        assertEquals(listOf("the bear", "ספורט 5"), after("The Bear", " ספורט   5 ", "the bear "))
    }

    @Test
    fun tooShortToSearchIsNotKept() {
        assertEquals(listOf("כאן"), after("כאן", " a ", ""))
    }

    @Test
    fun savedAndReadBack() {
        val list = after("a\nb", "Real Madrid - ברצלונה", "10,5|x")
        assertEquals(listOf("10,5|x", "Real Madrid - ברצלונה", "a b"), RecentSearches.decode(RecentSearches.encode(list)))
        assertEquals(emptyList<String>(), RecentSearches.decode(null))
        assertEquals(emptyList<String>(), RecentSearches.decode(""))
    }
}
