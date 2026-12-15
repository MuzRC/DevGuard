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

        if (!prefs.isInBankSession) {
            prefs.isInBankSession = true
            prefs.savedAdbWasOn = currentUsbAdb
            prefs.savedWifiAdbWasOn = currentWifiAdb
        } else {
            if (currentUsbAdb) prefs.savedAdbWasOn = true
            if (currentWifiAdb) prefs.savedWifiAdbWasOn = true
        }
        prefs.activeBankPackage = targetPkg
        prefs.pendingRestoreAtMillis = 0L

        var disabledAny = false
        if (currentUsbAdb) {
            if (AdbHelper.setAdbEnabled(this, false)) {
                disabledAny = true
            }
        }
        if (currentWifiAdb) {
            if (AdbHelper.setWifiAdbEnabled(this, false)) {
                disabledAny = true
            }
        }

        val startTime = System.currentTimeMillis()
        val pollRunnable = object : Runnable {
            override fun run() {
                if (launched || isFinishing) return
                val elapsed = System.currentTimeMillis() - startTime
                val allOff = !AdbHelper.isAdbEnabled(this@SafeLaunchActivity) &&
                    !AdbHelper.isWifiAdbEnabled(this@SafeLaunchActivity)

                val minWaitMs = if (disabledAny) 220L else 60L
                val maxWaitMs = 500L

                if ((allOff && elapsed >= minWaitMs) || elapsed >= maxWaitMs) {
                    launched = true
                    prefs.appendLog(
                        if (disabledAny) "$targetLabel dilancar selamat → ADB OFF"
                        else "$targetLabel dilancar selamat (ADB sedia mati)"
                    )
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
