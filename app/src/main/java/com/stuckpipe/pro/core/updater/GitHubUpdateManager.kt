package com.stuckpipe.pro.core.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.stuckpipe.pro.BuildConfig
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class GitHubAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url")
    val browserDownloadUrl: String = ""
)

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name")
    val tagName: String = "",
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("html_url")
    val htmlUrl: String = "",
    @SerialName("published_at")
    val publishedAt: String = "",
    val assets: List<GitHubAssetDto> = emptyList()
)

data class AppUpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val tagName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val publishedAt: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val isUpdateAvailable: Boolean
)

/**
 * Offline-safe GitHub Releases in-app updater:
 * Checks GitHub Releases API when online, compares semantic versions against BuildConfig.VERSION_NAME,
 * downloads the attached APK asset with live progress, and triggers Android's native PackageInstaller.
 */
object GitHubUpdateManager {

    private val json = Json { ignoreUnknownKeys = true }

    fun latestReleaseApiUrl(
        owner: String = BuildConfig.GITHUB_OWNER,
        repo: String = BuildConfig.GITHUB_REPO
    ): String = "https://api.github.com/repos/$owner/$repo/releases/latest"

    /**
     * Parses version strings such as "v1.2.3", "1.2.3-beta", "1.2" into comparable integer tuples.
     */
    fun parseVersionParts(version: String): List<Int> {
        val cleaned = version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        return cleaned.split(".")
            .map { part -> part.filter { it.isDigit() }.toIntOrNull() ?: 0 }
            .ifEmpty { listOf(0) }
    }

    /**
     * Returns true if [latestVersion] is strictly newer than [currentVersion].
     */
    fun isNewerVersion(currentVersion: String, latestVersion: String): Boolean {
        val cur = parseVersionParts(currentVersion)
        val lat = parseVersionParts(latestVersion)
        val maxLen = maxOf(cur.size, lat.size)
        for (i in 0 until maxLen) {
            val c = cur.getOrElse(i) { 0 }
            val l = lat.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    fun parseReleaseJson(
        rawJson: String,
        currentVersion: String = BuildConfig.VERSION_NAME
    ): AppUpdateInfo {
        val dto = json.decodeFromString<GitHubReleaseDto>(rawJson)
        val latest = dto.tagName.trim().removePrefix("v").removePrefix("V")
        val apkAsset = dto.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
        val updateAvailable = !dto.draft && isNewerVersion(currentVersion, latest)
        return AppUpdateInfo(
            currentVersion = currentVersion,
            latestVersion = latest.ifBlank { currentVersion },
            tagName = dto.tagName,
            releaseTitle = dto.name.ifBlank { dto.tagName },
            releaseNotes = dto.body.ifBlank { "Bug fixes and engineering improvements." },
            publishedAt = dto.publishedAt,
            releasePageUrl = dto.htmlUrl.ifBlank {
                "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases"
            },
            apkDownloadUrl = apkAsset?.browserDownloadUrl,
            apkFileName = apkAsset?.name,
            apkSizeBytes = apkAsset?.size ?: 0L,
            isUpdateAvailable = updateAvailable
        )
    }

    fun checkForUpdate(
        currentVersion: String = BuildConfig.VERSION_NAME,
        owner: String = BuildConfig.GITHUB_OWNER,
        repo: String = BuildConfig.GITHUB_REPO
    ): Result<AppUpdateInfo> = runCatching {
        val conn = (URL(latestReleaseApiUrl(owner, repo)).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "StuckPipePro-Android/$currentVersion")
        }
        try {
            val code = conn.responseCode
            if (code == 404) {
                return@runCatching AppUpdateInfo(
                    currentVersion = currentVersion,
                    latestVersion = currentVersion,
                    tagName = "v$currentVersion",
                    releaseTitle = "v$currentVersion",
                    releaseNotes = "",
                    publishedAt = "",
                    releasePageUrl = "https://github.com/$owner/$repo/releases",
                    apkDownloadUrl = null,
                    apkFileName = null,
                    apkSizeBytes = 0L,
                    isUpdateAvailable = false
                )
            }
            if (code !in 200..299) {
                error("GitHub API HTTP $code")
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseReleaseJson(body, currentVersion)
        } finally {
            conn.disconnect()
        }
    }

    fun downloadApk(
        context: Context,
        downloadUrl: String,
        fileName: String,
        onProgress: (Float) -> Unit
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean older cached APKs
        dir.listFiles()?.forEach { it.delete() }
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "StuckPipePro-update.apk" }
        val outFile = File(dir, safeName)

        var currentUrl = downloadUrl
        var redirects = 0
        var conn: HttpURLConnection
        while (true) {
            conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "StuckPipePro-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308) && redirects < 5) {
                val loc = conn.getHeaderField("Location") ?: error("Redirect missing Location")
                conn.disconnect()
                currentUrl = loc
                redirects++
            } else if (code in 200..299) {
                break
            } else {
                conn.disconnect()
                error("Download failed HTTP $code")
            }
        }

        try {
            val totalBytes = conn.contentLengthLong
            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            onProgress(1f)
            outFile
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Launches Android's package installer for the downloaded APK.
     * On Android 8+ (API 26+), checks canRequestPackageInstalls() first and opens permission settings if needed.
     * Returns true if installer was launched, false if user was directed to grant Unknown Sources permission.
     */
    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(settingsIntent)
            return false
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }

    fun openReleasePage(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
