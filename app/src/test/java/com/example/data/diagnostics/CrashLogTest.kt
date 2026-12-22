package com.example.data.diagnostics

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CrashLogTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `report names the exception, its cause and the frames`() {
        val error = IllegalStateException("outer", IllegalArgumentException("Key \"x\" was already used"))
        val report = CrashLog.buildReport("קריסה", "main", error)
        assertTrue(report.startsWith("קריסה\n"))
        assertTrue(report.contains("java.lang.IllegalStateException: outer"))
        assertTrue(report.contains("Caused by: java.lang.IllegalArgumentException: Key \"x\" was already used"))
        assertTrue(report.contains("  at com.example.data.diagnostics.CrashLogTest"))
        assertTrue(report.contains("thread main"))
    }

    @Test
    fun `provider credentials inside stream links are hidden`() {
        val text = "Unable to connect to http://host:8080/live/myuser/secret123/555.m3u8 and " +
            "http://host/player_api.php?username=myuser&password=secret123&action=x"
        val clean = CrashLog.redact(text)
        assertFalse(clean.contains("myuser"))
        assertFalse(clean.contains("secret123"))
        assertTrue(clean.contains("/live/***/***/555.m3u8"))
        assertTrue(clean.contains("password=***"))
    }

    @Test
    fun `short live links hide the credentials`() {
        for (tail in listOf("1234", "1234.ts", "1234.m3u8?x=1")) {
            val clean = CrashLog.redact("open http://host.test:8080/myuser/secret123/$tail failed")
            assertEquals("open http://host.test:8080/***/***/$tail failed", clean)
        }
        assertEquals("http://host.test/iptv/***/***/9.", CrashLog.redact("http://host.test/iptv/myuser/secret123/9."))
        assertEquals("(http://host.test/***/***/9)", CrashLog.redact("(http://host.test/myuser/secret123/9)"))
    }

    @Test
    fun `credentials in front of the host are hidden`() {
        assertEquals("GET http://***@host.test/a.xml", CrashLog.redact("GET http://myuser:secret123@host.test/a.xml"))
        assertEquals("proxy ***@host.test:80", CrashLog.redact("proxy myuser:secret123@host.test:80"))
    }

    @Test
    fun `token-like parameters are hidden`() {
        val names = listOf("token", "play_token", "access_token", "api_key", "apikey", "auth", "key", "sig", "signature", "user", "pass", "PASSWORD")
        for (name in names) {
            assertEquals("http://h.test/x?$name=***&id=5", CrashLog.redact("http://h.test/x?$name=abc123&id=5"))
        }
    }

    @Test
    fun `ordinary report text is left alone`() {
        val text = "java.io.IOException: HTTP 503 at https://api.github.com/repos/a/b/releases/latest\n" +
            "  at com.example.Foo\$bar\$1.invoke(Foo.kt:10)\n  | group=\"main\" prio=5 tid=1 obj=0x7 self=0x8\n" +
            "  - locked <0x01> (a java.lang.Object)\nkotlinx.coroutines.Job@1a2b: lost"
        assertEquals(text, CrashLog.redact(text))
    }

    @Test
    fun `a link cut by the message limit does not leak`() {
        val pad = "x".repeat(380)
        val report = CrashLog.buildReport("t", "main", RuntimeException("$pad http://h.test/live/myuser/secret123/5.ts"))
        assertFalse(report.contains("myuser"))
    }

    @Test
    fun `reported errors keep the stack but not the credentials`() {
        val link = "http://host.test/myuser/secret123/1234"
        val error = IllegalStateException("outer $link", java.io.IOException("inner $link"))
        val safe = CrashLog.redacted(error)
        val all = java.io.StringWriter().also { safe.printStackTrace(java.io.PrintWriter(it)) }.toString()
        assertFalse(all.contains("myuser") || all.contains("secret123"))
        assertTrue(safe.message!!.startsWith("java.lang.IllegalStateException: outer http://host.test/***"))
        assertTrue(safe.cause!!.message!!.startsWith("java.io.IOException: inner"))
        assertEquals(error.stackTrace.toList(), safe.stackTrace.toList())
        assertEquals(error.cause!!.stackTrace.toList(), safe.cause!!.stackTrace.toList())
    }

    @Test
    fun `ANR trace is cut to the main thread block`() {
        val trace = "----- pid 1 -----\n\n\"Signal Catcher\" daemon\n  at a\n\n" +
            "\"main\" prio=5 tid=1 Blocked\n  at com.example.Foo.bar(Foo.kt:10)\n  at x\n\n\"other\"\n  at y\n"
        val main = CrashLog.mainThreadOfAnr(trace)
        assertTrue(main.startsWith("\"main\""))
        assertTrue(main.contains("Foo.kt:10"))
        assertFalse(main.contains("other"))
    }

    @Test
    fun `ANR cut skips group main lines of other threads`() {
        val trace = "\"DefaultDispatcher-worker-1\" daemon prio=5 tid=20 Runnable\n" +
            "  | group=\"main\" sCount=0 dsCount=0\n  at com.example.Busy.work(Busy.kt:1)\n\n" +
            "\"main\" prio=5 tid=1 Native\n  | group=\"main\" sCount=1\n  at android.os.MessageQueue.nativePollOnce\n\n"
        val main = CrashLog.mainThreadOfAnr(trace)
        assertTrue(main.startsWith("\"main\" prio=5 tid=1"))
        assertFalse(main.contains("Busy.kt"))
    }

    @Test
    fun `uncaught crash is saved, shown once, then cleared`() {
        CrashLog.install(context)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        assertNotNull(previous)
        // Simulate the handler without killing the test: the chained default may rethrow.
        runCatching { previous!!.uncaughtException(Thread.currentThread(), RuntimeException("boom")) }
        val report = CrashLog.takePendingReport(context)
        assertNotNull(report)
        assertTrue(report!!.contains("java.lang.RuntimeException: boom"))
        assertNull(CrashLog.takePendingReport(context))
    }

    @Test
    fun `caught errors are kept newest first and can be cleared`() {
        CrashLog.install(context)
        CrashLog.clearRecentErrors(context)
        CrashLog.recordNonFatal(RuntimeException("first"), "test")
        CrashLog.recordNonFatal(RuntimeException("second"), "test")
        val text = CrashLog.recentErrors(context)!!
        assertTrue(text.indexOf("second") < text.indexOf("first"))
        CrashLog.clearRecentErrors(context)
        assertNull(CrashLog.recentErrors(context))
        assertEquals(false, File(context.filesDir, "diagnostics/recent_errors.txt").exists())
    }
}
