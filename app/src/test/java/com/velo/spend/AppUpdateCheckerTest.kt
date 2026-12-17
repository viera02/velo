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
              "html_url": "https://github.com/vytr09/velo/releases/tag/v1.3.0",
              "body": "Fixes bank alert listener and adds in-app updates.\n\nSHA-256: `aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa`",
              "assets": [
                {
                  "name": "SHA256SUMS.txt",
                  "size": 92,
                  "browser_download_url": "https://github.com/vytr09/velo/releases/download/v1.3.0/SHA256SUMS.txt"
                },
                {
                  "name": "velo-v1.3.0.apk",
                  "size": 3019154,
                  "digest": "sha256:fbdf3943e0418d18f9ce9814c9c58f5a5ebe4db3f2a65b6b46a10f6a05c18303",
                  "browser_download_url": "https://github.com/vytr09/velo/releases/download/v1.3.0/velo-v1.3.0.apk"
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
              "html_url": "https://github.com/vytr09/velo/releases/tag/v1.2.2",
              "body": "SHA-256: fbdf3943e0418d18f9ce9814c9c58f5a5ebe4db3f2a65b6b46a10f6a05c18303",
              "assets": [
                {
                  "name": "velo-v1.2.2.apk",
                  "size": 3100000,
                  "browser_download_url": "https://github.com/vytr09/velo/releases/download/v1.2.2/velo-v1.2.2.apk"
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
                  "browser_download_url": "https://github.com/vytr09/velo/releases/download/v2.0.0-beta.1/velo.apk"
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
}
