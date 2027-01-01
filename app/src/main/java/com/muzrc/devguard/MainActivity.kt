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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.StrokeCap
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
import com.muzrc.devguard.ui.components.CompactStepperRow
import com.muzrc.devguard.ui.components.GradientActionButton
import com.muzrc.devguard.ui.components.InfoHelpIconButton
import com.muzrc.devguard.ui.components.MinimalSwitchRow
import com.muzrc.devguard.ui.components.SegmentedPillRow
import com.muzrc.devguard.ui.components.StatusPillBadge
import com.muzrc.devguard.ui.components.TonalDarkCard
import com.muzrc.devguard.ui.components.TonalIconBadge
import com.muzrc.devguard.ui.components.TonalOutlineButton
import com.muzrc.devguard.ui.theme.AccentPrimary
import com.muzrc.devguard.ui.theme.AmoledBlack
import com.muzrc.devguard.ui.theme.DevGuardTheme
import com.muzrc.devguard.ui.theme.OutlineDark
import com.muzrc.devguard.ui.theme.SemanticDanger
import com.muzrc.devguard.ui.theme.SemanticSuccess
import com.muzrc.devguard.ui.theme.SemanticWarning
import com.muzrc.devguard.ui.theme.SurfaceDark
import com.muzrc.devguard.ui.theme.SurfaceElevated
import com.muzrc.devguard.ui.theme.TextPrimary
import com.muzrc.devguard.ui.theme.TextSecondary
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

private enum class DashboardTab(val label: String, val icon: ImageVector) {
    HOME("Utama", Icons.Rounded.Shield),
    APPS("Aplikasi", Icons.Rounded.Apps),
    UPDATE("Kemaskini", Icons.Rounded.SystemUpdate)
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

    var currentTab by remember { mutableStateOf(DashboardTab.HOME) }
    var showLogSheet by remember { mutableStateOf(false) }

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
    var selectedFilterTab by remember { mutableStateOf(AppFilterTab.ALL) }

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

