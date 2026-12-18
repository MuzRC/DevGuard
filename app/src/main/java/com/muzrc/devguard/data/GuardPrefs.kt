package com.muzrc.devguard.data

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ActivityLogEntry(
    val timestamp: String,
    val message: String
)

class GuardPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    var delaySeconds: Int
        get() = prefs.getInt(KEY_DELAY_SECONDS, 10)
        set(value) = prefs.edit().putInt(KEY_DELAY_SECONDS, value.coerceIn(0, 60)).apply()

    var autoPauseAccessibility: Boolean
        get() = prefs.getBoolean(KEY_AUTO_PAUSE_A11Y, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_PAUSE_A11Y, value).apply()

    var isInBankSession: Boolean
        get() = prefs.getBoolean(KEY_IS_IN_BANK, false)
        set(value) = prefs.edit().putBoolean(KEY_IS_IN_BANK, value).apply()

    var activeBankPackage: String?
        get() = prefs.getString(KEY_ACTIVE_BANK_PKG, null)
        set(value) = prefs.edit().putString(KEY_ACTIVE_BANK_PKG, value).apply()

    var savedAdbWasOn: Boolean
        get() = prefs.getBoolean(KEY_SAVED_ADB_ON, false)
        set(value) = prefs.edit().putBoolean(KEY_SAVED_ADB_ON, value).apply()

    var savedWifiAdbWasOn: Boolean
        get() = prefs.getBoolean(KEY_SAVED_WIFI_ADB_ON, false)
        set(value) = prefs.edit().putBoolean(KEY_SAVED_WIFI_ADB_ON, value).apply()

    var savedAccessibilityServices: String
        get() = prefs.getString(KEY_SAVED_A11Y_SERVICES, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SAVED_A11Y_SERVICES, value.trim()).apply()

    var savedAccessibilityWasEnabled: Boolean
        get() = prefs.getBoolean(KEY_SAVED_A11Y_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_SAVED_A11Y_ENABLED, value).apply()

    var pendingRestoreAtMillis: Long
        get() = prefs.getLong(KEY_PENDING_RESTORE_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_PENDING_RESTORE_AT, value).apply()

    fun hasSavedAccessibilityToRestore(): Boolean {
        return savedAccessibilityServices.isNotBlank() || savedAccessibilityWasEnabled
    }

    fun getWatchedPackages(): Set<String> {
        val rawSet = prefs.getStringSet(KEY_WATCHED_APPS, emptySet()) ?: emptySet()
        val result = LinkedHashSet<String>()
        for (entry in rawSet) {
            val idx = entry.indexOf('|')
            val pkg = if (idx > 0) entry.substring(0, idx) else entry
            if (pkg.isNotBlank()) {
                result.add(pkg)
            }
        }
        return result
    }

    fun setAppWatched(packageName: String, watched: Boolean) {
        val current = getWatchedPackages().toMutableSet()
        if (watched) {
            current.add(packageName)
        } else {
            current.remove(packageName)
        }
        prefs.edit().putStringSet(KEY_WATCHED_APPS, current).apply()
    }

    fun clearBankSession() {
        prefs.edit()
            .putBoolean(KEY_IS_IN_BANK, false)
            .remove(KEY_ACTIVE_BANK_PKG)
            .putBoolean(KEY_SAVED_ADB_ON, false)
            .putBoolean(KEY_SAVED_WIFI_ADB_ON, false)
            .remove(KEY_SAVED_A11Y_SERVICES)
            .putBoolean(KEY_SAVED_A11Y_ENABLED, false)
            .putLong(KEY_PENDING_RESTORE_AT, 0L)
            .apply()
    }

    fun appendLog(message: String) {
        val formatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val now = formatter.format(Date())
        val existing = getLogsRaw().toMutableList()
        existing.add(0, "$now|||$message")
        val trimmed = existing.take(MAX_LOGS)
        prefs.edit().putString(KEY_ACTIVITY_LOGS, trimmed.joinToString("\n")).apply()
    }

    fun getLogs(): List<ActivityLogEntry> {
        return getLogsRaw().mapNotNull { line ->
            val parts = line.split("|||", limit = 2)
            if (parts.size == 2) {
                ActivityLogEntry(timestamp = parts[0], message = parts[1])
            } else {
                null
            }
        }
    }

    fun clearLogs() {
        prefs.edit().remove(KEY_ACTIVITY_LOGS).apply()
    }

    private fun getLogsRaw(): List<String> {
        val raw = prefs.getString(KEY_ACTIVITY_LOGS, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split("\n").filter { it.isNotBlank() }
    }

    companion object {
        private const val PREFS_NAME = "devguard_prefs"
        private const val KEY_DELAY_SECONDS = "delay_seconds"
        private const val KEY_AUTO_PAUSE_A11Y = "auto_pause_accessibility_v1"
        private const val KEY_WATCHED_APPS = "watched_apps_v1"
        private const val KEY_IS_IN_BANK = "is_in_bank_session"
        private const val KEY_ACTIVE_BANK_PKG = "active_bank_pkg"
        private const val KEY_SAVED_ADB_ON = "saved_adb_was_on"
        private const val KEY_SAVED_WIFI_ADB_ON = "saved_wifi_adb_was_on"
        private const val KEY_SAVED_A11Y_SERVICES = "saved_a11y_services"
        private const val KEY_SAVED_A11Y_ENABLED = "saved_a11y_was_enabled"
        private const val KEY_PENDING_RESTORE_AT = "pending_restore_at"
        private const val KEY_ACTIVITY_LOGS = "activity_logs_v1"
        private const val MAX_LOGS = 15
    }
}
