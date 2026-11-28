package com.pebbly.app.feature.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pebbly.app.HomeUiState
import com.pebbly.app.core.designsystem.LocalPebblyColors
import java.time.LocalDate

@Composable
fun JournalScreen(uiState: HomeUiState) {
    val colors = LocalPebblyColors.current
    val pet = uiState.petState

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Adventure & Journal",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.ink
                )
                Text(
                    text = "Postcards, storylines & your non-punitive calendar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
            }
        }

        // Weekly Companion Storyline (Mon–Sun)
        item {
            val todayDow = LocalDate.now().dayOfWeek
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.card)
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${pet.species.emoji} ${pet.name}'s Weekly Storyline",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink
                )
                Text(
                    text = "Synced daily with your energy & routine blocks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
                uiState.weeklyStoryline.forEach { chapter ->
                    val isToday = chapter.dayOfWeek == todayDow
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isToday) colors.honeyAmber.copy(alpha = 0.16f) else colors.cardAlt)
                            .border(
                                width = if (isToday) 1.5.dp else 1.dp,
                                color = if (isToday) colors.honeyAmber else colors.hairlineBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isToday) "${chapter.chapterTitle} • Today" else chapter.chapterTitle,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.ink
                            )
                            Text(
                                text = chapter.activityBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.skyPeriwinkle
                            )
                        }
                        Text(
                            text = chapter.narrative,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText
                        )
                    }
                }
            }
        }

        // Postcard Gallery
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.card)
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Postcard Gallery", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                if (uiState.postcards.isEmpty()) {
                    Text(
                        text = "Fill ${pet.name}'s Adventure Energy to 100% to unlock your first illustrated postcard & lore entry!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedText
                    )
                } else {
                    uiState.postcards.forEach { card ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.cardAlt)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = card.locationEmoji, fontSize = 26.sp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(card.title, fontWeight = FontWeight.Bold, color = colors.ink)
                                Text(card.loreEntry, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                            }
                        }
                    }
                }
            }
        }

        // Evolution & Trait Log
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.card)
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Personality Evolution & Traits", style = MaterialTheme.typography.titleMedium, color = colors.ink)

                CategoryProgressRow("Health & Movement", pet.healthCompletedCount, colors.sageMint)
                CategoryProgressRow("Work & Study", pet.workCompletedCount, colors.skyPeriwinkle)
                CategoryProgressRow("Rest & Personal", pet.restCompletedCount, colors.softLavender)

                uiState.evolutionMilestones.forEach { milestone ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (milestone.unlocked) colors.sageMint.copy(alpha = 0.16f) else colors.cardAlt)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = milestone.title,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.ink
                            )
                            Text(
                                text = milestone.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                        }
                        Text(
                            text = if (milestone.unlocked) "Unlocked ✓" else "Growing",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (milestone.unlocked) colors.sageMint else colors.mutedText
                        )
                    }
                }
            }
        }

        // Non-Punitive Activity Calendar
        item {
            val today = LocalDate.now()
            val recentDays = (13 downTo 0).map { today.minusDays(it.toLong()) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.card)
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("14-Day Cozy Calendar", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                    Text("Zero broken streaks", style = MaterialTheme.typography.labelMedium, color = colors.sageMint)
                }

                recentDays.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        week.forEach { date ->
                            val stamped = date.toEpochDay() in uiState.activeCompletedDays
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (stamped) colors.honeyAmber.copy(alpha = 0.25f) else colors.cardAlt)
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (stamped) "🐾" else "${date.dayOfMonth}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.ink
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryProgressRow(
    label: String,
    count: Int,
    barColor: androidx.compose.ui.graphics.Color
) {
    val colors = LocalPebblyColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.ink)
            Text("$count completed", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
        }
        LinearProgressIndicator(
            progress = { (count / 6f).coerceIn(0.08f, 1f) },
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)),
            color = barColor,
            trackColor = colors.cardAlt
        )
    }
}
