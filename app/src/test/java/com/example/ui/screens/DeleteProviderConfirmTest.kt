package com.example.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.cloud.PlaylistProfile
import com.example.data.iptv.SyncProgress
import com.example.data.local.AutoSyncInterval
import com.example.data.local.DisplayModePreference
import com.example.ui.components.LocalIsTvMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class DeleteProviderConfirmTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val provider = PlaylistProfile(id = "p1", name = "הספק שלי", active = true)
    private val deleted = mutableListOf<String>()

    private var signedOut = 0

    private fun showSettings(isTv: Boolean, category: SettingsCategory = SettingsCategory.PROVIDERS) {
        composeRule.setContent {
            CompositionLocalProvider(LocalIsTvMode provides isTv) {
                SettingsScreen(
                    userEmail = "", userDisplayName = "", playlists = listOf(provider), activePlaylist = provider,
                    accountInfo = null, syncProgress = SyncProgress(), displayModePref = DisplayModePreference.AUTO,
                    isHardwareTv = isTv, cleanChannelNames = true, autoSyncInterval = AutoSyncInterval.DAILY,
                    autoSyncWifiOnly = true, lastLocalSyncMs = 0, pinnedCategoriesCount = 0, hiddenCategoriesCount = 0,
                    channelCount = 0, vodCount = 0, seriesCount = 0, onAddProvider = {}, onEditProvider = {},
                    onSelectProvider = {}, onDeleteProvider = { deleted += it.id }, onSyncNow = {}, onRefreshEpg = {},
                    onChangeDisplayMode = {}, onToggleCleanChannelNames = {}, onChangeAutoSyncInterval = {},
                    onToggleAutoSyncWifiOnly = {}, onOpenCategoryManager = {}, onSignOut = { signedOut++ },
                    initialCategory = category
                )
            }
        }
    }

    private fun pressBin(isTv: Boolean) {
        showSettings(isTv)
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasContentDescription("מחק ספק"))
        composeRule.onNodeWithContentDescription("מחק ספק").performClick()
    }

    private fun pressSignOut(isTv: Boolean) {
        showSettings(isTv, SettingsCategory.ACCOUNT)
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("sign_out_button"))
        composeRule.onNodeWithTag("sign_out_button").performClick()
    }

    @Test
    fun signOutOnlyAsks() {
        pressSignOut(isTv = false)
        assertEquals(0, signedOut)
        composeRule.onNodeWithTag("sign_out_confirm").performClick()
        assertEquals(1, signedOut)
        composeRule.onNodeWithTag("sign_out_confirm").assertDoesNotExist()
    }

    @Test
    fun onTvSignOutStartsOnCancel() {
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        pressSignOut(isTv = true)
        composeRule.onNodeWithTag("sign_out_cancel").assertIsFocused()
        composeRule.onNodeWithTag("sign_out_cancel").performClick()
        assertEquals(0, signedOut)
        composeRule.onNodeWithTag("sign_out_cancel").assertDoesNotExist()
    }

    @Test
    fun theBinOnlyAsks() {
        pressBin(isTv = false)
        assertEquals(emptyList<String>(), deleted)
        composeRule.onNodeWithTag("delete_provider_confirm").performClick()
        assertEquals(listOf("p1"), deleted)
        composeRule.onNodeWithTag("delete_provider_confirm").assertDoesNotExist()
    }

    @Test
    fun onTvTheFocusIsOnCancel() {
        // A remote, not a finger: buttons take the focus only then.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        pressBin(isTv = true)
        composeRule.onNodeWithTag("delete_provider_cancel").assertIsFocused()
        composeRule.onNodeWithTag("delete_provider_cancel").performClick()
        assertEquals(emptyList<String>(), deleted)
        composeRule.onNodeWithTag("delete_provider_cancel").assertDoesNotExist()
    }
}
