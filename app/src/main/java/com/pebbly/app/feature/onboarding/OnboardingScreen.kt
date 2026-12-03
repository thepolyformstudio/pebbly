package com.pebbly.app.feature.onboarding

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
import com.pebbly.app.core.database.PetSpecies
import com.pebbly.app.core.designsystem.LocalPebblyColors
import com.pebbly.app.feature.alerts.AlertPermissionHelper
import com.pebbly.app.feature.home.PetCompanionCanvas

@Composable
fun OnboardingScreen(
    onSwitchToProUi: () -> Unit = {},
    onFinishOnboarding: (PetSpecies, String, String) -> Unit
) {
    val colors = LocalPebblyColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var selectedSpecies by remember { mutableStateOf(PetSpecies.PUPPY) }
    var petName by remember { mutableStateOf(PetSpecies.PUPPY.defaultName) }
    var firstTask by remember { mutableStateOf("Drink a glass of water") }
    var fedFirstBerry by remember { mutableStateOf(false) }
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Welcome to Pebbly",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.ink
            )
            OutlinedButton(onClick = onSwitchToProUi) {
                Text("Strict Pro UI ->", fontSize = 11.sp)
            }
        }
        Text(
            text = "A guilt-free daily companion. Progress pauses, never punishes—missed days simply let your pet nap peacefully.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mutedText
        )

        // Step 1: Starter Egg / Pet Picker
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(colors.card)
                .border(1.dp, colors.hairlineBorder, RoundedCornerShape(24.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PetCompanionCanvas(
                species = selectedSpecies,
                isSleeping = false,
                size = 156.dp
            )

            PetSpecies.entries.chunked(4).forEach { rowSpecies ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowSpecies.forEach { species ->
                        val selected = selectedSpecies == species
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) colors.honeyAmber.copy(alpha = 0.22f) else colors.cardAlt)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) colors.honeyAmber else colors.hairlineBorder,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable {
                                    selectedSpecies = species
                                    petName = species.defaultName
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${species.emoji} ${species.displayName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.ink,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                    repeat(4 - rowSpecies.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // Step 2: Name Companion
            OutlinedTextField(
                value = petName,
                onValueChange = { petName = it },
                label = { Text("Name your companion") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Step 3: Log & check off first Quick Win
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(colors.cardAlt)
                .border(1.dp, colors.hairlineBorder, RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Your First Quick Win",
                style = MaterialTheme.typography.titleMedium,
                color = colors.ink
            )
            OutlinedTextField(
                value = firstTask,
                onValueChange = { firstTask = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { fedFirstBerry = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (fedFirstBerry) colors.sageMint else colors.honeyAmber
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = if (fedFirstBerry) "🍓 Berry Fed! (+15% Energy)" else "Check Off & Feed First Berry",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Step 4: Enable Reminders & Exact Alarms
        if (!notifAllowed || !exactAlarmAllowed) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(colors.card)
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "🔔 Reminders & Exact Alarms",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink
                )
                Text(
                    text = "Allow notifications and exact alarms so routine tasks alert you on time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (notifAllowed) "Notifications: Allowed ✓" else "Notifications: Needed",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (notifAllowed) colors.sageMint else colors.ink
                    )
                    OutlinedButton(
                        enabled = !notifAllowed,
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                AlertPermissionHelper.openAppNotificationSettings(context)
                            }
                        }
                    ) {
                        Text(if (notifAllowed) "Allowed ✓" else "Allow", fontSize = 12.sp)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (exactAlarmAllowed) "Exact Alarms: Allowed ✓" else "Exact Alarms: Needed on Android 14+",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (exactAlarmAllowed) colors.sageMint else colors.ink
                        )
                        OutlinedButton(
                            enabled = !exactAlarmAllowed,
                            onClick = { AlertPermissionHelper.openExactAlarmSettings(context) }
                        ) {
                            Text(if (exactAlarmAllowed) "Allowed ✓" else "Allow", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = { onFinishOnboarding(selectedSpecies, petName, firstTask) },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.ink),
            shape = RoundedCornerShape(18.dp)
        ) {
            Text("Enter Pebbly Home", color = colors.canvas, fontWeight = FontWeight.Bold)
        }
    }
}
