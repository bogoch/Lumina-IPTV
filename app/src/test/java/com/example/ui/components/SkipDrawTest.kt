package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The screens under a full-screen player are not drawn, and come back as they were when it closes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SkipDrawTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun hiddenWhileCoveredAndBackAfter() {
        var covered by mutableStateOf(true)
        composeRule.setContent {
            Box(Modifier.testTag("outer").size(20.dp).background(Color.Black)) {
                Box(Modifier.size(20.dp).skipDrawWhen(covered).background(Color.Red))
            }
        }
        assertEquals(Color.Black, centrePixel())

        covered = false
        composeRule.waitForIdle()
        assertEquals(Color.Red, centrePixel())
    }

    private fun centrePixel(): Color {
        val map = composeRule.onNodeWithTag("outer").captureToImage().toPixelMap()
        return map[map.width / 2, map.height / 2]
    }
}
