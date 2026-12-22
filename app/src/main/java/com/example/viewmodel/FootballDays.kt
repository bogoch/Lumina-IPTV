package com.example.viewmodel

import com.example.data.football.FootballFixture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The football hub's day tab and its matches, and beside them today's matches, which the goal check
 * and the home card follow whatever day the hub was left on. Used from the main thread.
 */
internal class FootballDays {
    private val _selectedDay = MutableStateFlow(0)
    val selectedDay: StateFlow<Int> = _selectedDay.asStateFlow()

    private val _shown = MutableStateFlow<List<FootballFixture>>(emptyList())
    /** The matches of the hub's selected day. */
    val shown: StateFlow<List<FootballFixture>> = _shown.asStateFlow()

    private val _today = MutableStateFlow<List<FootballFixture>>(emptyList())
    val today: StateFlow<List<FootballFixture>> = _today.asStateFlow()

    /** Moves the tab. The previous day's matches leave at once: today's are known, others load. */
    fun select(dayOffset: Int) {
        if (dayOffset == _selectedDay.value) return
        _selectedDay.value = dayOffset
        _shown.value = if (dayOffset == 0) _today.value else emptyList()
    }

    /**
     * A finished load. The hub takes it only when its day is still the selected one: another tab
     * may have been pressed meanwhile, and today is also loaded in the background.
     */
    fun publish(dayOffset: Int, fixtures: List<FootballFixture>) {
        if (dayOffset == 0) _today.value = fixtures
        if (dayOffset == _selectedDay.value) _shown.value = fixtures
    }
}
