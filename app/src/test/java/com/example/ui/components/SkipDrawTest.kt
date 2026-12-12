package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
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
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun notSkippingLeavesTheModifierAlone() {
        val m = Modifier.size(1.dp)
        assertSame(m, m.skipDrawWhen(false))
    }

    @Test
    fun hiddenWhileCoveredAndBackAfter() {
        var covered by mutableStateOf(true)
        composeRule.setContent {
            Box(Modifier.size(40.dp).background(Color.Black)) {
                Box(Modifier.size(40.dp).skipDrawWhen(covered).background(Color.Red))
            }
        }
        composeRule.waitForIdle()
        assertEquals(Color.Black.toArgb(), pixelInsideBox())

        covered = false
        composeRule.waitForIdle()
        assertEquals(Color.Red.toArgb(), pixelInsideBox())
    }

    /** Software-draws the window and reads a pixel inside the 40dp box (top-left corner). */
    private fun pixelInsideBox(): Int {
        var pixel = 0
        composeRule.runOnUiThread {
            val root = composeRule.activity.window.decorView
            val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bmp))
            val px = (10 * root.resources.displayMetrics.density).toInt()
            pixel = bmp.getPixel(px, px + statusBarOffset(root))
        }
        return pixel
    }

    private fun statusBarOffset(root: android.view.View): Int {
        val content = root.findViewById<android.view.View>(android.R.id.content)
        val loc = IntArray(2)
        content.getLocationInWindow(loc)
        return loc[1]
    }
}
