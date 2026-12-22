package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.data.football.FootballFixture
import com.example.data.football.MatchStatusState
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Inflates the widget's RemoteViews as a launcher would, light and dark, small and wide. */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xhdpi")
class NextMatchWidgetScreenshotTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val now = 1_797_933_600_000L
    private val match = WidgetMatch("a", "h", "a", "יובנטוס", "ארסנל", now + 7_200_000, false, false, "ספורט 5 פלוס")
    private val long = match.copy(homeName = "בורוסיה מנשנגלדבאך", awayName = "Wolverhampton Wanderers", channel = "ספורט 5 לייב אולטרה HD")

    private fun view(state: WidgetState, wide: Boolean, widthDp: Int, heightDp: Int): View {
        val d = context.resources.displayMetrics.density
        val parent = FrameLayout(context)
        val v = NextMatchWidget.render(context, state, wide, now).apply(context, parent)
        parent.addView(v)
        val w = (widthDp * d).toInt()
        val h = (heightDp * d).toInt()
        parent.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        parent.layout(0, 0, w, h)
        return parent
    }

    /** All states on one sheet over a launcher-like wallpaper colour. */
    private fun sheet(name: String, wallpaper: Int) {
        val d = context.resources.displayMetrics.density
        val sheet = Bitmap.createBitmap((390 * d).toInt(), (1190 * d).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(wallpaper)
        fun draw(v: View, x: Int, y: Int) {
            canvas.save()
            canvas.translate(x * d, y * d)
            v.draw(canvas)
            canvas.restore()
        }
        val smalls = listOf(
            WidgetState.Upcoming(match), WidgetState.Live(match),
            WidgetState.Upcoming(long), WidgetState.Upcoming(long.copy(kickoffMs = now + 5 * 86_400_000L)),
            WidgetState.NoTeam, WidgetState.NoMatch
        )
        smalls.forEachIndexed { i, s -> draw(view(s, false, 150, 160), 20 + (i % 2) * 180, 10 + (i / 2) * 170) }
        val wides = listOf(WidgetState.Upcoming(match), WidgetState.Live(long), WidgetState.NotLoaded)
        wides.forEachIndexed { i, s -> draw(view(s, true, 320, 120), 30, 525 + i * 125) }
        // The smallest size a launcher may give it.
        val farMatch = WidgetState.Upcoming(long.copy(kickoffMs = now + 5 * 86_400_000L))
        val tiny = listOf(WidgetState.Upcoming(long), WidgetState.NoTeam, WidgetState.NoMatch, farMatch)
        tiny.forEachIndexed { i, s -> draw(view(s, false, 130, 130), (i % 3) * 130, 905 + (i / 3) * 135) }
        sheet.captureRoboImage("build/screenshots/$name.png")
    }

    @Test
    fun light() = sheet("widget_light", 0xFF8FA7C4.toInt())

    @Test @Config(qualifiers = "+night")
    fun dark() = sheet("widget_dark", 0xFF2A2440.toInt())

    @Test
    fun theKickoffTimeIsWholeAtTheSmallestSize() = assertTimeIsWhole()

    @Test @Config(fontScale = 1.3f)
    fun theKickoffTimeIsWholeWithLargeText() = assertTimeIsWhole()

    private fun assertTimeIsWhole() {
        val v = view(WidgetState.Upcoming(long.copy(kickoffMs = now + 5 * 86_400_000L)), false, 130, 130)
        val time = v.findViewById<TextView>(R.id.widget_time)
        assertTrue("${time.width}", time.width >= time.paint.measureText(time.text.toString()))
        assertTrue("${time.left}", time.left >= 0)
    }

    @Test
    fun liveShowsNoScoreAndNoStaleChannel() {
        val v = view(WidgetState.Live(match.copy(channel = "")), false, 150, 160)
        assertEquals(View.GONE, v.findViewById<View>(R.id.widget_channel).visibility)
        assertEquals("התחיל", v.findViewById<TextView>(R.id.widget_day).text.toString())
    }

    @Test
    fun publishStoresOnlyWhatAPlacedWidgetCanShow() {
        val manager = org.robolectric.Shadows.shadowOf(AppWidgetManager.getInstance(context))
        val id = manager.createWidget(NextMatchWidget::class.java, R.layout.widget_next_match)
        assertTrue(NextMatchWidget.isPlaced(context))
        NextMatchStore.write(context, WidgetSnapshot(true, listOf(match.copy(kickoffMs = System.currentTimeMillis() + 3_600_000))))
        NextMatchWidget().onReceive(context, android.content.Intent(NextMatchWidget.ACTION_REFRESH))
        assertEquals("יובנטוס", manager.getViewFor(id).findViewById<TextView>(R.id.widget_home).text.toString())
    }

    private fun publishOne() = runBlocking {
        val fixture = FootballFixture(
            eventId = "a", leagueSlug = "x", leagueNameHe = "x", homeTeam = "Juventus", awayTeam = "Arsenal",
            homeLogo = "", awayLogo = "", homeScore = "", awayScore = "", statusState = MatchStatusState.PRE,
            statusDetail = "", kickoffMs = System.currentTimeMillis() + 3_600_000
        )
        NextMatchWidget.publish(context, listOf(fixture), emptyMap())
    }

    @Test
    fun publishStoresOnAPhone() {
        publishOne()
        assertNotNull(NextMatchStore.read(context))
    }

    @Test @Config(qualifiers = "+television")
    fun doesNothingOnATv() {
        val manager = org.robolectric.Shadows.shadowOf(AppWidgetManager.getInstance(context))
        val id = manager.createWidget(NextMatchWidget::class.java, R.layout.widget_next_match)
        assertFalse(NextMatchWidget.isPlaced(context))
        publishOne()
        assertNull(NextMatchStore.read(context))
        NextMatchStore.write(context, WidgetSnapshot(true, listOf(match.copy(kickoffMs = System.currentTimeMillis() + 3_600_000))))
        NextMatchWidget().onReceive(context, android.content.Intent(NextMatchWidget.ACTION_REFRESH))
        assertEquals("", manager.getViewFor(id).findViewById<TextView>(R.id.widget_home).text.toString())
    }
}
