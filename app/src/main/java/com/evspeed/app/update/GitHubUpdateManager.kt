package com.evspeed.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed class UpdateCheckResult {
    data class UpdateAvailable(
        val tagName: String,
        val releaseName: String,
        val changelog: String,
        val apkUrl: String,
        val apkSizeBytes: Long
    ) : UpdateCheckResult()

    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class NoReleaseYet(val repo: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object GitHubUpdateManager {

    suspend fun checkLatestRelease(repo: String, currentVersion: String): UpdateCheckResult {
        return withContext(Dispatchers.IO) {
            val cleanRepo = repo.trim().trim('/')
            if (!cleanRepo.contains('/')) {
                return@withContext UpdateCheckResult.Error("Format repo harus owner/nama-repo, misalnya binolus/ev-speed.")
            }

            val apiUrl = "https://api.github.com/repos/$cleanRepo/releases/latest"
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "EVSpeed-Android/$currentVersion")
                }

                val code = connection.responseCode
                if (code == 404) {
                    return@withContext UpdateCheckResult.NoReleaseYet(cleanRepo)
                }
                if (code == 403 || code == 429) {
                    return@withContext checkViaWebRedirectFallback(cleanRepo, currentVersion)
                }
                if (code !in 200..299) {
                    return@withContext UpdateCheckResult.Error("GitHub API merespons HTTP $code.")
                }

                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(body)
                val tagName = json.optString("tag_name", "").trim()
                val releaseName = json.optString("name", tagName).ifBlank { tagName }
                val changelog = json.optString("body", "").trim()

                if (tagName.isEmpty()) {
                    return@withContext UpdateCheckResult.NoReleaseYet(cleanRepo)
                }

                if (!UpdateVersionComparator.isNewerVersion(tagName, currentVersion)) {
                    return@withContext UpdateCheckResult.UpToDate(currentVersion)
                }

                val assets = json.optJSONArray("assets")
                var apkUrl: String? = null
                var apkSize = 0L
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url", "")
                            apkSize = asset.optLong("size", 0L)
                            break
                        }
                    }
                }

                if (apkUrl.isNullOrBlank()) {
                    return@withContext UpdateCheckResult.Error(
                        "Rilis $tagName ditemukan di GitHub, tetapi belum ada file .apk di lampiran rilis."
                    )
                }

                UpdateCheckResult.UpdateAvailable(
                    tagName = tagName,
                    releaseName = releaseName,
                    changelog = changelog.ifEmpty { "Tidak ada catatan perubahan." },
                    apkUrl = apkUrl,
                    apkSizeBytes = apkSize
                )
            } catch (e: Exception) {
                UpdateCheckResult.Error("Gagal memeriksa update: ${e.message ?: "periksa koneksi internet"}")
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun checkViaWebRedirectFallback(
        cleanRepo: String,
        currentVersion: String
    ): UpdateCheckResult {
        var redirectConn: HttpURLConnection? = null
        try {
            val latestWebUrl = "https://github.com/$cleanRepo/releases/latest"
            redirectConn = (URL(latestWebUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", "EVSpeed-Android/$currentVersion")
            }
            val code = redirectConn.responseCode
            val location = redirectConn.getHeaderField("Location")
            val tagName = extractTagFromReleaseRedirect(location)
                ?: return UpdateCheckResult.Error(
                    "GitHub API rate limit (HTTP 403). Buka https://github.com/$cleanRepo/releases untuk cek update."
                )

            if (!UpdateVersionComparator.isNewerVersion(tagName, currentVersion)) {
                return UpdateCheckResult.UpToDate(currentVersion)
            }

            val apkUrl = "https://github.com/$cleanRepo/releases/download/$tagName/EVSpeed-$tagName-release.apk"
            val apkSize = probeApkSize(apkUrl, currentVersion)
                ?: return UpdateCheckResult.Error(
                    "Versi $tagName tersedia di GitHub, silakan unduh manual di https://github.com/$cleanRepo/releases/tag/$tagName"
                )

            return UpdateCheckResult.UpdateAvailable(
                tagName = tagName,
                releaseName = "EV Speed $tagName",
                changelog = "Rilis $tagName tersedia (via fallback non-API).",
                apkUrl = apkUrl,
                apkSizeBytes = apkSize
            )
        } catch (_: Exception) {
            return UpdateCheckResult.Error(
                "GitHub API rate limit (HTTP 403). Buka https://github.com/$cleanRepo/releases untuk cek update."
            )
        } finally {
            redirectConn?.disconnect()
        }
    }

    private fun probeApkSize(apkUrl: String, currentVersion: String): Long? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", "EVSpeed-Android/$currentVersion")
            }
            val code = conn.responseCode
            if (code in 200..299) conn.contentLengthLong.coerceAtLeast(0L) else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    internal fun extractTagFromReleaseRedirect(location: String?): String? {
        if (location.isNullOrBlank()) return null
        val marker = "/releases/tag/"
        val idx = location.indexOf(marker)
        if (idx < 0) return null
        val rawTag = location.substring(idx + marker.length)
            .substringBefore('?')
            .substringBefore('#')
            .trim('/')
        return rawTag.takeIf { it.isNotEmpty() }
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (Int) -> Unit
    ): File {
        return withContext(Dispatchers.IO) {
            val updateDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val targetFile = File(updateDir, "evspeed-update.apk")
            if (targetFile.exists()) targetFile.delete()

            var connection: HttpURLConnection? = null
            try {
                connection = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "EVSpeed-Android")
                }

                val code = connection.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("Gagal mengunduh APK (HTTP $code).")
                }

                val totalBytes = connection.contentLengthLong
                var downloaded = 0L
                val buffer = ByteArray(8192)

                connection.inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                onProgress(pct)
                            }
                        }
                        output.flush()
                    }
                }
                onProgress(100)
                targetFile
            } finally {
                connection?.disconnect()
            }
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(settingsIntent)
            return false
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }
}
