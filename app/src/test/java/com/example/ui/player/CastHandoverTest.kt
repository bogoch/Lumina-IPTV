package com.example.ui.player

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CastHandoverTest {

    private val cast = CastHandover()

    @Test
    fun theNextEpisodeCardGoesAwayWhenCastingStarts_andComesBackAfter() {
        // As in the player: a value derived from state, so the countdown is cancelled.
        val card by derivedStateOf { isNextEpisodeDue(cast.isActive, ended = false, positionMs = 2_990_000L, durationMs = 3_000_000L) }
        assertTrue(card)
        cast.isActive = true
        assertFalse(card)
        assertFalse(isNextEpisodeDue(isCasting = true, ended = true, positionMs = 0L, durationMs = 0L))
        cast.isActive = false
        assertTrue(card)
    }
}
