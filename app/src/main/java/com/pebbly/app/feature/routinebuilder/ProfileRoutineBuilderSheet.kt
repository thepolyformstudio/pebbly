package com.pebbly.app.feature.routinebuilder

import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pebbly.app.RoutineBuilderDraft
import com.pebbly.app.core.database.EffortTier
import com.pebbly.app.core.database.EnergyLevel
import com.pebbly.app.core.database.TaskCategory
import com.pebbly.app.core.database.TimeSlot
import com.pebbly.app.core.designsystem.LocalPebblyColors
import com.pebbly.app.domain.routine.FocusPillar
import com.pebbly.app.domain.routine.GeneratedRoutineBlock
import com.pebbly.app.domain.routine.NoRoutineWindow
import com.pebbly.app.domain.routine.RoutinePacing
import com.pebbly.app.domain.routine.SaturdayRule
import com.pebbly.app.domain.routine.UserRole
import com.pebbly.app.domain.routine.UserRoutineProfile
import java.util.Locale
import java.util.UUID

private enum class BuilderStage {
    QUESTIONS,
    MONDAY_AND_COPY,
    WEEKEND_SETUP
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileRoutineBuilderSheet(
    initialProfile: UserRoutineProfile?,
    existingProfiles: List<UserRoutineProfile>,
    builderDraft: RoutineBuilderDraft?,
    onGeneratePack: (UserRoutineProfile) -> Unit,
    onApplyPack: (UserRoutineProfile, List<GeneratedRoutineBlock>, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalPebblyColors.current

    var profile by remember(initialProfile) {
        mutableStateOf(
            initialProfile ?: UserRoutineProfile(
                id = "profile_${System.currentTimeMillis()}",
                profileName = "Routine ${existingProfiles.size + 1}"
            )
        )
    }
    var stage by remember(builderDraft) {
        mutableStateOf(if (builderDraft != null) BuilderStage.MONDAY_AND_COPY else BuilderStage.QUESTIONS)
    }
    var replaceExistingProfile by remember { mutableStateOf(true) }

    // Day blocks map: 1=Mon..6=WorkingSat, 0=OffSat, 7=Sun
    val dayBlocksMap = remember(builderDraft) {
        mutableStateMapOf<Int, List<GeneratedRoutineBlock>>().apply {
            builderDraft?.dayBlocks?.forEach { (k, v) -> put(k, v) }
        }
    }

    var activeWeekdayTab by remember { mutableIntStateOf(1) } // 1..6
    var copyTargets by remember { mutableStateOf(setOf(2, 3, 4, 5)) } // Tue..Fri default, Sat selectable!
    var activeWeekendTab by remember {
        mutableIntStateOf(if (profile.saturdayRule.offWeeksOfMonth.isNotEmpty()) 0 else 7)
    }
    var editingBlockTarget by remember { mutableStateOf<Pair<Int, GeneratedRoutineBlock?>?>(null) }

    val duplicateName = existingProfiles.any {
        it.id != profile.id && it.profileName.trim().equals(profile.profileName.trim(), ignoreCase = true)
    }
    val nameValid = profile.profileName.trim().isNotEmpty() && !duplicateName

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.canvas) {
        BackHandler(enabled = stage != BuilderStage.QUESTIONS) {
            stage = when (stage) {
                BuilderStage.WEEKEND_SETUP -> BuilderStage.MONDAY_AND_COPY
                BuilderStage.MONDAY_AND_COPY -> BuilderStage.QUESTIONS
                BuilderStage.QUESTIONS -> BuilderStage.QUESTIONS
            }
        }

        when (stage) {
            BuilderStage.QUESTIONS -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 620.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Personalize Your Week", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.sageMint.copy(alpha = 0.18f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("100% On-Device", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.ink)
                            }
                        }
                        Text(
                            text = "Answer these quick questions to draft Monday first, copy to Tue–Sat, then set up Sat Off & Sunday.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText
                        )
                    }

