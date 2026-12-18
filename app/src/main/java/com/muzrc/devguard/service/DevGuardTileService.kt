package com.muzrc.devguard.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.muzrc.devguard.MainActivity
import com.muzrc.devguard.data.GuardPrefs
import com.muzrc.devguard.util.AdbHelper

class DevGuardTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileUi()
    }

    override fun onClick() {
        super.onClick()

        if (!AdbHelper.hasSecureSettingsPermission(this)) {
            openMainApp()
            return
        }

        val prefs = GuardPrefs(this)
        if (prefs.isInBankSession) {
            BankSessionMonitorService.triggerRestoreNow(this)
            syncTileUi()
            return
        }

        val currentAdb = AdbHelper.isAdbEnabled(this)
        val nextAdb = !currentAdb

        val changed = AdbHelper.setAdbEnabled(this, nextAdb)
        if (!nextAdb && AdbHelper.isWifiAdbEnabled(this)) {
            AdbHelper.setWifiAdbEnabled(this, false)
        }
        if (changed) {
            prefs.appendLog(
                if (nextAdb) "Quick Tile → USB Debugging ON"
                else "Quick Tile → USB Debugging OFF"
            )
        }
        syncTileUi()
    }

    private fun syncTileUi() {
        val tile = qsTile ?: return
        val hasPerm = AdbHelper.hasSecureSettingsPermission(this)
        val inBankSession = GuardPrefs(this).isInBankSession
        val adbOn = AdbHelper.isAdbEnabled(this)
        val wifiAdbOn = AdbHelper.isWifiAdbEnabled(this)

        tile.label = "DevGuard ADB"
        if (!hasPerm) {
            tile.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "Perlu Izin"
            }
        } else if (inBankSession) {
            tile.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "SESI BANK"
            }
        } else if (adbOn || wifiAdbOn) {
            tile.state = Tile.STATE_ACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "ADB AKTIF"
            }
        } else {
            tile.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "ADB MATI"
            }
        }
        tile.updateTile()
    }

    private fun openMainApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
