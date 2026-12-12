package com.example.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.football.FixtureWatchTarget
import com.example.data.football.MatchStreamResolution
import com.example.data.local.CachedChannelEntity
import com.example.ui.components.LocalIsTvMode
import com.example.ui.player.PlayerMatchStatsDrawer
import com.example.ui.theme.LuminaTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders screens with sample data, at phone and TV sizes, into app/build/screenshots.
 * Run: ./gradlew :app:testDebugUnitTest --tests "com.example.screenshots.*"
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class MatchStatsScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Composable
    private fun Frame(isTv: Boolean, content: @Composable () -> Unit) {
        LuminaTheme {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalIsTvMode provides isTv
            ) {
                // Stand-in for the video behind the drawer.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF1E5B2E), Color(0xFF2F7A3E), Color(0xFF14361D))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) { content() }
            }
        }
    }

    /** Screen size comes from the test's @Config qualifiers. */
    private fun capture(name: String, content: @Composable () -> Unit) {
        composeRule.setContent(content)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Composable
    private fun Drawer(isPortrait: Boolean, tab: Int = 0, detected: Boolean = true, withWatchButton: Boolean = false) {
        Box(Modifier.fillMaxSize(), contentAlignment = if (isPortrait) Alignment.BottomCenter else Alignment.CenterEnd) {
            PlayerMatchStatsDrawer(
                isPortrait = isPortrait,
                liveFixtures = SampleFootball.fixtures,
                activeFixture = if (detected) SampleFootball.main else null,
                details = if (detected) SampleFootball.details else null,
                loading = false,
                antiSpoilerMode = false,
                onSelectFixture = {},
                onRefresh = {},
                onSwitchToParallelFixture = {},
                onAddParallelToMultiView = {},
                onClose = {},
                suggestedFixtureIds = if (detected) emptyList() else listOf("1"),
                initialTab = tab,
                watchTarget = if (withWatchButton) sampleWatchTarget() else null
            )
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun statsDrawer_tv() = capture("stats_drawer_tv") {
        Frame(isTv = true) { Drawer(isPortrait = false) }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun eventsDrawer_tv() = capture("events_drawer_tv") {
        Frame(isTv = true) { Drawer(isPortrait = false, tab = 1) }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun lineupsDrawer_tv() = capture("lineups_drawer_tv") {
        Frame(isTv = true) { Drawer(isPortrait = false, tab = 2) }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun pickerDrawer_tv() = capture("picker_drawer_tv") {
        Frame(isTv = true) { Drawer(isPortrait = false, detected = false) }
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun statsDrawer_phoneLandscape() = capture("stats_drawer_phone_landscape") {
        Frame(isTv = false) { Drawer(isPortrait = false) }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun statsDrawer_phonePortrait() = capture("stats_drawer_phone_portrait") {
        Frame(isTv = false) { Drawer(isPortrait = true) }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun eventsDrawer_phonePortrait() = capture("events_drawer_phone_portrait") {
        Frame(isTv = false) { Drawer(isPortrait = true, tab = 1) }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun lineupsDrawer_phonePortrait() = capture("lineups_drawer_phone_portrait") {
        Frame(isTv = false) { Drawer(isPortrait = true, tab = 2) }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun tableDrawer_tv() = capture("table_drawer_tv") {
        Frame(isTv = true) { Drawer(isPortrait = false, tab = 3) }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun tableDrawer_phonePortrait() = capture("table_drawer_phone_portrait") {
        Frame(isTv = false) { Drawer(isPortrait = true, tab = 3) }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun watchButton_tv() = capture("watch_button_tv") {
        Frame(isTv = true) { Drawer(isPortrait = false, withWatchButton = true) }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun watchButton_phonePortrait() = capture("watch_button_phone_portrait") {
        Frame(isTv = false) { Drawer(isPortrait = true, withWatchButton = true) }
    }

    private fun sampleWatchTarget(): FixtureWatchTarget {
        val channel = CachedChannelEntity(
            uid = "p_5", playlistId = "p", streamId = "5", number = 5, name = "Sport 5 HD",
            categoryName = "Sport", logoUrl = "", streamUrl = "", epgChannelId = ""
        )
        return FixtureWatchTarget(
            eventId = SampleFootball.main.eventId,
            channel = channel,
            resolution = MatchStreamResolution(SampleFootball.main, directMatch = null, candidates = emptyList()),
            labelHe = "ספורט 5"
        )
    }
}
