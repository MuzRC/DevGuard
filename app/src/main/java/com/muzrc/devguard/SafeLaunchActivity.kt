package com.muzrc.devguard

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.muzrc.devguard.data.GuardPrefs
import com.muzrc.devguard.service.BankSessionMonitorService
import com.muzrc.devguard.util.AdbHelper
import com.muzrc.devguard.util.AppCatalogHelper

class SafeLaunchActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var launched = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val targetPkg = intent?.getStringExtra(EXTRA_TARGET_PACKAGE)?.trim().orEmpty()
        if (targetPkg.isEmpty()) {
            finishSilently()
            return
        }

        val targetLabel = intent?.getStringExtra(EXTRA_TARGET_LABEL)
            ?.takeIf { it.isNotBlank() }
            ?: AppCatalogHelper.getAppLabel(this, targetPkg)

        val launchIntent = packageManager.getLaunchIntentForPackage(targetPkg)
        if (launchIntent == null) {
            Toast.makeText(this, "Aplikasi $targetLabel tidak ditemui.", Toast.LENGTH_SHORT).show()
            finishSilently()
            return
        }

        if (!AdbHelper.hasSecureSettingsPermission(this)) {
            Toast.makeText(
                this,
                "Beri izin WRITE_SECURE_SETTINGS dalam DevGuard terlebih dahulu.",
                Toast.LENGTH_LONG
            ).show()
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
            )
            finishSilently()
            return
        }

        val prefs = GuardPrefs(this)
        val currentUsbAdb = AdbHelper.isAdbEnabled(this)
        val currentWifiAdb = AdbHelper.isWifiAdbEnabled(this)
        val shouldPauseA11y = prefs.autoPauseAccessibility
        val currentA11yServices = if (shouldPauseA11y) {
            AdbHelper.getEnabledAccessibilityServices(this)
        } else {
            ""
        }
        val currentA11yEnabled = if (shouldPauseA11y) {
            AdbHelper.isAccessibilityEnabled(this)
        } else {
            false
        }
        val hasActiveA11y = currentA11yServices.isNotBlank() || currentA11yEnabled

        if (!prefs.isInBankSession) {
            prefs.isInBankSession = true
            prefs.savedAdbWasOn = currentUsbAdb
            prefs.savedWifiAdbWasOn = currentWifiAdb
            prefs.savedAccessibilityServices = currentA11yServices
            prefs.savedAccessibilityWasEnabled = currentA11yEnabled
        } else {
            if (currentUsbAdb) prefs.savedAdbWasOn = true
            if (currentWifiAdb) prefs.savedWifiAdbWasOn = true
            if (shouldPauseA11y && currentA11yServices.isNotBlank()) {
                val existing = prefs.savedAccessibilityServices
                prefs.savedAccessibilityServices = if (existing.isBlank()) {
                    currentA11yServices
                } else {
                    (existing.split(":") + currentA11yServices.split(":"))
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .distinct()
                        .joinToString(":")
                }
            }
            if (shouldPauseA11y && currentA11yEnabled) {
                prefs.savedAccessibilityWasEnabled = true
            }
        }
        prefs.activeBankPackage = targetPkg
        prefs.pendingRestoreAtMillis = 0L

        // Hantar isyarat jeda kepada ADBAutoMY dahulu supaya ia tidak hidupkan semula Wireless ADB/Shizuku
        val pausedAdbAutoMy = AdbHelper.notifyAdbAutoMyPause(
            context = this,
            pauseMinutes = 30,
            reason = "DevGuard • $targetLabel",
            disableAdbNow = true
        )

        var disabledAdb = false
        if (currentUsbAdb && AdbHelper.setAdbEnabled(this, false)) {
            disabledAdb = true
        }
        if (currentWifiAdb && AdbHelper.setWifiAdbEnabled(this, false)) {
            disabledAdb = true
        }

        var disabledA11y = false
        if (shouldPauseA11y && hasActiveA11y) {
            if (AdbHelper.pauseAccessibilityServices(this)) {
                disabledA11y = true
            }
        }

        val startTime = System.currentTimeMillis()
        val pollRunnable = object : Runnable {
            override fun run() {
                if (launched || isFinishing) return
                val elapsed = System.currentTimeMillis() - startTime
                val adbAllOff = !AdbHelper.isAdbEnabled(this@SafeLaunchActivity) &&
                    !AdbHelper.isWifiAdbEnabled(this@SafeLaunchActivity)
                val a11yAllOff = !shouldPauseA11y ||
                    !AdbHelper.hasAnyActiveAccessibilityService(this@SafeLaunchActivity)

                val minWaitMs = when {
                    disabledA11y -> 380L
                    disabledAdb -> 220L
                    else -> 60L
                }
                val maxWaitMs = 750L

                if ((adbAllOff && a11yAllOff && elapsed >= minWaitMs) || elapsed >= maxWaitMs) {
                    launched = true
                    val coopTag = if (pausedAdbAutoMy) " + ADBAutoMY jeda" else ""
                    val logText = when {
                        disabledAdb && disabledA11y -> "$targetLabel dilancar selamat → ADB & Accessibility OFF$coopTag"
                        disabledA11y -> "$targetLabel dilancar selamat → Accessibility OFF$coopTag"
                        disabledAdb -> "$targetLabel dilancar selamat → ADB OFF$coopTag"
                        else -> "$targetLabel dilancar selamat (ADB & Accessibility sedia mati)$coopTag"
                    }
                    prefs.appendLog(logText)
                    BankSessionMonitorService.startSession(
                        context = this@SafeLaunchActivity,
                        targetPackage = targetPkg,
                        targetLabel = targetLabel
                    )
                    launchIntent.addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                    )
                    runCatching { startActivity(launchIntent) }
                    finishSilently()
                } else {
                    handler.postDelayed(this, 45L)
                }
            }
        }

        handler.post(pollRunnable)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun finishSilently() {
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    companion object {
        const val ACTION_SAFE_LAUNCH = "com.muzrc.devguard.ACTION_SAFE_LAUNCH"
        const val EXTRA_TARGET_PACKAGE = "extra_target_package"
        const val EXTRA_TARGET_LABEL = "extra_target_label"

        fun launch(context: Context, packageName: String, label: String) {
            val intent = Intent(context, SafeLaunchActivity::class.java).apply {
                action = ACTION_SAFE_LAUNCH
                putExtra(EXTRA_TARGET_PACKAGE, packageName)
                putExtra(EXTRA_TARGET_LABEL, label)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