                    OutlinedTextField(
                        value = profile.profileName,
                        onValueChange = { profile = profile.copy(profileName = it) },
                        label = { Text("Profile Name (e.g., School Week, Exam Prep, Break)") },
                        isError = !nameValid,
                        supportingText = if (duplicateName) {
                            { Text("Choose a different name from your other profiles.") }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Q1: What do you do?
                    QuestionSection("1. What do you do?") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            UserRole.entries.chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    pair.forEach { role ->
                                        val selected = profile.role == role
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (selected) colors.honeyAmber.copy(alpha = 0.22f) else colors.card)
                                                .border(
                                                    width = if (selected) 1.5.dp else 1.dp,
                                                    color = if (selected) colors.honeyAmber else colors.hairlineBorder,
                                                    shape = RoundedCornerShape(14.dp)
                                                )
                                                .clickable {
                                                    val defaultCoreLabel = when (role) {
                                                        UserRole.STUDENT -> "School / Classes"
                                                        UserRole.PROFESSIONAL -> "Work Block"
                                                        UserRole.CREATIVE -> "Client / Studio Hours"
                                                        UserRole.RESET_MODE -> "Gentle Anchor Block"
                                                    }
                                                    profile = profile.copy(
                                                        role = role,
                                                        coreLabel = defaultCoreLabel,
                                                        hasCoreCommitment = role != UserRole.RESET_MODE
                                                    )
                                                }
                                                .padding(10.dp)
                                        ) {
                                            Text(role.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.ink)
                                            Text(role.subtitle, fontSize = 11.sp, color = colors.mutedText)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Q2: Daily Anchor Times & Core Commitment
                    QuestionSection("2. What are your daily time slots?") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            TimePickerPill("Wake-up", profile.wakeMinute, Modifier.weight(1f)) { min ->
                                profile = profile.copy(wakeMinute = min)
                            }
                            TimePickerPill("Bedtime", profile.bedMinute, Modifier.weight(1f)) { min ->
                                profile = profile.copy(bedMinute = min)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Fixed School / Work block", style = MaterialTheme.typography.bodySmall, color = colors.ink)
                            Switch(
                                checked = profile.hasCoreCommitment,
                                onCheckedChange = { profile = profile.copy(hasCoreCommitment = it) }
                            )
                        }

                        if (profile.hasCoreCommitment) {
                            OutlinedTextField(
                                value = profile.coreLabel,
                                onValueChange = { profile = profile.copy(coreLabel = it) },
                                label = { Text("Commitment name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                TimePickerPill("Starts", profile.coreStartMinute, Modifier.weight(1f)) { min ->
                                    profile = profile.copy(coreStartMinute = min)
                                }
                                TimePickerPill("Ends", profile.coreEndMinute, Modifier.weight(1f)) { min ->
                                    profile = profile.copy(coreEndMinute = min)
                                }
                            }
                            DaySelectorChips(
                                selectedDays = profile.coreDays,
                                onToggleDay = { day ->
                                    val updated = if (day in profile.coreDays) profile.coreDays - day else profile.coreDays + day
                                    profile = profile.copy(coreDays = updated)
                                }
                            )
                        }

                        Text("Peak focus energy", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TimeSlot.entries.forEach { slot ->
                                FilterChip(
                                    selected = profile.peakFocusWindow == slot,
                                    onClick = { profile = profile.copy(peakFocusWindow = slot) },
                                    label = { Text(slot.name.lowercase().replaceFirstChar { it.uppercase() }) }
                                )
                            }
                        }
                    }

                    // Q3: Saturday Schedule Rule
                    QuestionSection("3. How do Saturdays work for you?") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SaturdayRule.entries.forEach { rule ->
                                val selected = profile.saturdayRule == rule
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) colors.honeyAmber.copy(alpha = 0.20f) else colors.card)
                                        .border(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) colors.honeyAmber else colors.hairlineBorder,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            val updatedCoreDays = if (rule.workingWeeksOfMonth.isNotEmpty()) {
                                                profile.coreDays + 6
                                            } else {
                                                profile.coreDays - 6
                                            }
                                            profile = profile.copy(saturdayRule = rule, coreDays = updatedCoreDays)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(rule.label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = colors.ink)
                                    if (selected) Text("✓", fontWeight = FontWeight.Bold, color = colors.honeyAmber)
                                }
                            }
                        }
                    }

                    // Q4: Protected No-Routine Times
                    QuestionSection("4. Times you want NO routine (Protected Free Time)") {
                        Text(
                            text = "Pebbly won't schedule recurring chores here—you can add multiple free slots or still add manual tasks anytime.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText
                        )

                        var customStart by remember { mutableIntStateOf(16 * 60) }
                        var customEnd by remember { mutableIntStateOf(18 * 60) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TimePickerPill("Free from", customStart, Modifier.weight(1f)) { customStart = it }
                            TimePickerPill("To", customEnd, Modifier.weight(1f)) { customEnd = it }
                            Button(
                                onClick = {
                                    val id = "custom_${customStart}_${customEnd}"
                                    val label = "${format12h(customStart)} – ${format12h(customEnd)}"
                                    if (customStart != customEnd && profile.noRoutineWindows.none { it.id == id }) {
                                        profile = profile.copy(
                                            noRoutineWindows = profile.noRoutineWindows + NoRoutineWindow(id, label, customStart, customEnd)
                                        )
                                    }
                                },
                                enabled = customStart != customEnd,
                                colors = ButtonDefaults.buttonColors(containerColor = colors.honeyAmber),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Add", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (profile.noRoutineWindows.isEmpty()) {
                            Text(
                                text = "No protected time slots added yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                profile.noRoutineWindows.forEach { win ->
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(colors.softLavender.copy(alpha = 0.22f))
                                            .border(1.dp, colors.softLavender, RoundedCornerShape(12.dp))
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "${format12h(win.startMinute)} – ${format12h(win.endMinute)}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = colors.ink
                                        )
                                        Text(
                                            text = "✕",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.mutedText,
                                            modifier = Modifier.clickable {
                                                profile = profile.copy(
                                                    noRoutineWindows = profile.noRoutineWindows.filterNot { it.id == win.id }
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Q5: Focus Pillars & Pacing
                    QuestionSection("5. What do you want to focus on? (Pick 1–3)") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FocusPillar.entries.forEach { pillar ->
                                val selected = pillar in profile.focusPillars
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val next = if (selected) {
                                            if (profile.focusPillars.size > 1) profile.focusPillars - pillar else profile.focusPillars
                                        } else if (profile.focusPillars.size < 3) {
                                            profile.focusPillars + pillar
                                        } else {
                                            profile.focusPillars.drop(1).toSet() + pillar
                                        }
                                        profile = profile.copy(focusPillars = next)
                                    },
                                    label = { Text(pillar.label, fontSize = 12.sp) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RoutinePacing.entries.forEach { p ->
                                FilterChip(
                                    selected = profile.pacing == p,
                                    onClick = { profile = profile.copy(pacing = p) },
                                    label = { Text(p.label, fontSize = 12.sp) }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onGeneratePack(profile.copy(profileName = profile.profileName.trim()))
                            stage = BuilderStage.MONDAY_AND_COPY
                        },
                        enabled = nameValid,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.sageMint),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Step 1: Build Monday Routine →", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            BuilderStage.MONDAY_AND_COPY -> {
                val activeList = dayBlocksMap[activeWeekdayTab].orEmpty()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Monday First → Copy (Mon–Sat)", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                            Text("Edit Monday, copy to Tue–Sat, then tweak any day.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                        }
                        OutlinedButton(onClick = { stage = BuilderStage.QUESTIONS }) {
                            Text("Questions")
                        }
                    }

                    builderDraft?.capacityNotes?.forEach { note ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.honeyAmber.copy(alpha = 0.16f))
                                .padding(8.dp)
                        ) {
                            Text("💡 $note", style = MaterialTheme.typography.bodySmall, color = colors.ink)
                        }
                    }

                    // Copy Monday -> Mon..Sat selector
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.cardAlt)
                            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Copy Monday's routine to:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.ink)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat").forEach { (dayNum, label) ->
                                val selected = dayNum in copyTargets
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) colors.honeyAmber else colors.card)
                                        .border(1.dp, colors.hairlineBorder, RoundedCornerShape(10.dp))
                                        .clickable {
                                            copyTargets = if (selected) copyTargets - dayNum else copyTargets + dayNum
                                        }
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (selected) Color.White else colors.ink)
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val mondayBlocks = dayBlocksMap[1].orEmpty()
                                copyTargets.forEach { targetDay ->
                                    val weekFilter = if (targetDay == 6) profile.saturdayRule.workingWeeksOfMonth else emptySet()
                                    dayBlocksMap[targetDay] = mondayBlocks.map { block ->
                                        block.copy(
                                            id = UUID.randomUUID().toString(),
                                            daysOfWeek = setOf(targetDay),
                                            weekOfMonthFilter = weekFilter
                                        )
                                    }
                                }
                            },
                            enabled = copyTargets.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Copy Monday to Selected Days")
                        }
                    }

                    // Day Tabs (Mon..Sat)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat").forEach { (d, lbl) ->
                            val count = dayBlocksMap[d]?.size ?: 0
                            FilterChip(
                                selected = activeWeekdayTab == d,
                                onClick = { activeWeekdayTab = d },
                                label = { Text("$lbl ($count)") }
                            )
                        }
                    }

                    if (activeWeekdayTab == 6 && profile.saturdayRule == SaturdayRule.ALL_OFF) {
                        Text(
                            text = "Saturday is set to All Saturdays Off—configure Saturday Off in the next step.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText
                        )
                    } else {
                        RoutineBlocksEditorList(
                            blocks = activeList,
                            dayKey = activeWeekdayTab,
                            onEditBlock = { editingBlockTarget = activeWeekdayTab to it },
                            onToggleAlert = { idx ->
                                val list = activeList.toMutableList()
                                list[idx] = list[idx].copy(alertsEnabled = !list[idx].alertsEnabled)
                                dayBlocksMap[activeWeekdayTab] = list
                            },
                            onRemoveBlock = { idx ->
                                val list = activeList.toMutableList()
                                list.removeAt(idx)
                                dayBlocksMap[activeWeekdayTab] = list
                            },
                            onAddBlock = { editingBlockTarget = activeWeekdayTab to null }
                        )
                    }

                    Button(
                        onClick = {
                            activeWeekendTab = if (profile.saturdayRule.offWeeksOfMonth.isNotEmpty()) 0 else 7
                            stage = BuilderStage.WEEKEND_SETUP
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.sageMint),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Next: Sat Off & Sunday Setup →", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }

            BuilderStage.WEEKEND_SETUP -> {
                val activeList = dayBlocksMap[activeWeekendTab].orEmpty()
                val hasOffSaturdays = profile.saturdayRule.offWeeksOfMonth.isNotEmpty()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Weekend & Off-Day Setup", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                            Text(profile.saturdayRule.label, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                        }
                        OutlinedButton(onClick = { stage = BuilderStage.MONDAY_AND_COPY }) {
                            Text("← Mon–Sat")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (hasOffSaturdays) {
                            FilterChip(
                                selected = activeWeekendTab == 0,
                                onClick = { activeWeekendTab = 0 },
                                label = { Text("Off-Saturday (${dayBlocksMap[0]?.size ?: 0})") }
                            )
                        }
                        FilterChip(
                            selected = activeWeekendTab == 7,
                            onClick = { activeWeekendTab = 7 },
                            label = { Text("Sunday (${dayBlocksMap[7]?.size ?: 0})") }
                        )
                    }

                    RoutineBlocksEditorList(
                        blocks = activeList,
                        dayKey = activeWeekendTab,
                        onEditBlock = { editingBlockTarget = activeWeekendTab to it },
                        onToggleAlert = { idx ->
                            val list = activeList.toMutableList()
                            list[idx] = list[idx].copy(alertsEnabled = !list[idx].alertsEnabled)
                            dayBlocksMap[activeWeekendTab] = list
                        },
                        onRemoveBlock = { idx ->
                            val list = activeList.toMutableList()
                            list.removeAt(idx)
                            dayBlocksMap[activeWeekendTab] = list
                        },
                        onAddBlock = { editingBlockTarget = activeWeekendTab to null }
                    )

                    if (initialProfile != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Replace old profile routines (keep manual tasks)", style = MaterialTheme.typography.bodySmall, color = colors.ink, modifier = Modifier.weight(1f))
                            Switch(checked = replaceExistingProfile, onCheckedChange = { replaceExistingProfile = it })
                        }
                    }

                    Button(
                        onClick = {
                            val combined = buildList {
                                for (d in 1..5) addAll(dayBlocksMap[d].orEmpty())
                                if (profile.saturdayRule.workingWeeksOfMonth.isNotEmpty()) {
                                    addAll(
                                        dayBlocksMap[6].orEmpty().map {
                                            it.copy(daysOfWeek = setOf(6), weekOfMonthFilter = profile.saturdayRule.workingWeeksOfMonth)
                                        }
                                    )
                                }
                                if (profile.saturdayRule.offWeeksOfMonth.isNotEmpty()) {
                                    addAll(
                                        dayBlocksMap[0].orEmpty().map {
                                            it.copy(daysOfWeek = setOf(6), weekOfMonthFilter = profile.saturdayRule.offWeeksOfMonth)
                                        }
                                    )
                                }
                                addAll(dayBlocksMap[7].orEmpty().map { it.copy(daysOfWeek = setOf(7), weekOfMonthFilter = emptySet()) })
                            }
                            onApplyPack(profile, combined, replaceExistingProfile)
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.sageMint),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Apply Routine to My Week", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Block Editor Dialog (supports multi-line notes + quick "+ Add Subject" helper)
    editingBlockTarget?.let { (dayKey, existingBlock) ->
        BlockEditorDialog(
            initial = existingBlock,
            dayKey = dayKey,
            saturdayRule = profile.saturdayRule,
            onDismiss = { editingBlockTarget = null },
            onSave = { saved ->
                val list = dayBlocksMap[dayKey].orEmpty().toMutableList()
                val idx = list.indexOfFirst { it.id == saved.id }
                if (idx >= 0) list[idx] = saved else list += saved
                dayBlocksMap[dayKey] = list.sortedBy { it.dueMinuteOfDay }
                editingBlockTarget = null
            }
        )
    }
}

@Composable
private fun RoutineBlocksEditorList(
    blocks: List<GeneratedRoutineBlock>,
    dayKey: Int,
    onEditBlock: (GeneratedRoutineBlock) -> Unit,
    onToggleAlert: (Int) -> Unit,
    onRemoveBlock: (Int) -> Unit,
    onAddBlock: () -> Unit
) {
    val colors = LocalPebblyColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LazyColumn(
            modifier = Modifier.height(210.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(blocks) { idx, block ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.card)
                        .border(1.dp, colors.hairlineBorder, RoundedCornerShape(14.dp))
                        .clickable { onEditBlock(block) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(block.title, fontWeight = FontWeight.SemiBold, color = colors.ink, fontSize = 13.sp)
                        if (block.notes.isNotBlank()) {
                            Text(block.notes, style = MaterialTheme.typography.bodySmall, color = colors.mutedText, maxLines = 3)
                        }
                        val tierEmoji = when (block.effortTier) {
                            EffortTier.QUICK_WIN -> "🍓"
                            EffortTier.STANDARD -> "🍲"
                            EffortTier.BOSS -> "✨"
                        }
                        Text(
                            text = "⏰ ${format12h(block.dueMinuteOfDay)} • $tierEmoji",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText
                        )
                    }
                    IconButton(onClick = { onEditBlock(block) }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit block", tint = colors.mutedText)
                    }
                    IconButton(onClick = { onToggleAlert(idx) }) {
                        Icon(
                            imageVector = if (block.alertsEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                            contentDescription = "Toggle alert",
                            tint = if (block.alertsEnabled) colors.honeyAmber else colors.mutedText
                        )
                    }
                    IconButton(onClick = { onRemoveBlock(idx) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove block", tint = colors.mutedText)
                    }
                }
            }
        }
        OutlinedButton(onClick = onAddBlock, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Text(" Add Block / Subject Session")
        }
    }
}

@Composable
private fun BlockEditorDialog(
    initial: GeneratedRoutineBlock?,
    dayKey: Int,
    saturdayRule: SaturdayRule,
    onDismiss: () -> Unit,
    onSave: (GeneratedRoutineBlock) -> Unit
) {
    val colors = LocalPebblyColors.current
    val context = LocalContext.current
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var subjectDraft by remember { mutableStateOf("") }
    var dueMinute by remember { mutableIntStateOf(initial?.dueMinuteOfDay ?: 9 * 60) }
    var tier by remember { mutableStateOf(initial?.effortTier ?: EffortTier.STANDARD) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.canvas,
        title = { Text(if (initial == null) "Add Routine Block" else "Edit Block & Subjects", color = colors.ink) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Block title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TimePickerPill("Time", dueMinute, Modifier.fillMaxWidth()) { dueMinute = it }

                // Quick "+ Subject" chip helper for students
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = subjectDraft,
                        onValueChange = { subjectDraft = it },
                        label = { Text("Add subject (e.g., Maths 45m)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val cleanSub = subjectDraft.trim()
                            if (cleanSub.isNotEmpty()) {
                                notes = if (notes.isBlank()) "• $cleanSub" else "$notes\n• $cleanSub"
                                subjectDraft = ""
                            }
                        }
                    ) {
                        Text("+")
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Multi-line notes / sub-tasks / subjects") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EffortTier.entries.forEach { t ->
                        FilterChip(
                            selected = tier == t,
                            onClick = { tier = t },
                            label = {
                                Text(
                                    when (t) {
                                        EffortTier.QUICK_WIN -> "🍓 Quick"
                                        EffortTier.STANDARD -> "🍲 Std"
                                        EffortTier.BOSS -> "✨ Boss"
                                    },
                                    fontSize = 11.sp
                                )
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val slot = when {
                        dueMinute < 12 * 60 -> TimeSlot.MORNING
                        dueMinute < 17 * 60 -> TimeSlot.AFTERNOON
                        else -> TimeSlot.EVENING
                    }
                    val energy = when (tier) {
                        EffortTier.QUICK_WIN -> EnergyLevel.LOW
                        EffortTier.STANDARD -> EnergyLevel.MEDIUM
                        EffortTier.BOSS -> EnergyLevel.DEEP_FOCUS
                    }
                    val targetDays = if (dayKey == 0) setOf(6) else setOf(dayKey)
                    val weekFilter = when (dayKey) {
                        6 -> saturdayRule.workingWeeksOfMonth
                        0 -> saturdayRule.offWeeksOfMonth
                        else -> emptySet()
                    }
                    onSave(
                        GeneratedRoutineBlock(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            title = title.trim(),
                            notes = notes.trim(),
                            effortTier = tier,
                            category = initial?.category ?: TaskCategory.WORK_STUDY,
                            requiredEnergy = energy,
                            timeSlot = slot,
                            dueMinuteOfDay = dueMinute,
                            durationMinutes = initial?.durationMinutes ?: 45,
                            isOutdoor = initial?.isOutdoor ?: false,
                            alertsEnabled = initial?.alertsEnabled ?: true,
                            daysOfWeek = targetDays,
                            weekOfMonthFilter = weekFilter,
                            isLifestyleAnchor = initial?.isLifestyleAnchor ?: false
                        )
                    )
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.sageMint)
            ) {
                Text("Save", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.ink) }
        }
    )
}

@Composable
private fun QuestionSection(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = LocalPebblyColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.cardAlt.copy(alpha = 0.6f))
            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(18.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.ink)
        content()
    }
}

@Composable
private fun TimePickerPill(
    label: String,
    minuteOfDay: Int,
    modifier: Modifier = Modifier,
    onPicked: (Int) -> Unit
) {
    val colors = LocalPebblyColors.current
    val context = LocalContext.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(12.dp))
            .clickable {
                TimePickerDialog(
                    context,
                    { _, hourOfDay, minute -> onPicked(hourOfDay * 60 + minute) },
                    (minuteOfDay / 60) % 24,
                    minuteOfDay % 60,
                    false
                ).show()
            }
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label, fontSize = 10.sp, color = colors.mutedText)
        Text(format12h(minuteOfDay), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.ink)
    }
}

@Composable
private fun DaySelectorChips(
    selectedDays: Set<Int>,
    onToggleDay: (Int) -> Unit
) {
    val colors = LocalPebblyColors.current
    val labels = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        labels.forEach { (dayNum, short) ->
            val selected = dayNum in selectedDays
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) colors.honeyAmber else colors.card)
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(10.dp))
                    .clickable { onToggleDay(dayNum) }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(short, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (selected) Color.White else colors.ink)
            }
        }
    }
}

private fun format12h(totalMinutes: Int): String {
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
