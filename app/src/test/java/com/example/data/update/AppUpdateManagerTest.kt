package com.example.data.update

import org.json.JSONObject
import org.junit.Assert.assertEquals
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
}
