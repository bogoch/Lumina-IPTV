package com.example.ui.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.cloud.MediaContentType
import com.example.data.local.CachedEpgEntity
import com.example.viewmodel.EpgNowNext
import com.example.viewmodel.PlaybackRequest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The player's now/next moves on by itself when a programme ends. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RememberNowNextTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun guideThatArrivesAfterTheChannelOpened_isShown() {
        // As in the app: one lookup function that reads the guide when called.
        var guide by mutableStateOf<Map<String, EpgNowNext>>(emptyMap())
        val find: (String) -> EpgNowNext = { guide[it] ?: EpgNowNext(null, null) }
        val request = PlaybackRequest("p", "1", MediaContentType.LIVE, "ערוץ", "", "", "")
        val now = System.currentTimeMillis()
        val film = CachedEpgEntity(
            playlistId = "p", channelEpgId = "1", title = "סרט", description = "", startTimeMs = now, endTimeMs = now + 3_600_000
        )
        var shown: String? = null
        composeRule.setContent { shown = rememberNowNext(request, find).current?.title }
        composeRule.waitForIdle()
        assertEquals(null, shown)
        guide = mapOf("1" to EpgNowNext(film, null))
        composeRule.waitForIdle()
        assertEquals("סרט", shown)
    }

    @Test
    fun movesToTheNextProgrammeWhenTheCurrentOneEnds() {
        val end = System.currentTimeMillis() + 1_500
        fun programme(title: String, start: Long, stop: Long) = CachedEpgEntity(
            playlistId = "p", channelEpgId = "c", title = title, description = "", startTimeMs = start, endTimeMs = stop
        )
        val news = programme("חדשות", end - 60_000, end)
        val film = programme("סרט", end, end + 60_000)
        val find: (String) -> EpgNowNext = {
            if (System.currentTimeMillis() < end) EpgNowNext(news, film) else EpgNowNext(film, null)
        }
        val request = PlaybackRequest("p", "1", MediaContentType.LIVE, "ערוץ", "", "", "")
        val seen = mutableListOf<String?>()
        composeRule.setContent { seen += rememberNowNext(request, find).current?.title }
        composeRule.waitForIdle()
        assertEquals("חדשות", seen.last())
        composeRule.waitUntil(10_000) {
            composeRule.mainClock.advanceTimeBy(500)
            seen.last() == "סרט"
        }
    }
}
