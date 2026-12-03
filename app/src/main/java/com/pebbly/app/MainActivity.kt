package com.pebbly.app

import android.Manifest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.pebbly.app.feature.alerts.AlertPermissionHelper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.pebbly.app.core.database.AppExperienceMode
import com.pebbly.app.core.designsystem.LocalPebblyColors
import com.pebbly.app.core.designsystem.PebblyTheme
import com.pebbly.app.domain.routine.UserRoutineProfile
import com.pebbly.app.feature.home.HomeScreen
import com.pebbly.app.feature.journal.JournalScreen
import com.pebbly.app.feature.nest.NestShopScreen
import com.pebbly.app.feature.onboarding.OnboardingScreen
import com.pebbly.app.feature.proworkspace.ProAnalyticsScreen
import com.pebbly.app.feature.proworkspace.ProDiaryScreen
import com.pebbly.app.feature.proworkspace.ProOnboardingScreen
import com.pebbly.app.feature.proworkspace.ProTasksScreen
import com.pebbly.app.feature.routinebuilder.ProfileRoutineBuilderSheet
import com.pebbly.app.feature.routinebuilder.ProfilesSheet
import com.pebbly.app.feature.routineimport.RoutineImportSheet
import com.pebbly.app.feature.settings.SettingsScreen

enum class PebblyTab(val label: String) {
    HOME("Home"),
    JOURNAL("Journal"),
    NEST("Nest"),
    SETTINGS("Settings")
}

class MainActivity : ComponentActivity() {

