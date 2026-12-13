package com.stuckpipe.pro.core.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubUpdateManagerTest {

    @Test
    fun semanticVersionComparisonHandlesPrefixesAndPatchUpdates() {
        assertTrue(GitHubUpdateManager.isNewerVersion("1.0.0", "v1.0.1"))
        assertTrue(GitHubUpdateManager.isNewerVersion("1.0.9", "1.1.0"))
        assertTrue(GitHubUpdateManager.isNewerVersion("1.2.3", "2.0.0"))
        assertFalse(GitHubUpdateManager.isNewerVersion("1.0.0", "v1.0.0"))
        assertFalse(GitHubUpdateManager.isNewerVersion("1.2.0", "v1.1.9"))
    }

    @Test
    fun parsesGitHubReleaseJsonAndExtractsApkAsset() {
        val sampleJson = """
            {
              "tag_name": "v1.1.0",
              "name": "StuckPipe Pro v1.1.0",
              "body": "- Added new API 5CT casing sizes\n- Improved DOCX table styling",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/aliazizdbab/stuckpipe-pro/releases/tag/v1.1.0",
              "published_at": "2026-12-15T10:00:00Z",
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 256,
                  "browser_download_url": "https://github.com/aliazizdbab/stuckpipe-pro/releases/download/v1.1.0/checksums.txt"
                },
                {
                  "name": "StuckPipePro-v1.1.0.apk",
                  "size": 18500000,
                  "browser_download_url": "https://github.com/aliazizdbab/stuckpipe-pro/releases/download/v1.1.0/StuckPipePro-v1.1.0.apk"
                }
              ]
            }
        """.trimIndent()

        val info = GitHubUpdateManager.parseReleaseJson(sampleJson, currentVersion = "1.0.0")
        assertTrue(info.isUpdateAvailable)
        assertEquals("1.1.0", info.latestVersion)
        assertEquals("StuckPipePro-v1.1.0.apk", info.apkFileName)
        assertTrue(info.apkDownloadUrl!!.endsWith(".apk"))
        assertEquals(18_500_000L, info.apkSizeBytes)
    }
}
