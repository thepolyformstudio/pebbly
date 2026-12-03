package com.pebbly.app.feature.proworkspace

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pebbly.app.HomeUiState
import com.pebbly.app.RepeatPattern
import com.pebbly.app.core.database.EffortTier
import com.pebbly.app.core.database.EnergyLevel
import com.pebbly.app.core.database.TaskCategory
import com.pebbly.app.core.database.TaskEntity
import com.pebbly.app.core.designsystem.LocalPebblyColors
import com.pebbly.app.domain.scheduleparser.RamblerParsedTask
import com.pebbly.app.domain.scoring.ScoredTask
import com.pebbly.app.domain.scoring.TaskFilterMode
import com.pebbly.app.feature.alerts.AlertPermissionHelper
import com.pebbly.app.feature.focusshield.FocusShieldPermissionHelper
import com.pebbly.app.feature.home.VoiceRamblerSheet
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProTasksScreen(
    uiState: HomeUiState,
    onSelectDay: (Long) -> Unit,
    onSelectFilter: (TaskFilterMode) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onAddTask: (String, EffortTier, TaskCategory, Long, Int?, Boolean, RepeatPattern, String) -> Unit,
    onAddRamblerTasks: (List<RamblerParsedTask>, Long) -> Unit,
    onUpdateTask: (TaskEntity) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onDeferTask: (TaskEntity) -> Unit,
    onStartFocusSession: (TaskEntity, Int) -> Unit,
    onTakeFocusBreak: () -> Unit,
    onStopFocusSession: () -> Unit,
    onOpenImporter: () -> Unit,
    onOpenRoutineBuilder: () -> Unit,
    onClearBanner: () -> Unit
) {
    val colors = LocalPebblyColors.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var quickTitle by remember { mutableStateOf("") }
    var quickTier by remember { mutableStateOf(EffortTier.STANDARD) }
    var quickDateEpochDay by remember(uiState.selectedEpochDay) { mutableStateOf(uiState.selectedEpochDay) }
    var quickDueMinute by remember { mutableStateOf<Int?>(null) }
    var quickRepeat by remember { mutableStateOf(RepeatPattern.ONCE) }
    var calendarExpanded by remember { mutableStateOf(false) }
    var showBacklogSheet by remember { mutableStateOf(false) }
    var showRamblerSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var focusDialogTask by remember { mutableStateOf<TaskEntity?>(null) }
    var nowTickerMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var notifAllowed by remember { mutableStateOf(AlertPermissionHelper.hasNotificationPermission(context)) }
    var exactAlarmAllowed by remember { mutableStateOf(AlertPermissionHelper.canScheduleExactAlarms(context)) }
    var hidePermBanner by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifAllowed = granted
        if (!granted) AlertPermissionHelper.openAppNotificationSettings(context)
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, ev ->
            if (ev == Lifecycle.Event.ON_RESUME) {
                notifAllowed = AlertPermissionHelper.hasNotificationPermission(context)
                exactAlarmAllowed = AlertPermissionHelper.canScheduleExactAlarms(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val focusEndsAt = uiState.preferences.activeFocusEndsAtMillis
    val hasActiveFocus = focusEndsAt != null && focusEndsAt > nowTickerMillis
    LaunchedEffect(focusEndsAt) {
        while (focusEndsAt != null && System.currentTimeMillis() < focusEndsAt) {
            nowTickerMillis = System.currentTimeMillis()
            delay(1_000L)
        }
        nowTickerMillis = System.currentTimeMillis()
    }

    val selectedDate = LocalDate.ofEpochDay(uiState.selectedEpochDay)
    val pendingCount = uiState.rankedTasks.count { !it.task.isCompleted }
    val doneCount = uiState.rankedTasks.count { it.task.isCompleted }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        // Executive Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d")),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.ink
                )
                Text(
                    text = "$pendingCount pending · $doneCount completed",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                    fontFamily = FontFamily.Monospace
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val profileName = uiState.userProfile?.profileName?.take(10) ?: "Profiles"
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.card)
                        .border(1.dp, colors.hairlineBorder, RoundedCornerShape(10.dp))
                        .clickable { onOpenRoutineBuilder() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(profileName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.ink, maxLines = 1, softWrap = false)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.card)
                        .border(1.dp, colors.hairlineBorder, RoundedCornerShape(10.dp))
                        .clickable { showBacklogSheet = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("All", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.ink, maxLines = 1, softWrap = false)
                }
                IconButton(onClick = onOpenImporter, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = "Import schedule", tint = colors.ink, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Alert Permission Strip when needed
        if ((!notifAllowed || !exactAlarmAllowed) && !hidePermBanner) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.goldenMarigold.copy(alpha = 0.14f))
                    .border(1.dp, colors.goldenMarigold, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (!notifAllowed) "Enable Notifications for scheduled alerts" else "Enable Exact Alarms for punctual reminders",
                    fontSize = 11.sp,
                    color = colors.ink,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        if (!notifAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else if (!notifAllowed) {
                            AlertPermissionHelper.openAppNotificationSettings(context)
                        } else {
                            AlertPermissionHelper.openExactAlarmSettings(context)
                        }
                    }
                ) { Text("Allow", fontSize = 11.sp) }
                IconButton(onClick = { hidePermBanner = true }, modifier = Modifier.size(22.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = colors.mutedText, modifier = Modifier.size(14.dp))
                }
            }
        }

        if (uiState.statusBanner != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.card)
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(uiState.statusBanner, style = MaterialTheme.typography.bodySmall, color = colors.ink, modifier = Modifier.weight(1f))
                IconButton(onClick = onClearBanner, modifier = Modifier.size(22.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = colors.mutedText, modifier = Modifier.size(14.dp))
                }
            }
        }

        // Compact 7-day Calendar Strip
        ProCalendarStrip(
            selectedEpochDay = uiState.selectedEpochDay,
            scheduledDays = uiState.scheduledDays,
            expanded = calendarExpanded,
            onToggleExpand = { calendarExpanded = !calendarExpanded },
            onSelectDay = onSelectDay
        )

        // Filter Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TaskFilterMode.entries.forEach { mode ->
                val selected = uiState.selectedFilter == mode
                val label = when (mode) {
                    TaskFilterMode.DAY -> "All"
                    TaskFilterMode.LOW -> "Low Load"
                    TaskFilterMode.MEDIUM -> "Standard"
                    TaskFilterMode.DEEP -> "Deep Focus"
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) colors.honeyAmber else colors.card)
                        .border(1.dp, if (selected) colors.honeyAmber else colors.hairlineBorder, RoundedCornerShape(10.dp))
                        .clickable { onSelectFilter(mode) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (selected) Color.White else colors.mutedText, maxLines = 1, softWrap = false)
                }
            }
        }

        // Active Focus Shield Banner
        if (hasActiveFocus && focusEndsAt != null) {
            val remSec = ((focusEndsAt - nowTickerMillis) / 1000L).coerceAtLeast(0L)
            val breakUntil = uiState.preferences.focusBreakUntilMillis
            val onBreak = breakUntil != null && breakUntil > nowTickerMillis
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.honeyAmber.copy(alpha = 0.16f))
                    .border(1.dp, colors.honeyAmber, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (onBreak) "BREAK · 5m Pause" else "ACTIVE SHIELD · ${uiState.preferences.activeFocusTaskTitle ?: "Deep Focus"}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = String.format(Locale.US, "%02d:%02d remaining · Distractions paused", remSec / 60L, remSec % 60L),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = colors.mutedText
                    )
                }
                if (!onBreak) {
                    TextButton(onClick = onTakeFocusBreak) { Text("Break", fontSize = 11.sp, color = colors.ink) }
                }
                TextButton(onClick = onStopFocusSession) { Text("Stop", fontSize = 11.sp, color = colors.mutedText) }
            }
        }

        // Time-Rail Task List (Concept G Editorial Time-Blocker)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (uiState.rankedTasks.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("No tasks scheduled for this date", fontWeight = FontWeight.SemiBold, color = colors.ink)
                        Text("Add an action item below or configure a weekly routine profile.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                        Button(
                            onClick = onOpenRoutineBuilder,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.honeyAmber),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Configure Weekly Routine", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                    }
                }
            } else {
                items(uiState.rankedTasks, key = { it.task.id }) { scored ->
                    ProTimeRailTaskCard(
                        scoredTask = scored,
                        onToggle = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleTask(scored.task)
                        },
                        onStartFocus = { focusDialogTask = scored.task },
                        onEdit = { editingTask = scored.task },
                        onDefer = { onDeferTask(scored.task) }
                    )
                }
            }
        }

        // Quick-Add Bar with Priority Tier + Voice Rambler
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.card)
                .border(1.dp, colors.hairlineBorder)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val quickDate = LocalDate.ofEpochDay(quickDateEpochDay)
                val dateLabel = when (quickDateEpochDay) {
                    LocalDate.now().toEpochDay() -> "Today"
                    LocalDate.now().plusDays(1).toEpochDay() -> "Tomorrow"
                    else -> quickDate.format(DateTimeFormatter.ofPattern("MMM d"))
                }
                ProMiniChip(text = "📅 $dateLabel") {
                    DatePickerDialog(
                        context,
                        { _, year, month, dayOfMonth ->
                            quickDateEpochDay = LocalDate.of(year, month + 1, dayOfMonth).toEpochDay()
                        },
                        quickDate.year, quickDate.monthValue - 1, quickDate.dayOfMonth
                    ).show()
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (quickDueMinute != null) colors.honeyAmber.copy(alpha = 0.16f) else colors.cardAlt)
                        .border(1.dp, colors.hairlineBorder, RoundedCornerShape(8.dp))
                        .clickable {
                            val initHour = quickDueMinute?.div(60) ?: 9
                            val initMin = quickDueMinute?.rem(60) ?: 0
                            TimePickerDialog(context, { _, h, m -> quickDueMinute = h * 60 + m }, initHour, initMin, false).show()
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tStr = quickDueMinute?.let { formatProTime12h(it) } ?: "Set time"
                    Text("⏰ $tStr", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = colors.ink, maxLines = 1, softWrap = false)
                    if (quickDueMinute != null) {
                        Text("✕", fontSize = 11.sp, color = colors.mutedText, modifier = Modifier.clickable { quickDueMinute = null })
                    }
                }
                ProMiniChip(text = "🔁 ${quickRepeat.label}", highlighted = quickRepeat != RepeatPattern.ONCE) {
                    quickRepeat = quickRepeat.next()
                }
                val pLabel = when (quickTier) {
                    EffortTier.BOSS -> "P1 Focus"
                    EffortTier.STANDARD -> "P2 Std"
                    EffortTier.QUICK_WIN -> "P3 Quick"
                }
                ProMiniChip(text = pLabel, highlighted = quickTier == EffortTier.BOSS) {
                    quickTier = when (quickTier) {
                        EffortTier.QUICK_WIN -> EffortTier.STANDARD
                        EffortTier.STANDARD -> EffortTier.BOSS
                        EffortTier.BOSS -> EffortTier.QUICK_WIN
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = quickTitle,
                    onValueChange = { quickTitle = it },
                    placeholder = { Text("Add task or multi-line item...", fontSize = 13.sp) },
                    singleLine = false,
                    maxLines = 4,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showRamblerSheet = true }, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Rounded.Mic, contentDescription = "Voice Rambler", tint = colors.honeyAmber)
                }
                Button(
                    onClick = {
                        val lines = quickTitle.lines()
                        onAddTask(
                            lines.firstOrNull().orEmpty().trim(),
                            quickTier,
                            TaskCategory.WORK_STUDY,
                            quickDateEpochDay,
                            quickDueMinute,
                            false,
                            quickRepeat,
                            lines.drop(1).joinToString("\n").trim()
                        )
                        quickTitle = ""
                        quickDueMinute = null
                        quickRepeat = RepeatPattern.ONCE
                    },
                    enabled = quickTitle.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.honeyAmber),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add task", tint = Color.White)
                }
            }
        }
    }

    if (showBacklogSheet) {
        ModalBottomSheet(onDismissRequest = { showBacklogSheet = false }, containerColor = colors.canvas) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("All Tasks (${uiState.allTasks.size})", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.allTasks, key = { it.id }) { t ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.card)
                                .border(1.dp, colors.hairlineBorder, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = t.title,
                                    textDecoration = if (t.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                    color = colors.ink,
                                    fontWeight = FontWeight.Medium
                                )
                                val dStr = LocalDate.ofEpochDay(t.scheduledDateEpochDay).format(DateTimeFormatter.ofPattern("MMM d"))
                                val tStr = t.dueMinuteOfDay?.let { " · ${formatProTime12h(it)}" } ?: ""
                                Text("$dStr$tStr", style = MaterialTheme.typography.bodySmall, color = colors.mutedText, fontFamily = FontFamily.Monospace)
                            }
                            IconButton(onClick = { onDeleteTask(t.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.mutedText)
                            }
                        }
                    }
                }
            }
        }
    }

    editingTask?.let { target ->
        ProTaskEditorSheet(
            task = target,
            onDismiss = { editingTask = null },
            onSave = { updated -> onUpdateTask(updated); editingTask = null },
            onDelete = { onDeleteTask(target.id); editingTask = null }
        )
    }

    focusDialogTask?.let { target ->
        var selectedMinutes by remember { mutableIntStateOf(25) }
        val usageOk = FocusShieldPermissionHelper.hasUsageStatsPermission(context)
        val overlayOk = FocusShieldPermissionHelper.hasOverlayPermission(context)
        AlertDialog(
            onDismissRequest = { focusDialogTask = null },
            containerColor = colors.canvas,
            title = { Text("Start Deep Focus", color = colors.ink) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(target.title, fontWeight = FontWeight.SemiBold, color = colors.ink)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(25, 45, 60).forEach { mins ->
                            FilterChip(selected = selectedMinutes == mins, onClick = { selectedMinutes = mins }, label = { Text("${mins}m") })
                        }
                    }
                    if (uiState.preferences.focusShieldEnabled && (!usageOk || !overlayOk)) {
                        Text("Grant Usage Access & Overlay permissions to pause distracting apps:", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!usageOk) OutlinedButton(onClick = { FocusShieldPermissionHelper.openUsageAccessSettings(context) }) { Text("Usage Access", fontSize = 11.sp) }
                            if (!overlayOk) OutlinedButton(onClick = { FocusShieldPermissionHelper.openOverlaySettings(context) }) { Text("Overlay", fontSize = 11.sp) }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { onStartFocusSession(target, selectedMinutes); focusDialogTask = null },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.honeyAmber)
                ) { Text("Start ${selectedMinutes}m", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { focusDialogTask = null }) { Text("Cancel", color = colors.ink) } }
        )
    }

    if (showRamblerSheet) {
        VoiceRamblerSheet(
            initialText = quickTitle,
            onInsertSingleText = { text -> quickTitle = text; showRamblerSheet = false },
            onAddSplitTasks = { split -> onAddRamblerTasks(split, quickDateEpochDay); quickTitle = ""; showRamblerSheet = false },
            onDismiss = { showRamblerSheet = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProTimeRailTaskCard(
    scoredTask: ScoredTask,
    onToggle: () -> Unit,
    onStartFocus: () -> Unit,
    onEdit: () -> Unit,
    onDefer: () -> Unit
) {
    val colors = LocalPebblyColors.current
    val task = scoredTask.task
    val (prioLabel, prioColor) = when (task.effortTier) {
        EffortTier.BOSS -> "P1 · Deep Focus" to colors.goldenMarigold
        EffortTier.STANDARD -> "P2 · Standard" to colors.honeyAmber
        EffortTier.QUICK_WIN -> "P3 · Quick" to colors.sageMint
    }
    val railText = task.dueMinuteOfDay?.let { formatProRailTime(it) } ?: "Flex"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(14.dp))
            .background(if (task.isCompleted) colors.card.copy(alpha = 0.55f) else colors.card)
            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(14.dp))
            .clickable { onToggle() }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Left Monospace Time Rail (Concept C structure + Concept F theme)
        Box(
            modifier = Modifier
                .width(56.dp)
                .fillMaxHeight()
                .padding(top = 2.dp, end = 6.dp),
            contentAlignment = Alignment.TopEnd
        ) {
            Text(
                text = railText,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = if (task.dueMinuteOfDay != null) FontWeight.SemiBold else FontWeight.Normal,
                color = if (task.dueMinuteOfDay != null) colors.ink else colors.mutedText,
                maxLines = 1,
                softWrap = false
            )
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(colors.hairlineBorder)
        )

        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (task.isCompleted) colors.sageMint else Color.Transparent)
                .border(2.dp, if (task.isCompleted) colors.sageMint else prioColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (task.isCompleted) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onEdit, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit task", tint = colors.mutedText, modifier = Modifier.size(15.dp))
                }
            }
            if (task.notes.isNotBlank()) {
                Text(task.notes, style = MaterialTheme.typography.bodySmall, color = colors.mutedText, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(prioColor.copy(alpha = 0.18f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(prioLabel, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = prioColor, maxLines = 1, softWrap = false)
                }
                if (!task.isCompleted) {
                    if (task.requiredEnergy == EnergyLevel.DEEP_FOCUS || task.effortTier == EffortTier.BOSS) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.honeyAmber.copy(alpha = 0.16f))
                                .clickable { onStartFocus() }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Start Focus", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = colors.softLavender, maxLines = 1, softWrap = false)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.cardAlt)
                            .clickable { onDefer() }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Defer", fontSize = 10.sp, color = colors.mutedText, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProCalendarStrip(
    selectedEpochDay: Long,
    scheduledDays: Set<Long>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelectDay: (Long) -> Unit
) {
    val colors = LocalPebblyColors.current
    val today = LocalDate.now()
    val weekDays = remember(today) { (-2..4).map { today.plusDays(it.toLong()) } }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val selectedDate = LocalDate.ofEpochDay(selectedEpochDay)
            Text(
                text = "${selectedDate.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${selectedDate.year}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.mutedText
            )
            Text(
                text = if (expanded) "Week ▲" else "Month ▼",
                style = MaterialTheme.typography.labelMedium,
                color = colors.softLavender,
                modifier = Modifier.clickable { onToggleExpand() }
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            weekDays.forEach { date ->
                val ep = date.toEpochDay()
                val active = ep == selectedEpochDay
                val hasDot = ep in scheduledDays
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) colors.honeyAmber else colors.card)
                        .border(1.dp, if (active) colors.honeyAmber else colors.hairlineBorder, RoundedCornerShape(10.dp))
                        .clickable { onSelectDay(ep) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3), fontSize = 10.sp, color = if (active) Color.White else colors.mutedText, maxLines = 1, softWrap = false)
                    Text("${date.dayOfMonth}", fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = if (active) Color.White else colors.ink, maxLines = 1, softWrap = false)
                    Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(if (hasDot) (if (active) Color.White else colors.sageMint) else Color.Transparent))
                }
            }
        }
        AnimatedVisibility(visible = expanded) {
            val monthDays = remember(selectedEpochDay) {
                val base = LocalDate.ofEpochDay(selectedEpochDay).withDayOfMonth(1)
                (0 until base.lengthOfMonth()).map { base.plusDays(it.toLong()) }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.cardAlt)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                monthDays.chunked(7).forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { d ->
                            val ep = d.toEpochDay()
                            val sel = ep == selectedEpochDay
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (sel) colors.honeyAmber else colors.card)
                                    .clickable { onSelectDay(ep) }
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) { Text("${d.dayOfMonth}", fontSize = 11.sp, color = if (sel) Color.White else colors.ink) }
                        }
                        repeat(7 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProTaskEditorSheet(
    task: TaskEntity,
    onDismiss: () -> Unit,
    onSave: (TaskEntity) -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalPebblyColors.current
    var title by remember { mutableStateOf(task.title) }
    var notes by remember { mutableStateOf(task.notes) }
    var tier by remember { mutableStateOf(task.effortTier) }
    var category by remember { mutableStateOf(task.category) }
    var alertsEnabled by remember { mutableStateOf(task.alertsEnabled) }
    var dueText by remember { mutableStateOf(task.dueMinuteOfDay?.let { String.format(Locale.US, "%02d:%02d", it / 60, it % 60) } ?: "") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.canvas) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Edit Task", style = MaterialTheme.typography.titleMedium, color = colors.ink)
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Details / Sub-items") }, minLines = 2, maxLines = 5, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(EffortTier.BOSS to "P1 Focus", EffortTier.STANDARD to "P2 Std", EffortTier.QUICK_WIN to "P3 Quick").forEach { (t, lbl) ->
                    FilterChip(selected = tier == t, onClick = { tier = t }, label = { Text(lbl) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TaskCategory.entries.forEach { c ->
                    FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.name.lowercase().replace('_', '/')) })
                }
            }
            OutlinedTextField(value = dueText, onValueChange = { dueText = it }, label = { Text("Due time (HH:MM, optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Scheduled reminders", color = colors.ink)
                Switch(checked = alertsEnabled, onCheckedChange = { alertsEnabled = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f)) { Text("Delete", color = colors.mutedText) }
                Button(
                    onClick = {
                        val parsedDue = dueText.trim().split(":").let { parts ->
                            if (parts.size == 2) {
                                val h = parts[0].toIntOrNull(); val m = parts[1].toIntOrNull()
                                if (h != null && m != null && h in 0..23 && m in 0..59) h * 60 + m else null
                            } else null
                        }
                        onSave(task.copy(title = title.trim().ifBlank { task.title }, notes = notes.trim(), effortTier = tier, category = category, alertsEnabled = alertsEnabled, dueMinuteOfDay = parsedDue))
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.honeyAmber)
                ) { Text("Save", color = Color.White, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun ProMiniChip(text: String, highlighted: Boolean = false, onClick: () -> Unit) {
    val colors = LocalPebblyColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (highlighted) colors.honeyAmber.copy(alpha = 0.18f) else colors.cardAlt)
            .border(1.dp, if (highlighted) colors.honeyAmber else colors.hairlineBorder, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = colors.ink, maxLines = 1, softWrap = false)
    }
}

private fun formatProRailTime(totalMinutes: Int): String {
    val hour24 = (totalMinutes / 60) % 24
    val minute = totalMinutes % 60
    val suffix = if (hour24 >= 12) "p" else "a"
    val hour12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return String.format(Locale.US, "%02d:%02d%s", hour12, minute, suffix)
}

private fun formatProTime12h(totalMinutes: Int): String {
    val hour24 = (totalMinutes / 60) % 24
    val minute = totalMinutes % 60
    val period = if (hour24 >= 12) "PM" else "AM"
    val hour12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return String.format(Locale.US, "%d:%02d %s", hour12, minute, period)
}
