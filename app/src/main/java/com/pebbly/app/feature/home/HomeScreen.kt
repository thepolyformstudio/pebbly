package com.pebbly.app.feature.home

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pebbly.app.feature.alerts.AlertPermissionHelper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.pebbly.app.feature.focusshield.FocusShieldPermissionHelper
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onSelectDay: (Long) -> Unit,
    onSelectFilter: (TaskFilterMode) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onAddTask: (String, EffortTier, TaskCategory, Long, Int?, Boolean, RepeatPattern, String) -> Unit,
    onAddRamblerTasks: (List<RamblerParsedTask>, Long) -> Unit,
    onUpdateTask: (TaskEntity) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onDeferTask: (TaskEntity) -> Unit,
    onSplitHeavyTask: (TaskEntity, String, String) -> Unit,
    onStartFocusSession: (TaskEntity, Int) -> Unit,
    onTakeFocusBreak: () -> Unit,
    onStopFocusSession: () -> Unit,
    onOpenImporter: () -> Unit,
    onOpenRoutineBuilder: () -> Unit,
    onGoToNest: () -> Unit,
    onClearBanner: () -> Unit
) {
    val colors = LocalPebblyColors.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val pet = uiState.petState

    var quickTitle by remember { mutableStateOf("") }
    var quickTier by remember { mutableStateOf(EffortTier.QUICK_WIN) }
    var quickDateEpochDay by remember(uiState.selectedEpochDay) { mutableStateOf(uiState.selectedEpochDay) }
    var quickDueMinute by remember { mutableStateOf<Int?>(null) }
    var quickRepeat by remember { mutableStateOf(RepeatPattern.ONCE) }
    var calendarExpanded by remember { mutableStateOf(false) }
    var showBacklogSheet by remember { mutableStateOf(false) }
    var showRamblerSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var splittingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var focusDialogTask by remember { mutableStateOf<TaskEntity?>(null) }
    var nowTickerMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    var notifAllowed by remember { mutableStateOf(AlertPermissionHelper.hasNotificationPermission(context)) }
    var exactAlarmAllowed by remember { mutableStateOf(AlertPermissionHelper.canScheduleExactAlarms(context)) }
    var hidePermissionBanner by remember { mutableStateOf(false) }

    val homeNotifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifAllowed = granted
        if (!granted) AlertPermissionHelper.openAppNotificationSettings(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifAllowed = AlertPermissionHelper.hasNotificationPermission(context)
                exactAlarmAllowed = AlertPermissionHelper.canScheduleExactAlarms(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        // Compact Top Status Header (Companion moved to Nest tab for maximum task room)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.card)
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(22.dp))
                    .clickable { onGoToNest() }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PetCompanionCanvas(
                    species = pet.species,
                    isSleeping = uiState.isTwilightActive,
                    size = 34.dp
                )
                Column {
                    Text(
                        text = pet.name,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.ink,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "${pet.adventureEnergy}% ⚡ • Visit Nest ->",
                        fontSize = 10.sp,
                        color = if (pet.adventureEnergy < 20) Color(0xFFD96B43) else colors.mutedText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.card)
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("🪨 ${pet.pebbles}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.ink, maxLines = 1, softWrap = false)
                Text("✨ ${pet.evolutionSparks}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.ink, maxLines = 1, softWrap = false)
            }
        }

        // Alert Permission Strip when Notifications or Exact Alarms are disabled
        val missingAlertPerms = (!notifAllowed || !exactAlarmAllowed) && !hidePermissionBanner
        if (missingAlertPerms) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFFFEFE6))
                    .border(1.dp, Color(0xFFE07A5F), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (!notifAllowed) "🔔 Enable notifications for routine alerts" else "⏰ Allow Exact Alarms for on-time tasks",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF7A2E1D),
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        if (!notifAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            homeNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else if (!notifAllowed) {
                            AlertPermissionHelper.openAppNotificationSettings(context)
                        } else {
                            AlertPermissionHelper.openExactAlarmSettings(context)
                        }
                    }
                ) {
                    Text("Allow", fontSize = 11.sp, color = Color(0xFF9E3B24))
                }
                IconButton(onClick = { hidePermissionBanner = true }, modifier = Modifier.size(22.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = Color(0xFF7A2E1D), modifier = Modifier.size(14.dp))
                }
            }
        }

        // Compact Prompt / Snooze Check-In / Twilight Wind-Down Strip
        val snoozeTask = uiState.snoozeCandidate
        if (uiState.isTwilightActive || snoozeTask != null || uiState.statusBanner != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.card)
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                when {
                    uiState.isTwilightActive -> {
                        val todayCompleted = uiState.rankedTasks.filter { it.task.isCompleted }
                        val pebblesEarnedToday = todayCompleted.sumOf { it.task.grantedPebbles }
                        Text(
                            text = "🌙 Twilight Wind-Down: You completed ${todayCompleted.size} tasks and earned $pebblesEarnedToday Pebbles today. Time to rest!",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.ink
                        )
                    }
                    snoozeTask != null -> {
                        Text(
                            text = "💭 \"${snoozeTask.title}\" looks heavy (3+ days). Want me to help break it into two smaller nibbles?",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.ink
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                            Button(
                                onClick = { splittingTask = snoozeTask },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.sageMint),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Yes, split", fontSize = 12.sp, color = Color.White)
                            }
                            OutlinedButton(
                                onClick = { onDeferTask(snoozeTask) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Not Today", fontSize = 12.sp, color = colors.mutedText)
                            }
                        }
                    }
                    uiState.statusBanner != null -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = uiState.statusBanner,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.ink,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onClearBanner, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = colors.mutedText, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // FULL-HEIGHT Dynamic Smart To-Do Workspace
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(colors.canvas)
                .border(1.dp, colors.hairlineBorder, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
        ) {
            // Collapsible Week Strip + Monthly Expand
            PlannerCalendarStrip(
                selectedEpochDay = uiState.selectedEpochDay,
                scheduledDays = uiState.scheduledDays,
                expanded = calendarExpanded,
                onToggleExpand = { calendarExpanded = !calendarExpanded },
                onSelectDay = onSelectDay
            )

            // Filter Pills (Day, Low, Medium, Deep) + Backlog & Importer shortcuts
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskFilterMode.entries.forEach { mode ->
                        val selected = uiState.selectedFilter == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) colors.ink else colors.card)
                                .border(1.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
                                .clickable { onSelectFilter(mode) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) colors.canvas else colors.mutedText
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.cardAlt)
                            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(14.dp))
                            .clickable { showBacklogSheet = true }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text("All", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.ink)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.honeyAmber.copy(alpha = 0.20f))
                            .border(1.dp, colors.honeyAmber, RoundedCornerShape(14.dp))
                            .clickable { onOpenRoutineBuilder() }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        val profileLabel = uiState.userProfile?.profileName?.take(8) ?: "Profile"
                        Text("👤 $profileLabel", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.ink)
                    }
                    IconButton(onClick = onOpenImporter, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = "Import schedule PDF or photo", tint = colors.ink, modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (hasActiveFocus && focusEndsAt != null) {
                val remSec = ((focusEndsAt - nowTickerMillis) / 1000L).coerceAtLeast(0L)
                val breakUntil = uiState.preferences.focusBreakUntilMillis
                val onBreak = breakUntil != null && breakUntil > nowTickerMillis
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.honeyAmber.copy(alpha = 0.18f))
                        .border(1.dp, colors.honeyAmber, RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (onBreak) "☕ On 5m Break" else "🎯 Focusing: ${uiState.preferences.activeFocusTaskTitle ?: "Deep Focus"}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = String.format(Locale.US, "%02d:%02d left • Shield %s", remSec / 60L, remSec % 60L, if (uiState.preferences.focusShieldEnabled) "ON" else "OFF"),
                            fontSize = 11.sp,
                            color = colors.mutedText
                        )
                    }
                    if (!onBreak) {
                        TextButton(onClick = onTakeFocusBreak) {
                            Text("5m Break", fontSize = 11.sp, color = colors.ink)
                        }
                    }
                    TextButton(onClick = onStopFocusSession) {
                        Text("Stop", fontSize = 11.sp, color = colors.mutedText)
                    }
                }
            }

            // Smart Task List
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (uiState.rankedTasks.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("No tasks for this day yet", fontWeight = FontWeight.SemiBold, color = colors.ink)
                            Text("Add a Quick Win below or build a routine tailored to your day.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                            Button(
                                onClick = onOpenRoutineBuilder,
                                colors = ButtonDefaults.buttonColors(containerColor = colors.honeyAmber),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("✨ Personalize My Week (45s)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    items(uiState.rankedTasks, key = { it.task.id }) { scored ->
                        TaskRowCard(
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

            // Quick-Add Bar with Date & Time selection + Effort Tier Picker + Voice Input
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.card)
                    .border(1.dp, colors.hairlineBorder)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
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
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.cardAlt)
                            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                DatePickerDialog(
                                    context,
                                    { _, year, month, dayOfMonth ->
                                        quickDateEpochDay = LocalDate.of(year, month + 1, dayOfMonth).toEpochDay()
                                    },
                                    quickDate.year,
                                    quickDate.monthValue - 1,
                                    quickDate.dayOfMonth
                                ).show()
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text("📅 $dateLabel", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = colors.ink, maxLines = 1, softWrap = false)
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (quickDueMinute != null) colors.honeyAmber.copy(alpha = 0.20f) else colors.cardAlt)
                            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                val initHour = quickDueMinute?.div(60) ?: 9
                                val initMin = quickDueMinute?.rem(60) ?: 0
                                TimePickerDialog(
                                    context,
                                    { _, hourOfDay, minute ->
                                        quickDueMinute = hourOfDay * 60 + minute
                                    },
                                    initHour,
                                    initMin,
                                    false
                                ).show()
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val timeText = quickDueMinute?.let { formatMinutes12h(it) } ?: "Set time"
                        Text("⏰ $timeText", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = colors.ink, maxLines = 1, softWrap = false)
                        if (quickDueMinute != null) {
                            Text(
                                text = "✕",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.mutedText,
                                modifier = Modifier.clickable { quickDueMinute = null }
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (quickRepeat != RepeatPattern.ONCE) colors.sageMint.copy(alpha = 0.20f) else colors.cardAlt)
                            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(12.dp))
                            .clickable { quickRepeat = quickRepeat.next() }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text("🔁 ${quickRepeat.label}", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = colors.ink, maxLines = 1, softWrap = false)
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
                        placeholder = { Text("Quick-add task (supports multi-line)...", fontSize = 13.sp) },
                        singleLine = false,
                        maxLines = 4,
                        modifier = Modifier.weight(1f)
                    )

                    // Cycle Effort Tier badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.cardAlt)
                            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(14.dp))
                            .clickable {
                                quickTier = when (quickTier) {
                                    EffortTier.QUICK_WIN -> EffortTier.STANDARD
                                    EffortTier.STANDARD -> EffortTier.BOSS
                                    EffortTier.BOSS -> EffortTier.QUICK_WIN
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = when (quickTier) {
                                EffortTier.QUICK_WIN -> "🍓"
                                EffortTier.STANDARD -> "🍲"
                                EffortTier.BOSS -> "✨"
                            },
                            fontSize = 16.sp
                        )
                    }

                    IconButton(
                        onClick = { showRamblerSheet = true },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = "Open Voice Rambler", tint = colors.honeyAmber)
                    }

                    Button(
                        onClick = {
                            val lines = quickTitle.lines()
                            val mainTitle = lines.firstOrNull().orEmpty().trim()
                            val extraNotes = lines.drop(1).joinToString("\n").trim()
                            onAddTask(mainTitle, quickTier, TaskCategory.WORK_STUDY, quickDateEpochDay, quickDueMinute, false, quickRepeat, extraNotes)
                            quickTitle = ""
                            quickDueMinute = null
                            quickRepeat = RepeatPattern.ONCE
                        },
                        enabled = quickTitle.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.sageMint),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add task", tint = Color.White)
                    }
                }
            }
        }
    }

    // Backlog & All Tasks Sheet
    if (showBacklogSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBacklogSheet = false },
            containerColor = colors.canvas
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Backlog & All Tasks (${uiState.allTasks.size})", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.allTasks, key = { it.id }) { t ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.card)
                                .border(1.dp, colors.hairlineBorder, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = t.title,
                                    textDecoration = if (t.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                    color = colors.ink,
                                    fontWeight = FontWeight.Medium
                                )
                                val dStr = LocalDate.ofEpochDay(t.scheduledDateEpochDay).format(DateTimeFormatter.ofPattern("MMM d"))
                                val tStr = t.dueMinuteOfDay?.let { " • ⏰ ${formatMinutes12h(it)}" } ?: ""
                                Text(
                                    text = "📅 $dStr$tStr • ${t.effortTier.name.lowercase().replace('_', ' ')}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedText,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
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

    // Task Editor Sheet
    editingTask?.let { target ->
        TaskEditorSheet(
            task = target,
            onDismiss = { editingTask = null },
            onSave = { updated ->
                onUpdateTask(updated)
                editingTask = null
            },
            onDelete = {
                onDeleteTask(target.id)
                editingTask = null
            }
        )
    }

    // Compassionate Snooze 2-Nibble Split Composer
    splittingTask?.let { heavy ->
        var part1 by remember { mutableStateOf("${heavy.title} — Part 1 (Start small)") }
        var part2 by remember { mutableStateOf("${heavy.title} — Part 2 (Finish up)") }
        ModalBottomSheet(
            onDismissRequest = { splittingTask = null },
            containerColor = colors.canvas
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Break Into Two Quick Wins", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                Text("Each nibble drops a Berry (+15% Energy & +2 Pebbles).", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                OutlinedTextField(value = part1, onValueChange = { part1 = it }, label = { Text("Nibble 1") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = part2, onValueChange = { part2 = it }, label = { Text("Nibble 2") }, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = {
                        onSplitHeavyTask(heavy, part1, part2)
                        splittingTask = null
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.sageMint)
                ) {
                    Text("Create 2 Quick Wins", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Start Deep Focus Session Dialog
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
                            FilterChip(
                                selected = selectedMinutes == mins,
                                onClick = { selectedMinutes = mins },
                                label = { Text("${mins}m") }
                            )
                        }
                    }
                    if (uiState.preferences.focusShieldEnabled && (!usageOk || !overlayOk)) {
                        Text(
                            text = "To auto-pause social & entertainment apps, grant Usage Access and Overlay permissions (or start the timer anyway):",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!usageOk) {
                                OutlinedButton(onClick = { FocusShieldPermissionHelper.openUsageAccessSettings(context) }) {
                                    Text("Usage Access", fontSize = 11.sp)
                                }
                            }
                            if (!overlayOk) {
                                OutlinedButton(onClick = { FocusShieldPermissionHelper.openOverlaySettings(context) }) {
                                    Text("Overlay", fontSize = 11.sp)
                                }
                            }
                        }
                    } else if (uiState.preferences.focusShieldEnabled) {
                        Text(
                            text = "✓ Cozy App Shield ready — social & entertainment apps will pause gently while focusing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.sageMint
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onStartFocusSession(target, selectedMinutes)
                        focusDialogTask = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.sageMint)
                ) {
                    Text("Start ${selectedMinutes}m", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { focusDialogTask = null }) {
                    Text("Cancel", color = colors.ink)
                }
            }
        )
    }

    if (showRamblerSheet) {
        VoiceRamblerSheet(
            initialText = quickTitle,
            onInsertSingleText = { text ->
                quickTitle = text
                showRamblerSheet = false
            },
            onAddSplitTasks = { splitTasks ->
                onAddRamblerTasks(splitTasks, quickDateEpochDay)
                quickTitle = ""
                showRamblerSheet = false
            },
            onDismiss = { showRamblerSheet = false }
        )
    }
}

