package com.example.ui.player

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** An automatic retry of a dropped live stream respects a pause and the app being in the background. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LiveRetryPauseTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var player: ExoPlayer

    @Before
    fun createPlayer() {
        player = ExoPlayer.Builder(ApplicationProvider.getApplicationContext()).build()
        player.setMediaItem(MediaItem.fromUri("http://localhost/live.ts"))
    }

    @After
    fun releasePlayer() = player.release()

    @Test
    fun retryLoadsAgainWithoutUndoingAPause() {
        player.playWhenReady = false
        player.rejoinLive()
        assertEquals(Player.STATE_BUFFERING, player.playbackState)
        assertFalse(player.playWhenReady)
    }

    @Test
    fun retryKeepsPlayingWhenTheViewerWasWatching() {
        player.playWhenReady = true
        player.rejoinLive()
        assertTrue(player.playWhenReady)
    }

    @Test
    fun retryInTheBackgroundStaysSilentUntilTheAppIsBack() {
        val owner = object : LifecycleOwner {
            val registry = LifecycleRegistry(this)
            override val lifecycle: Lifecycle get() = registry
        }
        composeRule.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                PauseWhenBackgrounded(players = listOf(player), isLive = true)
            }
        }
        composeRule.runOnIdle {
            player.playWhenReady = true
            owner.registry.currentState = Lifecycle.State.CREATED // Home
            player.rejoinLive()
            assertFalse(player.playWhenReady)
            owner.registry.currentState = Lifecycle.State.RESUMED
            assertTrue(player.playWhenReady)
        }
    }

    @Test
    fun aLoadingOrReconnectingStreamCanBePaused() {
        player.playWhenReady = true
        player.togglePlay(hasError = false) // idle: a retry is waiting its turn
        assertFalse(player.playWhenReady)
        player.togglePlay(hasError = false)
        assertTrue(player.playWhenReady)
        player.prepare()
        assertEquals(Player.STATE_BUFFERING, player.playbackState)
        player.togglePlay(hasError = false)
        assertFalse(player.playWhenReady)
    }

    @Test
    fun withAnErrorOnScreenTheButtonAsksToPlay() {
        player.playWhenReady = true
        player.togglePlay(hasError = true)
        assertTrue(player.playWhenReady)
    }

    @Test
    fun onlyTheAudiblePlayerOnAPhoneFollowsAudioFocus() {
        assertTrue(handlesAudioFocus(isTv = false, isAudible = true))
        assertFalse(handlesAudioFocus(isTv = false, isAudible = false))
        assertFalse(handlesAudioFocus(isTv = true, isAudible = true))
    }

    @Test
    fun aRetryWaitsWhileACallHoldsTheSound() = kotlinx.coroutines.test.runTest {
        var reason = Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS
        val silenced = object : androidx.media3.common.ForwardingPlayer(player) {
            override fun getPlaybackSuppressionReason(): Int = reason
        }
        var waited = false
        val job = launch { silenced.awaitNotSilenced(); waited = true }
        advanceTimeBy(60_000L)
        assertFalse(waited)
        reason = Player.PLAYBACK_SUPPRESSION_REASON_NONE
        advanceTimeBy(1_000L)
        assertTrue(waited)
        job.join()
    }

    @Test
    fun automaticFailoverKeepsAPauseButAChosenChannelPlays() {
        assertFalse(StreamErrorPolicy.playAfterLoad(isAutoFailover = true, wasPlaying = false))
        assertTrue(StreamErrorPolicy.playAfterLoad(isAutoFailover = true, wasPlaying = true))
        assertTrue(StreamErrorPolicy.playAfterLoad(isAutoFailover = false, wasPlaying = false))
    }
}
