package com.muzrc.devguard.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.muzrc.devguard.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class RemoteUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val releaseNotes: String,
    val sizeBytes: Long,
    val updatedAt: String
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val info: RemoteUpdateInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String, val latestVersion: String) : UpdateCheckResult()
    data object NotPublishedYet : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object UpdateChecker {

    private const val TIMEOUT_MS = 15_000

    suspend fun checkForUpdates(): UpdateCheckResult = withContext(Dispatchers.IO) {
        val repo = BuildConfig.GITHUB_REPO
        val bust = System.currentTimeMillis()
        val versionJsonUrl = "https://raw.githubusercontent.com/$repo/main/version.json?t=$bust"

        val remote = fetchFromVersionJson(versionJsonUrl)
            ?: fetchFromGithubReleasesApi("https://api.github.com/repos/$repo/releases/latest")

        when (remote) {
            is FetchOutcome.Success -> {
                val info = remote.info
                val hasNewerCode = info.versionCode > BuildConfig.VERSION_CODE
                val hasNewerName = info.versionCode <= 0 &&
                    compareSemVer(info.versionName, BuildConfig.VERSION_NAME) > 0

                if (hasNewerCode || hasNewerName) {
                    UpdateCheckResult.UpdateAvailable(info)
                } else {
                    UpdateCheckResult.UpToDate(
                        currentVersion = BuildConfig.VERSION_NAME,
                        latestVersion = info.versionName.ifBlank { BuildConfig.VERSION_NAME }
                    )
                }
            }
            is FetchOutcome.NotFound -> UpdateCheckResult.NotPublishedYet
            is FetchOutcome.Failure -> UpdateCheckResult.Error(remote.reason)
        }
    }

    fun openDownloadUrl(context: Context, url: String) {
        if (url.isBlank()) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun openInstallUnknownAppsSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val targeted = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching { context.startActivity(targeted) }.isSuccess
        if (!opened) {
            val fallback = Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
        }
    }

    fun getUpdatesDir(context: Context): File {
        val dir = File(context.applicationContext.cacheDir, "updates")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun cleanupOldApks(context: Context, keepFileName: String? = null) {
        runCatching {
            val dir = getUpdatesDir(context)
            dir.listFiles()?.forEach { file ->
                if (keepFileName == null || file.name != keepFileName) {
                    file.delete()
                }
            }
        }
    }

    fun verifyDownloadedApk(context: Context, apkFile: File): String? {
        if (!apkFile.exists() || apkFile.length() < 64_000L) {
            return "Fail APK tidak lengkap atau terlalu kecil."
        }

        val header = ByteArray(4)
        val readCount = runCatching {
            FileInputStream(apkFile).use { it.read(header) }
        }.getOrDefault(0)

        val validZipMagic = readCount == 4 &&
            header[0] == 0x50.toByte() &&
            header[1] == 0x4B.toByte() &&
            header[2] == 0x03.toByte() &&
            header[3] == 0x04.toByte()

        if (!validZipMagic) {
            return "Fail yang dimuat turun bukan APK sah (mungkin ralat pelayan)."
        }

        val archiveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
            }
        }.getOrNull() ?: return "Fail APK rosak dan tidak dapat dibaca oleh pemasang Android."

        if (archiveInfo.packageName != context.packageName) {
            return "Package ID APK (${archiveInfo.packageName}) tidak sepadan dengan DevGuard."
        }

        return null
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        return try {
            val apkUri = FileProvider.getUriForFile(
                context.applicationContext,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            context.startActivity(installIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.2f MB", mb)
    }

    private sealed class FetchOutcome {
        data class Success(val info: RemoteUpdateInfo) : FetchOutcome()
        data object NotFound : FetchOutcome()
        data class Failure(val reason: String) : FetchOutcome()
    }

    private fun fetchFromVersionJson(urlString: String): FetchOutcome? {
        return try {
            val response = httpGet(urlString)
            if (response.code == 404) return null
            if (response.code !in 200..299 || response.body.isBlank()) {
                return FetchOutcome.Failure("Gagal baca version.json (HTTP ${response.code})")
            }

            val json = JSONObject(response.body)
            val versionCode = json.optInt("versionCode", 0)
            val versionName = json.optString("versionName")
                .ifBlank { json.optString("latestVersion") }
                .removePrefix("v")
            val apkUrl = json.optString("apkUrl")
                .ifBlank { json.optString("downloadUrl") }
            val releaseNotes = json.optString("releaseNotes", "")
            val sizeBytes = json.optLong("size", -1L)
            val updatedAt = json.optString("updatedAt", "")

            if (versionName.isBlank() && versionCode <= 0) {
                return FetchOutcome.Failure("Format version.json tidak sah.")
            }

            FetchOutcome.Success(
                RemoteUpdateInfo(
                    versionCode = versionCode,
                    versionName = versionName,
                    apkUrl = apkUrl,
                    releaseNotes = releaseNotes,
                    sizeBytes = sizeBytes,
                    updatedAt = updatedAt
                )
            )
        } catch (e: Exception) {
            FetchOutcome.Failure("Ralat sambungan: ${e.localizedMessage ?: "Tiada internet"}")
        }
    }

    private fun fetchFromGithubReleasesApi(urlString: String): FetchOutcome {
        return try {
            val response = httpGet(urlString)
            if (response.code == 404) return FetchOutcome.NotFound
            if (response.code !in 200..299 || response.body.isBlank()) {
                return FetchOutcome.Failure("Gagal semak GitHub Releases (HTTP ${response.code})")
            }

            val json = JSONObject(response.body)
            val tagName = json.optString("tag_name", "").removePrefix("v")
            val body = json.optString("body", "")
            val publishedAt = json.optString("published_at", "").take(10)

            var apkUrl = json.optString("html_url", "")
            var sizeBytes = -1L
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", apkUrl)
                        sizeBytes = asset.optLong("size", -1L)
                        break
                    }
                }
            }

            FetchOutcome.Success(
                RemoteUpdateInfo(
                    versionCode = 0,
                    versionName = tagName,
                    apkUrl = apkUrl,
                    releaseNotes = body,
                    sizeBytes = sizeBytes,
                    updatedAt = publishedAt
                )
            )
        } catch (e: Exception) {
            FetchOutcome.Failure("Ralat sambungan: ${e.localizedMessage ?: "Tiada internet"}")
        }
    }

    private data class HttpResponse(val code: Int, val body: String)

    private fun httpGet(urlString: String): HttpResponse {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "DevGuard-Android/${BuildConfig.VERSION_NAME}")
            setRequestProperty("Cache-Control", "no-cache")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = if (stream != null) {
                BufferedReader(InputStreamReader(stream)).use { it.readText() }
            } else {
                ""
            }
            HttpResponse(code, text)
        } finally {
            conn.disconnect()
        }
    }

    private fun compareSemVer(remote: String, local: String): Int {
        val rParts = remote.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val lParts = local.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }
}
