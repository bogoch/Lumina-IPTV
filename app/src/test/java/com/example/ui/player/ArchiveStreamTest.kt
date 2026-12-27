package com.example.ui.player

import android.content.Context
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.test.utils.FakeRenderer
import androidx.test.core.app.ApplicationProvider
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.net.InetSocketAddress
import java.time.Duration
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/** A real player on 90 seconds of a recording, from a provider that does or doesn't tell its length. */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class ArchiveStreamTest {
    private val recording = javaClass.classLoader!!.getResourceAsStream("archive_90s.ts")!!.readBytes()
    private val requests = AtomicInteger()
    private var tellsLength = false
    private var refusesParts = false
    private lateinit var server: HttpServer
    private lateinit var player: ExoPlayer
    private lateinit var stream: ArchiveStream
    private val archive = ArchiveExtractors()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val url get() = "http://127.0.0.1:${server.address.port}/a.ts"

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newCachedThreadPool()
        server.createContext("/") { exchange ->
            requests.incrementAndGet()
            val from = exchange.requestHeaders.getFirst("Range")?.substringAfter("bytes=")?.substringBefore("-")?.toInt()?.takeIf { tellsLength } ?: 0
            runCatching {
                if (from > 0 && refusesParts) exchange.sendResponseHeaders(403, -1)
                else {
                    if (from > 0) exchange.responseHeaders.add("Content-Range", "bytes $from-${recording.size - 1}/${recording.size}")
                    exchange.sendResponseHeaders(if (from > 0) 206 else 200, if (tellsLength) (recording.size - from).toLong() else 0L)
                    exchange.responseBody.write(recording, from, recording.size - from)
                }
            }
            exchange.close()
        }
        server.start()
        val context = ApplicationProvider.getApplicationContext<Context>()
        player = ExoPlayer.Builder(context) { _, _, _, _, _ -> arrayOf(FakeRenderer(C.TRACK_TYPE_VIDEO), FakeRenderer(C.TRACK_TYPE_AUDIO)) }
            .setMediaSourceFactory(DefaultMediaSourceFactory(OkHttpDataSource.Factory(OkHttpClient()), archive))
            .setLoadControl(DefaultLoadControl.Builder().setBackBuffer(ArchiveStream.HELD_BEHIND_MS.toInt(), true).build())
            .build()
        stream = ArchiveStream(player, archive)
    }

    @After
    fun tearDown() {
        player.release()
        server.stop(0)
    }

    private fun waitFor(what: String, isDone: () -> Boolean) {
        val until = System.nanoTime() + 20_000_000_000L
        while (!isDone()) {
            assertTrue("$what: position ${player.currentPosition}, state ${player.playbackState}, ${player.playerError?.cause}", System.nanoTime() < until)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(10))
            Thread.sleep(2)
        }
    }

    private fun <T> run(what: String, block: suspend () -> T): T {
        val job = scope.async { block() }
        waitFor(what) { job.isCompleted }
        @kotlin.OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        return job.getCompleted()
    }

    @Test
    fun opensAtTheExactSecond_alsoWhenTheProviderDoesNotTellTheLength() {
        assertTrue(run("open") { stream.open(url, 55_000L) })
        assertFalse(archive.canJump)
        assertEquals(55_000L, player.currentPosition)
        assertEquals("one connection", 1, requests.get())
    }

    @Test
    fun movesBackAndForthInWhatIsHeld_andOnPastIt() {
        run("open") { stream.open(url, 30_000L) }
        assertTrue(stream.isAtHand(20_000L))
        assertTrue(run("back") { stream.moveTo(20_000L) })
        assertEquals(20_000L, player.currentPosition)
        assertTrue(run("on") { stream.moveTo(80_000L) })
        assertEquals(80_000L, player.currentPosition)
        assertFalse("let go of", stream.isAtHand(20_000L))
        assertFalse(run("too far back") { stream.moveTo(20_000L) })
        assertEquals("one connection", 1, requests.get())
    }

    @Test
    fun endsWhereTheRecordingEnds() {
        run("open") { stream.open(url, 85_000L) }
        waitFor("length") { player.duration in 80_000L..91_000L }
        player.play()
        waitFor("end") { player.playbackState == Player.STATE_ENDED }
        assertTrue(player.currentPosition in 85_000L..91_000L)
    }

    @Test
    fun aRecordingThatIsTooShortIsNotAClip() {
        assertFalse(run("open") { stream.open(url, 200_000L) })
    }

    @Test
    fun aProviderThatTellsTheLengthIsJumpedIn() {
        tellsLength = true
        assertTrue(run("open") { stream.open(url, 55_000L) })
        assertTrue(archive.canJump)
        assertEquals(55_000L, player.currentPosition)
    }

    @Test
    fun aProviderThatRefusesPartsIsReadFromTheStart() {
        tellsLength = true
        refusesParts = true
        assertTrue(run("open") { stream.open(url, 55_000L) })
        assertFalse(archive.canJump)
        assertEquals(55_000L, player.currentPosition)
    }
}
