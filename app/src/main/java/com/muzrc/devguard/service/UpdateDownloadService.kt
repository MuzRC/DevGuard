package com.muzrc.devguard.service

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.muzrc.devguard.BuildConfig
import com.muzrc.devguard.MainActivity
import com.muzrc.devguard.R
import com.muzrc.devguard.data.GuardPrefs
import com.muzrc.devguard.util.UpdateChecker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed class UpdateDownloadState {
    data object Idle : UpdateDownloadState()

    data class Downloading(
        val versionName: String,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val progressPercent: Int
    ) : UpdateDownloadState()

    data class Verifying(val versionName: String) : UpdateDownloadState()

    data class NeedsInstallPermission(
        val versionName: String,
        val apkPath: String,
        val totalBytes: Long
    ) : UpdateDownloadState()

    data class ReadyToInstall(
        val versionName: String,
        val apkPath: String,
        val totalBytes: Long,
        val autoTriggered: Boolean
    ) : UpdateDownloadState()

    data class Error(
        val versionName: String,
        val apkUrl: String,
        val expectedSize: Long,
        val message: String
    ) : UpdateDownloadState()
}

class UpdateDownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL_DOWNLOAD -> {
                downloadJob?.cancel()
                _state.value = UpdateDownloadState.Idle
                releaseLocks()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START_DOWNLOAD -> {
                val apkUrl = intent.getStringExtra(EXTRA_APK_URL)?.trim().orEmpty()
                val versionName = intent.getStringExtra(EXTRA_VERSION_NAME)?.trim().orEmpty()
                    .ifBlank { "terkini" }
                val expectedSize = intent.getLongExtra(EXTRA_EXPECTED_SIZE, -1L)

                if (apkUrl.isBlank()) {
                    stopSelf()
                    return START_NOT_STICKY
                }

                if (downloadJob?.isActive == true) {
                    return START_NOT_STICKY
                }

                cancelCompleteNotification()
                startForegroundCompat(
                    buildProgressNotification(
                        title = "Memuat turun DevGuard v$versionName",
                        content = "Menyambung ke GitHub...",
                        progress = 0,
                        indeterminate = true
                    )
                )

                _state.value = UpdateDownloadState.Downloading(
                    versionName = versionName,
                    downloadedBytes = 0L,
                    totalBytes = expectedSize,
                    progressPercent = 0
                )

                acquireLocks()
                downloadJob = serviceScope.launch {
                    runDownload(apkUrl, versionName, expectedSize)
                }
                return START_NOT_STICKY
            }

