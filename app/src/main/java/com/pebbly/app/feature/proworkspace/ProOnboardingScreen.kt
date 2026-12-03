package com.pebbly.app.feature.proworkspace

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pebbly.app.core.database.AppExperienceMode
import com.pebbly.app.core.designsystem.LocalPebblyColors
import com.pebbly.app.feature.alerts.AlertPermissionHelper

@Composable
fun ProOnboardingScreen(
    isDarkTheme: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSwitchToCompanion: () -> Unit,
    onFinishProOnboarding: (String) -> Unit
) {
    val colors = LocalPebblyColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var firstTask by remember { mutableStateOf("Plan today's priorities") }
    var notifAllowed by remember { mutableStateOf(AlertPermissionHelper.hasNotificationPermission(context)) }
    var exactAlarmAllowed by remember { mutableStateOf(AlertPermissionHelper.canScheduleExactAlarms(context)) }

    val notifLauncher = rememberLauncherForActivityResult(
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Pebbly Workspace", style = MaterialTheme.typography.headlineSmall, color = colors.ink)
        Text(
            text = "Strict Professional UI with time-rail task scheduling, Deep Focus App Shield, Execution Analytics & Daily Diary.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mutedText
        )

        // Mode Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.card)
                .border(1.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BoxModeButton(
                title = "Companion UI",
                selected = false,
                onClick = onSwitchToCompanion,
                modifier = Modifier.weight(1f)
            )
            BoxModeButton(
                title = "Strict Pro UI ✓",
                selected = true,
                onClick = {},
                modifier = Modifier.weight(1f)
            )
        }

        // Theme Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.card)
                .border(1.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Dark Theme", fontWeight = FontWeight.SemiBold, color = colors.ink)
                Text(if (isDarkTheme) "Carbon Dark active" else "Alabaster Light active", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
            }
            Switch(checked = isDarkTheme, onCheckedChange = onToggleDarkTheme)
        }

        // First Priority Task
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.card)
                .border(1.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("First Action Item (Optional)", style = MaterialTheme.typography.titleMedium, color = colors.ink)
            OutlinedTextField(
                value = firstTask,
                onValueChange = { firstTask = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Reminders & Exact Alarms
        if (!notifAllowed || !exactAlarmAllowed) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.card)
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Reminders & Exact Alarms", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                Text("Allow notifications and exact alarms for punctual task reminders.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (notifAllowed) "Notifications: Allowed ✓" else "Notifications: Needed", style = MaterialTheme.typography.bodySmall, color = colors.ink)
                    OutlinedButton(enabled = !notifAllowed, onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else AlertPermissionHelper.openAppNotificationSettings(context)
                    }) { Text(if (notifAllowed) "Allowed ✓" else "Allow", fontSize = 12.sp) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (exactAlarmAllowed) "Exact Alarms: Allowed ✓" else "Exact Alarms: Needed", style = MaterialTheme.typography.bodySmall, color = colors.ink)
                        OutlinedButton(enabled = !exactAlarmAllowed, onClick = { AlertPermissionHelper.openExactAlarmSettings(context) }) {
                            Text(if (exactAlarmAllowed) "Allowed ✓" else "Allow", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = { onFinishProOnboarding(firstTask) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.honeyAmber),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Enter Workspace", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BoxModeButton(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalPebblyColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.honeyAmber else colors.cardAlt)
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else colors.ink
        )
    }
}
