package com.example.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.viewmodel.EpgNowNext
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** On TV the focused channel row shows what the programme on now is about. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ChannelNowDescriptionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val now = System.currentTimeMillis()
    private val channel = CachedChannelEntity("u5", "p", "5", 5, "ספורט 5", "ספורט", "", "", "c5")
    private val current = CachedEpgEntity(
        playlistId = "p", channelEpgId = "c5", title = "ליגה ספרדית",
        description = "ריאל בטיס מארחת את ראסינג סנטנדר",
        startTimeMs = now - 30 * 60_000L, endTimeMs = now + 30 * 60_000L
    )

    @Test
    fun descriptionAppearsOnlyWhenTheRowHasFocus() {
        composeRule.setContent {
            CompositionLocalProvider(LocalIsTvMode provides true) {
                ChannelCard(
                    channel = channel,
                    nowNext = EpgNowNext(current, null),
                    isFavorite = false,
                    onClick = {},
                    onToggleFavorite = {},
                    modifier = Modifier.testTag("row")
                )
            }
        }
        composeRule.onNodeWithTag("channel_now_description_5", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("row").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("channel_now_description_5", useUnmergedTree = true).assertIsDisplayed()
    }
}
