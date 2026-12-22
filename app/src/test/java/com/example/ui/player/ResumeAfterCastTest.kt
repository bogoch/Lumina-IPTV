package com.example.ui.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.MediaContentType
import com.example.viewmodel.PlaybackRequest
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
class ResumeAfterCastTest {

    private val player = ExoPlayer.Builder(ApplicationProvider.getApplicationContext<Context>()).build().apply {
        setMediaItem(MediaItem.fromUri("http://provider.test/movie/u/p/1.mp4"))
        prepare()
        seekTo(600_000L)
        pause()
        stop()
    }

    @After
    fun release() = player.release()

    @Test
    fun aStoppedFilmLoadsAgainWhereTheChromecastWas() {
        assertEquals(Player.STATE_IDLE, player.playbackState)
        player.resumeAfterCast(isLive = false, castPositionMs = 1_500_000L)
        assertEquals(Player.STATE_BUFFERING, player.playbackState)
        assertEquals(1_500_000L, player.currentPosition)
    }

    @Test
    fun liveGoesBackToTheLiveEdge() {
        player.resumeAfterCast(isLive = true, castPositionMs = 1_500_000L)
        assertEquals(Player.STATE_BUFFERING, player.playbackState)
        assertEquals(0L, player.currentPosition)
    }

    @Test
    fun sentToTv_closesOnlyWhatWasSent() {
        val sent = PlaybackRequest("p", "7", MediaContentType.EPISODE, "פרק", "", "", "http://a")
        assertTrue(sent.isSameItemAs(sent.copy(title = "פרק 7", startPositionMs = 5L)))
        assertFalse(sent.isSameItemAs(sent.copy(itemKey = "8")))
        assertFalse(sent.isSameItemAs(sent.copy(playlistId = "q")))
        assertFalse(sent.isSameItemAs(null))
    }
}
