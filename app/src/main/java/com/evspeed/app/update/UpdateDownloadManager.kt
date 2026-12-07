package com.evspeed.app.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

sealed class DownloadOutcome {
    data class Ready(val apkFile: File) : DownloadOutcome()
    data class Failed(val reason: String) : DownloadOutcome()
}

object UpdateDownloadManager {

    private const val UPDATES_SUBDIR = "updates"

    fun enqueueAndTrack(
        context: Context,
        apkUrl: String,
        tagName: String
    ): Pair<Long, File> {
        cleanupOldApks(context)
        val safeTag = tagName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val fileName = "EVSpeed-$safeTag.apk"
        val relativePath = "$UPDATES_SUBDIR/$fileName"

        val baseDownloads = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val targetDir = File(baseDownloads, UPDATES_SUBDIR).apply { mkdirs() }
        val targetFile = File(targetDir, fileName)
        if (targetFile.exists()) targetFile.delete()

        val request = DownloadManager.Request(Uri.parse(apkUrl)).apply {
            setTitle("EV Speed $tagName")
            setDescription("Downloading EV Speed update APK")
            setMimeType("application/vnd.android.package-archive")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
            setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, relativePath)
        }

        val dm = context.getSystemService(DownloadManager::class.java)
            ?: throw IllegalStateException("DownloadManager unavailable")
        val downloadId = dm.enqueue(request)
        return downloadId to targetFile
    }

    suspend fun awaitCompletion(
        context: Context,
        downloadId: Long,
        targetFile: File,
        onProgress: (Int) -> Unit
    ): DownloadOutcome = withContext(Dispatchers.IO) {
        val dm = context.getSystemService(DownloadManager::class.java)
            ?: return@withContext DownloadOutcome.Failed("DownloadManager unavailable")

        val query = DownloadManager.Query().setFilterById(downloadId)
        while (true) {
            dm.query(query)?.use { cursor ->
                if (!cursor.moveToFirst()) {
                    return@withContext DownloadOutcome.Failed("Download canceled")
                }
                val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                val downloadedIdx = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val totalIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)

                val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else DownloadManager.STATUS_FAILED
                val downloaded = if (downloadedIdx >= 0) cursor.getLong(downloadedIdx) else 0L
                val total = if (totalIdx >= 0) cursor.getLong(totalIdx) else -1L

                if (total > 0L) {
                    val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                    onProgress(pct)
                }

                when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        onProgress(100)
                        return@withContext DownloadOutcome.Ready(targetFile)
                    }
                    DownloadManager.STATUS_FAILED -> {
                        val reasonIdx = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)
                        val reason = if (reasonIdx >= 0) cursor.getInt(reasonIdx) else -1
                        return@withContext DownloadOutcome.Failed("Download failed (code $reason)")
                    }
                }
            }
            delay(400L)
        }
        @Suppress("UNREACHABLE_CODE")
        DownloadOutcome.Failed("Download interrupted")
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

    /** Removes leftover cached/downloaded update APKs on app startup after installation completes. */
    fun cleanupOldApks(context: Context) {
        runCatching {
            File(context.cacheDir, UPDATES_SUBDIR).listFiles()?.forEach { file ->
                if (file.name.endsWith(".apk", ignoreCase = true)) {
                    file.delete()
                }
            }
            val extUpdates = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), UPDATES_SUBDIR)
            extUpdates.listFiles()?.forEach { file ->
                if (file.name.endsWith(".apk", ignoreCase = true)) {
                    file.delete()
                }
            }
        }
    }
}
