package com.pebbly.app

import com.pebbly.app.feature.updates.GitHubReleaseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun `normalizes GitHub URL or owner-repo slug cleanly`() {
        assertEquals("alex/pebbly", GitHubReleaseParser.normalizeRepoSlug("https://github.com/alex/pebbly.git"))
        assertEquals("alex/pebbly", GitHubReleaseParser.normalizeRepoSlug("  alex/pebbly/ "))
        assertTrue(GitHubReleaseParser.isValidRepoSlug("alex/pebbly"))
        assertFalse(GitHubReleaseParser.isValidRepoSlug("invalid-slug"))
    }

    @Test
    fun `parses release json with apk asset and versionCode and compares updates`() {
        val sampleJson = """
            {
              "tag_name": "v1.0.5",
              "name": "Pebbly v1.0.5",
              "body": "Automated build\nversionCode=6",
              "assets": [
                {
                  "name": "pebbly-v1.0.5.apk",
                  "size": 12345678,
                  "browser_download_url": "https://github.com/alex/pebbly/releases/download/v1.0.5/pebbly-v1.0.5.apk"
                }
              ]
            }
        """.trimIndent()

        val release = GitHubReleaseParser.parseLatestReleaseJson(sampleJson)
        assertNotNull(release)
        release!!
        assertEquals("v1.0.5", release.tagName)
        assertEquals(6, release.embeddedVersionCode)
        assertEquals("pebbly-v1.0.5.apk", release.apkFileName)

        assertTrue(GitHubReleaseParser.isNewerUpdate(currentVersionCode = 1, currentVersionName = "1.0.0", release = release))
        assertFalse(GitHubReleaseParser.isNewerUpdate(currentVersionCode = 6, currentVersionName = "1.0.5", release = release))
    }

    @Test
    fun `falls back to semantic tag comparison when versionCode absent`() {
        val sampleJson = """
            {
              "tag_name": "v1.2.0",
              "name": "Manual Release",
              "body": "Notes without build number",
              "assets": [
                {
                  "name": "pebbly.apk",
                  "size": 999,
                  "browser_download_url": "https://example.com/pebbly.apk"
                }
              ]
            }
        """.trimIndent()

        val release = GitHubReleaseParser.parseLatestReleaseJson(sampleJson)!!
        assertTrue(GitHubReleaseParser.isNewerUpdate(1, "1.0.9", release))
        assertFalse(GitHubReleaseParser.isNewerUpdate(1, "1.2.0", release))
    }
}
