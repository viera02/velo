package com.velo.spend

import com.velo.spend.data.util.AppUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    @Test
    fun comparesSemanticVersionsProperly() {
        assertTrue(AppUpdateChecker.isNewerVersion("v1.2.2", "1.2.1"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.10.0", "1.2.9"))
        assertTrue(AppUpdateChecker.isNewerVersion("2.0.0", "1.9.9"))
        assertFalse(AppUpdateChecker.isNewerVersion("v1.2.1", "1.2.1"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.2.0", "1.2.1"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.2.2", "1.2.2-rc1"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.2.2-rc1", "1.2.1"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.2.2-rc1", "1.2.2"))
    }

    @Test
    fun parsesGithubLatestReleaseWithDigest() {
        val sampleJson = """
            {
              "tag_name": "v1.3.0",
              "name": "Velo v1.3.0",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/viera02/velo/releases/tag/v1.3.0",
              "body": "Fixes bank alert listener and adds in-app updates.\n\nSHA-256: `aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa`",
              "assets": [
                {
                  "name": "SHA256SUMS.txt",
                  "size": 92,
                  "browser_download_url": "https://github.com/viera02/velo/releases/download/v1.3.0/SHA256SUMS.txt"
                },
                {
                  "name": "velo-v1.3.0.apk",
                  "size": 3019154,
                  "digest": "sha256:fbdf3943e0418d18f9ce9814c9c58f5a5ebe4db3f2a65b6b46a10f6a05c18303",
                  "browser_download_url": "https://github.com/viera02/velo/releases/download/v1.3.0/velo-v1.3.0.apk"
                }
              ]
            }
        """.trimIndent()

        val release = AppUpdateChecker.parseReleaseJson(sampleJson)
        assertNotNull(release)
        assertEquals("v1.3.0", release!!.tagName)
        assertEquals("1.3.0", release.version)
        assertEquals("velo-v1.3.0.apk", release.apkName)
        assertEquals(3019154L, release.apkSizeBytes)
        assertEquals(
            "fbdf3943e0418d18f9ce9814c9c58f5a5ebe4db3f2a65b6b46a10f6a05c18303",
            release.expectedSha256
        )
    }

    @Test
    fun fallsBackToSha256InReleaseBodyWhenDigestMissing() {
        val sampleJson = """
            {
              "tag_name": "v1.2.2",
              "name": "v1.2.2",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/viera02/velo/releases/tag/v1.2.2",
              "body": "SHA-256: fbdf3943e0418d18f9ce9814c9c58f5a5ebe4db3f2a65b6b46a10f6a05c18303",
              "assets": [
                {
                  "name": "velo-v1.2.2.apk",
                  "size": 3100000,
                  "browser_download_url": "https://github.com/viera02/velo/releases/download/v1.2.2/velo-v1.2.2.apk"
                }
              ]
            }
        """.trimIndent()

        val release = AppUpdateChecker.parseReleaseJson(sampleJson)
        assertNotNull(release)
        assertEquals(
            "fbdf3943e0418d18f9ce9814c9c58f5a5ebe4db3f2a65b6b46a10f6a05c18303",
            release!!.expectedSha256
        )
    }

    @Test
    fun ignoresPrereleasesDraftsAndUntrustedUrls() {
        val prereleaseJson = """
            {
              "tag_name": "v2.0.0-beta.1",
              "draft": false,
              "prerelease": true,
              "assets": [
                {
                  "name": "velo-v2.0.0-beta.1.apk",
                  "size": 3000000,
                  "browser_download_url": "https://github.com/viera02/velo/releases/download/v2.0.0-beta.1/velo.apk"
                }
              ]
            }
        """.trimIndent()
        assertNull(AppUpdateChecker.parseReleaseJson(prereleaseJson))

        val untrustedJson = """
            {
              "tag_name": "v1.4.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "velo-v1.4.0.apk",
                  "size": 3000000,
                  "browser_download_url": "https://evil.example.com/velo.apk"
                }
              ]
            }
        """.trimIndent()
        assertNull(AppUpdateChecker.parseReleaseJson(untrustedJson))
    }

    @Test
    fun formatsGithubMarkdownIntoCleanShortHighlightsAndSections() {
        val raw = """
            ## What's changed

            ### Built-in GitHub Releases updater
            - Added an in-app updater in Preferences (Updates & About) that checks GitHub Releases, downloads the APK with a progress bar, verifies the SHA-256 checksum, and launches the Android installer in place.
            - Removed the Obtainium setup dialog.

            ### Permissions note
            Starting with v1.2.2, Velo requests `INTERNET` and `REQUEST_INSTALL_PACKAGES` strictly to check releases from `github.com/viera02/velo`. Your balances stay on your phone.

            If you want a strictly offline build, install [v1.2.1](https://github.com/viera02/velo/releases/tag/v1.2.1) instead.

            ### Compact Appearance panel
            - Replaced the **6-row** vertical theme list with a single horizontal swatch bar.

            ### Checksum
            `velo-v1.2.2.apk` SHA-256:
            ```text
            0c5ca5ca41c53fdb471bb8e89010c68c3523d6c979272c4445c4534d8bced5cb
            ```
        """.trimIndent()

        val formatted = AppUpdateChecker.formatReleaseNotes(raw)
        assertEquals(3, formatted.sections.size)
        assertEquals("Built-in GitHub Releases updater", formatted.sections[0].heading)
        assertEquals(3, formatted.shortHighlights.size)
        assertTrue(formatted.hasMoreDetail)

        // Ensure no raw markdown tokens or checksums survive anywhere
        val allText = (formatted.shortHighlights + formatted.sections.flatMap { it.items }).joinToString("\n")
        assertFalse(allText.contains("```"))
        assertFalse(allText.contains("`"))
        assertFalse(allText.contains("**"))
        assertFalse(allText.contains("https://"))
        assertFalse(allText.contains("0c5ca5ca41c53fdb"))
        assertTrue(allText.contains("v1.2.1"))
        assertTrue(allText.contains("INTERNET"))
    }
}
