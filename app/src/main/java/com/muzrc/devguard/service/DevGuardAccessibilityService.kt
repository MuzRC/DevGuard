package com.muzrc.devguard.service

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.muzrc.devguard.R
import com.muzrc.devguard.data.GuardMode
import com.muzrc.devguard.data.GuardPrefs
import com.muzrc.devguard.util.AdbHelper
import com.muzrc.devguard.util.AppCatalogHelper

class DevGuardAccessibilityService : AccessibilityService() {

    private lateinit var prefs: GuardPrefs
    private val mainHandler = Handler(Looper.getMainLooper())
    private var countdownRunnable: Runnable? = null
    private var receiverRegistered = false

    private val staticIgnoredPackages = setOf(
        "com.android.systemui",
        "android",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.biometric"
    )

    private val restoreNowReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_RESTORE_NOW) {
                cancelPendingRestore()
                restoreSettingsNow(manualTrigger = true)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = GuardPrefs(this)
        ensureNotificationChannel()
        registerRestoreReceiver()
        prefs.appendLog("Servis pemantau DevGuard aktif.")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (!::prefs.isInitialized) prefs = GuardPrefs(this)
        if (!prefs.isMasterEnabled) return

        val pkg = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        if (shouldIgnorePackage(pkg)) return

        val watchedApps = prefs.getWatchedApps()
        val matchedMode = watchedApps[pkg]

        if (matchedMode != null) {
            handleWatchedAppEntered(pkg, matchedMode)
        } else {
            handleOtherAppEntered()
        }
    }

    override fun onInterrupt() {
        // Tiada tindakan tambahan diperlukan
    }

    override fun onDestroy() {
        cancelPendingRestore()
        if (receiverRegistered) {
            runCatching { unregisterReceiver(restoreNowReceiver) }
            receiverRegistered = false
        }
        super.onDestroy()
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

    private fun handleWatchedAppEntered(pkg: String, mode: GuardMode) {
        cancelPendingRestore()

        if (!AdbHelper.hasSecureSettingsPermission(this)) {
            if (!prefs.isInBankSession) {
                val appName = AppCatalogHelper.getAppLabel(this, pkg)
                prefs.appendLog("$appName dibuka tetapi izin WRITE_SECURE_SETTINGS tiada.")
            }
            return
        }

        val currentAdb = AdbHelper.isAdbEnabled(this)
        val currentDev = AdbHelper.isDevOptionsEnabled(this)

        if (!prefs.isInBankSession) {
            prefs.isInBankSession = true
            prefs.activeBankPackage = pkg
            prefs.savedAdbWasOn = currentAdb
            prefs.savedDevWasOn = currentDev
        } else {
            prefs.activeBankPackage = pkg
            if (currentAdb) prefs.savedAdbWasOn = true
            if (currentDev) prefs.savedDevWasOn = true
        }

        val appName = AppCatalogHelper.getAppLabel(this, pkg)
        when (mode) {
            GuardMode.ADB_ONLY -> {
                if (currentAdb) {
                    val ok = AdbHelper.setAdbEnabled(this, false)
                    prefs.appendLog(
                        if (ok) "$appName dibuka → ADB OFF"
                        else "$appName dibuka → Gagal matikan ADB"
                    )
                }
            }
            GuardMode.ADB_AND_DEV -> {
                var changed = false
                if (currentAdb) {
                    AdbHelper.setAdbEnabled(this, false)
                    changed = true
                }
                if (currentDev) {
                    AdbHelper.setDevOptionsEnabled(this, false)
                    changed = true
                }
                if (changed) {
                    prefs.appendLog("$appName dibuka → ADB & Dev Options OFF")
                }
            }
        }
    }

    private fun handleOtherAppEntered() {
        if (!prefs.isInBankSession) return
        if (countdownRunnable != null) return

        val delaySec = prefs.delaySeconds
        if (delaySec <= 0) {
            restoreSettingsNow(manualTrigger = false)
        } else {
            startRestoreCountdown(delaySec)
        }
    }

    private fun startRestoreCountdown(totalSeconds: Int) {
        val targetMillis = System.currentTimeMillis() + (totalSeconds * 1000L)
        prefs.pendingRestoreAtMillis = targetMillis

        val runnable = object : Runnable {
            override fun run() {
                val remainingMs = prefs.pendingRestoreAtMillis - System.currentTimeMillis()
                val remainingSec = ((remainingMs + 999L) / 1000L).toInt()

                if (remainingSec <= 0) {
                    countdownRunnable = null
                    dismissCountdownNotification()
                    restoreSettingsNow(manualTrigger = false)
                } else {
                    showCountdownNotification(remainingSec)
                    mainHandler.postDelayed(this, 1000L)
                }
            }
        }

        countdownRunnable = runnable
        mainHandler.post(runnable)
    }

    private fun cancelPendingRestore() {
        countdownRunnable?.let { mainHandler.removeCallbacks(it) }
        countdownRunnable = null
        if (::prefs.isInitialized) {
            prefs.pendingRestoreAtMillis = 0L
        }
        dismissCountdownNotification()
    }

    private fun restoreSettingsNow(manualTrigger: Boolean) {
        if (!prefs.isInBankSession) return

        val shouldRestoreDev = prefs.savedDevWasOn
        val shouldRestoreAdb = prefs.savedAdbWasOn
        val prevPkg = prefs.activeBankPackage
        val appName = if (!prevPkg.isNullOrBlank()) {
            AppCatalogHelper.getAppLabel(this, prevPkg)
        } else {
            "Aplikasi bank"
        }

        prefs.clearBankSession()

        if (!AdbHelper.hasSecureSettingsPermission(this)) return

        var restoredDev = false
        var restoredAdb = false

        if (shouldRestoreDev && !AdbHelper.isDevOptionsEnabled(this)) {
            restoredDev = AdbHelper.setDevOptionsEnabled(this, true)
        }
        if (shouldRestoreAdb && !AdbHelper.isAdbEnabled(this)) {
            restoredAdb = AdbHelper.setAdbEnabled(this, true)
        }

        val suffix = if (manualTrigger) " (manual)" else ""
        when {
            restoredDev && restoredAdb ->
                prefs.appendLog("$appName ditutup → Dev Options & ADB ON balik$suffix")
            restoredAdb ->
                prefs.appendLog("$appName ditutup → ADB ON balik$suffix")
            restoredDev ->
                prefs.appendLog("$appName ditutup → Dev Options ON balik$suffix")
        }
    }

    private fun registerRestoreReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter(ACTION_RESTORE_NOW)
        ContextCompat.registerReceiver(
            this,
            restoreNowReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Pemasa On-Balik DevGuard",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Kiraan detik sebelum USB Debugging dihidupkan semula."
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun showCountdownNotification(secondsLeft: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val restoreIntent = Intent(ACTION_RESTORE_NOW).setPackage(packageName)
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            REQ_RESTORE_NOW,
            restoreIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_shield)
            .setContentTitle("DevGuard — Menunggu On-Balik")
            .setContentText("USB Debugging akan dihidupkan semula dalam ${secondsLeft}s")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Hidupkan Sekarang", pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(this).notify(NOTIF_ID_COUNTDOWN, notification)
        }
    }

    private fun dismissCountdownNotification() {
        runCatching {
            NotificationManagerCompat.from(this).cancel(NOTIF_ID_COUNTDOWN)
        }
    }

    companion object {
        const val ACTION_RESTORE_NOW = "com.muzrc.devguard.ACTION_RESTORE_NOW"
        private const val CHANNEL_ID = "devguard_restore_timer"
        private const val NOTIF_ID_COUNTDOWN = 4102
        private const val REQ_RESTORE_NOW = 4103
    }
}
