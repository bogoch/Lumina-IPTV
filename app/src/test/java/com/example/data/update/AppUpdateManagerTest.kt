package com.example.data.update

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpdateManagerTest {

    private fun release(tag: String, assetName: String?) = JSONObject(
        """
        {
          "tag_name": "$tag",
          "body": "• שיפור\n• תיקון",
          "assets": [
            ${if (assetName == null) "" else """{"name": "$assetName", "size": 1234, "browser_download_url": "https://example.com/$assetName"}"""}
          ]
        }
        """.trimIndent()
    )

    @Test
    fun parsesVersionFromTag() {
        val info = AppUpdateManager.parseRelease(release("v4.1.12-b112", "LuminaTV-v4.1.12-b112.apk"))!!
        assertEquals(112, info.versionCode)
        assertEquals("4.1.12", info.versionName)
        assertEquals("https://example.com/LuminaTV-v4.1.12-b112.apk", info.apkUrl)
        assertEquals(1234L, info.apkSizeBytes)
    }

    @Test
    fun parsesLegacyTag() {
        val info = AppUpdateManager.parseRelease(release("v4.0-b10", "LuminaTV-v4.0.apk"))!!
        assertEquals(10, info.versionCode)
        assertEquals("4.0", info.versionName)
    }

    @Test
    fun ignoresReleaseWithoutApk() {
        assertNull(AppUpdateManager.parseRelease(release("v4.1.12-b112", null)))
    }

    @Test
    fun ignoresTagWithoutBuildNumber() {
        assertNull(AppUpdateManager.parseRelease(release("nightly", "app.apk")))
    }

    @Test
    fun releaseWithFixedNameCopyStillGetsBuildFromTag() {
        // CI also uploads LuminaTV.apk (same file, fixed name) for the "latest" download link.
        // GitHub may list it first; the build number must still come from the tag.
        val json = JSONObject(
            """
            {
              "tag_name": "v4.1.60-b160",
              "assets": [
                {"name": "LuminaTV.apk", "size": 99, "browser_download_url": "https://example.com/LuminaTV.apk"},
                {"name": "LuminaTV-v4.1.60-b160.apk", "size": 99, "browser_download_url": "https://example.com/LuminaTV-v4.1.60-b160.apk"}
              ]
            }
            """.trimIndent()
        )
        val info = AppUpdateManager.parseRelease(json)!!
        assertEquals(160, info.versionCode)
        assertEquals("4.1.60", info.versionName)
    }

    @Test
    fun checksOnEveryAppStartEvenRightAfterAPreviousCheck() {
        val now = 1_000_000_000L
        assertTrue(AppUpdateManager.isCheckDue(checkedThisProcess = false, lastCheckMs = now - 1_000, nowMs = now))
    }

    @Test
    fun throttlesRepeatChecksWithinTheSameRun() {
        val now = 1_000_000_000L
        assertFalse(AppUpdateManager.isCheckDue(true, now - 60_000, now))
        assertTrue(AppUpdateManager.isCheckDue(true, now - AppUpdateManager.AUTO_CHECK_INTERVAL_MS, now))
    }
}
