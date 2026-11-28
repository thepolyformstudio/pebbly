package com.pebbly.app.feature.updates

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UpdateReleaseInfo(
    val tagName: String,
    val releaseTitle: String,
    val notes: String,
    val embeddedVersionCode: Int?,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long
)

object GitHubReleaseParser {
    private val json = Json { ignoreUnknownKeys = true }
    private val repoSlugRegex = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")
    private val versionCodeRegex = Regex("""versionCode\s*=\s*(\d+)""", RegexOption.IGNORE_CASE)

    fun isValidRepoSlug(slug: String): Boolean = repoSlugRegex.matches(slug.trim())

    fun normalizeRepoSlug(rawInput: String): String {
        val trimmed = rawInput.trim().removeSuffix("/")
        val withoutPrefix = trimmed
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removeSuffix(".git")
        return withoutPrefix.trim('/')
    }

    fun parseLatestReleaseJson(rawJson: String): UpdateReleaseInfo? {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return null
        val tagName = root["tag_name"]?.jsonPrimitive?.contentOrNull ?: return null
        val releaseTitle = root["name"]?.jsonPrimitive?.contentOrNull ?: tagName
        val body = root["body"]?.jsonPrimitive?.contentOrNull.orEmpty()

        val apkAsset = root["assets"]?.jsonArray
            ?.map { it.jsonObject }
            ?.firstOrNull { asset ->
                val name = asset["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                name.endsWith(".apk", ignoreCase = true)
            } ?: return null

        val downloadUrl = apkAsset["browser_download_url"]?.jsonPrimitive?.contentOrNull ?: return null
        val apkName = apkAsset["name"]?.jsonPrimitive?.contentOrNull ?: "pebbly-update.apk"
        val sizeBytes = apkAsset["size"]?.jsonPrimitive?.longOrNull ?: 0L
        val embeddedCode = versionCodeRegex.find(body)?.groupValues?.getOrNull(1)?.toIntOrNull()

        return UpdateReleaseInfo(
            tagName = tagName,
            releaseTitle = releaseTitle,
            notes = body.trim(),
            embeddedVersionCode = embeddedCode,
            apkDownloadUrl = downloadUrl,
            apkFileName = apkName,
            apkSizeBytes = sizeBytes
        )
    }

    fun isNewerUpdate(
        currentVersionCode: Int,
        currentVersionName: String,
        release: UpdateReleaseInfo
    ): Boolean {
        if (release.embeddedVersionCode != null) {
            return release.embeddedVersionCode > currentVersionCode
        }
        return compareSemver(release.tagName, currentVersionName) > 0
    }

    private fun compareSemver(candidateTag: String, currentName: String): Int {
        val a = candidateTag.removePrefix("v").removePrefix("V")
            .substringBefore('-')
            .split('.')
            .map { it.toIntOrNull() ?: 0 }
        val b = currentName.removePrefix("v").removePrefix("V")
            .substringBefore('-')
            .split('.')
            .map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(a.size, b.size)
        for (i in 0 until maxLen) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }
}

sealed interface ApkInstallLaunchResult {
    data object InstallerOpened : ApkInstallLaunchResult
    data object PermissionRequired : ApkInstallLaunchResult
    data class Failed(val reason: String) : ApkInstallLaunchResult
}

object AppUpdateManager {

    suspend fun fetchLatestRelease(repoSlugInput: String): Result<UpdateReleaseInfo> =
        withContext(Dispatchers.IO) {
            val repoSlug = GitHubReleaseParser.normalizeRepoSlug(repoSlugInput)
            if (!GitHubReleaseParser.isValidRepoSlug(repoSlug)) {
                return@withContext Result.failure(
                    IllegalArgumentException("Enter a valid GitHub repo as owner/repo (e.g. yourname/pebbly).")
                )
            }
            val url = URL("https://api.github.com/repos/$repoSlug/releases/latest")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Pebbly-Android-Updater")
            }
            try {
                val code = conn.responseCode
                if (code == 404) {
                    return@withContext Result.failure(
                        IllegalStateException("No GitHub Release found yet for $repoSlug. Push to main first!")
                    )
                }
                if (code !in 200..299) {
                    return@withContext Result.failure(
                        IllegalStateException("GitHub API returned HTTP $code")
                    )
                }
                val raw = conn.inputStream.bufferedReader().use { it.readText() }
                val parsed = GitHubReleaseParser.parseLatestReleaseJson(raw)
                    ?: return@withContext Result.failure(
                        IllegalStateException("Latest release has no .apk attachment.")
                    )
                Result.success(parsed)
            } catch (t: Throwable) {
                Result.failure(t)
            } finally {
                conn.disconnect()
            }
        }

    suspend fun downloadAndLaunchInstaller(
        context: Context,
        release: UpdateReleaseInfo,
        onProgress: (Int) -> Unit
    ): ApkInstallLaunchResult = withContext(Dispatchers.IO) {
        try {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { old -> if (old.name != release.apkFileName) old.delete() }
            val targetApk = File(updatesDir, release.apkFileName)

            val conn = (URL(release.apkDownloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "Pebbly-Android-Updater")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    return@withContext ApkInstallLaunchResult.Failed("Download failed (HTTP ${conn.responseCode})")
                }
                val total = if (conn.contentLengthLong > 0) conn.contentLengthLong else release.apkSizeBytes
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)
                conn.inputStream.use { input ->
                    FileOutputStream(targetApk).use { out ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                            downloaded += read
                            if (total > 0) {
                                onProgress(((downloaded * 100) / total).toInt().coerceIn(0, 100))
                            }
                        }
                    }
                }
                onProgress(100)
            } finally {
                conn.disconnect()
            }

            withContext(Dispatchers.Main) {
                if (!context.packageManager.canRequestPackageInstalls()) {
                    val permIntent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(permIntent)
                    return@withContext ApkInstallLaunchResult.PermissionRequired
                }

                val apkUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    targetApk
                )
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(installIntent)
                ApkInstallLaunchResult.InstallerOpened
            }
        } catch (t: Throwable) {
            ApkInstallLaunchResult.Failed(t.message ?: "Unable to download update APK")
        }
    }
}
