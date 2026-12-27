package com.muzrc.devguard

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.muzrc.devguard.data.ActivityLogEntry
import com.muzrc.devguard.data.GuardPrefs
import com.muzrc.devguard.service.BankSessionMonitorService
import com.muzrc.devguard.service.UpdateDownloadService
import com.muzrc.devguard.service.UpdateDownloadState
import com.muzrc.devguard.ui.theme.Amber400
import com.muzrc.devguard.ui.theme.DevGuardTheme
import com.muzrc.devguard.ui.theme.Emerald400
import com.muzrc.devguard.ui.theme.Rose400
import com.muzrc.devguard.util.AdbHelper
import com.muzrc.devguard.util.AppCatalogHelper
import com.muzrc.devguard.util.InstalledAppItem
import com.muzrc.devguard.util.RemoteUpdateInfo
import com.muzrc.devguard.util.ShortcutHelper
import com.muzrc.devguard.util.UpdateCheckResult
import com.muzrc.devguard.util.UpdateChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val installTriggerNonce = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        enableEdgeToEdge()
        setContent {
            DevGuardTheme {
                DevGuardDashboard(
                    lifecycleOwner = this@MainActivity,
                    installTriggerNonce = installTriggerNonce.intValue
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_TRIGGER_INSTALL, false) == true) {
            intent.removeExtra(EXTRA_TRIGGER_INSTALL)
            installTriggerNonce.intValue += 1
        }
    }

    companion object {
        const val EXTRA_TRIGGER_INSTALL = "extra_trigger_install"
    }
}

private enum class AppFilterTab {
    SELECTED, ALL
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DevGuardDashboard(
    lifecycleOwner: LifecycleOwner,
    installTriggerNonce: Int
) {
    val context = LocalContext.current
    val prefs = remember { GuardPrefs(context) }
    val coroutineScope = rememberCoroutineScope()

    var delaySeconds by remember { mutableIntStateOf(prefs.delaySeconds) }
    var autoPauseA11y by remember { mutableStateOf(prefs.autoPauseAccessibility) }
    var watchedPackages by remember { mutableStateOf(prefs.getWatchedPackages()) }
    var logs by remember { mutableStateOf(prefs.getLogs()) }
    var isInBankSession by remember { mutableStateOf(prefs.isInBankSession) }
    var hasSavedA11y by remember { mutableStateOf(prefs.hasSavedAccessibilityToRestore()) }
    var activeBankPkg by remember { mutableStateOf(prefs.activeBankPackage) }

    var hasSecurePerm by remember { mutableStateOf(AdbHelper.hasSecureSettingsPermission(context)) }
    var hasUsagePerm by remember { mutableStateOf(AdbHelper.hasUsageStatsPermission(context)) }
    var adbEnabled by remember { mutableStateOf(AdbHelper.isAdbEnabled(context)) }
    var wifiAdbEnabled by remember { mutableStateOf(AdbHelper.isWifiAdbEnabled(context)) }
    var devOptionsEnabled by remember { mutableStateOf(AdbHelper.isDevOptionsEnabled(context)) }
    var activeA11yNames by remember { mutableStateOf(AdbHelper.getReadableAccessibilityServiceNames(context)) }
    var hasActiveA11y by remember { mutableStateOf(AdbHelper.hasAnyActiveAccessibilityService(context)) }
    var isAdbAutoMyInstalled by remember { mutableStateOf(AdbHelper.isAdbAutoMyInstalled(context)) }
    var hasNotifPerm by remember { mutableStateOf(hasNotificationPermission(context)) }
    var canInstallApk by remember { mutableStateOf(UpdateChecker.canRequestPackageInstalls(context)) }

    var installedApps by remember { mutableStateOf<List<InstalledAppItem>>(emptyList()) }
    var loadingApps by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(AppFilterTab.ALL) }

