package com.muzrc.devguard.util

import android.Manifest
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.service.quicksettings.TileService
import com.muzrc.devguard.service.DevGuardTileService

object AdbHelper {

    private const val KEY_ADB_WIFI_ENABLED = "adb_wifi_enabled"

    // Protokol kerjasama DevGuard <-> ADBAutoMY
    const val ADBAUTOMY_PACKAGE = "com.muzrc.adbautomy"
    private const val ACTION_ADBAUTOMY_PAUSE = "com.muzrc.adbautomy.ACTION_PAUSE"
    private const val ACTION_ADBAUTOMY_RESUME = "com.muzrc.adbautomy.ACTION_RESUME"
    private const val EXTRA_PAUSE_MINUTES = "pause_minutes"
    private const val EXTRA_PAUSE_REASON = "pause_reason"
    private const val EXTRA_DISABLE_ADB_NOW = "disable_adb_now"
    private const val DEFAULT_ADBAUTOMY_PAUSE_MINUTES = 30

    fun hasSecureSettingsPermission(context: Context): Boolean {
        return context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }
    }

    fun isAdbAutoMyInstalled(context: Context): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    ADBAUTOMY_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(ADBAUTOMY_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun openAdbAutoMyApp(context: Context): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(
            ADBAUTOMY_PACKAGE
        )?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return false

        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    fun notifyAdbAutoMyPause(
        context: Context,
        pauseMinutes: Int = DEFAULT_ADBAUTOMY_PAUSE_MINUTES,
        reason: String = "DevGuard • Sesi Bank",
        disableAdbNow: Boolean = true
    ): Boolean {
        if (!isAdbAutoMyInstalled(context)) return false
        return runCatching {
            val intent = Intent(ACTION_ADBAUTOMY_PAUSE).apply {
                setPackage(ADBAUTOMY_PACKAGE)
                putExtra(EXTRA_PAUSE_MINUTES, pauseMinutes.coerceIn(1, 180))
                putExtra(EXTRA_PAUSE_REASON, reason)
                putExtra(EXTRA_DISABLE_ADB_NOW, disableAdbNow)
            }
            context.applicationContext.sendBroadcast(intent)
            true
        }.getOrDefault(false)
    }

    fun notifyAdbAutoMyResume(context: Context): Boolean {
        if (!isAdbAutoMyInstalled(context)) return false
        return runCatching {
            val intent = Intent(ACTION_ADBAUTOMY_RESUME).apply {
                setPackage(ADBAUTOMY_PACKAGE)
            }
            context.applicationContext.sendBroadcast(intent)
            true
        }.getOrDefault(false)
    }

    fun isAdbEnabled(context: Context): Boolean {
        return try {
            Settings.Global.getInt(
                context.contentResolver,
                Settings.Global.ADB_ENABLED,
                0
            ) == 1
        } catch (_: Exception) {
            false
        }
    }

    fun setAdbEnabled(context: Context, enable: Boolean): Boolean {
        if (!hasSecureSettingsPermission(context)) return false
        return try {
            val ok = Settings.Global.putInt(
                context.contentResolver,
                Settings.Global.ADB_ENABLED,
                if (enable) 1 else 0
            )
            requestTileRefresh(context)
            ok
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun isWifiAdbEnabled(context: Context): Boolean {
        return try {
            Settings.Global.getInt(
                context.contentResolver,
                KEY_ADB_WIFI_ENABLED,
                0
            ) == 1
        } catch (_: Exception) {
            false
        }
    }

    fun setWifiAdbEnabled(context: Context, enable: Boolean): Boolean {
        if (!hasSecureSettingsPermission(context)) return false
        return try {
            val ok = Settings.Global.putInt(
                context.contentResolver,
                KEY_ADB_WIFI_ENABLED,
                if (enable) 1 else 0
            )
            requestTileRefresh(context)
            ok
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun isAnyDebuggingEnabled(context: Context): Boolean {
        return isAdbEnabled(context) || isWifiAdbEnabled(context)
    }

    fun isDevOptionsEnabled(context: Context): Boolean {
        return try {
            Settings.Global.getInt(
                context.contentResolver,
                Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
                0
            ) == 1
        } catch (_: Exception) {
            false
        }
    }

    fun getEnabledAccessibilityServices(context: Context): String {
        return try {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )?.trim().orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    fun getEnabledAccessibilityServiceList(context: Context): List<String> {
        val raw = getEnabledAccessibilityServices(context)
        if (raw.isBlank()) return emptyList()
        return raw.split(":")
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    fun isAccessibilityEnabled(context: Context): Boolean {
        return try {
            Settings.Secure.getInt(
                context.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                0
            ) == 1
        } catch (_: Exception) {
            false
        }
    }

    fun hasAnyActiveAccessibilityService(context: Context): Boolean {
        return getEnabledAccessibilityServiceList(context).isNotEmpty() || isAccessibilityEnabled(context)
    }

    fun getReadableAccessibilityServiceNames(context: Context): List<String> {
        return getEnabledAccessibilityServiceList(context)
            .map { component ->
                val pkg = component.substringBefore('/').trim()
                if (pkg.isNotBlank()) {
                    AppCatalogHelper.getAppLabel(context, pkg)
                } else {
                    component
                }
            }
            .distinct()
    }

    fun pauseAccessibilityServices(context: Context): Boolean {
        if (!hasSecureSettingsPermission(context)) return false
        return try {
            val cleared = Settings.Secure.putString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                ""
            )
            val disabled = Settings.Secure.putInt(
                context.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                0
            )
            requestTileRefresh(context)
            cleared || disabled
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun restoreAccessibilityServices(
        context: Context,
        services: String,
        enableFlag: Boolean = true
    ): Boolean {
        if (!hasSecureSettingsPermission(context)) return false
        val savedList = services.split(":")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val currentList = getEnabledAccessibilityServiceList(context)
        val merged = LinkedHashSet<String>().apply {
            addAll(currentList)
            addAll(savedList)
        }.joinToString(":")

        return try {
            val wroteServices = if (merged.isNotBlank()) {
                Settings.Secure.putString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                    merged
                )
            } else {
                true
            }
            val shouldEnable = enableFlag && (merged.isNotBlank() || enableFlag)
            val wroteFlag = Settings.Secure.putInt(
                context.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                if (shouldEnable) 1 else 0
            )
            requestTileRefresh(context)
            wroteServices && wroteFlag
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun getGrantCommand(context: Context): String {
        return "adb shell pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS"
    }

    fun openUsageAccessSettings(context: Context) {
        val targeted = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching { context.startActivity(targeted) }.isSuccess
        if (!opened) {
            val fallback = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
        }
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openDeveloperSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun requestTileRefresh(context: Context) {
        runCatching {
            TileService.requestListeningState(
                context.applicationContext,
                ComponentName(context.applicationContext, DevGuardTileService::class.java)
            )
        }
    }
}
