package com.example.ui.player

import android.content.Context
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CastHandoverTest {

    private val player = ExoPlayer.Builder(ApplicationProvider.getApplicationContext<Context>()).build().apply {
        setMediaItem(MediaItem.fromUri("http://provider.test/movie/u/p/1.mp4"))
        prepare()
        seekTo(600_000L)
    }
    private var remoteStops = 0
    private val cast = CastHandover(player) { remoteStops++ }

    @After
    fun release() = player.release()

    @Test
    fun castingToASecondDeviceGoesOnFromTheFirst() {
        assertEquals(600_000L, cast.currentPositionMs())
        cast.start()
        assertEquals(Player.STATE_IDLE, player.playbackState)
        assertEquals(600_000L, cast.currentPositionMs())
        cast.positionMs = 3_600_000L // the Chromecast played on
        assertEquals(3_600_000L, cast.currentPositionMs())
        cast.start()
        assertEquals(3_600_000L, cast.currentPositionMs())
    }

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

    @Test
    fun aSeekHereMovesTheChromecastOnce() {
        val sent = mutableListOf<Long>()
        cast.seekTo(700_000L) // not casting: only the player here
        cast.start()
        cast.sync({ 710_000L }, { sent += it })
        assertEquals(710_000L, cast.currentPositionMs())
        cast.seekTo(900_000L)
        cast.seekTo(1_000_000L)
        // The Chromecast hasn't moved yet: its old position doesn't undo the seek.
        cast.sync({ 711_000L }, { sent += it })
        assertEquals(1_000_000L, cast.currentPositionMs())
        cast.sync({ 1_001_000L }, { sent += it })
        assertEquals(1_001_000L, cast.currentPositionMs())
        assertEquals(listOf(1_000_000L), sent)
    }

    @Test
    fun takingBackStopsTheChromecastOnce_andOnlyWhenCasting() {
        cast.takeBack()
        cast.stopWithPlayer()
        assertEquals("another cast is left alone", 0, remoteStops)
        cast.start()
        cast.takeBack()
        cast.takeBack()
        assertEquals(1, remoteStops)
        assertFalse(cast.isActive)
        assertFalse(player.playWhenReady)
    }

    @Test
    fun closingWhileCastingKeepsTheChromecastPositionForTheSave() {
        cast.start()
        cast.positionMs = 3_600_000L
        cast.stopWithPlayer()
        assertEquals(1, remoteStops)
        assertEquals(3_600_000L, cast.currentPositionMs())
        assertFalse(player.playWhenReady)
    }
}