    private val viewModel: PebblyViewModel by viewModels {
        val app = application as PebblyApplication
        PebblyViewModel.Factory(this, app.container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val sharedScheduleUri = intent?.getStringExtra("shared_schedule_uri")?.let { Uri.parse(it) }

        setContent {
            val uiState by viewModel.uiState.collectAsState()
            val billingStatus by viewModel.billingStatus.collectAsState()
            var activeTab by remember { mutableStateOf(PebblyTab.HOME) }
            var showImporter by remember { mutableStateOf(sharedScheduleUri != null) }
            var showProfilesSheet by remember { mutableStateOf(false) }
            var showRoutineBuilder by remember { mutableStateOf(false) }
            var editingProfile by remember { mutableStateOf<UserRoutineProfile?>(null) }

            val notifPermLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { /* User choice respected */ }

            LaunchedEffect(uiState.preferences.onboardingCompleted) {
                if (uiState.preferences.onboardingCompleted &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !AlertPermissionHelper.hasNotificationPermission(this@MainActivity)
                ) {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            LaunchedEffect(sharedScheduleUri) {
                if (sharedScheduleUri != null) {
                    val mime = contentResolver.getType(sharedScheduleUri).orEmpty()
                    viewModel.parseScheduleFromUri(sharedScheduleUri, isPdf = mime.contains("pdf"))
                }
            }

            val isProMode = uiState.preferences.experienceMode == AppExperienceMode.PROFESSIONAL

            PebblyTheme(
                twilightMode = uiState.isTwilightActive,
                professionalMode = isProMode,
                proDarkMode = uiState.preferences.proDarkTheme
            ) {
                val colors = LocalPebblyColors.current

                if (!uiState.preferences.onboardingCompleted) {
                    if (isProMode) {
                        ProOnboardingScreen(
                            isDarkTheme = uiState.preferences.proDarkTheme,
                            onToggleDarkTheme = viewModel::setProDarkTheme,
                            onSwitchToCompanion = { viewModel.setExperienceMode(AppExperienceMode.COMPANION) },
                            onFinishProOnboarding = viewModel::completeProOnboarding
                        )
                    } else {
                        OnboardingScreen(
                            onSwitchToProUi = { viewModel.setExperienceMode(AppExperienceMode.PROFESSIONAL) },
                            onFinishOnboarding = viewModel::completeOnboarding
                        )
                    }
                } else {
                    BackHandler(enabled = activeTab != PebblyTab.HOME && !showImporter && !showProfilesSheet && !showRoutineBuilder) {
                        activeTab = PebblyTab.HOME
                    }
                    Scaffold(
                        containerColor = colors.canvas,
                        bottomBar = {
                            NavigationBar(containerColor = colors.card) {
                                PebblyTab.entries.forEach { tab ->
                                    val label = if (isProMode) {
                                        when (tab) {
                                            PebblyTab.HOME -> "Tasks"
                                            PebblyTab.JOURNAL -> "Analytics"
                                            PebblyTab.NEST -> "Diary"
                                            PebblyTab.SETTINGS -> "Settings"
                                        }
                                    } else {
                                        tab.label
                                    }
                                    val icon = if (isProMode) {
                                        when (tab) {
                                            PebblyTab.HOME -> Icons.Rounded.Checklist
                                            PebblyTab.JOURNAL -> Icons.Rounded.BarChart
                                            PebblyTab.NEST -> Icons.Rounded.EditNote
                                            PebblyTab.SETTINGS -> Icons.Rounded.Settings
                                        }
                                    } else {
                                        when (tab) {
                                            PebblyTab.HOME -> Icons.Rounded.Home
                                            PebblyTab.JOURNAL -> Icons.Rounded.AutoStories
                                            PebblyTab.NEST -> Icons.Rounded.Storefront
                                            PebblyTab.SETTINGS -> Icons.Rounded.Settings
                                        }
                                    }
                                    NavigationBarItem(
                                        selected = activeTab == tab,
                                        onClick = { activeTab = tab },
                                        icon = { Icon(icon, contentDescription = label) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(modifier = Modifier.padding(innerPadding)) {
                            when (activeTab) {
                                PebblyTab.HOME -> if (isProMode) {
                                    ProTasksScreen(
                                        uiState = uiState,
                                        onSelectDay = viewModel::selectDay,
                                        onSelectFilter = viewModel::selectFilter,
                                        onToggleTask = viewModel::toggleTaskCompletion,
                                        onAddTask = viewModel::addTask,
                                        onAddRamblerTasks = viewModel::addRamblerTasks,
                                        onUpdateTask = viewModel::updateTask,
                                        onDeleteTask = viewModel::deleteTask,
                                        onDeferTask = viewModel::deferTaskPenaltyFree,
                                        onStartFocusSession = viewModel::startFocusSession,
                                        onTakeFocusBreak = viewModel::takeFocusBreak,
                                        onStopFocusSession = viewModel::stopFocusSession,
                                        onOpenImporter = { showImporter = true },
                                        onOpenRoutineBuilder = { showProfilesSheet = true },
                                        onClearBanner = viewModel::clearBanner
                                    )
                                } else {
                                    HomeScreen(
                                        uiState = uiState,
                                        onSelectDay = viewModel::selectDay,
                                        onSelectFilter = viewModel::selectFilter,
                                        onToggleTask = viewModel::toggleTaskCompletion,
                                        onAddTask = viewModel::addTask,
                                        onAddRamblerTasks = viewModel::addRamblerTasks,
                                        onUpdateTask = viewModel::updateTask,
                                        onDeleteTask = viewModel::deleteTask,
                                        onDeferTask = viewModel::deferTaskPenaltyFree,
                                        onSplitHeavyTask = viewModel::splitHeavyTask,
                                        onStartFocusSession = viewModel::startFocusSession,
                                        onTakeFocusBreak = viewModel::takeFocusBreak,
                                        onStopFocusSession = viewModel::stopFocusSession,
                                        onOpenImporter = { showImporter = true },
                                        onOpenRoutineBuilder = { showProfilesSheet = true },
                                        onGoToNest = { activeTab = PebblyTab.NEST },
                                        onClearBanner = viewModel::clearBanner
                                    )
                                }
                                PebblyTab.JOURNAL -> if (isProMode) {
                                    ProAnalyticsScreen(uiState = uiState)
                                } else {
                                    JournalScreen(uiState = uiState)
                                }
                                PebblyTab.NEST -> if (isProMode) {
                                    ProDiaryScreen(
                                        uiState = uiState,
                                        onSaveEntry = viewModel::saveDiaryEntry,
                                        onDeleteEntry = viewModel::deleteDiaryEntry
                                    )
                                } else {
                                    NestShopScreen(
                                        uiState = uiState,
                                        onBuyOrEquip = viewModel::buyOrEquipHabitatItem,
                                        onPerformTrick = viewModel::performPetTrick,
                                        onFeedSnack = viewModel::feedPetSnack,
                                        onGoToTasks = { activeTab = PebblyTab.HOME }
                                    )
                                }
                                PebblyTab.SETTINGS -> SettingsScreen(
                                    uiState = uiState,
                                    billingStatus = billingStatus,
                                    onSetExperienceMode = viewModel::setExperienceMode,
                                    onSetProDarkTheme = viewModel::setProDarkTheme,
                                    onSwitchCompanion = viewModel::switchCompanion,
                                    onOpenProfiles = { showProfilesSheet = true },
                                    onClearRoutine = viewModel::clearAllRoutines,
                                    onUpdateFocusShield = viewModel::updateFocusShieldSettings,
                                    onUpdateAlerts = viewModel::updateAlertSettings,
                                    onUpdateBedtime = viewModel::updateBedtime,
                                    onUpdateWeatherCity = viewModel::updateWeatherCity,
                                    onExportBackup = viewModel::exportBackupToUri,
                                    onImportBackup = viewModel::importBackupFromUri,
                                    onSaveUpdateRepo = viewModel::updateUpdateRepoSlug,
                                    onUpgradePro = viewModel::upgradePro,
                                    onRestorePro = viewModel::restorePro
                                )
                            }
                        }
                    }

                    if (showProfilesSheet) {
                        ProfilesSheet(
                            profiles = uiState.userProfiles,
                            activeProfileId = uiState.activeProfileId,
                            onSelectProfile = { id ->
                                viewModel.switchProfile(id)
                                showProfilesSheet = false
                            },
                            onEditProfile = { profile ->
                                editingProfile = profile
                                showProfilesSheet = false
                                showRoutineBuilder = true
                            },
                            onCreateNewProfile = {
                                editingProfile = null
                                showProfilesSheet = false
                                showRoutineBuilder = true
                            },
                            onDeleteProfile = viewModel::deleteProfile,
                            onDismiss = { showProfilesSheet = false }
                        )
                    }

                    if (showRoutineBuilder) {
                        ProfileRoutineBuilderSheet(
                            initialProfile = editingProfile,
                            existingProfiles = uiState.userProfiles,
                            builderDraft = uiState.builderDraft,
                            onGeneratePack = viewModel::generateCustomPack,
                            onApplyPack = { profile, blocks, replaceOld ->
                                viewModel.applyCustomRoutinePack(profile, blocks, replaceOld)
                                showRoutineBuilder = false
                            },
                            onDismiss = {
                                viewModel.clearGeneratedPack()
                                showRoutineBuilder = false
                            }
                        )
                    }

                    if (showImporter) {
                        RoutineImportSheet(
                            parsedItems = uiState.parsedImportItems,
                            inProgress = uiState.importInProgress,
                            onPickUri = viewModel::parseScheduleFromUri,
                            onParseRawText = viewModel::parseScheduleFromText,
                            onConfirmImport = { items, recurring ->
                                viewModel.confirmImportedItems(items, recurring)
                                showImporter = false
                            },
                            onDismiss = {
                                viewModel.clearParsedImport()
                                showImporter = false
                            }
                        )
                    }
                }
            }
        }
    }
}
