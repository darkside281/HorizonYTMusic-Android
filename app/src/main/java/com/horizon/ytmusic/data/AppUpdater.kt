package com.horizon.ytmusic.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.horizon.ytmusic.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UpdateState(
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val latestVersion: String = "",
    val hasUpdate: Boolean = false,
    val downloadUrl: String = "",
    val releaseUrl: String = RELEASES_PAGE_URL,
    val statusMessage: String = "",
) {
    companion object {
        const val RELEASES_PAGE_URL = "https://github.com/darkside281/HorizonYTMusic-Android/releases/latest"
    }
}

object AppUpdater {

    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/darkside281/HorizonYTMusic-Android/releases/latest"

    suspend fun checkForUpdate(): UpdateState = withContext(Dispatchers.IO) {
        val current = BuildConfig.VERSION_NAME
        try {
            val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "HorizonYTMusic-Android/$current")
            }
            val (code, body) = try {
                val status = conn.responseCode
                val stream = if (status in 200..299) conn.inputStream else conn.errorStream
                status to (stream?.bufferedReader()?.use { it.readText() }.orEmpty())
            } finally {
                conn.disconnect()
            }

            if (code !in 200..299) {
                return@withContext UpdateState(
                    currentVersion = current,
                    statusMessage = "Update check failed (HTTP $code)",
                )
            }

            val root = JSONObject(body)
            val tagName = root.optString("tag_name", "").trim()
            val latest = tagName.removePrefix("v").removePrefix("V").ifBlank { current }
            val htmlUrl = root.optString("html_url", UpdateState.RELEASES_PAGE_URL)

            var apkUrl = ""
            val assets = root.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("https://")) {
                        apkUrl = url
                        if (name.contains("Horizon", ignoreCase = true)) break
                    }
                }
            }

            val hasUpdate = compareSemver(latest, current) > 0
            val msg = when {
                hasUpdate && apkUrl.isNotBlank() -> "New version v$latest available!"
                hasUpdate -> "v$latest found (APK still building on GitHub)"
                else -> "You're up to date (v$current)"
            }

            UpdateState(
                currentVersion = current,
                latestVersion = latest,
                hasUpdate = hasUpdate,
                downloadUrl = apkUrl,
                releaseUrl = htmlUrl,
                statusMessage = msg,
            )
        } catch (t: Throwable) {
            UpdateState(
                currentVersion = current,
                statusMessage = "Update check failed: ${t.message ?: "Offline"}",
            )
        }
    }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(updatesDir, "Horizon-YT-Music-Update.apk")
            if (outFile.exists()) outFile.delete()

            // Follow GitHub release redirects explicitly across hosts
            var currentUrl = downloadUrl
            var redirects = 0
            var conn: HttpURLConnection
            while (true) {
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = true
                    connectTimeout = 12000
                    readTimeout = 20000
                    setRequestProperty("User-Agent", "HorizonYTMusic-Android/${BuildConfig.VERSION_NAME}")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                        ?: error("Redirect missing Location header")
                    conn.disconnect()
                    currentUrl = location
                    redirects += 1
                    if (redirects > 6) error("Too many redirects")
                } else if (code in 200..299) {
                    break
                } else {
                    conn.disconnect()
                    error("Download failed (HTTP $code)")
                }
            }

            try {
                val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: -1L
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
                        output.flush()
                    }
                }
                onProgress(1f)
            } finally {
                conn.disconnect()
            }

            require(outFile.exists() && outFile.length() > 100_000L) {
                "Downloaded APK is incomplete"
            }
            outFile
        }
    }

    /**
     * Launches Android's native package installer for [apkFile], or opens the system
     * "Install unknown apps" settings page if permission has not been granted yet.
     * Returns true if the installer was launched, false if user needs to grant permission first.
     */
    fun launchInstaller(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(settingsIntent)
            return false
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            apkFile,
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }

    fun compareSemver(a: String, b: String): Int {
        val pa = a.removePrefix("v").removePrefix("V").split(".").map { it.toIntOrNull() ?: 0 }
        val pb = b.removePrefix("v").removePrefix("V").split(".").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until 3) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va > vb) return 1
            if (va < vb) return -1
        }
        return 0
    }
}
