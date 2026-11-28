package com.pebbly.app.feature.nest

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.pebbly.app.feature.home.PetHabitatStage

@Composable
fun NestShopScreen(
    uiState: HomeUiState,
    onBuyOrEquip: (HabitatItemEntity) -> Unit
) {
    val colors = LocalPebblyColors.current
    val pet = uiState.petState
    val equippedGear = uiState.habitatItems.firstOrNull { it.slot == "GEAR" && it.equipped }?.id
    val equippedDecor = uiState.habitatItems.filter { it.slot == "DECOR" && it.equipped }.map { it.id }.toSet()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        // Live Preview Stage
        PetHabitatStage(
            species = pet.species,
            petName = pet.name,
            energyPercent = pet.adventureEnergy,
            isSleeping = uiState.isTwilightActive,
            isOnAdventure = pet.adventureEndsAtEpochMillis != null,
            isWeatherRainy = uiState.preferences.cachedWeatherIsRainy,
            temperatureCelsius = uiState.preferences.cachedTempCelsius,
            equippedGearId = equippedGear,
            equippedDecorIds = equippedDecor,
            modifier = Modifier.heightIn(min = 190.dp, max = 210.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Nest & Habitat Shop", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                Text("Live preview in ${pet.name}'s habitat", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.card)
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("🪨 ${pet.pebbles}", fontWeight = FontWeight.Bold, color = colors.ink)
                Text("✨ ${pet.evolutionSparks}", fontWeight = FontWeight.Bold, color = colors.ink)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                            item.equipped -> "Equipped ✓"
                            item.unlocked -> "Equip"
                            item.sparkCost > 0 -> "🪨 ${item.pebbleCost} + ✨ ${item.sparkCost}"
                            else -> "🪨 ${item.pebbleCost}"
                        }
                        Text(
                            text = label,
                            color = if (item.unlocked && !item.equipped) colors.ink else Color.White,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}