            else -> {
                if (downloadJob?.isActive != true) {
                    stopSelf()
                }
                return START_NOT_STICKY
            }
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        downloadJob?.cancel()
        releaseLocks()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        downloadJob?.cancel()
        serviceScope.cancel()
        releaseLocks()
        super.onDestroy()
    }

    private fun runDownload(apkUrl: String, versionName: String, expectedSize: Long) {
        val updatesDir = UpdateChecker.getUpdatesDir(this)
        val safeVer = versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val finalFile = File(updatesDir, "DevGuard-v$safeVer.apk")
        val partFile = File(updatesDir, "DevGuard-v$safeVer.apk.part")

        var connection: HttpURLConnection? = null
        try {
            UpdateChecker.cleanupOldApks(this)
            connection = openConnectionWithRedirects(apkUrl)

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw IllegalStateException("Pelayan menolak muat turun (HTTP $responseCode)")
            }

            val contentLength = connection.contentLengthLong.takeIf { it > 0L } ?: expectedSize
            var downloaded = 0L
            var lastUiEmitMs = 0L
            var lastNotifPercent = -1

            BufferedInputStream(connection.inputStream, BUFFER_SIZE).use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (serviceScope.isActive) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read

                        val now = System.currentTimeMillis()
                        val percent = if (contentLength > 0L) {
                            ((downloaded * 100L) / contentLength).toInt().coerceIn(0, 100)
                        } else {
                            -1
                        }

                        if (now - lastUiEmitMs >= 300L || percent == 100) {
                            lastUiEmitMs = now
                            _state.value = UpdateDownloadState.Downloading(
                                versionName = versionName,
                                downloadedBytes = downloaded,
                                totalBytes = contentLength,
                                progressPercent = percent.coerceAtLeast(0)
                            )
                            if (percent < 0 || percent != lastNotifPercent) {
                                lastNotifPercent = percent
                                val progressText = buildProgressText(downloaded, contentLength, percent)
                                updateProgressNotification(
                                    title = "Memuat turun DevGuard v$versionName",
                                    content = progressText,
                                    progress = percent.coerceAtLeast(0),
                                    indeterminate = percent < 0
                                )
                            }
                        }
                    }
                    output.flush()
                    runCatching { output.fd.sync() }
                }
            }

            if (!serviceScope.isActive) {
                partFile.delete()
                return
            }

            if (contentLength > 0L && downloaded < contentLength) {
                partFile.delete()
                throw IllegalStateException("Muat turun terputus sebelum selesai ($downloaded / $contentLength bait).")
            }

            _state.value = UpdateDownloadState.Verifying(versionName)
            updateProgressNotification(
                title = "Mengesahkan DevGuard v$versionName",
                content = "Menyemak integriti fail APK sebelum pemasangan...",
                progress = 100,
                indeterminate = true
            )

            if (finalFile.exists()) {
                finalFile.delete()
            }
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            val verifyError = UpdateChecker.verifyDownloadedApk(this, finalFile)
            if (verifyError != null) {
                finalFile.delete()
                throw IllegalStateException(verifyError)
            }

            GuardPrefs(this).appendLog("Kemaskini v$versionName selesai dimuat turun")

            // Lepaskan kunci & tamatkan foreground service dahulu sebelum pemasangan untuk elak freeze
            releaseLocks()
            stopForeground(STOP_FOREGROUND_REMOVE)

            val canInstall = UpdateChecker.canRequestPackageInstalls(this)
            if (!canInstall) {
                _state.value = UpdateDownloadState.NeedsInstallPermission(
                    versionName = versionName,
                    apkPath = finalFile.absolutePath,
                    totalBytes = finalFile.length()
                )
            } else {
                _state.value = UpdateDownloadState.ReadyToInstall(
                    versionName = versionName,
                    apkPath = finalFile.absolutePath,
                    totalBytes = finalFile.length(),
                    autoTriggered = false
                )
            }

            // Papar notifikasi siap dipasang jika skrin sedang padam atau aplikasi di latar belakang
            if (!isDeviceReadyForImmediateInstall(this) || !isAppInForeground) {
                showInstallReadyNotification(versionName, needsPermission = !canInstall)
            }

            stopSelf()
        } catch (_: CancellationException) {
            partFile.delete()
            _state.value = UpdateDownloadState.Idle
            releaseLocks()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } catch (e: Exception) {
            partFile.delete()
            val msg = e.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Gagal memuat turun fail kemaskini."
            _state.value = UpdateDownloadState.Error(
                versionName = versionName,
                apkUrl = apkUrl,
                expectedSize = expectedSize,
                message = msg
            )
            releaseLocks()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } finally {
            connection?.disconnect()
        }
    }

    private fun openConnectionWithRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "DevGuard-Android/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "application/octet-stream, */*")
                setRequestProperty("Cache-Control", "no-cache")
            }
            val code = conn.responseCode
            if (code in setOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Pautan lencongan kosong (HTTP $code)")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Terlalu banyak lencongan URL muat turun.")
    }

    private fun acquireLocks() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (wakeLock == null && pm != null) {
                wakeLock = pm.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "DevGuard:UpdateDownloadWakeLock"
                ).apply {
                    setReferenceCounted(false)
                    acquire(WAKELOCK_TIMEOUT_MS)
                }
            }
        }
        runCatching {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (wifiLock == null && wm != null) {
                val lockMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm.createWifiLock(lockMode, "DevGuard:UpdateWifiLock").apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }
        }
    }

    private fun releaseLocks() {
        runCatching {
            wakeLock?.let { if (it.isHeld) it.release() }
        }
        wakeLock = null
        runCatching {
            wifiLock?.let { if (it.isHeld) it.release() }
        }
        wifiLock = null
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_PROGRESS_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIF_PROGRESS_ID, notification)
        }
    }

    private fun updateProgressNotification(
        title: String,
        content: String,
        progress: Int,
        indeterminate: Boolean
    ) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.notify(
            NOTIF_PROGRESS_ID,
            buildProgressNotification(title, content, progress, indeterminate)
        )
    }

    private fun buildProgressNotification(
        title: String,
        content: String,
        progress: Int,
        indeterminate: Boolean
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val contentPi = PendingIntent.getActivity(
            this,
            REQ_OPEN_PROGRESS,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(this, UpdateDownloadService::class.java).apply {
            action = ACTION_CANCEL_DOWNLOAD
        }
        val cancelPi = PendingIntent.getService(
            this,
            REQ_CANCEL_DOWNLOAD,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_PROGRESS_ID)
            .setSmallIcon(R.drawable.ic_qs_shield)
            .setContentTitle(title)
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(100, progress, indeterminate)
            .setContentIntent(contentPi)
            .addAction(0, "Batal", cancelPi)
            .build()
    }

    private fun showInstallReadyNotification(versionName: String, needsPermission: Boolean) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val installIntent = Intent(this, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_TRIGGER_INSTALL, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val contentPi = PendingIntent.getActivity(
            this,
            REQ_OPEN_INSTALL,
            installIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = if (needsPermission) {
            "Ketik untuk benarkan izin pasang APK dan pasang v$versionName."
        } else {
            "Muat turun selesai. Ketik untuk pasang v$versionName sekarang."
        }

        val notif = NotificationCompat.Builder(this, CHANNEL_COMPLETE_ID)
            .setSmallIcon(R.drawable.ic_qs_shield)
            .setContentTitle("DevGuard v$versionName Sedia Dipasang")
            .setContentText(bodyText)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(contentPi)
            .build()

        manager.notify(NOTIF_COMPLETE_ID, notif)
    }

    private fun cancelCompleteNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.cancel(NOTIF_COMPLETE_ID)
    }

    private fun ensureNotificationChannels() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val progressChannel = NotificationChannel(
            CHANNEL_PROGRESS_ID,
            "Muat Turun Kemaskini DevGuard",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Paparan progres muat turun kemaskini APK walaupun skrin ditutup."
            setShowBadge(false)
        }

        val completeChannel = NotificationChannel(
            CHANNEL_COMPLETE_ID,
            "Kemaskini Sedia Dipasang",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Pemberitahuan apabila APK kemaskini selesai dimuat turun dan sedia dipasang."
        }

        manager.createNotificationChannel(progressChannel)
        manager.createNotificationChannel(completeChannel)
    }

    private fun buildProgressText(downloaded: Long, total: Long, percent: Int): String {
        val dlText = UpdateChecker.formatFileSize(downloaded).ifBlank { "0.00 MB" }
        return if (total > 0L && percent >= 0) {
            val totalText = UpdateChecker.formatFileSize(total)
            "$percent% • $dlText / $totalText (kekal aktif walau skrin off)"
        } else {
            "$dlText dimuat turun (kekal aktif walau skrin off)"
        }
    }

    companion object {
        const val ACTION_START_DOWNLOAD = "com.muzrc.devguard.ACTION_START_UPDATE_DOWNLOAD"
        const val ACTION_CANCEL_DOWNLOAD = "com.muzrc.devguard.ACTION_CANCEL_UPDATE_DOWNLOAD"
        const val EXTRA_APK_URL = "extra_apk_url"
        const val EXTRA_VERSION_NAME = "extra_version_name"
        const val EXTRA_EXPECTED_SIZE = "extra_expected_size"

        private const val CHANNEL_PROGRESS_ID = "devguard_update_progress"
        private const val CHANNEL_COMPLETE_ID = "devguard_update_complete"
        private const val NOTIF_PROGRESS_ID = 4301
        private const val NOTIF_COMPLETE_ID = 4302
        private const val REQ_OPEN_PROGRESS = 4303
        private const val REQ_CANCEL_DOWNLOAD = 4304
        private const val REQ_OPEN_INSTALL = 4305
        private const val BUFFER_SIZE = 16 * 1024
        private const val CONNECT_TIMEOUT_MS = 20_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val WAKELOCK_TIMEOUT_MS = 15 * 60 * 1000L
        private const val MAX_REDIRECTS = 6

        private val _state = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
        val state: StateFlow<UpdateDownloadState> = _state.asStateFlow()

        @Volatile
        var isAppInForeground: Boolean = false
            private set

        fun setAppInForeground(inForeground: Boolean) {
            isAppInForeground = inForeground
        }

        fun startDownload(
            context: Context,
            apkUrl: String,
            versionName: String,
            expectedSize: Long
        ) {
            val intent = Intent(context.applicationContext, UpdateDownloadService::class.java).apply {
                action = ACTION_START_DOWNLOAD
                putExtra(EXTRA_APK_URL, apkUrl)
                putExtra(EXTRA_VERSION_NAME, versionName)
                putExtra(EXTRA_EXPECTED_SIZE, expectedSize)
            }
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }

        fun cancelDownload(context: Context) {
            val intent = Intent(context.applicationContext, UpdateDownloadService::class.java).apply {
                action = ACTION_CANCEL_DOWNLOAD
            }
            runCatching { context.applicationContext.startService(intent) }
        }

        fun resetState() {
            _state.value = UpdateDownloadState.Idle
        }

        fun isDeviceReadyForImmediateInstall(context: Context): Boolean {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            val screenOn = pm?.isInteractive ?: true
            val locked = km?.isKeyguardLocked ?: false
            return screenOn && !locked
        }

        fun tryLaunchInstaller(context: Context, forceManual: Boolean): Boolean {
            val current = _state.value
            val (versionName, apkPath, totalBytes, alreadyAutoTriggered) = when (current) {
                is UpdateDownloadState.ReadyToInstall ->
                    Quad(current.versionName, current.apkPath, current.totalBytes, current.autoTriggered)
                is UpdateDownloadState.NeedsInstallPermission ->
                    Quad(current.versionName, current.apkPath, current.totalBytes, false)
                else -> return false
            }

            if (!forceManual && alreadyAutoTriggered) {
                return false
            }

            if (!forceManual && (!isAppInForeground || !isDeviceReadyForImmediateInstall(context))) {
                return false
            }

            val apkFile = File(apkPath)
            if (!apkFile.exists()) {
                _state.value = UpdateDownloadState.Idle
                return false
            }

            if (!UpdateChecker.canRequestPackageInstalls(context)) {
                _state.value = UpdateDownloadState.NeedsInstallPermission(
                    versionName = versionName,
                    apkPath = apkPath,
                    totalBytes = totalBytes
                )
                if (forceManual) {
                    UpdateChecker.openInstallUnknownAppsSettings(context)
                }
                return false
            }

            // Tandakan autoTriggered sebelum lancar pemasang supaya tidak berulang atau freeze
            _state.value = UpdateDownloadState.ReadyToInstall(
                versionName = versionName,
                apkPath = apkPath,
                totalBytes = totalBytes,
                autoTriggered = true
            )

            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(NOTIF_COMPLETE_ID)

            return UpdateChecker.launchApkInstaller(context, apkFile)
        }

        private data class Quad(
            val versionName: String,
            val apkPath: String,
            val totalBytes: Long,
            val autoTriggered: Boolean
        )
    }
}
