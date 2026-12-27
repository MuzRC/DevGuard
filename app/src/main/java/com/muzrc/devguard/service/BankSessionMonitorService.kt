package com.muzrc.devguard.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.inputmethod.InputMethodManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.muzrc.devguard.MainActivity
import com.muzrc.devguard.R
import com.muzrc.devguard.SafeLaunchActivity
import com.muzrc.devguard.data.GuardPrefs
import com.muzrc.devguard.util.AdbHelper
import com.muzrc.devguard.util.AppCatalogHelper

class BankSessionMonitorService : Service() {

    private lateinit var prefs: GuardPrefs
    private val handler = Handler(Looper.getMainLooper())

    private var targetPackage: String = ""
    private var targetLabel: String = "Aplikasi Bank"
    private var sessionStartMillis: Long = 0L
    private var lastObservedPkg: String = ""
    private var countdownEndMillis: Long = 0L
    private var monitoring = false

    private val staticIgnoredPackages = setOf(
        "com.android.systemui",
        "android",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.biometric"
    )

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (!monitoring) return
            pollUsageState()
            if (monitoring) {
                handler.postDelayed(this, POLL_INTERVAL_MS)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = GuardPrefs(this)
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_RESTORE_NOW -> {
                startForegroundCompat(
                    buildNotification(
                        title = "DevGuard — Mengembalikan Tetapan...",
                        content = "Menghidupkan semula ADB & Accessibility"
                    )
                )
                restoreAndStop(manualTrigger = true)
                return START_NOT_STICKY
            }

            ACTION_START_SESSION -> {
                val pkg = intent.getStringExtra(EXTRA_TARGET_PACKAGE)?.trim().orEmpty()
                if (pkg.isBlank()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                targetPackage = pkg
                targetLabel = intent.getStringExtra(EXTRA_TARGET_LABEL)
                    ?.takeIf { it.isNotBlank() }
                    ?: AppCatalogHelper.getAppLabel(this, pkg)
                sessionStartMillis = System.currentTimeMillis()
                lastObservedPkg = pkg
                countdownEndMillis = 0L
                prefs.pendingRestoreAtMillis = 0L

                val hasUsage = AdbHelper.hasUsageStatsPermission(this)
                val pausedLabel = if (prefs.hasSavedAccessibilityToRestore()) {
                    "ADB & Accessibility dijeda"
                } else {
                    "ADB dimatikan"
                }
                val subtitle = if (hasUsage) {
                    "$pausedLabel • Auto-ON aktif bila selesai"
                } else {
                    "$pausedLabel • Tekan butang bawah bila selesai"
                }
                startForegroundCompat(
                    buildNotification(
                        title = "DevGuard — Sesi $targetLabel Aktif",
                        content = subtitle
                    )
                )

                handler.removeCallbacks(pollRunnable)
                monitoring = hasUsage
                if (monitoring) {
                    handler.postDelayed(pollRunnable, POLL_INTERVAL_MS)
                }
                return START_STICKY
            }

            else -> {
                if (!prefs.isInBankSession) {
                    stopSelf()
                }
                return START_NOT_STICKY
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        monitoring = false
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun pollUsageState() {
        if (!prefs.isInBankSession) {
            stopServiceCleanly()
            return
        }

        val pausedLabel = if (prefs.hasSavedAccessibilityToRestore()) {
            "ADB & Accessibility dijeda"
        } else {
            "ADB dimatikan"
        }

        if (!AdbHelper.hasUsageStatsPermission(this)) {
            monitoring = false
            updateNotification(
                title = "DevGuard — Sesi $targetLabel Aktif",
                content = "$pausedLabel • Tekan 'ON Balik Sekarang' bila selesai"
            )
            return
        }

        val now = System.currentTimeMillis()
        val latestPkg = queryLatestForegroundPackage(now)
        if (!latestPkg.isNullOrBlank()) {
            lastObservedPkg = latestPkg
        }

        // Beri tempoh 4 saat mula supaya aplikasi bank sempat dimuatkan sepenuhnya
        val elapsedSinceStart = now - sessionStartMillis
        if (elapsedSinceStart < INITIAL_GRACE_MS) {
            return
        }

        val watchedSet = prefs.getWatchedPackages()
        val stillInsideSafeApp = lastObservedPkg == targetPackage || lastObservedPkg in watchedSet

        if (stillInsideSafeApp) {
            if (countdownEndMillis > 0L) {
                countdownEndMillis = 0L
                prefs.pendingRestoreAtMillis = 0L
                updateNotification(
                    title = "DevGuard — Sesi $targetLabel Aktif",
                    content = "Kembali ke $targetLabel • $pausedLabel"
                )
            }
            return
        }

        // Pengguna telah keluar daripada aplikasi bank
        val delaySec = prefs.delaySeconds
        if (delaySec <= 0) {
            restoreAndStop(manualTrigger = false)
            return
        }

        if (countdownEndMillis == 0L) {
            countdownEndMillis = now + (delaySec * 1000L)
            prefs.pendingRestoreAtMillis = countdownEndMillis
        }

        val remainingMs = countdownEndMillis - now
        val remainingSec = ((remainingMs + 999L) / 1000L).toInt()
        if (remainingSec <= 0) {
            restoreAndStop(manualTrigger = false)
        } else {
            updateNotification(
                title = "DevGuard — Keluar dari $targetLabel",
                content = "Tetapan akan ON balik dalam ${remainingSec}s"
            )
        }
    }

    private fun queryLatestForegroundPackage(now: Long): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val begin = maxOf(sessionStartMillis, now - USAGE_LOOKBACK_MS)
        val events = try {
            usm.queryEvents(begin, now)
        } catch (_: Exception) {
            return null
        } ?: return null

        val resumedType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            UsageEvents.Event.ACTIVITY_RESUMED
        } else {
            @Suppress("DEPRECATION")
            UsageEvents.Event.MOVE_TO_FOREGROUND
        }

        val event = UsageEvents.Event()
        var latestPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType != resumedType) continue

            val pkg = event.packageName ?: continue
            val cls = event.className ?: ""
            if (cls == SafeLaunchActivity::class.java.name) continue
            if (shouldIgnorePackage(pkg)) continue

            latestPkg = pkg
        }
        return latestPkg
    }

    private fun shouldIgnorePackage(pkg: String): Boolean {
        if (pkg in staticIgnoredPackages) return true
        return try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.enabledInputMethodList?.any { it.packageName == pkg } == true
        } catch (_: Exception) {
            false
        }
    }

    private fun restoreAndStop(manualTrigger: Boolean) {
        monitoring = false
        handler.removeCallbacksAndMessages(null)

        val shouldRestoreUsb = prefs.savedAdbWasOn
        val shouldRestoreWifi = prefs.savedWifiAdbWasOn
        val savedA11yServices = prefs.savedAccessibilityServices
        val savedA11yWasEnabled = prefs.savedAccessibilityWasEnabled
        val shouldRestoreA11y = savedA11yServices.isNotBlank() || savedA11yWasEnabled
        val prevPkg = prefs.activeBankPackage ?: targetPackage
        val appName = if (prevPkg.isNotBlank()) {
            AppCatalogHelper.getAppLabel(this, prevPkg)
        } else {
            targetLabel
        }

        prefs.clearBankSession()

        val restoredItems = mutableListOf<String>()

        if (AdbHelper.hasSecureSettingsPermission(this)) {
            var restoredUsb = false
            var restoredWifi = false
            var restoredA11y = false

            if (shouldRestoreUsb && !AdbHelper.isAdbEnabled(this)) {
                restoredUsb = AdbHelper.setAdbEnabled(this, true)
            }
            if (shouldRestoreWifi && !AdbHelper.isWifiAdbEnabled(this)) {
                restoredWifi = AdbHelper.setWifiAdbEnabled(this, true)
            }
            if (shouldRestoreA11y) {
                restoredA11y = AdbHelper.restoreAccessibilityServices(
                    context = this,
                    services = savedA11yServices,
                    enableFlag = true
                )
            }
            // Jika manual ditekan walau tiada status asal tersimpan, hidupkan USB Debugging
            if (manualTrigger && !shouldRestoreUsb && !shouldRestoreWifi && !shouldRestoreA11y && !AdbHelper.isAdbEnabled(this)) {
                restoredUsb = AdbHelper.setAdbEnabled(this, true)
            }

            if (restoredUsb) restoredItems.add("USB ADB")
            if (restoredWifi) restoredItems.add("Wireless ADB")
            if (restoredA11y) restoredItems.add("Accessibility")
        }

        // Hantar isyarat sambung semula kepada ADBAutoMY supaya ia aktifkan semula Wireless ADB & Shizuku
        val resumedAdbAutoMy = AdbHelper.notifyAdbAutoMyResume(this)
        if (resumedAdbAutoMy) {
            restoredItems.add("ADBAutoMY")
        }

        val suffix = if (manualTrigger) " (1-Tap)" else " (Auto)"
        if (restoredItems.isNotEmpty()) {
            prefs.appendLog("Selesai $appName → ${restoredItems.joinToString(" & ")} ON balik$suffix")
        } else {
            prefs.appendLog("Sesi $appName ditamatkan$suffix")
        }

        AdbHelper.requestTileRefresh(this)
        stopServiceCleanly()
    }

    private fun stopServiceCleanly() {
        monitoring = false
        handler.removeCallbacksAndMessages(null)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun updateNotification(title: String, content: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.notify(NOTIF_ID, buildNotification(title, content))
    }

    private fun buildNotification(title: String, content: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val contentPi = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val restoreIntent = Intent(this, BankSessionMonitorService::class.java).apply {
            action = ACTION_RESTORE_NOW
        }
        val restorePi = PendingIntent.getForegroundService(
            this,
            REQ_RESTORE_NOW,
            restoreIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_shield)
            .setContentTitle(title)
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPi)
            .addAction(0, "ON Balik Sekarang", restorePi)
            .build()
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Sesi Selamat DevGuard",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Paparan status sesi bank aktif dan butang pantas hidupkan semula ADB & Accessibility."
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val ACTION_START_SESSION = "com.muzrc.devguard.ACTION_START_SESSION"
        const val ACTION_RESTORE_NOW = "com.muzrc.devguard.ACTION_RESTORE_NOW"
        const val EXTRA_TARGET_PACKAGE = "extra_target_package"
        const val EXTRA_TARGET_LABEL = "extra_target_label"

        private const val CHANNEL_ID = "devguard_safe_session"
        private const val NOTIF_ID = 4201
        private const val REQ_OPEN_APP = 4202
        private const val REQ_RESTORE_NOW = 4203
        private const val POLL_INTERVAL_MS = 1000L
        private const val INITIAL_GRACE_MS = 4000L
        private const val USAGE_LOOKBACK_MS = 20_000L

        fun startSession(context: Context, targetPackage: String, targetLabel: String) {
            val intent = Intent(context.applicationContext, BankSessionMonitorService::class.java).apply {
                action = ACTION_START_SESSION
                putExtra(EXTRA_TARGET_PACKAGE, targetPackage)
                putExtra(EXTRA_TARGET_LABEL, targetLabel)
            }
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }

        fun triggerRestoreNow(context: Context) {
            val intent = Intent(context.applicationContext, BankSessionMonitorService::class.java).apply {
                action = ACTION_RESTORE_NOW
            }
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }
    }
}