    var checkingUpdate by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
    val downloadState by UpdateDownloadService.state.collectAsState()

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
    }

    fun refreshSystemStatus() {
        hasSecurePerm = AdbHelper.hasSecureSettingsPermission(context)
        hasUsagePerm = AdbHelper.hasUsageStatsPermission(context)
        adbEnabled = AdbHelper.isAdbEnabled(context)
        wifiAdbEnabled = AdbHelper.isWifiAdbEnabled(context)
        devOptionsEnabled = AdbHelper.isDevOptionsEnabled(context)
        activeA11yNames = AdbHelper.getReadableAccessibilityServiceNames(context)
        hasActiveA11y = AdbHelper.hasAnyActiveAccessibilityService(context)
        isAdbAutoMyInstalled = AdbHelper.isAdbAutoMyInstalled(context)
        hasNotifPerm = hasNotificationPermission(context)
        canInstallApk = UpdateChecker.canRequestPackageInstalls(context)
        delaySeconds = prefs.delaySeconds
        autoPauseA11y = prefs.autoPauseAccessibility
        watchedPackages = prefs.getWatchedPackages()
        logs = prefs.getLogs()
        isInBankSession = prefs.isInBankSession
        hasSavedA11y = prefs.hasSavedAccessibilityToRestore()
        activeBankPkg = prefs.activeBankPackage
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    UpdateDownloadService.setAppInForeground(true)
                    refreshSystemStatus()
                    // Auto-pasang secara selamat sebaik sahaja pengguna kembali selepas izin diberi atau muat turun selesai semasa skrin off
                    val currentDl = UpdateDownloadService.state.value
                    val shouldAutoResumeInstall = when (currentDl) {
                        is UpdateDownloadState.NeedsInstallPermission ->
                            UpdateChecker.canRequestPackageInstalls(context)
                        is UpdateDownloadState.ReadyToInstall ->
                            !currentDl.autoTriggered
                        else -> false
                    }
                    if (shouldAutoResumeInstall) {
                        coroutineScope.launch {
                            delay(320L)
                            UpdateDownloadService.tryLaunchInstaller(context, forceManual = false)
                        }
                    }
                }

                Lifecycle.Event.ON_PAUSE -> {
                    UpdateDownloadService.setAppInForeground(false)
                }

                else -> Unit
            }
        }
        val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            refreshSystemStatus()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        prefs.registerListener(prefListener)
        onDispose {
            UpdateDownloadService.setAppInForeground(false)
            lifecycleOwner.lifecycle.removeObserver(observer)
            prefs.unregisterListener(prefListener)
        }
    }

    // Auto-install segera apabila muat turun selesai semasa skrin ON & app di hadapan (dengan lengah 320ms anti-freeze)
    LaunchedEffect(downloadState) {
        val current = downloadState
        if (current is UpdateDownloadState.ReadyToInstall && !current.autoTriggered) {
            delay(320L)
            UpdateDownloadService.tryLaunchInstaller(context, forceManual = false)
        }
    }

    // Pemasangan apabila pengguna menekan notifikasi "Kemaskini Sedia Dipasang"
    LaunchedEffect(installTriggerNonce) {
        if (installTriggerNonce > 0) {
            delay(300L)
            UpdateDownloadService.tryLaunchInstaller(context, forceManual = true)
        }
    }

    LaunchedEffect(Unit) {
        if (UpdateDownloadService.state.value is UpdateDownloadState.Idle) {
            withContext(Dispatchers.IO) {
                UpdateChecker.cleanupOldApks(context)
            }
        }
        loadingApps = true
        val apps = withContext(Dispatchers.IO) {
            AppCatalogHelper.loadLaunchableApps(context)
        }
        installedApps = apps
        loadingApps = false
        if (prefs.getWatchedPackages().isNotEmpty()) {
            selectedTab = AppFilterTab.SELECTED
        }
    }

    val filteredApps = remember(installedApps, watchedPackages, searchQuery, selectedTab) {
        val q = searchQuery.trim().lowercase()
        installedApps.filter { app ->
            val matchesTab = when (selectedTab) {
                AppFilterTab.SELECTED -> app.packageName in watchedPackages
                AppFilterTab.ALL -> true
            }
            val matchesQuery = q.isEmpty() ||
                app.label.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            matchesTab && matchesQuery
        }.sortedWith(
            compareByDescending<InstalledAppItem> { it.packageName in watchedPackages }
                .thenByDescending { it.isRecommendedBank }
                .thenBy { it.label.lowercase() }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "DevGuard",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} • Safe Launcher + Auto-Pause",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = {
                        refreshSystemStatus()
                        Toast.makeText(context, "Status sistem dikemaskini", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Segar semula status"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Safe Launcher Hero & Active Session Banner
            item(key = "hero_card") {
                SafeLauncherHeroCard(
                    watchedCount = watchedPackages.size,
                    autoPauseA11y = autoPauseA11y,
                    isInBankSession = isInBankSession,
                    hasSavedA11y = hasSavedA11y,
                    activeBankName = activeBankPkg?.let { AppCatalogHelper.getAppLabel(context, it) },
                    hasUsagePerm = hasUsagePerm,
                    onRestoreNow = {
                        BankSessionMonitorService.triggerRestoreNow(context)
                        refreshSystemStatus()
                    }
                )
            }

            // 2. System Status & Quick Controls Card
            item(key = "status_card") {
                SystemStatusCard(
                    adbEnabled = adbEnabled,
                    wifiAdbEnabled = wifiAdbEnabled,
                    devOptionsEnabled = devOptionsEnabled,
                    autoPauseA11y = autoPauseA11y,
                    activeA11yNames = activeA11yNames,
                    hasActiveA11y = hasActiveA11y,
                    isInBankSession = isInBankSession,
                    hasSavedA11y = hasSavedA11y,
                    isAdbAutoMyInstalled = isAdbAutoMyInstalled,
                    hasUsagePerm = hasUsagePerm,
                    hasSecurePerm = hasSecurePerm,
                    grantCommand = AdbHelper.getGrantCommand(context),
                    onToggleAdbManual = { turnOn ->
                        val ok = AdbHelper.setAdbEnabled(context, turnOn)
                        if (!turnOn && wifiAdbEnabled) {
                            AdbHelper.setWifiAdbEnabled(context, false)
                        }
                        if (ok) {
                            prefs.appendLog(
                                if (turnOn) "Suis manual → USB Debugging ON"
                                else "Suis manual → USB Debugging OFF"
                            )
                        } else {
                            Toast.makeText(
                                context,
                                "Perlu izin WRITE_SECURE_SETTINGS melalui ADB.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        refreshSystemStatus()
                    },
                    onToggleAutoPauseA11y = { enabled ->
                        prefs.autoPauseAccessibility = enabled
                        autoPauseA11y = enabled
                        prefs.appendLog(
                            if (enabled) "Auto-Pause Accessibility → ON"
                            else "Auto-Pause Accessibility → OFF"
                        )
                    },
                    onOpenAccessibilitySettings = { AdbHelper.openAccessibilitySettings(context) },
                    onOpenUsageAccess = { AdbHelper.openUsageAccessSettings(context) },
                    onOpenDevSettings = { AdbHelper.openDeveloperSettings(context) },
                    onOpenAdbAutoMy = {
                        if (!AdbHelper.openAdbAutoMyApp(context)) {
                            Toast.makeText(
                                context,
                                "Aplikasi ADBAutoMY tidak ditemui pada peranti ini.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onCopyAdbCommand = {
                        copyToClipboard(context, AdbHelper.getGrantCommand(context))
                        Toast.makeText(context, "Arahan ADB disalin!", Toast.LENGTH_SHORT).show()
                    }
                )
            }

            // 3. Re-enable Delay & 1-Tap Notification Card
            item(key = "delay_card") {
                ReEnableDelayCard(
                    selectedDelay = delaySeconds,
                    hasNotifPerm = hasNotifPerm,
                    onSelectDelay = { sec ->
                        prefs.delaySeconds = sec
                        delaySeconds = sec
                    },
                    onRequestNotifPerm = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }

            // 4. App List Header, Tabs & Search Bar
            item(key = "apps_header") {
                AppsSectionHeader(
                    selectedCount = watchedPackages.size,
                    totalCount = installedApps.size,
                    selectedTab = selectedTab,
                    searchQuery = searchQuery,
                    onSelectTab = { selectedTab = it },
                    onSearchChange = { searchQuery = it }
                )
            }

            // 5. App Rows with Safe Launch + Pin Home Shortcut
            if (loadingApps) {
                item(key = "apps_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                }
            } else if (filteredApps.isEmpty()) {
                item(key = "apps_empty") {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (selectedTab == AppFilterTab.SELECTED && searchQuery.isBlank()) {
                                "Belum ada aplikasi bank dipilih. Tukar ke tab 'Semua App', tanda app bank, kemudian tekan 'Pin Home' atau 'Buka Selamat'."
                            } else {
                                "Tiada aplikasi sepadan dengan carian."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(
                    items = filteredApps,
                    key = { it.packageName }
                ) { app ->
                    val isWatched = app.packageName in watchedPackages
                    AppWatchRow(
                        app = app,
                        isWatched = isWatched,
                        onToggleWatch = { checked ->
                            prefs.setAppWatched(app.packageName, checked)
                            watchedPackages = prefs.getWatchedPackages()
                        },
                        onSafeLaunch = {
                            if (!hasSecurePerm) {
                                Toast.makeText(
                                    context,
                                    "Sila beri izin WRITE_SECURE_SETTINGS melalui ADB dahulu.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                SafeLaunchActivity.launch(context, app.packageName, app.label)
                            }
                        },
                        onPinShortcut = {
                            val ok = ShortcutHelper.pinSafeShortcut(context, app)
                            val msg = if (ok) {
                                "Shortcut '${app.label} • Safe' dihantar ke Home Screen."
                            } else {
                                "Launcher telefon tidak menyokong pin shortcut automatik."
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    )
                }
            }

            // 6. Mini Activity Log Card
            item(key = "mini_log") {
                MiniActivityLogCard(
                    logs = logs,
                    onClearLogs = {
                        prefs.clearLogs()
                        logs = emptyList()
                    }
                )
            }

            // 7. GitHub Update Checker, Background Downloader & Auto-Install Card
            item(key = "update_card") {
                GitHubUpdateCard(
                    checking = checkingUpdate,
                    result = updateResult,
                    downloadState = downloadState,
                    canInstallApk = canInstallApk,
                    onCheckUpdate = {
                        coroutineScope.launch {
                            checkingUpdate = true
                            updateResult = UpdateChecker.checkForUpdates()
                            checkingUpdate = false
                        }
                    },
                    onStartAutoDownload = { info ->
                        if (info.apkUrl.isBlank()) {
                            Toast.makeText(context, "Pautan APK tidak ditemui.", Toast.LENGTH_SHORT).show()
                        } else {
                            UpdateDownloadService.startDownload(
                                context = context,
                                apkUrl = info.apkUrl,
                                versionName = info.versionName,
                                expectedSize = info.sizeBytes
                            )
                        }
                    },
                    onCancelDownload = {
                        UpdateDownloadService.cancelDownload(context)
                    },
                    onInstallNow = {
                        val launched = UpdateDownloadService.tryLaunchInstaller(context, forceManual = true)
                        if (!launched && !UpdateChecker.canRequestPackageInstalls(context)) {
                            Toast.makeText(
                                context,
                                "Benarkan izin pasang APK untuk DevGuard, pemasangan akan sambung automatik.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    onOpenInstallPermission = {
                        UpdateChecker.openInstallUnknownAppsSettings(context)
                    },
                    onOpenInBrowser = { url ->
                        UpdateChecker.openDownloadUrl(context, url)
                    }
                )
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SafeLauncherHeroCard(
    watchedCount: Int,
    autoPauseA11y: Boolean,
    isInBankSession: Boolean,
    hasSavedA11y: Boolean,
    activeBankName: String?,
    hasUsagePerm: Boolean,
    onRestoreNow: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Mod Safe Launcher Aktif",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            val pauseDesc = if (autoPauseA11y) {
                "Matikan USB/Wireless ADB & jeda servis Accessibility lain dahulu sebelum lancar bank ($watchedCount app dipilih)."
            } else {
                "Matikan USB & Wireless ADB dahulu sebelum lancar bank ($watchedCount app dipilih)."
            }
            Text(
                text = "$pauseDesc DevGuard sendiri bebas Accessibility Service.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!hasUsagePerm) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tip: Hidupkan Usage Access di bawah untuk Auto-ON balik, atau guna butang notifikasi 1-Tap bila selesai bank.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Amber400
                )
            }

            if (isInBankSession) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Amber400.copy(alpha = 0.18f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val pausedState = if (hasSavedA11y) "ADB & Accessibility dijeda" else "ADB dijeda"
                        Text(
                            text = "Sesi aktif: ${activeBankName ?: "Aplikasi bank"} ($pausedState)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = onRestoreNow,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text("ON Balik", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemStatusCard(
    adbEnabled: Boolean,
    wifiAdbEnabled: Boolean,
    devOptionsEnabled: Boolean,
    autoPauseA11y: Boolean,
    activeA11yNames: List<String>,
    hasActiveA11y: Boolean,
    isInBankSession: Boolean,
    hasSavedA11y: Boolean,
    isAdbAutoMyInstalled: Boolean,
    hasUsagePerm: Boolean,
    hasSecurePerm: Boolean,
    grantCommand: String,
    onToggleAdbManual: (Boolean) -> Unit,
    onToggleAutoPauseA11y: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenDevSettings: () -> Unit,
    onOpenAdbAutoMy: () -> Unit,
    onCopyAdbCommand: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Status Sistem & Kawalan Pantas",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )

            // Indicator 1: USB Debugging & Wireless Debugging
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    StatusIconBadge(
                        icon = Icons.Rounded.Usb,
                        tint = if (adbEnabled || wifiAdbEnabled) Emerald400 else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "USB Debugging",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(
                                text = if (adbEnabled) "AKTIF" else "MATI",
                                color = if (adbEnabled) Emerald400 else MaterialTheme.colorScheme.outline
                            )
                        }
                        Text(
                            text = "Wireless ADB: ${if (wifiAdbEnabled) "AKTIF" else "MATI"} • Dev Options: ${if (devOptionsEnabled) "ON" else "OFF"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = adbEnabled,
                    enabled = hasSecurePerm,
                    onCheckedChange = onToggleAdbManual
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            // Indicator 2: Auto-Pause Accessibility Services
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    StatusIconBadge(
                        icon = Icons.Rounded.AccessibilityNew,
                        tint = when {
                            autoPauseA11y -> Emerald400
                            hasActiveA11y -> Amber400
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Auto-Pause Accessibility",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(
                                text = if (autoPauseA11y) "ON" else "OFF",
                                color = if (autoPauseA11y) Emerald400 else MaterialTheme.colorScheme.outline
                            )
                        }
                        val a11ySubtitle = when {
                            activeA11yNames.isNotEmpty() ->
                                "Aktif sekarang: ${activeA11yNames.joinToString(", ")}"
                            hasActiveA11y ->
                                "Servis Accessibility sistem aktif"
                            isInBankSession && hasSavedA11y ->
                                "Dijeda sementara sepanjang sesi bank"
                            else ->
                                "Tiada servis Accessibility aktif sekarang"
                        }
                        Text(
                            text = a11ySubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenAccessibilitySettings) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = "Buka tetapan Accessibility",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Switch(
                        checked = autoPauseA11y,
                        enabled = hasSecurePerm,
                        onCheckedChange = onToggleAutoPauseA11y
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            // Indicator 3: Usage Access (Auto-ON Balik)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    StatusIconBadge(
                        icon = Icons.Rounded.QueryStats,
                        tint = if (hasUsagePerm) Emerald400 else Amber400
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Usage Access",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(
                                text = if (hasUsagePerm) "AKTIF" else "PILIHAN",
                                color = if (hasUsagePerm) Emerald400 else Amber400
                            )
                        }
                        Text(
                            text = "Kesan bila keluar bank untuk Auto-ON tetapan balik",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                FilledTonalButton(
                    onClick = onOpenUsageAccess,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(if (hasUsagePerm) "Urus" else "Buka")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            // Indicator 4: WRITE_SECURE_SETTINGS
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    StatusIconBadge(
                        icon = Icons.Rounded.Security,
                        tint = if (hasSecurePerm) Emerald400 else Rose400
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Izin Secure Settings",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(
                                text = if (hasSecurePerm) "SAH" else "TIADA",
                                color = if (hasSecurePerm) Emerald400 else Rose400
                            )
                        }
                        Text(
                            text = if (hasSecurePerm) {
                                "Sedia kawal suis ADB & Accessibility automatik"
                            } else {
                                "Perlu beri izin sekali melalui ADB"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onOpenDevSettings) {
                    Icon(
                        imageVector = Icons.Rounded.DeveloperMode,
                        contentDescription = "Buka Developer Options"
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            // Indicator 5: Kerjasama ADBAutoMY (Auto-Jeda Wireless ADB & Shizuku)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val coopPillText = when {
                    !isAdbAutoMyInstalled -> "TIADA"
                    isInBankSession -> "DIJEDA"
                    else -> "TERHUBUNG"
                }
                val coopColor = when {
                    !isAdbAutoMyInstalled -> MaterialTheme.colorScheme.outline
                    isInBankSession -> Amber400
                    else -> Emerald400
                }
                val coopSubtitle = when {
                    !isAdbAutoMyInstalled -> "Pasang ADBAutoMY untuk auto-jeda Wireless ADB & Shizuku"
                    isInBankSession -> "Jeda dihantar — sambung balik automatik bila selesai"
                    else -> "Auto-jeda Wireless ADB & Shizuku bila buka bank"
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    StatusIconBadge(
                        icon = Icons.Rounded.Shield,
                        tint = if (isAdbAutoMyInstalled) coopColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Kerjasama ADBAutoMY",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(
                                text = coopPillText,
                                color = coopColor
                            )
                        }
                        Text(
                            text = coopSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (isAdbAutoMyInstalled) {
                    IconButton(onClick = onOpenAdbAutoMy) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = "Buka ADBAutoMY",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (!hasSecurePerm) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = grantCommand,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onCopyAdbCommand,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Salin Arahan ADB")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReEnableDelayCard(
    selectedDelay: Int,
    hasNotifPerm: Boolean,
    onSelectDelay: (Int) -> Unit,
    onRequestNotifPerm: () -> Unit
) {
    val options = listOf(
        0 to "Serta-merta",
        10 to "10 saat",
        20 to "20 saat",
        30 to "30 saat"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Tempoh Tunggu Auto-ON & Notifikasi 1-Tap",
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Text(
                text = "Beri masa jika ko beralih sekejap ke WhatsApp/SMS untuk salin nombor akaun. Notifikasi 1-Tap juga disediakan sepanjang sesi bank.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { (sec, label) ->
                    FilterChip(
                        selected = selectedDelay == sec,
                        onClick = { onSelectDelay(sec) },
                        label = {
                            Text(
                                text = label,
                                maxLines = 1,
                                fontSize = 12.sp
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Benarkan notifikasi untuk paparan butang 1-Tap 'ON Balik Sekarang' di bar atas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Amber400,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRequestNotifPerm) {
                        Text("Benarkan")
                    }
                }
            }
        }
    }
}

@Composable
private fun AppsSectionHeader(
    selectedCount: Int,
    totalCount: Int,
    selectedTab: AppFilterTab,
    searchQuery: String,
    onSelectTab: (AppFilterTab) -> Unit,
    onSearchChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Senarai Aplikasi Bank & Safe Shortcut",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedTab == AppFilterTab.SELECTED,
                onClick = { onSelectTab(AppFilterTab.SELECTED) },
                label = { Text("Dipilih ($selectedCount)") }
            )
            FilterChip(
                selected = selectedTab == AppFilterTab.ALL,
                onClick = { onSelectTab(AppFilterTab.ALL) },
                label = { Text("Semua App ($totalCount)") }
            )
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Cari nama bank atau package ID...") },
            leadingIcon = {
                Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(imageVector = Icons.Rounded.Close, contentDescription = "Padam carian")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AppWatchRow(
    app: InstalledAppItem,
    isWatched: Boolean,
    onToggleWatch: (Boolean) -> Unit,
    onSafeLaunch: () -> Unit,
    onPinShortcut: () -> Unit
) {
    val iconBitmap = remember(app.packageName) {
        runCatching { app.icon?.toBitmap(width = 72, height = 72)?.asImageBitmap() }.getOrNull()
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isWatched) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleWatch(!isWatched) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = app.label,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (app.isRecommendedBank) {
                            Spacer(modifier = Modifier.width(6.dp))
                            StatusPill(
                                text = "Bank/eWallet",
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Checkbox(
                    checked = isWatched,
                    onCheckedChange = onToggleWatch
                )
            }

            if (isWatched) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSafeLaunch,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buka Selamat", fontSize = 12.sp)
                    }
                    FilledTonalButton(
                        onClick = onPinShortcut,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pin Home", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniActivityLogCard(
    logs: List<ActivityLogEntry>,
    onClearLogs: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Mini Log Aktiviti",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                if (logs.isNotEmpty()) {
                    TextButton(
                        onClick = onClearLogs,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Padam")
                    }
                }
            }

            if (logs.isEmpty()) {
                Text(
                    text = "Belum ada rekod aktiviti lagi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                logs.take(8).forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = entry.timestamp,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = entry.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GitHubUpdateCard(
    checking: Boolean,
    result: UpdateCheckResult?,
    downloadState: UpdateDownloadState,
    canInstallApk: Boolean,
    onCheckUpdate: () -> Unit,
    onStartAutoDownload: (RemoteUpdateInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onInstallNow: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onOpenInBrowser: (String) -> Unit
) {
    val isBusyDownloading = downloadState is UpdateDownloadState.Downloading ||
        downloadState is UpdateDownloadState.Verifying

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Kemas Kini GitHub & Auto-Install",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                StatusPill(
                    text = if (canInstallApk) "AUTO-PASANG SAH" else "PERLU IZIN",
                    color = if (canInstallApk) Emerald400 else Amber400
                )
            }

            Text(
                text = "Versi Semasa: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})\n" +
                    "Repositori: github.com/${BuildConfig.GITHUB_REPO}\n" +
                    "Dibangunkan oleh: ${BuildConfig.CREATOR_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!canInstallApk) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Amber400.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Benarkan 'Pasang apl tidak dikenali' untuk auto-pasang selepas muat turun.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onOpenInstallPermission) {
                            Text("Tetapan")
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onCheckUpdate,
                enabled = !checking && !isBusyDownloading,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (checking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Menyemak GitHub...")
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Semak Update dari GitHub")
                }
            }

            // Status aktif muat turun latar belakang / sedia dipasang
            when (downloadState) {
                is UpdateDownloadState.Downloading -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Memuat turun v${downloadState.versionName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (downloadState.totalBytes > 0L) {
                                        "${downloadState.progressPercent}%"
                                    } else {
                                        UpdateChecker.formatFileSize(downloadState.downloadedBytes)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (downloadState.totalBytes > 0L) {
                                val fraction = (downloadState.progressPercent / 100f).coerceIn(0f, 1f)
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }

                            val dlStr = UpdateChecker.formatFileSize(downloadState.downloadedBytes)
                                .ifBlank { "0.00 MB" }
                            val totalStr = UpdateChecker.formatFileSize(downloadState.totalBytes)
                            Text(
                                text = if (totalStr.isNotEmpty()) {
                                    "$dlStr / $totalStr • Muat turun kekal berjalan walau skrin ditutup."
                                } else {
                                    "$dlStr dimuat turun • Kekal berjalan walau skrin ditutup."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedButton(
                                onClick = onCancelDownload,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Batal Muat Turun")
                            }
                        }
                    }
                }

                is UpdateDownloadState.Verifying -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Mengesahkan APK v${downloadState.versionName}...",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                text = "Menyemak integriti APK sebelum auto-pasang untuk elak skrin pemasang sangkut.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is UpdateDownloadState.NeedsInstallPermission -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Amber400.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "APK v${downloadState.versionName} sudah siap dimuat turun!",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Benarkan izin 'Pasang apl tidak dikenali' dahulu. Sebaik sahaja kembali ke DevGuard, pemasangan akan bermula automatik.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onOpenInstallPermission,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.InstallMobile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Benarkan Izin Pasang APK")
                            }
                        }
                    }
                }

                is UpdateDownloadState.ReadyToInstall -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Emerald400.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = Emerald400,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "APK v${downloadState.versionName} Sedia Dipasang",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "Fail APK disahkan bersih (${UpdateChecker.formatFileSize(downloadState.totalBytes)}). Jika pemasang tidak terbuka automatik, tekan butang di bawah.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onInstallNow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.InstallMobile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Pasang APK Sekarang")
                            }
                        }
                    }
                }

                is UpdateDownloadState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Rose400.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = Rose400,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = downloadState.message,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        onStartAutoDownload(
                                            RemoteUpdateInfo(
                                                versionCode = 0,
                                                versionName = downloadState.versionName,
                                                apkUrl = downloadState.apkUrl,
                                                releaseNotes = "",
                                                sizeBytes = downloadState.expectedSize,
                                                updatedAt = ""
                                            )
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cuba Semula", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = { onOpenInBrowser(downloadState.apkUrl) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Pelayar", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                UpdateDownloadState.Idle -> Unit
            }

            when (result) {
                is UpdateCheckResult.UpToDate -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Emerald400.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = Emerald400,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Aplikasi sudah versi terkini (v${result.latestVersion}).",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                is UpdateCheckResult.NotPublishedYet -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Belum ada release APK diterbitkan di GitHub buat masa ini.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                is UpdateCheckResult.Error -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Rose400.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = Rose400,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = result.message,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                is UpdateCheckResult.UpdateAvailable -> {
                    val info = result.info
                    val sizeText = UpdateChecker.formatFileSize(info.sizeBytes)
                    val meta = buildString {
                        append("Versi baharu: v${info.versionName}")
                        if (sizeText.isNotEmpty()) append(" • $sizeText")
                        if (info.updatedAt.isNotBlank()) append(" • ${info.updatedAt}")
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (info.releaseNotes.isNotBlank()) {
                                Text(
                                    text = info.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (info.apkUrl.isNotBlank() && !isBusyDownloading) {
                                Button(
                                    onClick = { onStartAutoDownload(info) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Muat Turun & Auto-Pasang")
                                }
                                TextButton(
                                    onClick = { onOpenInBrowser(info.apkUrl) },
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Text("Muat turun di pelayar", fontSize = 12.sp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                null -> Unit
            }
        }
    }
}

@Composable
private fun StatusIconBadge(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Text(
        text = text,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = color,
        modifier = Modifier
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(50))
            .padding(horizontal = 7.dp, vertical = 1.dp)
    )
}

private fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("DevGuard ADB Command", text))
}
