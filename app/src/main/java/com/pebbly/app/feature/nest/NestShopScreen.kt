package com.pebbly.app.feature.nest

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pebbly.app.HomeUiState
import com.pebbly.app.core.database.HabitatItemEntity
import com.pebbly.app.core.designsystem.LocalPebblyColors
import com.pebbly.app.domain.habit.CompanionActivityState
import com.pebbly.app.domain.habit.PetTrickEngine
import com.pebbly.app.feature.home.PetHabitatStage

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NestShopScreen(
    uiState: HomeUiState,
    onBuyOrEquip: (HabitatItemEntity) -> Unit,
    onPerformTrick: (Int) -> Unit,
    onFeedSnack: () -> Unit,
    onGoToTasks: () -> Unit
) {
    val colors = LocalPebblyColors.current
    val pet = uiState.petState
    val equippedGear = uiState.habitatItems.firstOrNull { it.slot == "GEAR" && it.equipped }?.id
    val equippedDecor = uiState.habitatItems.filter { it.slot == "DECOR" && it.equipped }.map { it.id }.toSet()
    var tapTrickIndex by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        // Full 3D Interactive Pet Space — guides to your finger & performs tricks on tap
        PetHabitatStage(
            species = pet.species,
            petName = pet.name,
            energyPercent = pet.adventureEnergy,
            isSleeping = uiState.isTwilightActive,
            isOnAdventure = pet.adventureEndsAtEpochMillis != null,
            activityState = uiState.todayChapter?.activityState ?: CompanionActivityState.PATROLLING,
            activityBadge = uiState.todayChapter?.activityBadge ?: "",
            isWeatherRainy = uiState.preferences.cachedWeatherIsRainy,
            temperatureCelsius = uiState.preferences.cachedTempCelsius,
            equippedGearId = equippedGear,
            equippedDecorIds = equippedDecor,
            lastTrickMotion = uiState.trickFeedback?.motionType,
            lastTrickNonce = uiState.trickFeedback?.eventNonce ?: 0L,
            onPetTap = {
                onPerformTrick(tapTrickIndex)
                tapTrickIndex++
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp)
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Companion Status, Energy Meter, Speech Bubble + Feed & Signature Tricks
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.card)
                        .border(1.dp, colors.hairlineBorder, RoundedCornerShape(20.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${pet.species.emoji} ${pet.name}'s Nest",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.ink
                            )
                            Text(
                                text = "Energy: ${pet.adventureEnergy}% • ${pet.species.displayName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.cardAlt)
                                .border(1.dp, colors.hairlineBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("🪨 ${pet.pebbles}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.ink)
                            Text("✨ ${pet.evolutionSparks}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.ink)
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (pet.adventureEnergy / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(6.dp)),
                        color = if (pet.adventureEnergy < 20) Color(0xFFD96B43) else colors.honeyAmber,
                        trackColor = colors.cardAlt
                    )

                    // Dialogue / Energy Ask Banner
                    val feedback = uiState.trickFeedback
                    val needsTasks = (feedback?.needsTasksToEnergize == true) || pet.adventureEnergy < 20
                    val promptText = when {
                        feedback != null -> feedback.message
                        pet.adventureEnergy < 20 -> "${pet.name}: My energy is low (${pet.adventureEnergy}%)! Please complete your tasks to energise me!"
                        uiState.todayChapter != null -> uiState.todayChapter.narrative
                        else -> "Touch anywhere above so ${pet.name} follows you, feed snacks, or try a trick!"
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (needsTasks) Color(0xFFFFEFE6) else colors.cardAlt)
                            .border(
                                1.dp,
                                if (needsTasks) Color(0xFFE07A5F) else colors.hairlineBorder,
                                RoundedCornerShape(14.dp)
                            )
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = promptText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (needsTasks) Color(0xFF7A2E1D) else colors.ink
                        )
                        if (needsTasks) {
                            OutlinedButton(onClick = onGoToTasks) {
                                Text("Complete Tasks on Home ->", fontSize = 12.sp, color = Color(0xFF9E3B24))
                            }
                        }
                    }

                    // Feed & Signature Tricks Controls
                    Text(
                        text = "Care & Signature Tricks",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.ink
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onFeedSnack,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.sageMint),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = "🍓 Feed (-${PetTrickEngine.SNACK_PEBBLE_COST} 🪨 • +${PetTrickEngine.SNACK_ENERGY_GAIN}% ⚡)",
                                fontSize = 12.sp,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        uiState.availableTricks.forEachIndexed { idx, trick ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.honeyAmber.copy(alpha = 0.20f))
                                    .border(1.dp, colors.honeyAmber, RoundedCornerShape(14.dp))
                                    .clickable { onPerformTrick(idx) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "${trick.emoji} ${trick.title} (-${trick.energyCost}% ⚡)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.ink,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Habitat Decor & Gear",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink
                )
            }

            items(uiState.habitatItems, key = { it.id }) { item ->
                val canAfford = pet.pebbles >= item.pebbleCost && pet.evolutionSparks >= item.sparkCost
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.card)
                        .border(1.dp, colors.hairlineBorder, RoundedCornerShape(18.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = item.iconGlyph, fontSize = 26.sp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, fontWeight = FontWeight.SemiBold, color = colors.ink)
                        Text(item.description, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                    }
                    Button(
                        onClick = { onBuyOrEquip(item) },
                        enabled = item.unlocked || canAfford,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when {
                                item.equipped -> colors.sageMint
                                item.unlocked -> colors.cardAlt
                                else -> colors.honeyAmber
                            }
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        val label = when {
                            item.equipped -> "Equipped"
                            item.unlocked -> "Equip"
                            item.sparkCost > 0 -> "${item.pebbleCost}🪨 ${item.sparkCost}✨"
                            else -> "${item.pebbleCost}🪨"
                        }
                        Text(
                            text = label,
                            color = if (item.unlocked && !item.equipped) colors.ink else Color.White,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}