@Composable
private fun PlannerCalendarStrip(
    selectedEpochDay: Long,
    scheduledDays: Set<Long>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelectDay: (Long) -> Unit
) {
    val colors = LocalPebblyColors.current
    val today = LocalDate.now()
    val weekDays = remember(today) { (-2..4).map { today.plusDays(it.toLong()) } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val selectedDate = LocalDate.ofEpochDay(selectedEpochDay)
            Text(
                text = "${selectedDate.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${selectedDate.year}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.ink
            )
            Text(
                text = if (expanded) "Week view ▲" else "Month view ▼",
                style = MaterialTheme.typography.labelMedium,
                color = colors.mutedText,
                modifier = Modifier.clickable { onToggleExpand() }
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            weekDays.forEach { date ->
                val epoch = date.toEpochDay()
                val active = epoch == selectedEpochDay
                val hasDot = epoch in scheduledDays
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) colors.honeyAmber else Color.Transparent)
                        .clickable { onSelectDay(epoch) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3),
                        fontSize = 11.sp,
                        color = if (active) Color.White else colors.mutedText,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "${date.dayOfMonth}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) Color.White else colors.ink,
                        maxLines = 1,
                        softWrap = false
                    )
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (hasDot) (if (active) Color.White else colors.sageMint) else Color.Transparent)
                    )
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
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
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
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) colors.honeyAmber else colors.card)
                                    .clickable { onSelectDay(ep) }
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${d.dayOfMonth}", fontSize = 11.sp, color = if (sel) Color.White else colors.ink)
                            }
                        }
                        repeat(7 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskRowCard(
    scoredTask: ScoredTask,
    onToggle: () -> Unit,
    onStartFocus: () -> Unit,
    onEdit: () -> Unit,
    onDefer: () -> Unit
) {
    val colors = LocalPebblyColors.current
    val task = scoredTask.task
    val tierBadge = when (task.effortTier) {
        EffortTier.QUICK_WIN -> "🍓 Berry +15%" to colors.sageMint
        EffortTier.STANDARD -> "🍲 Meal +35%" to colors.honeyAmber
        EffortTier.BOSS -> "✨ Golden +60%" to colors.goldenMarigold
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (task.isCompleted) colors.card.copy(alpha = 0.6f) else colors.card)
            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(18.dp))
            .clickable { onToggle() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(if (task.isCompleted) colors.sageMint else Color.Transparent)
                .border(2.dp, if (task.isCompleted) colors.sageMint else tierBadge.second, CircleShape)
                .semantics { contentDescription = if (task.isCompleted) "Completed ${task.title}" else "Complete ${task.title}" },
            contentAlignment = Alignment.Center
        ) {
            if (task.isCompleted) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit task", tint = colors.mutedText, modifier = Modifier.size(16.dp))
                }
            }
            if (task.notes.isNotBlank()) {
                Text(
                    text = task.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(tierBadge.second.copy(alpha = 0.22f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(tierBadge.first, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = colors.ink, maxLines = 1, softWrap = false)
                }
                task.dueMinuteOfDay?.let { min ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.cardAlt)
                            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "⏰ ${formatMinutes12h(min)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.ink,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                if (task.isOutdoor) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.skyPeriwinkle.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (scoredTask.weatherTuckedAside) "🌧️ Rainy outside" else "🌿 Outdoor",
                            fontSize = 11.sp,
                            color = colors.skyPeriwinkle,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                if (!task.isCompleted) {
                    if (task.requiredEnergy == EnergyLevel.DEEP_FOCUS || task.effortTier == EffortTier.BOSS) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.honeyAmber.copy(alpha = 0.22f))
                                .clickable { onStartFocus() }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("🎯 Focus", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.ink, maxLines = 1, softWrap = false)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.cardAlt)
                            .clickable { onDefer() }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text("Later", fontSize = 11.sp, color = colors.mutedText, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskEditorSheet(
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
    var isOutdoor by remember { mutableStateOf(task.isOutdoor) }
    var alertsEnabled by remember { mutableStateOf(task.alertsEnabled) }
    var dueText by remember {
        mutableStateOf(
            task.dueMinuteOfDay?.let { String.format(Locale.US, "%02d:%02d", it / 60, it % 60) } ?: ""
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.canvas) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Edit Task", style = MaterialTheme.typography.titleMedium, color = colors.ink)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes / Subjects (multi-line)") },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EffortTier.entries.forEach { t ->
                    FilterChip(selected = tier == t, onClick = { tier = t }, label = { Text(t.name.lowercase().replace('_', ' ')) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TaskCategory.entries.forEach { c ->
                    FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.name.lowercase().replace('_', '/')) })
                }
            }

            OutlinedTextField(
                value = dueText,
                onValueChange = { dueText = it },
                label = { Text("Due time (HH:MM, optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Outdoor task (Weather-aware)", color = colors.ink)
                Switch(checked = isOutdoor, onCheckedChange = { isOutdoor = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Enable pre-due alerts", color = colors.ink)
                Switch(checked = alertsEnabled, onCheckedChange = { alertsEnabled = it })
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f)) {
                    Text("Delete", color = colors.mutedText)
                }
                Button(
                    onClick = {
                        val parsedDue = dueText.trim().split(":").let { parts ->
                            if (parts.size == 2) {
                                val h = parts[0].toIntOrNull()
                                val m = parts[1].toIntOrNull()
                                if (h != null && m != null && h in 0..23 && m in 0..59) h * 60 + m else null
                            } else null
                        }
                        onSave(
                            task.copy(
                                title = title.trim().ifBlank { task.title },
                                notes = notes.trim(),
                                effortTier = tier,
                                category = category,
                                isOutdoor = isOutdoor,
                                alertsEnabled = alertsEnabled,
                                dueMinuteOfDay = parsedDue
                            )
                        )
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.sageMint)
                ) {
                    Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun formatMinutes12h(totalMinutes: Int): String {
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
