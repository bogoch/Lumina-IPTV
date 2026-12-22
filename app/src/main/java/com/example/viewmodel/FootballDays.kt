package com.example.viewmodel

import com.example.data.football.FootballFixture
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.Calendar

/**
 * The football hub's day tab and its matches, and beside them today's matches, which the goal check
 * and the home card follow whatever day the hub was left on. Used from the main thread.
 *
 * "Today" moves at midnight while the app is open, so each list keeps the date it was loaded on.
 */
internal class FootballDays(private val clock: () -> Long = System::currentTimeMillis) {
    private var shownDate: Int? = null
    private var todayDate: Int? = null

    /** Today's date, to be read when a load starts and given to [publish] when it ends. */
    fun date(): Int = Calendar.getInstance().apply { timeInMillis = clock() }
        .let { it.get(Calendar.YEAR) * 1000 + it.get(Calendar.DAY_OF_YEAR) }

    private val _selectedDay = MutableStateFlow(0)
    val selectedDay: StateFlow<Int> = _selectedDay.asStateFlow()

    private val _shown = MutableStateFlow<List<FootballFixture>>(emptyList())
    /** The matches of the hub's selected day. */
    val shown: StateFlow<List<FootballFixture>> = _shown.asStateFlow()

    private val _today = MutableStateFlow<List<FootballFixture>>(emptyList())
    val today: StateFlow<List<FootballFixture>> = _today.asStateFlow()

    /** The matches of the days ahead, as last looked up for "my teams". Only the reminder bells need them here. */
    private val upcoming = MutableStateFlow<List<FootballFixture>>(emptyList())

    /** Every match the hub or the home screen may show with its broadcaster. */
    val listed: Flow<List<FootballFixture>> = combine(shown, today) { shown, today ->
        (shown + today).distinctBy { it.eventId }
    }.distinctUntilChanged()

    /** Every match that may show a reminder bell. */
    val withBell: Flow<List<FootballFixture>> = combine(listed, upcoming) { listed, ahead ->
        (listed + ahead).distinctBy { it.eventId }
    }.distinctUntilChanged()

    fun publishUpcoming(fixtures: List<FootballFixture>) {
        upcoming.value = fixtures
    }

    /** Moves the tab. The previous day's matches leave at once: today's are known, others load. */
    fun select(dayOffset: Int) {
        dropOld()
        if (dayOffset == _selectedDay.value) return
        _selectedDay.value = dayOffset
        _shown.value = if (dayOffset == 0) _today.value else emptyList()
        shownDate = if (dayOffset == 0) todayDate else null
    }

    /** Empties lists loaded before midnight. True when there were any, so they should be loaded again. */
    fun dropOld(): Boolean {
        val now = date()
        val oldShown = shownDate.let { it != null && it != now }
        val oldToday = todayDate.let { it != null && it != now }
        if (oldShown) {
            _shown.value = emptyList()
            shownDate = null
        }
        if (oldToday) {
            _today.value = emptyList()
            todayDate = null
        }
        return oldShown || oldToday
    }

    /**
     * A finished load. The hub takes it only when its day is still the selected one: another tab
     * may have been pressed meanwhile, and today is also loaded in the background. [loadedOn] is
     * the [date] when the load began; one that crossed midnight is about the wrong day.
     */
    fun publish(dayOffset: Int, fixtures: List<FootballFixture>, loadedOn: Int = date()) {
        if (loadedOn != date()) return
        if (dayOffset == 0) {
            _today.value = fixtures
            todayDate = loadedOn
        }
        if (dayOffset == _selectedDay.value) {
            _shown.value = fixtures
            shownDate = loadedOn
        }
    }
}
