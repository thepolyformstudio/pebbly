package com.pebbly.app.feature.routinebuilder

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pebbly.app.PebblyViewModel
import com.pebbly.app.core.designsystem.LocalPebblyColors
import com.pebbly.app.domain.routine.UserRoutineProfile
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesSheet(
    profiles: List<UserRoutineProfile>,
    activeProfileId: String?,
    onSelectProfile: (String) -> Unit,
    onEditProfile: (UserRoutineProfile) -> Unit,
    onCreateNewProfile: () -> Unit,
    onDeleteProfile: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalPebblyColors.current
    val maxProfiles = PebblyViewModel.MAX_PROFILES
    val canAddMore = profiles.size < maxProfiles

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.canvas) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Routine Profiles", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                    Text(
                        text = "Save up to $maxProfiles different schedules (e.g., School, Exam Week, Break).",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.cardAlt)
                        .border(1.dp, colors.hairlineBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("${profiles.size}/$maxProfiles", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.ink)
                }
            }

            if (profiles.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("No routine profiles yet", fontWeight = FontWeight.SemiBold, color = colors.ink)
                    Text(
                        text = "Create your first personalized profile using 5 quick questions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.height((profiles.size * 92).coerceAtMost(290).dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(profiles, key = { it.id }) { profile ->
                        val isActive = profile.id == activeProfileId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isActive) colors.honeyAmber.copy(alpha = 0.14f) else colors.card)
                                .border(
                                    width = if (isActive) 1.5.dp else 1.dp,
                                    color = if (isActive) colors.honeyAmber else colors.hairlineBorder,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(profile.profileName, fontWeight = FontWeight.Bold, color = colors.ink, fontSize = 14.sp)
                                    if (isActive) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(colors.sageMint)
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text("Active", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                    }
                                }
                                Text(
                                    text = "${profile.role.label} • ${formatMinute(profile.wakeMinute)}–${formatMinute(profile.bedMinute)} • ${profile.pacing.label.substringBefore(" ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedText
                                )
                            }

                            if (!isActive) {
                                OutlinedButton(onClick = { onSelectProfile(profile.id) }) {
                                    Text("Use", fontSize = 12.sp)
                                }
                            }
                            IconButton(onClick = { onEditProfile(profile) }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit profile", tint = colors.ink)
                            }
                            IconButton(onClick = { onDeleteProfile(profile.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete profile", tint = colors.mutedText)
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onCreateNewProfile,
                enabled = canAddMore,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.sageMint),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = if (canAddMore) "+ Create New Profile (${profiles.size}/$maxProfiles)" else "Maximum $maxProfiles Profiles Reached",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun formatMinute(totalMinutes: Int): String {
    val hour24 = (totalMinutes / 60) % 24
    val minute = totalMinutes % 60
    val period = if (hour24 >= 12) "PM" else "AM"
    val hour12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return String.format(Locale.US, "%d:%02d%s", hour12, minute, period)
}
