package app.focuslock.platform

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UpdaterTest {
    private fun json(tag: String, vararg names: String) =
        """{"tag_name":"$tag","assets":[${names.joinToString { """{"name":"$it","browser_download_url":"https://x/$it"}""" }}]}"""

    @Test fun comparesNumbersNotText() {
        assertTrue(isNewerVersion("v2.10", "2.9"))
        assertTrue(isNewerVersion("v3", "2.9.9"))
        assertFalse(isNewerVersion("v2.1", "2.1"))
        assertFalse(isNewerVersion("v2.1.0", "2.1"))
        assertFalse(isNewerVersion("v2.0", "2.1"))
        assertFalse(isNewerVersion("nightly", "2.1"))
    }

    @Test fun picksReleaseApkNotDevApk() {
        val u = parseRelease(json("v3.0", "focus-lock-3.0-dev.apk", "notes.txt", "focus-lock-3.0.apk"), "2.1")
        assertEquals(UpdateState.Available("3.0", "https://x/focus-lock-3.0.apk"), u)
    }

    @Test fun nothingWhenSameVersionOrNoApk() {
        assertNull(parseRelease(json("v2.1", "a.apk"), "2.1"))
        assertNull(parseRelease(json("v3.0", "notes.txt"), "2.1"))
    }
}
