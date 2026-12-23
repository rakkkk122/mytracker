package com.example.tracker.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.tracker.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

data class ReleaseInfo(
    val tagName: String,
    val body: String,
    val downloadUrl: String,
    val publishedAtIso: String,
    val publishedAtMillis: Long
)

sealed interface UpdateCheckResult {
    data class NewUpdateAvailable(val releaseInfo: ReleaseInfo) : UpdateCheckResult
    data object NoUpdateAvailable : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object AppUpdateManager {
    // Placeholder / constants for GitHub Repository details
    const val GITHUB_OWNER = "rakkkk122"
    const val GITHUB_REPO = "mytracker"

    // 10-minute buffer to allow time for building and uploading the APK to GitHub Releases
    private const val BUFFER_MILLIS = 10 * 60 * 1000L

    suspend fun checkForUpdate(
        owner: String = GITHUB_OWNER,
        repo: String = GITHUB_REPO
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val urlString = "https://api.github.com/repos/$owner/$repo/releases/latest"
            val connection = URL(urlString).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "Tracker-App")
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000

            val responseCode = connection.responseCode
            if (responseCode != 200) {
                return@withContext UpdateCheckResult.Error("HTTP error $responseCode dari GitHub Releases")
            }

            val jsonString = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(jsonString)

            val tagName = json.optString("tag_name", "Versi Baru")
            val body = json.optString("body", "Tidak ada rincian perubahan.")
            val publishedAtIso = json.optString("published_at", "")

            val assets = json.optJSONArray("assets")
            var downloadUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true) || url.endsWith(".apk", ignoreCase = true)) {
                        downloadUrl = url
                        break
                    }
                }
            }

            if (downloadUrl.isNullOrEmpty()) {
                return@withContext UpdateCheckResult.Error("File APK tidak ditemukan pada release terbaru.")
            }

            val publishedAtMillis = if (publishedAtIso.isNotBlank()) {
                try {
                    Instant.parse(publishedAtIso).toEpochMilli()
                } catch (_: Exception) {
                    0L
                }
            } else {
                0L
            }

            // Compare published_at timestamp against BuildConfig.BUILD_TIME_MILLIS with 10-minute buffer
            val buildTime = BuildConfig.BUILD_TIME_MILLIS
            val isNewer = publishedAtMillis > (buildTime + BUFFER_MILLIS)

            if (isNewer) {
                UpdateCheckResult.NewUpdateAvailable(
                    ReleaseInfo(
                        tagName = tagName,
                        body = body,
                        downloadUrl = downloadUrl,
                        publishedAtIso = publishedAtIso,
                        publishedAtMillis = publishedAtMillis
                    )
                )
            } else {
                UpdateCheckResult.NoUpdateAvailable
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.localizedMessage ?: "Terjadi kesalahan saat memeriksa pembaruan.")
        }
    }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        onProgress: (progress: Int) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        val apkFile = File(context.cacheDir, "update.apk")
        if (apkFile.exists()) {
            apkFile.delete()
        }

        val connection = openConnectionWithRedirects(downloadUrl)
        val contentLength = connection.contentLengthLong

        connection.inputStream.use { input ->
            FileOutputStream(apkFile).use { output ->
                val buffer = ByteArray(8192)
                var bytesRead: Int
                var totalBytesRead = 0L

                while (input.read(buffer).also { bytesRead = it } != -1) {
                    output.write(buffer, 0, bytesRead)
                    totalBytesRead += bytesRead
                    if (contentLength > 0) {
                        val progress = ((totalBytesRead * 100) / contentLength).toInt()
                        onProgress(progress)
                    }
                }
                output.flush()
            }
        }
        apkFile
    }

    private fun openConnectionWithRedirects(initialUrl: String, maxRedirects: Int = 5): HttpURLConnection {
        var url = initialUrl
        var redirects = 0
        while (redirects < maxRedirects) {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", "Tracker-App")
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.instanceFollowRedirects = false
            val responseCode = connection.responseCode
            if (responseCode in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (!location.isNullOrEmpty()) {
                    url = location
                    redirects++
                    continue
                }
            }
            return connection
        }
        throw IOException("Pengalihan terlalu banyak (too many redirects)")
    }

    fun canInstallPackages(context: Context): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    fun openInstallPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        )
        context.startActivity(intent)
    }

    fun installApk(context: Context, apkFile: File) {
        val apkUri: Uri = FileProvider.getUriForFile(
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
    }
}
