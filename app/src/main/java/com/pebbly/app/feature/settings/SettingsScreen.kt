package com.pebbly.app.feature.settings

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pebbly.app.BuildConfig
import com.pebbly.app.HomeUiState
import com.pebbly.app.core.database.AppExperienceMode
import com.pebbly.app.core.database.PetSpecies
import com.pebbly.app.core.designsystem.LocalPebblyColors
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import com.pebbly.app.feature.alerts.AlertPermissionHelper
import com.pebbly.app.feature.alerts.AlertReceiver
import com.pebbly.app.feature.focusshield.FocusCatalog
import com.pebbly.app.feature.focusshield.FocusShieldPermissionHelper
import com.pebbly.app.feature.updates.ApkInstallLaunchResult
import com.pebbly.app.feature.updates.AppUpdateManager
import com.pebbly.app.feature.updates.GitHubReleaseParser
import com.pebbly.app.feature.updates.UpdateReleaseInfo
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    uiState: HomeUiState,
    billingStatus: String,
    onSetExperienceMode: (AppExperienceMode) -> Unit,
    onSetProDarkTheme: (Boolean) -> Unit,
    onSwitchCompanion: (PetSpecies, String) -> Unit,
    onOpenProfiles: () -> Unit,
    onClearRoutine: () -> Unit,
    onUpdateFocusShield: (Boolean, Boolean, String) -> Unit,
    onUpdateAlerts: (Boolean, Int, Boolean, Boolean, Boolean, String) -> Unit,
    onUpdateBedtime: (Int, Int, Boolean) -> Unit,
    onUpdateWeatherCity: (String) -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onSaveUpdateRepo: (String) -> Unit,
    onUpgradePro: (Activity) -> Unit,
    onRestorePro: () -> Unit
) {
    val colors = LocalPebblyColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = uiState.preferences
    var selectedSpecies by remember(uiState.petState.species) { mutableStateOf(uiState.petState.species) }
    var companionNameInput by remember(uiState.petState.name) { mutableStateOf(uiState.petState.name) }
    var cityInput by remember(prefs.weatherCity) { mutableStateOf(prefs.weatherCity) }
    var repoInput by remember(prefs.updateRepoSlug) {
        mutableStateOf(prefs.updateRepoSlug.ifBlank { BuildConfig.DEFAULT_UPDATE_REPO })
    }
    var checkingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf<Int?>(null) }
    var availableRelease by remember { mutableStateOf<UpdateReleaseInfo?>(null) }
    var updateStatusText by remember { mutableStateOf<String?>(null) }
    var updateIsError by remember { mutableStateOf(false) }
    var showClearRoutineConfirm by remember { mutableStateOf(false) }
    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var notifGranted by remember { mutableStateOf(AlertPermissionHelper.hasNotificationPermission(context)) }
    var exactAlarmGranted by remember { mutableStateOf(AlertPermissionHelper.canScheduleExactAlarms(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayGranted = Settings.canDrawOverlays(context)
                notifGranted = AlertPermissionHelper.hasNotificationPermission(context)
                exactAlarmGranted = AlertPermissionHelper.canScheduleExactAlarms(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted
        if (!granted) AlertPermissionHelper.openAppNotificationSettings(context)
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportBackup(uri) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportBackup(uri) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = if (prefs.experienceMode == AppExperienceMode.PROFESSIONAL) "Workspace Settings" else "Settings & Pro",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.ink
            )
        }

        // Dual UI Mode & Concept G Light/Dark Toggle
        item {
            val isProMode = prefs.experienceMode == AppExperienceMode.PROFESSIONAL
            SettingsCard(title = "Interface Mode & Appearance") {
                Text(
                    text = "Switch between the Companion UI and Strict Professional UI anytime—your tasks, routines & diary stay intact.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onSetExperienceMode(AppExperienceMode.COMPANION) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (!isProMode) colors.honeyAmber else colors.cardAlt
                        )
                    ) {
                        Text(
                            text = if (!isProMode) "Companion UI ✓" else "Companion UI",
                            color = if (!isProMode) Color.White else colors.ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Button(
                        onClick = { onSetExperienceMode(AppExperienceMode.PROFESSIONAL) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isProMode) colors.honeyAmber else colors.cardAlt
                        )
                    ) {
                        Text(
                            text = if (isProMode) "Strict Pro UI ✓" else "Strict Pro UI",
                            color = if (isProMode) Color.White else colors.ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (isProMode) {
                    SettingToggleRow("Dark Theme (Carbon Dark / Alabaster Light)", prefs.proDarkTheme) {
                        onSetProDarkTheme(it)
                    }
                }
            }
        }

        // Companion Switcher (7 Pets) — Companion UI only
        if (prefs.experienceMode == AppExperienceMode.COMPANION) {
            item {
                SettingsCard(title = "Companion (${uiState.petState.species.emoji} ${uiState.petState.name})") {
                    Text(
                        text = "Switch between your 7 animated companions anytime—pebbles, postcards & routine progress stay intact.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                    PetSpecies.entries.chunked(4).forEach { rowSpecies ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowSpecies.forEach { species ->
                                val isSelected = selectedSpecies == species
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) colors.honeyAmber.copy(alpha = 0.22f) else colors.cardAlt)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) colors.honeyAmber else colors.hairlineBorder,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            selectedSpecies = species
                                            if (companionNameInput.isBlank() ||
                                                PetSpecies.entries.any { it.defaultName == companionNameInput }
                                            ) {
                                                companionNameInput = species.defaultName
                                            }
                                        }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "${species.emoji} ${species.displayName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.ink,
                                        maxLines = 1
                                    )
                                }
                            }
                            repeat(4 - rowSpecies.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = companionNameInput,
                            onValueChange = { companionNameInput = it },
                            label = { Text("Companion Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onSwitchCompanion(selectedSpecies, companionNameInput) },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.honeyAmber)
                        ) {
                            Text("Save", color = Color.White)
                        }
                    }
                }
            }
        }

        // Deep Focus App Shield
        item {
            val usageGranted = FocusShieldPermissionHelper.hasUsageStatsPermission(context)
            val dndGranted = FocusShieldPermissionHelper.hasDndPolicyAccess(context)
            val installedShieldApps = remember(context) { FocusCatalog.getInstalledCuratedApps(context) }
            val disabledSet = remember(prefs.disabledShieldPackagesCsv) {
                prefs.disabledShieldPackagesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            }

            SettingsCard(title = "Deep Focus App Shield") {
                Text(
                    text = "Gently pauses distracting social & entertainment apps during active Deep Focus sessions (messaging & phone calls stay untouched).",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
                SettingToggleRow("Shield Social & Entertainment Apps", prefs.focusShieldEnabled) {
                    onUpdateFocusShield(it, prefs.focusAutoDndEnabled, prefs.disabledShieldPackagesCsv)
                }
                SettingToggleRow("Auto-DND During Focus Session", prefs.focusAutoDndEnabled) {
                    onUpdateFocusShield(prefs.focusShieldEnabled, it, prefs.disabledShieldPackagesCsv)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (usageGranted) "Usage Access: Granted ✓" else "Usage Access: Needed for app detection",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (usageGranted) colors.sageMint else colors.mutedText,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { FocusShieldPermissionHelper.openUsageAccessSettings(context) }) {
                        Text(if (usageGranted) "Manage" else "Grant")
                    }
                }
                if (prefs.focusAutoDndEnabled && !dndGranted) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("DND Policy Access: Not granted", style = MaterialTheme.typography.bodySmall, color = colors.mutedText, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { FocusShieldPermissionHelper.openDndPolicySettings(context) }) {
                            Text("Grant")
                        }
                    }
                }
                if (installedShieldApps.isEmpty()) {
                    Text(
                        text = "Curated social & entertainment apps installed on your device will appear here automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                } else {
                    Text("Installed Apps to Shield:", style = MaterialTheme.typography.labelMedium, color = colors.ink)
                    installedShieldApps.forEach { app ->
                        val enabledForShield = app.packageName !in disabledSet
                        SettingToggleRow("${app.defaultLabel} (${app.categoryLabel})", enabledForShield) { checked ->
                            val nextDisabled = if (checked) disabledSet - app.packageName else disabledSet + app.packageName
                            onUpdateFocusShield(
                                prefs.focusShieldEnabled,
                                prefs.focusAutoDndEnabled,
                                nextDisabled.joinToString(",")
                            )
                        }
                    }
                }
            }
        }

        // Alert Settings
        item {
            SettingsCard(title = "Alert Settings") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (notifGranted) "Notifications: Allowed ✓" else "Notifications: Blocked (Required for alerts)",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (notifGranted) colors.sageMint else Color(0xFFD14B4B),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifGranted) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            AlertPermissionHelper.openAppNotificationSettings(context)
                        }
                    }) {
                        Text(if (notifGranted) "Manage" else "Allow")
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (exactAlarmGranted) "Exact Alarms: Allowed ✓" else "Exact Alarms: Needed for on-time reminders",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (exactAlarmGranted) colors.sageMint else Color(0xFFD14B4B),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = { AlertPermissionHelper.openExactAlarmSettings(context) }) {
                            Text(if (exactAlarmGranted) "Manage" else "Allow")
                        }
                    }
                }
                SettingToggleRow("Pre-Due Task Alerts", prefs.preDueAlertEnabled) {
                    onUpdateAlerts(it, prefs.preDueLeadMinutes, prefs.floatingBubbleEnabled, prefs.adventureAlertEnabled, prefs.respectDnd, prefs.deliveryMode)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 10, 15, 30).forEach { min ->
                        FilterChip(
                            selected = prefs.preDueLeadMinutes == min,
                            onClick = {
                                onUpdateAlerts(prefs.preDueAlertEnabled, min, prefs.floatingBubbleEnabled, prefs.adventureAlertEnabled, prefs.respectDnd, prefs.deliveryMode)
                            },
                            label = { Text("${min}m") }
                        )
                    }
                }
                Text("Alert Delivery Style:", style = MaterialTheme.typography.labelMedium, color = colors.ink)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "SOUND_VIBRATE" to "Sound",
                        "VIBRATE_ONLY" to "Vibrate",
                        "SILENT" to "Silent"
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = prefs.deliveryMode == mode,
                            onClick = {
                                onUpdateAlerts(prefs.preDueAlertEnabled, prefs.preDueLeadMinutes, prefs.floatingBubbleEnabled, prefs.adventureAlertEnabled, prefs.respectDnd, mode)
                            },
                            label = { Text(label) }
                        )
                    }
                }
                SettingToggleRow("1-Min Floating Countdown Bubble", prefs.floatingBubbleEnabled) {
                    onUpdateAlerts(prefs.preDueAlertEnabled, prefs.preDueLeadMinutes, it, prefs.adventureAlertEnabled, prefs.respectDnd, prefs.deliveryMode)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (overlayGranted) "Overlay Permission: Granted ✓" else "Overlay Permission: Not granted",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (overlayGranted) colors.sageMint else colors.mutedText
                    )
                    OutlinedButton(onClick = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    }) {
                        Text("Manage")
                    }
                }
                if (prefs.experienceMode == AppExperienceMode.COMPANION) {
                    SettingToggleRow("2-Hour Adventure Return Alerts", prefs.adventureAlertEnabled) {
                        onUpdateAlerts(prefs.preDueAlertEnabled, prefs.preDueLeadMinutes, prefs.floatingBubbleEnabled, it, prefs.respectDnd, prefs.deliveryMode)
                    }
                }
                SettingToggleRow("Respect Do Not Disturb (DND)", prefs.respectDnd) {
                    onUpdateAlerts(prefs.preDueAlertEnabled, prefs.preDueLeadMinutes, prefs.floatingBubbleEnabled, prefs.adventureAlertEnabled, it, prefs.deliveryMode)
                }
                OutlinedButton(
                    onClick = {
                        if (!AlertPermissionHelper.hasNotificationPermission(context) &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                        ) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            AlertReceiver.postTaskAlertNotification(
                                context = context,
                                taskId = 9999L,
                                title = "Pebbly Test Reminder",
                                leadMinutes = 0,
                                deliveryMode = prefs.deliveryMode,
                                isDueNow = true
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Send Test Alert Now")
                }
            }
        }

        // Twilight Wind-Down & Weather (Companion UI only)
        if (prefs.experienceMode == AppExperienceMode.COMPANION) {
            item {
                SettingsCard(title = "Twilight Wind-Down & Weather") {
                    SettingToggleRow("Preview Twilight Wind-Down Palette", prefs.forceTwilightMode) {
                        onUpdateBedtime(prefs.bedtimeHour, prefs.bedtimeMinute, it)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = cityInput,
                            onValueChange = { cityInput = it },
                            label = { Text("Open-Meteo City") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onUpdateWeatherCity(cityInput) },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.skyPeriwinkle)
                        ) {
                            Text("Sync", color = Color.White)
                        }
                    }
                }
            }
        }

        // Routines & Profiles
        item {
            SettingsCard(title = "Routines & Profiles") {
                val activeName = uiState.userProfile?.profileName ?: "None active"
                Text(
                    text = "Active profile: $activeName (${uiState.userProfiles.size}/3 saved) • ${uiState.routines.size} recurring blocks",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onOpenProfiles, modifier = Modifier.weight(1f)) {
                        Text("Profiles (${uiState.userProfiles.size}/3)")
                    }
                    OutlinedButton(
                        onClick = { showClearRoutineConfirm = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Clear Routine", color = Color(0xFFD14B4B))
                    }
                }
            }
        }

        // JSON Export / Import
        item {
            SettingsCard(title = "Local-First JSON Backup (SAF)") {
                Text("All tasks, pet state, postcards & decor stay on-device.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { exportLauncher.launch("pebbly-backup.json") }, modifier = Modifier.weight(1f)) {
                        Text("Export JSON")
                    }
                    OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json")) }, modifier = Modifier.weight(1f)) {
                        Text("Import JSON")
                    }
                }
            }
        }

        // App Updates (GitHub Releases)
        item {
            SettingsCard(title = "App Updates (GitHub Releases)") {
                Text(
                    text = "Installed: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.ink,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Point to your GitHub repo to check and install updates pushed to main.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
                OutlinedTextField(
                    value = repoInput,
                    onValueChange = { repoInput = it },
                    label = { Text("GitHub Repo (owner/repo)") },
                    placeholder = { Text("username/pebbly") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        enabled = !checkingUpdate && downloadProgress == null,
                        onClick = {
                            val normalized = GitHubReleaseParser.normalizeRepoSlug(repoInput)
                            repoInput = normalized
                            onSaveUpdateRepo(normalized)
                            checkingUpdate = true
                            availableRelease = null
                            updateStatusText = null
                            updateIsError = false
                            scope.launch {
                                val result = AppUpdateManager.fetchLatestRelease(normalized)
                                checkingUpdate = false
                                result.onSuccess { release ->
                                    if (GitHubReleaseParser.isNewerUpdate(
                                            currentVersionCode = BuildConfig.VERSION_CODE,
                                            currentVersionName = BuildConfig.VERSION_NAME,
                                            release = release
                                        )
                                    ) {
                                        availableRelease = release
                                        updateStatusText = "New update ready: ${release.releaseTitle} (${release.tagName})"
                                        updateIsError = false
                                    } else {
                                        updateStatusText = "You're already on the latest build (${release.tagName})."
                                        updateIsError = false
                                    }
                                }.onFailure { err ->
                                    updateStatusText = err.message ?: "Could not check GitHub Releases."
                                    updateIsError = true
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.skyPeriwinkle),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (checkingUpdate) "Checking..." else "Check for Updates", color = Color.White)
                    }
                }

                if (updateStatusText != null) {
                    Text(
                        text = updateStatusText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (updateIsError) Color(0xFFD14B4B) else colors.sageMint
                    )
                }

                val rel = availableRelease
                if (rel != null) {
                    if (rel.notes.isNotBlank()) {
                        Text(
                            text = rel.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText,
                            maxLines = 4
                        )
                    }
                    if (downloadProgress != null) {
                        LinearProgressIndicator(
                            progress = { (downloadProgress ?: 0) / 100f },
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)),
                            color = colors.honeyAmber,
                            trackColor = colors.cardAlt
                        )
                        Text(
                            text = "Downloading ${rel.apkFileName} (${downloadProgress}%)...",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                    } else {
                        Button(
                            onClick = {
                                downloadProgress = 0
                                scope.launch {
                                    when (val installRes = AppUpdateManager.downloadAndLaunchInstaller(context, rel) { downloadProgress = it }) {
                                        ApkInstallLaunchResult.InstallerOpened -> {
                                            downloadProgress = null
                                            updateStatusText = "Installer opened—confirm Update to install ${rel.tagName}."
                                            updateIsError = false
                                        }
                                        ApkInstallLaunchResult.PermissionRequired -> {
                                            downloadProgress = null
                                            updateStatusText = "Enable 'Allow from this source' for Pebbly, then tap Install Update again."
                                            updateIsError = true
                                        }
                                        is ApkInstallLaunchResult.Failed -> {
                                            downloadProgress = null
                                            updateStatusText = installRes.reason
                                            updateIsError = true
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.honeyAmber),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Download & Install ${rel.tagName}", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Pebbly Pro
        item {
            SettingsCard(title = "Pebbly Pro (100% Core Free Forever)") {
                Text(
                    text = when {
                        prefs.isProUnlocked -> "Pebbly Pro is active! Thank you for supporting Pebbly."
                        prefs.experienceMode == AppExperienceMode.PROFESSIONAL -> "Unlock advanced productivity analytics, focus timers & workspace themes."
                        else -> "Unlock extra pet species, multi-pet habitats, deep-work focus timers & seasonal room themes."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
                Text(billingStatus, style = MaterialTheme.typography.bodySmall, color = colors.ink)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { (context as? Activity)?.let(onUpgradePro) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.honeyAmber)
                    ) {
                        Text("Upgrade Pro", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = onRestorePro, modifier = Modifier.weight(1f)) {
                        Text("Restore")
                    }
                }
            }
        }
    }

    if (showClearRoutineConfirm) {
        AlertDialog(
            onDismissRequest = { showClearRoutineConfirm = false },
            containerColor = colors.canvas,
            title = { Text("Clear entire routine?", color = colors.ink) },
            text = {
                Text(
                    text = "This removes all recurring routine templates and uncompleted routine tasks. Your manual tasks, completed wins, and pet progress stay safe.",
                    color = colors.mutedText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearRoutine()
                        showClearRoutineConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD14B4B))
                ) {
                    Text("Clear Routine", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearRoutineConfirm = false }) {
                    Text("Cancel", color = colors.ink)
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = LocalPebblyColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.card)
            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.ink)
        content()
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalPebblyColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.ink, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
