package com.example.viewmodel

import com.example.data.football.FootballApiClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Calls [load] every [intervalMs] while [watching]. When nobody collects the alerts ([viewers] is
 * 0: the app is stopped) it waits, and loads as soon as the app is back, so the scores that the
 * next goal is compared with are fresh. [load] must not wait for the answer: a slow or hung
 * request then never delays the next check (see [NewestAnswer]).
 */
internal suspend fun pollGoals(intervalMs: Long, viewers: Flow<Int>, watching: () -> Boolean, load: () -> Unit) {
    while (watching()) {
        delay(intervalMs)
        viewers.first { it > 0 }
        load()
    }
}

/**
 * Loads of the same thing may overlap on a slow network. An answer to an earlier request that
 * arrives after a later one's is old. Used from the main thread.
 */
internal class NewestAnswer {
    private var started = 0
    private var newest = 0

    /** Call when the load starts; the result goes to [isOld] and [accept] when it ends. */
    fun start(): Int = ++started

    fun isOld(request: Int): Boolean = request < newest

    /** An answer with a league missing does not make an earlier, complete one old: that one may hold a goal. */
    fun accept(request: Int, answer: FootballApiClient.ScoreboardDay?) {
        if (answer == null || answer.failed || answer.fixtures.isEmpty()) return
        newest = maxOf(newest, request)
    }
}
