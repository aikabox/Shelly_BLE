package com.shellyble.app

import com.shellyble.app.update.GitHubReleaseUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubReleaseUtilsTest {

    @Test
    fun parseRepoUrl_supportsReleasesAndShorthandUrls() {
        val inputs = listOf(
            "https://github.com/aikabox/Shelly_BLE/releases",
            "https://github.com/aikabox/Shelly_BLE/releases/latest",
            "https://github.com/aikabox/Shelly_BLE",
            "https://github.com/aikabox/Shelly_BLE.git",
            "github.com/aikabox/Shelly_BLE/releases",
            "aikabox/Shelly_BLE",
            "https://api.github.com/repos/aikabox/Shelly_BLE/releases/latest",
        )
        for (input in inputs) {
            val parsed = GitHubReleaseUtils.parseRepoUrl(input)
            assertNotNull("Expected valid parse for $input", parsed)
            assertEquals("aikabox", parsed!!.owner)
            assertEquals("Shelly_BLE", parsed.repo)
            assertEquals(
                "https://github.com/aikabox/Shelly_BLE/releases",
                parsed.canonicalReleasesUrl,
            )
            assertEquals(
                "https://api.github.com/repos/aikabox/Shelly_BLE/releases/latest",
                parsed.latestReleaseApiUrl,
            )
        }
    }

    @Test
    fun parseRepoUrl_rejectsInvalidInputs() {
        assertNull(GitHubReleaseUtils.parseRepoUrl(""))
        assertNull(GitHubReleaseUtils.parseRepoUrl("https://github.com/aikabox"))
        assertNull(GitHubReleaseUtils.parseRepoUrl("https://example.com/aikabox/Shelly_BLE"))
    }

    @Test
    fun isRemoteNewer_comparesSemanticVersionsCorrectly() {
        assertTrue(GitHubReleaseUtils.isRemoteNewer("v1.0.2", "1.0.1"))
        assertTrue(GitHubReleaseUtils.isRemoteNewer("1.1.0", "1.0.9"))
        assertTrue(GitHubReleaseUtils.isRemoteNewer("2.0", "1.9.9"))
        assertTrue(GitHubReleaseUtils.isRemoteNewer("1.0.1", "1.0.1-rc1"))

        assertFalse(GitHubReleaseUtils.isRemoteNewer("v1.0.1", "1.0.1"))
        assertFalse(GitHubReleaseUtils.isRemoteNewer("v1.0.0", "1.0.1"))
        assertFalse(GitHubReleaseUtils.isRemoteNewer("1.0.1-beta", "1.0.1"))
        assertFalse(GitHubReleaseUtils.isRemoteNewer("", "1.0.1"))
    }
}
