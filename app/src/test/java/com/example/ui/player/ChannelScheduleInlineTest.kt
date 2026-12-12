package com.example.ui.player

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.ui.components.LocalIsTvMode
import com.example.ui.screens.ChannelScheduleDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The schedule inside the player is drawn in the player's own window (a dialog window over
 * the video made it flicker on TV boxes) and the remote starts on the programme on now.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ChannelScheduleInlineTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val now = System.currentTimeMillis()
    private val channel = CachedChannelEntity("u10", "p", "10", 10, "ערוץ 10", "חדשות", "", "", "c10")
    private fun prog(title: String, startMin: Int, endMin: Int) =
        CachedEpgEntity(
            playlistId = "p", channelEpgId = "c10", title = title, description = "",
            startTimeMs = now + startMin * 60_000L, endTimeMs = now + endMin * 60_000L
        )
    private val programs = listOf(
        prog("לפני", -120, -60),
        prog("עכשיו בשידור", -30, 30),
        prog("אחר כך", 30, 90)
    )

    @Test
    fun inlineOnTv_isInTheSameWindow_andFocusStartsOnTheProgrammeOnNow() {
        var dismissed = 0
        composeRule.setContent {
            CompositionLocalProvider(LocalIsTvMode provides true) {
                ChannelScheduleDialog(
                    channel = channel,
                    programs = programs,
                    scheduledReminderKeys = emptySet(),
                    onPlayLive = {},
                    onPlayCatchup = {},
                    onToggleReminder = {},
                    onDismiss = { dismissed++ },
                    inline = true
                )
            }
        }
        composeRule.waitForIdle()
        // Only one compose root: no separate dialog window was opened.
        assertEquals(1, composeRule.onAllNodes(isRoot()).fetchSemanticsNodes().size)
        composeRule.onNode(isFocused()).assert(hasText("עכשיו בשידור", substring = true))

        composeRule.onNodeWithTag("close_channel_schedule_button").performClick()
        assertEquals(1, dismissed)
    }
}
