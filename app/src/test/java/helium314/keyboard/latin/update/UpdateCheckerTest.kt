// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.update

import org.json.JSONObject
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReleaseVersionTest {
    @Test fun parsesTagsAndSuffixes() {
        assertEquals(listOf(3, 9), ReleaseVersion.parse("v3.9"))
        assertEquals(listOf(3, 9, 1), ReleaseVersion.parse("3.9.1"))
        assertEquals(listOf(3, 10), ReleaseVersion.parse("3.10-beta"))
        assertEquals(emptyList(), ReleaseVersion.parse("nightly"))
    }

    @Test fun comparesNumerically() {
        assertTrue(ReleaseVersion.isNewer("v3.9", "3.8"))
        assertTrue(ReleaseVersion.isNewer("3.10", "3.9"))
        assertTrue(ReleaseVersion.isNewer("3.8.1", "3.8"))
        assertFalse(ReleaseVersion.isNewer("3.8", "3.8"))
        assertFalse(ReleaseVersion.isNewer("3.8.0", "3.8"))
        assertFalse(ReleaseVersion.isNewer("3.7.9", "3.8"))
        assertFalse(ReleaseVersion.isNewer("garbage", "3.8"))
    }
}

@RunWith(RobolectricTestRunner::class)
class UpdateCheckerParseTest {
    private val release = """
        {"tag_name":"v3.9","html_url":"https://github.com/david-digitis/WhisperBoard/releases/tag/v3.9",
         "body":"notes","assets":[
           {"name":"WhisperBoard_3.9-debug.apk","size":1,"browser_download_url":"https://x/debug.apk"},
           {"name":"WhisperBoard_3.9-release.apk","size":79005600,"browser_download_url":"https://x/release.apk"},
           {"name":"WhisperBoard_3.9-release.apk.sha256","size":64,"browser_download_url":"https://x/release.apk.sha256"}
        ]}
    """.trimIndent()

    @Test fun picksReleaseApkAndItsChecksum() {
        val info = UpdateChecker().parse(JSONObject(release))!!
        assertEquals("3.9", info.version)
        assertEquals("WhisperBoard_3.9-release.apk", info.apkName)
        assertEquals("https://x/release.apk", info.apkUrl)
        assertEquals(79005600L, info.apkSize)
        assertEquals("https://x/release.apk.sha256", info.checksumUrl)
        assertEquals("notes", info.notes)
    }

    @Test fun ignoresReleasesWithoutReleaseApk() {
        val onlyDebug = JSONObject(release).apply {
            put("assets", getJSONArray("assets").apply { remove(2); remove(1) })
        }
        assertNull(UpdateChecker().parse(onlyDebug))
    }

    @Test fun missingChecksumIsReportedNotInvented() {
        val noChecksum = JSONObject(release).apply { put("assets", getJSONArray("assets").apply { remove(2) }) }
        assertNull(UpdateChecker().parse(noChecksum)!!.checksumUrl)
    }
}