    // Auto-install segera apabila muat turun selesai semasa skrin ON & app di hadapan (lengah 320ms anti-freeze)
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
            currentTab = DashboardTab.UPDATE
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
            selectedFilterTab = AppFilterTab.SELECTED
        }
    }

    val filteredApps = remember(installedApps, watchedPackages, searchQuery, selectedFilterTab) {
        val q = searchQuery.trim().lowercase()
        installedApps.filter { app ->
            val matchesTab = when (selectedFilterTab) {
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

    val hasActiveUpdateAlert = downloadState !is UpdateDownloadState.Idle ||
        updateResult is UpdateCheckResult.UpdateAvailable

    Scaffold(
        containerColor = AmoledBlack,
        topBar = {
            Column(modifier = Modifier.background(AmoledBlack)) {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AccentPrimary.copy(alpha = 0.14f))
                                    .border(
                                        1.dp,
                                        AccentPrimary.copy(alpha = 0.35f),
                                        RoundedCornerShape(10.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = AccentPrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "DevGuard",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1
                                    )
                                    StatusPillBadge(
                                        text = "v${BuildConfig.VERSION_NAME}",
                                        accentColor = AccentPrimary
                                    )
                                }
                                Text(
                                    text = "Safe Launcher • AMOLED",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { showLogSheet = true }) {
                            Box {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = "Log Aktiviti",
                                    tint = TextPrimary
                                )
                                if (logs.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .align(Alignment.TopEnd)
                                            .clip(CircleShape)
                                            .background(AccentPrimary)
                                    )
                                }
                            }
                        }
                        IconButton(onClick = {
                            refreshSystemStatus()
                            Toast.makeText(context, "Status dikemaskini", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Segar semula",
                                tint = TextPrimary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = AmoledBlack,
                        titleContentColor = TextPrimary
                    )
                )
                HorizontalDivider(color = OutlineDark.copy(alpha = 0.7f), thickness = 1.dp)
            }
        },
        bottomBar = {
            DevGuardBottomNavBar(
                currentTab = currentTab,
                watchedCount = watchedPackages.size,
                hasUpdateDot = hasActiveUpdateAlert,
                onSelectTab = { currentTab = it }
            )
        }
    ) { innerPadding ->
        when (currentTab) {
            DashboardTab.HOME -> {
                HomeTabContent(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    watchedCount = watchedPackages.size,
                    adbEnabled = adbEnabled,
                    wifiAdbEnabled = wifiAdbEnabled,
                    devOptionsEnabled = devOptionsEnabled,
                    autoPauseA11y = autoPauseA11y,
                    activeA11yNames = activeA11yNames,
                    hasActiveA11y = hasActiveA11y,
                    isInBankSession = isInBankSession,
                    hasSavedA11y = hasSavedA11y,
                    activeBankName = activeBankPkg?.let { AppCatalogHelper.getAppLabel(context, it) },
                    isAdbAutoMyInstalled = isAdbAutoMyInstalled,
                    hasSecurePerm = hasSecurePerm,
                    hasUsagePerm = hasUsagePerm,
                    hasNotifPerm = hasNotifPerm,
                    delaySeconds = delaySeconds,
                    grantCommand = AdbHelper.getGrantCommand(context),
                    onRestoreNow = {
                        BankSessionMonitorService.triggerRestoreNow(context)
                        refreshSystemStatus()
                    },
                    onOpenAppsTab = { currentTab = DashboardTab.APPS },
                    onToggleAdbManual = { turnOn ->
                        val ok = AdbHelper.setAdbEnabled(context, turnOn)
                        if (!turnOn && wifiAdbEnabled) {
                            AdbHelper.setWifiAdbEnabled(context, false)
                        }
                        if (ok) {
                            prefs.appendLog(
                                if (turnOn) "Suis manual -> USB Debugging ON"
                                else "Suis manual -> USB Debugging OFF"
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
                            if (enabled) "Auto-Pause Accessibility -> ON"
                            else "Auto-Pause Accessibility -> OFF"
                        )
                    },
                    onStepDelay = { newDelay ->
                        val clamped = newDelay.coerceIn(0, 60)
                        prefs.delaySeconds = clamped
                        delaySeconds = clamped
                    },
                    onOpenAccessibilitySettings = { AdbHelper.openAccessibilitySettings(context) },
                    onOpenUsageAccess = { AdbHelper.openUsageAccessSettings(context) },
                    onOpenDevSettings = { AdbHelper.openDeveloperSettings(context) },
                    onRequestNotifPerm = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onOpenAdbAutoMy = {
                        if (!AdbHelper.openAdbAutoMyApp(context)) {
                            Toast.makeText(
                                context,
                                "Aplikasi ADBAutoMY tidak ditemui.",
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

            DashboardTab.APPS -> {
                AppsTabContent(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    loadingApps = loadingApps,
                    filteredApps = filteredApps,
                    watchedPackages = watchedPackages,
                    totalCount = installedApps.size,
                    selectedFilterTab = selectedFilterTab,
                    searchQuery = searchQuery,
                    onSelectFilterTab = { selectedFilterTab = it },
                    onSearchChange = { searchQuery = it },
                    onToggleWatch = { pkg, checked ->
                        prefs.setAppWatched(pkg, checked)
                        watchedPackages = prefs.getWatchedPackages()
                    },
                    onSafeLaunch = { app ->
                        if (!hasSecurePerm) {
                            Toast.makeText(
                                context,
                                "Beri izin WRITE_SECURE_SETTINGS di tab Utama dahulu.",
                                Toast.LENGTH_SHORT
                            ).show()
                            currentTab = DashboardTab.HOME
                        } else {
                            SafeLaunchActivity.launch(context, app.packageName, app.label)
                        }
                    },
                    onPinShortcut = { app ->
                        val ok = ShortcutHelper.pinSafeShortcut(context, app)
                        val msg = if (ok) {
                            "Shortcut '${app.label} • Safe' dihantar ke Home."
                        } else {
                            "Launcher telefon tidak menyokong pin shortcut automatik."
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                )
            }

            DashboardTab.UPDATE -> {
                UpdateTabContent(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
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
                                "Benarkan izin pasang APK, pemasangan akan sambung automatik.",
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
        }
    }

    if (showLogSheet) {
        ActivityLogBottomSheet(
            logs = logs,
            onClearLogs = {
                prefs.clearLogs()
                logs = emptyList()
            },
            onDismiss = { showLogSheet = false }
        )
    }
}

@Composable
private fun DevGuardBottomNavBar(
    currentTab: DashboardTab,
    watchedCount: Int,
    hasUpdateDot: Boolean,
    onSelectTab: (DashboardTab) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceDark)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = OutlineDark, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DashboardTab.entries.forEach { tab ->
                val selected = tab == currentTab
                val pillShape = RoundedCornerShape(14.dp)
                val bgMod = if (selected) {
                    Modifier
                        .background(AccentPrimary.copy(alpha = 0.15f), pillShape)
                        .border(1.dp, AccentPrimary.copy(alpha = 0.40f), pillShape)
                } else {
                    Modifier
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(pillShape)
                        .then(bgMod)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 7.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) AccentPrimary else TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        if (tab == DashboardTab.UPDATE && hasUpdateDot) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(SemanticSuccess)
                            )
                        }
                    }
                    val tabLabel = if (tab == DashboardTab.APPS && watchedCount > 0) {
                        "${tab.label} ($watchedCount)"
                    } else {
                        tab.label
                    }
                    Text(
                        text = tabLabel,
                        color = if (selected) AccentPrimary else TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeTabContent(
    modifier: Modifier,
    watchedCount: Int,
    adbEnabled: Boolean,
    wifiAdbEnabled: Boolean,
    devOptionsEnabled: Boolean,
    autoPauseA11y: Boolean,
    activeA11yNames: List<String>,
    hasActiveA11y: Boolean,
    isInBankSession: Boolean,
    hasSavedA11y: Boolean,
    activeBankName: String?,
    isAdbAutoMyInstalled: Boolean,
    hasSecurePerm: Boolean,
    hasUsagePerm: Boolean,
    hasNotifPerm: Boolean,
    delaySeconds: Int,
    grantCommand: String,
    onRestoreNow: () -> Unit,
    onOpenAppsTab: () -> Unit,
    onToggleAdbManual: (Boolean) -> Unit,
    onToggleAutoPauseA11y: (Boolean) -> Unit,
    onStepDelay: (Int) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenDevSettings: () -> Unit,
    onRequestNotifPerm: () -> Unit,
    onOpenAdbAutoMy: () -> Unit,
    onCopyAdbCommand: () -> Unit
) {
    val allPermissionsReady = hasSecurePerm && hasUsagePerm && hasNotifPerm
    var permissionsExpanded by remember(allPermissionsReady) {
        mutableStateOf(!allPermissionsReady)
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero Status Card
        item(key = "hero") {
            val heroAccent = when {
                isInBankSession -> SemanticWarning
                !hasSecurePerm -> SemanticDanger
                else -> SemanticSuccess
            }
            val heroBadge = when {
                isInBankSession -> "SESI AKTIF"
                !hasSecurePerm -> "PERLU ADB"
                else -> "SEDIA"
            }

            TonalDarkCard(
                accentColor = heroAccent,
                isActive = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Safe Launcher",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        InfoHelpIconButton(
                            title = "Mod Safe Launcher",
                            description = "DevGuard mematikan USB/Wireless ADB, menjeda servis Accessibility lain (jika diaktifkan), dan menghantar isyarat jeda kepada ADBAutoMY sebelum melancarkan aplikasi bank. DevGuard sendiri bebas Accessibility Service."
                        )
                    }
                    StatusPillBadge(
                        text = heroBadge,
                        accentColor = heroAccent,
                        pulsing = isInBankSession
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 3 Metrik Ringkas 1 Saat
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiniMetricTile(
                        label = "App Bank",
                        value = "$watchedCount",
                        accent = if (watchedCount > 0) AccentPrimary else TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    MiniMetricTile(
                        label = "ADB",
                        value = if (adbEnabled || wifiAdbEnabled) "ON" else "OFF",
                        accent = if (adbEnabled || wifiAdbEnabled) SemanticSuccess else TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    MiniMetricTile(
                        label = "Auto-ON",
                        value = if (delaySeconds == 0) "0s" else "${delaySeconds}s",
                        accent = AccentPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (isInBankSession) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SemanticWarning.copy(alpha = 0.14f))
                            .border(
                                1.dp,
                                SemanticWarning.copy(alpha = 0.40f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeBankName ?: "Aplikasi Bank",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (hasSavedA11y) "ADB & A11y dijeda" else "ADB dijeda",
                                style = MaterialTheme.typography.bodySmall,
                                color = SemanticWarning,
                                maxLines = 1
                            )
                        }
                        GradientActionButton(
                            text = "ON Balik",
                            onClick = onRestoreNow,
                            startColor = SemanticWarning,
                            endColor = SemanticSuccess,
                            height = 36.dp
                        )
                    }
                } else if (watchedCount == 0) {
                    Spacer(modifier = Modifier.height(12.dp))
                    TonalOutlineButton(
                        text = "Pilih App Bank",
                        icon = Icons.Rounded.Apps,
                        accentColor = AccentPrimary,
                        onClick = onOpenAppsTab,
                        height = 38.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 2. Kawalan Pantas (Grouped List Card)
        item(key = "controls") {
            TonalDarkCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Kawalan Pantas",
                        style = MaterialTheme.typography.labelLarge,
                        color = AccentPrimary
                    )
                    Text(
                        text = "Dev: ${if (devOptionsEnabled) "ON" else "OFF"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 2.1 USB Debugging
                MinimalSwitchRow(
                    title = "USB Debugging",
                    checked = adbEnabled,
                    enabled = hasSecurePerm,
                    onCheckedChange = onToggleAdbManual,
                    badgeText = if (adbEnabled) "AKTIF" else "MATI",
                    badgeColor = if (adbEnabled) SemanticSuccess else TextSecondary,
                    subtitle = "Wi-Fi ADB: ${if (wifiAdbEnabled) "ON" else "OFF"}",
                    leadingIcon = Icons.Rounded.Usb,
                    leadingTint = if (adbEnabled || wifiAdbEnabled) SemanticSuccess else TextSecondary,
                    helpTitle = "USB & Wireless Debugging",
                    helpDescription = "Suis pantas mematikan atau menghidupkan USB Debugging secara manual. Apabila dimatikan, Wireless Debugging juga dimatikan bersama."
                )

                HorizontalDivider(
                    color = OutlineDark.copy(alpha = 0.7f),
                    modifier = Modifier.padding(vertical = 12.dp)
                )

                // 2.2 Auto-Pause Accessibility
                MinimalSwitchRow(
                    title = "Auto-Pause A11y",
                    checked = autoPauseA11y,
                    enabled = hasSecurePerm,
                    onCheckedChange = onToggleAutoPauseA11y,
                    badgeText = if (autoPauseA11y) "ON" else "OFF",
                    badgeColor = if (autoPauseA11y) SemanticSuccess else TextSecondary,
                    subtitle = when {
                        activeA11yNames.isNotEmpty() -> "${activeA11yNames.size} servis aktif"
                        isInBankSession && hasSavedA11y -> "Dijeda sepanjang sesi"
                        hasActiveA11y -> "Servis sistem aktif"
                        else -> "Tiada servis aktif"
                    },
                    leadingIcon = Icons.Rounded.AccessibilityNew,
                    leadingTint = when {
                        autoPauseA11y -> SemanticSuccess
                        hasActiveA11y -> SemanticWarning
                        else -> TextSecondary
                    },
                    helpTitle = "Auto-Pause Accessibility",
                    helpDescription = "Menyimpan senarai servis Accessibility yang sedang aktif (seperti MacroDroid atau Dpad), menjedanya sebelum aplikasi bank dibuka, dan memulihkannya semula selepas selesai.",
                    trailingAction = {
                        IconButton(
                            onClick = onOpenAccessibilitySettings,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = "Tetapan Accessibility",
                                tint = TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                )

                AnimatedVisibility(
                    visible = autoPauseA11y && activeA11yNames.isNotEmpty(),
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Text(
                        text = "Aktif: ${activeA11yNames.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AccentPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(AccentPrimary.copy(alpha = 0.08f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                HorizontalDivider(
                    color = OutlineDark.copy(alpha = 0.7f),
                    modifier = Modifier.padding(vertical = 12.dp)
                )

                // 2.3 Kerjasama ADBAutoMY
                val coopBadge = when {
                    !isAdbAutoMyInstalled -> "TIADA"
                    isInBankSession -> "DIJEDA"
                    else -> "TERHUBUNG"
                }
                val coopColor = when {
                    !isAdbAutoMyInstalled -> TextSecondary
                    isInBankSession -> SemanticWarning
                    else -> SemanticSuccess
                }
                val coopSub = when {
                    !isAdbAutoMyInstalled -> "Tidak dipasang"
                    isInBankSession -> "Sambung balik automatik"
                    else -> "Auto-jeda Shizuku & Wi-Fi"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TonalIconBadge(
                        icon = Icons.Rounded.Sync,
                        tint = coopColor
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "ADBAutoMY",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1
                            )
                            InfoHelpIconButton(
                                title = "Kerjasama ADBAutoMY",
                                description = "Apabila aplikasi bank dilancarkan melalui DevGuard, isyarat jeda dihantar kepada ADBAutoMY supaya ia tidak menghidupkan semula Wireless ADB atau Shizuku. Selepas keluar bank, ADBAutoMY disambung semula secara automatik."
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPillBadge(
                                text = coopBadge,
                                accentColor = coopColor,
                                pulsing = isAdbAutoMyInstalled && isInBankSession
                            )
                            Text(
                                text = coopSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (isAdbAutoMyInstalled) {
                        IconButton(
                            onClick = onOpenAdbAutoMy,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = "Buka ADBAutoMY",
                                tint = AccentPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(
                    color = OutlineDark.copy(alpha = 0.7f),
                    modifier = Modifier.padding(vertical = 12.dp)
                )

                // 2.4 Tempoh Auto-ON (CompactStepperRow — ganti cip sempit)
                CompactStepperRow(
                    label = "Tempoh Auto-ON",
                    subtitle = if (delaySeconds == 0) "Pulih terus selepas keluar" else "Tunggu sebelum pulih",
                    valueText = if (delaySeconds == 0) "0 saat" else "${delaySeconds}s",
                    canDecrement = delaySeconds > 0,
                    canIncrement = delaySeconds < 60,
                    onDecrement = { onStepDelay(delaySeconds - 5) },
                    onIncrement = { onStepDelay(delaySeconds + 5) },
                    helpTitle = "Tempoh Tunggu Auto-ON",
                    helpDescription = "Memberi ruang masa jika ko beralih sekejap ke WhatsApp atau SMS untuk salin nombor akaun sebelum ADB dan Accessibility dihidupkan balik. Butang notifikasi 1-Tap juga tersedia sepanjang sesi."
                )
            }
        }

        // 3. Izin Sistem (Auto-Lipat apabila 3/3 lengkap)
        item(key = "permissions") {
            val readyCount = listOf(hasSecurePerm, hasUsagePerm, hasNotifPerm).count { it }
            val permAccent = when {
                !hasSecurePerm -> SemanticDanger
                readyCount < 3 -> SemanticWarning
                else -> SemanticSuccess
            }

            TonalDarkCard(
                accentColor = if (!allPermissionsReady) permAccent else null,
                isActive = !allPermissionsReady,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { permissionsExpanded = !permissionsExpanded },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = permAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Izin Sistem",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1
                        )
                        StatusPillBadge(
                            text = "$readyCount/3 ${if (readyCount == 3) "SEDIA" else "SEMAK"}",
                            accentColor = permAccent
                        )
                    }
                    Icon(
                        imageVector = if (permissionsExpanded) {
                            Icons.Rounded.ExpandLess
                        } else {
                            Icons.Rounded.ExpandMore
                        },
                        contentDescription = "Kembang atau lipat",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                AnimatedVisibility(
                    visible = permissionsExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HorizontalDivider(color = OutlineDark.copy(alpha = 0.7f))

                        // 3.1 Secure Settings
                        PermissionActionRow(
                            icon = Icons.Rounded.Security,
                            title = "Secure Settings",
                            badge = if (hasSecurePerm) "SAH" else "WAJIB",
                            accent = if (hasSecurePerm) SemanticSuccess else SemanticDanger,
                            subtitle = if (hasSecurePerm) "Kawal ADB & A11y" else "Beri sekali via ADB",
                            helpTitle = "WRITE_SECURE_SETTINGS",
                            helpDescription = "Izin teras Android untuk mematikan dan menghidupkan suis ADB serta Accessibility secara terus tanpa root.",
                            trailing = {
                                IconButton(
                                    onClick = onOpenDevSettings,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeveloperMode,
                                        contentDescription = "Developer Options",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        )

                        if (!hasSecurePerm) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(AmoledBlack)
                                    .border(1.dp, OutlineDark, RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = grantCommand,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    color = AccentPrimary
                                )
                                GradientActionButton(
                                    text = "Salin ADB",
                                    icon = Icons.Rounded.ContentCopy,
                                    onClick = onCopyAdbCommand,
                                    height = 38.dp,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        HorizontalDivider(color = OutlineDark.copy(alpha = 0.55f))

                        // 3.2 Usage Access
                        PermissionActionRow(
                            icon = Icons.Rounded.QueryStats,
                            title = "Usage Access",
                            badge = if (hasUsagePerm) "AKTIF" else "PILIHAN",
                            accent = if (hasUsagePerm) SemanticSuccess else SemanticWarning,
                            subtitle = "Kesan keluar bank Auto-ON",
                            helpTitle = "Usage Access",
                            helpDescription = "Membolehkan DevGuard mengesan apabila pengguna sudah keluar daripada aplikasi bank supaya ADB dan Accessibility dihidupkan semula secara automatik.",
                            trailing = {
                                TonalOutlineButton(
                                    text = if (hasUsagePerm) "Urus" else "Buka",
                                    accentColor = if (hasUsagePerm) TextSecondary else SemanticWarning,
                                    onClick = onOpenUsageAccess,
                                    height = 32.dp
                                )
                            }
                        )

                        HorizontalDivider(color = OutlineDark.copy(alpha = 0.55f))

                        // 3.3 Notifikasi 1-Tap
                        PermissionActionRow(
                            icon = Icons.Rounded.NotificationsActive,
                            title = "Notifikasi 1-Tap",
                            badge = if (hasNotifPerm) "SAH" else "PILIHAN",
                            accent = if (hasNotifPerm) SemanticSuccess else SemanticWarning,
                            subtitle = "Butang ON Balik di bar atas",
                            helpTitle = "Notifikasi 1-Tap",
                            helpDescription = "Memaparkan butang pantas 'ON Balik Sekarang' di panel notifikasi sepanjang sesi bank sebagai sandaran pantas.",
                            trailing = {
                                if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    TonalOutlineButton(
                                        text = "Benar",
                                        accentColor = SemanticWarning,
                                        onClick = onRequestNotifPerm,
                                        height = 32.dp
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(AmoledBlack.copy(alpha = 0.65f))
            .border(1.dp, OutlineDark, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = accent,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 10.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PermissionActionRow(
    icon: ImageVector,
    title: String,
    badge: String,
    accent: Color,
    subtitle: String,
    helpTitle: String,
    helpDescription: String,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TonalIconBadge(icon = icon, tint = accent, size = 34.dp)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                InfoHelpIconButton(title = helpTitle, description = helpDescription)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPillBadge(text = badge, accentColor = accent)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing()
    }
}

@Composable
private fun AppsTabContent(
    modifier: Modifier,
    loadingApps: Boolean,
    filteredApps: List<InstalledAppItem>,
    watchedPackages: Set<String>,
    totalCount: Int,
    selectedFilterTab: AppFilterTab,
    searchQuery: String,
    onSelectFilterTab: (AppFilterTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleWatch: (String, Boolean) -> Unit,
    onSafeLaunch: (InstalledAppItem) -> Unit,
    onPinShortcut: (InstalledAppItem) -> Unit
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "apps_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Aplikasi Bank",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        InfoHelpIconButton(
                            title = "Safe Shortcut",
                            description = "Tanda aplikasi bank atau e-wallet yang diingini. Tekan 'Buka' untuk lancar selamat terus dari sini, atau tekan 'Pin Home' untuk letakkan ikon pintas selamat di skrin utama."
                        )
                    }
                    StatusPillBadge(
                        text = "${watchedPackages.size} DIPILIH",
                        accentColor = if (watchedPackages.isNotEmpty()) AccentPrimary else TextSecondary
                    )
                }

                SegmentedPillRow(
                    options = listOf(
                        AppFilterTab.SELECTED to "Dipilih (${watchedPackages.size})",
                        AppFilterTab.ALL to "Semua ($totalCount)"
                    ),
                    selected = selectedFilterTab,
                    onSelect = onSelectFilterTab
                )

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = {
                        Text(
                            text = "Cari nama bank atau package...",
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Padam",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SurfaceDark,
                        unfocusedContainerColor = SurfaceDark,
                        focusedBorderColor = AccentPrimary,
                        unfocusedBorderColor = OutlineDark,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = AccentPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (loadingApps) {
            item(key = "apps_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = AccentPrimary,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp
                    )
                }
            }
        } else if (filteredApps.isEmpty()) {
            item(key = "apps_empty") {
                TonalDarkCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (selectedFilterTab == AppFilterTab.SELECTED && searchQuery.isBlank()) {
                            "Belum ada aplikasi dipilih."
                        } else {
                            "Tiada aplikasi ditemui."
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (selectedFilterTab == AppFilterTab.SELECTED && searchQuery.isBlank()) {
                            "Tukar ke tab Semua untuk menanda aplikasi bank atau e-wallet."
                        } else {
                            "Cuba kata kunci lain atau kosongkan carian."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    if (selectedFilterTab == AppFilterTab.SELECTED && searchQuery.isBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        TonalOutlineButton(
                            text = "Lihat Semua",
                            accentColor = AccentPrimary,
                            onClick = { onSelectFilterTab(AppFilterTab.ALL) },
                            height = 36.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        } else {
            items(
                items = filteredApps,
                key = { it.packageName }
            ) { app ->
                val isWatched = app.packageName in watchedPackages
                AppWatchCard(
                    app = app,
                    isWatched = isWatched,
                    onToggleWatch = { checked -> onToggleWatch(app.packageName, checked) },
                    onSafeLaunch = { onSafeLaunch(app) },
                    onPinShortcut = { onPinShortcut(app) }
                )
            }
        }
    }
}

@Composable
private fun AppWatchCard(
    app: InstalledAppItem,
    isWatched: Boolean,
    onToggleWatch: (Boolean) -> Unit,
    onSafeLaunch: () -> Unit,
    onPinShortcut: () -> Unit
) {
    val iconBitmap = remember(app.packageName) {
        runCatching { app.icon?.toBitmap(width = 72, height = 72)?.asImageBitmap() }.getOrNull()
    }

    TonalDarkCard(
        accentColor = if (isWatched) AccentPrimary else null,
        isActive = isWatched,
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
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
                        .background(SurfaceElevated)
                        .border(1.dp, OutlineDark, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (app.isRecommendedBank) {
                        StatusPillBadge(
                            text = "BANK",
                            accentColor = AccentPrimary
                        )
                    }
                }
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Checkbox(
                checked = isWatched,
                onCheckedChange = onToggleWatch,
                colors = CheckboxDefaults.colors(
                    checkedColor = AccentPrimary,
                    uncheckedColor = OutlineDark,
                    checkmarkColor = AmoledBlack
                )
            )
        }

        AnimatedVisibility(
            visible = isWatched,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GradientActionButton(
                    text = "Buka",
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onSafeLaunch,
                    height = 38.dp,
                    modifier = Modifier.weight(1f)
                )
                TonalOutlineButton(
                    text = "Pin Home",
                    icon = Icons.Rounded.PushPin,
                    accentColor = AccentPrimary,
                    onClick = onPinShortcut,
                    height = 38.dp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun UpdateTabContent(
    modifier: Modifier,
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

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Kad Info Versi & Semakan Manual
        item(key = "update_main") {
            TonalDarkCard(
                accentColor = if (canInstallApk) AccentPrimary else SemanticWarning,
                isActive = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        TonalIconBadge(
                            icon = Icons.Rounded.SystemUpdate,
                            tint = AccentPrimary,
                            size = 34.dp
                        )
                        Text(
                            text = "Kemas Kini",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        InfoHelpIconButton(
                            title = "Auto-Update Latar Belakang",
                            description = "Muat turun berjalan menggunakan Foreground Service dengan WakeLock supaya kekal aktif walaupun skrin ditutup, kemudian mengesahkan integriti APK dan memulakan pemasangan automatik tanpa sangkut."
                        )
                    }
                    StatusPillBadge(
                        text = if (canInstallApk) "AUTO SAH" else "PERLU IZIN",
                        accentColor = if (canInstallApk) SemanticSuccess else SemanticWarning
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AmoledBlack.copy(alpha = 0.65f))
                        .border(1.dp, OutlineDark, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InfoKeyValueRow("Versi", "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})")
                    InfoKeyValueRow("Repo", BuildConfig.GITHUB_REPO)
                    InfoKeyValueRow("Pencipta", BuildConfig.CREATOR_NAME)
                }

                if (!canInstallApk) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SemanticWarning.copy(alpha = 0.14f))
                            .border(
                                1.dp,
                                SemanticWarning.copy(alpha = 0.40f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Benarkan pasang APK untuk auto-install.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TonalOutlineButton(
                            text = "Tetapan",
                            accentColor = SemanticWarning,
                            onClick = onOpenInstallPermission,
                            height = 32.dp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                GradientActionButton(
                    text = if (checking) "Menyemak..." else "Semak Update",
                    icon = Icons.Rounded.Refresh,
                    enabled = !isBusyDownloading,
                    loading = checking,
                    onClick = onCheckUpdate,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 2. Status Aktif Muat Turun / Sedia Dipasang (Perkara 8)
        if (downloadState !is UpdateDownloadState.Idle) {
            item(key = "download_state") {
                when (downloadState) {
                    is UpdateDownloadState.Downloading -> {
                        TonalDarkCard(
                            accentColor = AccentPrimary,
                            isActive = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "v${downloadState.versionName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                StatusPillBadge(
                                    text = if (downloadState.totalBytes > 0L) {
                                        "${downloadState.progressPercent}%"
                                    } else {
                                        "MUAT TURUN"
                                    },
                                    accentColor = AccentPrimary,
                                    pulsing = true
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            if (downloadState.totalBytes > 0L) {
                                val fraction = (downloadState.progressPercent / 100f).coerceIn(0f, 1f)
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    color = AccentPrimary,
                                    trackColor = OutlineDark,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = AccentPrimary,
                                    trackColor = OutlineDark,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            val dlStr = UpdateChecker.formatFileSize(downloadState.downloadedBytes)
                                .ifBlank { "0.00 MB" }
                            val totalStr = UpdateChecker.formatFileSize(downloadState.totalBytes)
                            Text(
                                text = if (totalStr.isNotEmpty()) {
                                    "$dlStr / $totalStr • Kekal jalan walau skrin off"
                                } else {
                                    "$dlStr dimuat turun • Kekal jalan walau skrin off"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            TonalOutlineButton(
                                text = "Batal",
                                icon = Icons.Rounded.Close,
                                accentColor = SemanticDanger,
                                onClick = onCancelDownload,
                                height = 38.dp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    is UpdateDownloadState.Verifying -> {
                        TonalDarkCard(
                            accentColor = AccentPrimary,
                            isActive = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Mengesahkan v${downloadState.versionName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                StatusPillBadge(
                                    text = "SAHKAN",
                                    accentColor = AccentPrimary,
                                    pulsing = true
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                color = AccentPrimary,
                                trackColor = OutlineDark,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Menyemak integriti fail APK sebelum auto-pasang.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    is UpdateDownloadState.NeedsInstallPermission -> {
                        TonalDarkCard(
                            accentColor = SemanticWarning,
                            isActive = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "v${downloadState.versionName} Sedia",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                StatusPillBadge(
                                    text = "PERLU IZIN",
                                    accentColor = SemanticWarning
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Benarkan pasang APK dahulu; pemasangan akan sambung automatik.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            GradientActionButton(
                                text = "Benarkan Izin",
                                icon = Icons.Rounded.InstallMobile,
                                startColor = SemanticWarning,
                                endColor = SemanticSuccess,
                                onClick = onOpenInstallPermission,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    is UpdateDownloadState.ReadyToInstall -> {
                        TonalDarkCard(
                            accentColor = SemanticSuccess,
                            isActive = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = SemanticSuccess,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "APK v${downloadState.versionName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary
                                    )
                                }
                                StatusPillBadge(
                                    text = "SEDIA",
                                    accentColor = SemanticSuccess,
                                    pulsing = true
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Fail disahkan (${UpdateChecker.formatFileSize(downloadState.totalBytes)}). Tekan jika pemasang belum terbuka.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            GradientActionButton(
                                text = "Pasang APK",
                                icon = Icons.Rounded.InstallMobile,
                                onClick = onInstallNow,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    is UpdateDownloadState.Error -> {
                        TonalDarkCard(
                            accentColor = SemanticDanger,
                            isActive = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = SemanticDanger,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = downloadState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GradientActionButton(
                                    text = "Cuba Lagi",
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
                                    height = 38.dp,
                                    modifier = Modifier.weight(1f)
                                )
                                TonalOutlineButton(
                                    text = "Pelayar",
                                    icon = Icons.Rounded.OpenInNew,
                                    accentColor = AccentPrimary,
                                    onClick = { onOpenInBrowser(downloadState.apkUrl) },
                                    height = 38.dp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    UpdateDownloadState.Idle -> Unit
                }
            }
        }

        // 3. Keputusan Semakan GitHub
        if (result != null) {
            item(key = "update_result") {
                when (result) {
                    is UpdateCheckResult.UpToDate -> {
                        TonalDarkCard(
                            accentColor = SemanticSuccess,
                            isActive = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = SemanticSuccess,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Sudah versi terkini (v${result.latestVersion}).",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }

                    is UpdateCheckResult.NotPublishedYet -> {
                        TonalDarkCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = AccentPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Belum ada release APK di GitHub.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    is UpdateCheckResult.Error -> {
                        TonalDarkCard(
                            accentColor = SemanticDanger,
                            isActive = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = SemanticDanger,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = result.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                        }
                    }

                    is UpdateCheckResult.UpdateAvailable -> {
                        val info = result.info
                        val sizeText = UpdateChecker.formatFileSize(info.sizeBytes)
                        val meta = buildString {
                            if (sizeText.isNotEmpty()) append(sizeText)
                            if (info.updatedAt.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(info.updatedAt)
                            }
                        }

                        TonalDarkCard(
                            accentColor = AccentPrimary,
                            isActive = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Versi v${info.versionName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                StatusPillBadge(
                                    text = "BAHARU",
                                    accentColor = SemanticSuccess,
                                    pulsing = true
                                )
                            }

                            if (meta.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AccentPrimary
                                )
                            }

                            if (info.releaseNotes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = info.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }

                            if (info.apkUrl.isNotBlank() && !isBusyDownloading) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    GradientActionButton(
                                        text = "Muat Turun",
                                        icon = Icons.Rounded.Download,
                                        onClick = { onStartAutoDownload(info) },
                                        modifier = Modifier.weight(1.4f)
                                    )
                                    TonalOutlineButton(
                                        text = "Pelayar",
                                        icon = Icons.Rounded.OpenInNew,
                                        accentColor = AccentPrimary,
                                        onClick = { onOpenInBrowser(info.apkUrl) },
                                        height = 44.dp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoKeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActivityLogBottomSheet(
    logs: List<ActivityLogEntry>,
    onClearLogs: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceDark,
        contentColor = TextPrimary,
        scrimColor = AmoledBlack.copy(alpha = 0.72f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = AccentPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Log Aktiviti",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    StatusPillBadge(
                        text = "${logs.size}",
                        accentColor = if (logs.isNotEmpty()) AccentPrimary else TextSecondary
                    )
                }

                if (logs.isNotEmpty()) {
                    TonalOutlineButton(
                        text = "Padam",
                        icon = Icons.Rounded.DeleteOutline,
                        accentColor = SemanticDanger,
                        onClick = onClearLogs,
                        height = 32.dp
                    )
                }
            }

            HorizontalDivider(color = OutlineDark)

            if (logs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Belum ada rekod aktiviti lagi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(logs) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceElevated)
                                .border(1.dp, OutlineDark, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = entry.timestamp,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AccentPrimary
                            )
                            Text(
                                text = entry.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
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
