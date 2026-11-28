package com.pebbly.app.feature.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pebbly.app.core.database.PetSpecies
import com.pebbly.app.core.designsystem.LocalPebblyColors
import com.pebbly.app.domain.habit.CompanionActivityState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PetHabitatStage(
    species: PetSpecies,
    petName: String,
    energyPercent: Int,
    isSleeping: Boolean,
    isOnAdventure: Boolean,
    activityState: CompanionActivityState = CompanionActivityState.PATROLLING,
    activityBadge: String = "",
    isWeatherRainy: Boolean,
    temperatureCelsius: Double,
    equippedGearId: String?,
    equippedDecorIds: Set<String>,
    onPetTap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalPebblyColors.current
    val transition = rememberInfiniteTransition(label = "habitat_motion")
    var tapPulseCount by remember { mutableIntStateOf(0) }

    val cycleDuration = when (activityState) {
        CompanionActivityState.PLAYFUL_BOUNCE -> 5200
        CompanionActivityState.ON_ADVENTURE -> 5600
        CompanionActivityState.PATROLLING -> 8400
        CompanionActivityState.DROWSY_STROLL -> 12000
        CompanionActivityState.DEEP_FOCUS_BUDDY -> 4000
        CompanionActivityState.SLEEPING -> 3200
    }

    // Continuous phase [0..2*PI] driving roaming, bouncing, and tail/wing wiggles
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = cycleDuration, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "roam_phase"
    )

    val breatheScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (isSleeping) 1.018f else 1.045f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (activityState == CompanionActivityState.PLAYFUL_BOUNCE) 950 else 1600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )

    val tapBounce by animateFloatAsState(
        targetValue = if (tapPulseCount % 2 == 1) -12f else 0f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 420f),
        label = "tap_bounce"
    )

    val roamAmplitudeDp = when (activityState) {
        CompanionActivityState.SLEEPING -> 0f
        CompanionActivityState.DEEP_FOCUS_BUDDY -> 6f
        CompanionActivityState.DROWSY_STROLL -> 22f
        CompanionActivityState.PATROLLING -> 58f
        CompanionActivityState.PLAYFUL_BOUNCE -> 74f
        CompanionActivityState.ON_ADVENTURE -> 64f
    }

    val offsetX = (sin(phase) * roamAmplitudeDp).dp
    val facingRight = cos(phase) >= 0f || roamAmplitudeDp == 0f
    val hopAmplitude = when (activityState) {
        CompanionActivityState.PLAYFUL_BOUNCE -> 12f
        CompanionActivityState.ON_ADVENTURE -> 7f
        CompanionActivityState.PATROLLING -> 3.5f
        else -> 0f
    }
    val hopY = (-abs(sin(phase * 3f)) * hopAmplitude + tapBounce).dp

    val bgGradient = if (colors.isTwilight) {
        Brush.verticalGradient(listOf(Color(0xFF211B2E), Color(0xFF2B2436)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFE7F2FA), Color(0xFFF5EFE4)))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(bgGradient)
            .semantics {
                contentDescription = "$petName habitat, ${species.displayName}, energy $energyPercent percent, " +
                    activityState.badgeLabel
            }
    ) {
        // Real-time Open-Meteo Weather Window (Top-left inside habitat)
        WeatherWindowCard(
            isRainy = isWeatherRainy,
            isTwilight = colors.isTwilight,
            tempCelsius = temperatureCelsius,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 8.dp)
        )

        // Optional Fairy Lights Decor
        if ("fairy_lights" in equippedDecorIds) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                repeat(4) { idx ->
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (idx % 2 == 0) colors.goldenMarigold else colors.honeyAmber)
                    )
                }
            }
        }

        // Optional Potted Monstera Decor
        if ("plant_monstera" in equippedDecorIds) {
            Text(
                text = "🪴",
                fontSize = 26.sp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = 10.dp)
            )
        }

        if ("bookshelf" in equippedDecorIds) {
            Text(
                text = "📚",
                fontSize = 22.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 18.dp, bottom = 10.dp)
            )
        }

        // Roaming, Energy-Animated Companion
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(x = offsetX, y = hopY)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    tapPulseCount++
                    onPetTap()
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val badgeText = when {
                isOnAdventure -> "🎒 Exploring (~2h)"
                activityBadge.isNotBlank() -> activityBadge
                else -> activityState.badgeLabel
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when (activityState) {
                            CompanionActivityState.PLAYFUL_BOUNCE -> colors.honeyAmber.copy(alpha = 0.92f)
                            CompanionActivityState.DEEP_FOCUS_BUDDY -> colors.skyPeriwinkle.copy(alpha = 0.92f)
                            CompanionActivityState.ON_ADVENTURE -> colors.sageMint
                            else -> colors.card.copy(alpha = 0.88f)
                        }
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                val darkText = activityState in setOf(
                    CompanionActivityState.SLEEPING,
                    CompanionActivityState.DROWSY_STROLL,
                    CompanionActivityState.PATROLLING
                ) && !isOnAdventure
                Text(
                    text = badgeText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (darkText) colors.ink else Color.White
                )
            }

            Box(
                modifier = Modifier.graphicsLayer {
                    scaleX = if (facingRight) 1f else -1f
                }
            ) {
                PetCompanionCanvas(
                    species = species,
                    isSleeping = isSleeping,
                    breatheScale = breatheScale,
                    wigglePhase = phase,
                    equippedGearId = equippedGearId,
                    hasRug = "cozy_rug" in equippedDecorIds,
                    isDeepFocus = activityState == CompanionActivityState.DEEP_FOCUS_BUDDY,
                    size = 112.dp
                )
            }
        }
    }
}

@Composable
private fun WeatherWindowCard(
    isRainy: Boolean,
    isTwilight: Boolean,
    tempCelsius: Double,
    modifier: Modifier = Modifier
) {
    val colors = LocalPebblyColors.current
    val skyColor = when {
        isTwilight -> Color(0xFF181426)
        isRainy -> Color(0xFFC8DAE6)
        else -> Color(0xFFCFE9FB)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(skyColor)
            .border(2.dp, colors.hairlineBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val icon = when {
            isRainy -> "🌧️"
            isTwilight -> "✨"
            else -> "☀️"
        }
        Text(
            text = "$icon ${tempCelsius.toInt()}°C",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isTwilight) Color.White else colors.ink
        )
    }
}

@Composable
fun PetCompanionCanvas(
    species: PetSpecies,
    isSleeping: Boolean,
    breatheScale: Float = 1f,
    wigglePhase: Float = 0f,
    equippedGearId: String? = null,
    hasRug: Boolean = false,
    isDeepFocus: Boolean = false,
    size: Dp = 110.dp
) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val wiggle = sin(wigglePhase * 4f)

        if (hasRug) {
            drawOval(
                color = Color(0xFFEBD9C5),
                topLeft = Offset(w * 0.12f, h * 0.80f),
                size = Size(w * 0.76f, h * 0.16f)
            )
        } else {
            drawOval(
                color = Color(0x18000000),
                topLeft = Offset(w * 0.22f, h * 0.84f),
                size = Size(w * 0.56f, h * 0.10f)
            )
        }

        when (species) {
            PetSpecies.PUPPY -> drawPuppy(w, h, breatheScale, wiggle, isSleeping)
            PetSpecies.CAT -> drawCat(w, h, breatheScale, wiggle, isSleeping)
            PetSpecies.DRAGON -> drawDragon(w, h, breatheScale, wiggle, isSleeping)
            PetSpecies.PENGUIN -> drawPenguin(w, h, breatheScale, wiggle, isSleeping)
            PetSpecies.LION -> drawLion(w, h, breatheScale, wiggle, isSleeping)
            PetSpecies.WOLF -> drawWolf(w, h, breatheScale, wiggle, isSleeping)
            PetSpecies.ELEPHANT -> drawElephant(w, h, breatheScale, wiggle, isSleeping)
        }

        // Study prop when Deep Focus session is underway
        if (isDeepFocus && !isSleeping) {
            drawRoundRect(
                color = Color(0xFF72B4EB),
                topLeft = Offset(w * 0.68f, h * 0.70f),
                size = Size(w * 0.20f, h * 0.14f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w * 0.70f, h * 0.72f),
                size = Size(w * 0.16f, h * 0.10f),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }

        // Slot-based accessories
        when (equippedGearId) {
            "round_glasses" -> {
                val eyeY = if (species == PetSpecies.PENGUIN) h * 0.42f else h * 0.44f
                drawCircle(Color(0xFF2D2622), radius = w * 0.062f, center = Offset(w * 0.39f, eyeY), style = Stroke(width = 3.5f))
                drawCircle(Color(0xFF2D2622), radius = w * 0.062f, center = Offset(w * 0.61f, eyeY), style = Stroke(width = 3.5f))
                drawLine(Color(0xFF2D2622), Offset(w * 0.452f, eyeY), Offset(w * 0.548f, eyeY), strokeWidth = 3.5f)
            }
            "sage_bandana" -> {
                val path = Path().apply {
                    moveTo(w * 0.30f, h * 0.64f)
                    lineTo(w * 0.70f, h * 0.64f)
                    lineTo(w * 0.50f, h * 0.79f)
                    close()
                }
                drawPath(path, color = Color(0xFF6BBF8E))
            }
            "cozy_beret" -> {
                drawOval(
                    color = Color(0xFF9B8CE8),
                    topLeft = Offset(w * 0.33f, h * 0.19f),
                    size = Size(w * 0.34f, h * 0.13f)
                )
            }
        }
    }
}

private fun DrawScope.drawPuppy(w: Float, h: Float, scale: Float, wiggle: Float, sleeping: Boolean) {
    // Wagging tail
    drawLine(
        color = Color(0xFFD69A5C),
        start = Offset(w * 0.24f, h * 0.70f),
        end = Offset(w * (0.12f + wiggle * 0.04f), h * 0.55f),
        strokeWidth = 9f,
        cap = StrokeCap.Round
    )
    // Body & belly
    drawOval(Color(0xFFE3AA6E), Offset(w * 0.24f, h * 0.56f), Size(w * 0.52f, h * 0.31f * scale))
    drawOval(Color(0xFFFFF2DF), Offset(w * 0.36f, h * 0.62f), Size(w * 0.28f, h * 0.20f))
    // Floppy ears
    drawOval(Color(0xFFB57642), Offset(w * 0.19f, h * (0.34f + wiggle * 0.02f)), Size(w * 0.14f, h * 0.24f))
    drawOval(Color(0xFFB57642), Offset(w * 0.67f, h * (0.34f - wiggle * 0.02f)), Size(w * 0.14f, h * 0.24f))
    // Head & muzzle
    drawOval(Color(0xFFEAB379), Offset(w * 0.26f, h * 0.29f), Size(w * 0.48f, h * 0.38f))
    drawOval(Color(0xFFFFF2DF), Offset(w * 0.38f, h * 0.48f), Size(w * 0.24f, h * 0.14f))
    drawCircle(Color(0xFF2D2622), radius = w * 0.03f, center = Offset(w * 0.50f, h * 0.52f))
    drawFaceEyes(w, h * 0.44f, sleeping)
}

private fun DrawScope.drawCat(w: Float, h: Float, scale: Float, wiggle: Float, sleeping: Boolean) {
    // Curled swishing tail
    val tail = Path().apply {
        moveTo(w * 0.25f, h * 0.76f)
        quadraticTo(w * 0.10f, h * (0.62f + wiggle * 0.06f), w * 0.18f, h * 0.48f)
    }
    drawPath(tail, color = Color(0xFFF3A76B), style = Stroke(width = 10f, cap = StrokeCap.Round))
    drawOval(Color(0xFFF6B97E), Offset(w * 0.25f, h * 0.56f), Size(w * 0.50f, h * 0.31f * scale))
    drawOval(Color(0xFFFFF5EA), Offset(w * 0.38f, h * 0.61f), Size(w * 0.24f, h * 0.21f))
    // Pointed ears
    val lEar = Path().apply { moveTo(w * 0.28f, h * 0.40f); lineTo(w * 0.31f, h * 0.21f); lineTo(w * 0.43f, h * 0.33f); close() }
    val rEar = Path().apply { moveTo(w * 0.72f, h * 0.40f); lineTo(w * 0.69f, h * 0.21f); lineTo(w * 0.57f, h * 0.33f); close() }
    drawPath(lEar, Color(0xFFF3A76B))
    drawPath(rEar, Color(0xFFF3A76B))
    // Head & whiskers
    drawOval(Color(0xFFF6B97E), Offset(w * 0.26f, h * 0.31f), Size(w * 0.48f, h * 0.36f))
    drawCircle(Color(0xFFF28B82), radius = w * 0.022f, center = Offset(w * 0.50f, h * 0.52f))
    drawLine(Color(0xFF7A6F66), Offset(w * 0.22f, h * 0.51f), Offset(w * 0.34f, h * 0.52f), strokeWidth = 2f)
    drawLine(Color(0xFF7A6F66), Offset(w * 0.66f, h * 0.52f), Offset(w * 0.78f, h * 0.51f), strokeWidth = 2f)
    drawFaceEyes(w, h * 0.44f, sleeping)
}

private fun DrawScope.drawDragon(w: Float, h: Float, scale: Float, wiggle: Float, sleeping: Boolean) {
    // Little fluttering wings
    val wingDy = wiggle * 0.04f
    val lWing = Path().apply { moveTo(w * 0.26f, h * 0.58f); lineTo(w * 0.09f, h * (0.40f + wingDy)); lineTo(w * 0.24f, h * 0.46f); close() }
    val rWing = Path().apply { moveTo(w * 0.74f, h * 0.58f); lineTo(w * 0.91f, h * (0.40f + wingDy)); lineTo(w * 0.76f, h * 0.46f); close() }
    drawPath(lWing, Color(0xFFF4A259))
    drawPath(rWing, Color(0xFFF4A259))
    // Tail & body
    drawOval(Color(0xFF6BBF8E), Offset(w * 0.24f, h * 0.55f), Size(w * 0.52f, h * 0.33f * scale))
    drawOval(Color(0xFFF6E3B4), Offset(w * 0.37f, h * 0.60f), Size(w * 0.26f, h * 0.23f))
    // Horns
    val lHorn = Path().apply { moveTo(w * 0.34f, h * 0.33f); lineTo(w * 0.30f, h * 0.19f); lineTo(w * 0.41f, h * 0.30f); close() }
    val rHorn = Path().apply { moveTo(w * 0.66f, h * 0.33f); lineTo(w * 0.70f, h * 0.19f); lineTo(w * 0.59f, h * 0.30f); close() }
    drawPath(lHorn, Color(0xFFF6C453))
    drawPath(rHorn, Color(0xFFF6C453))
    // Head
    drawOval(Color(0xFF7AD19D), Offset(w * 0.27f, h * 0.30f), Size(w * 0.46f, h * 0.36f))
    drawFaceEyes(w, h * 0.44f, sleeping)
}

private fun DrawScope.drawPenguin(w: Float, h: Float, scale: Float, wiggle: Float, sleeping: Boolean) {
    // Flippers
    drawOval(Color(0xFF3E4A61), Offset(w * 0.18f, h * (0.50f + wiggle * 0.03f)), Size(w * 0.14f, h * 0.24f))
    drawOval(Color(0xFF3E4A61), Offset(w * 0.68f, h * (0.50f - wiggle * 0.03f)), Size(w * 0.14f, h * 0.24f))
    // Rounded body & white belly
    drawOval(Color(0xFF44526B), Offset(w * 0.25f, h * 0.30f), Size(w * 0.50f, h * 0.58f * scale))
    drawOval(Color(0xFFFFFFFF), Offset(w * 0.32f, h * 0.40f), Size(w * 0.36f, h * 0.44f))
    // Orange beak & feet
    val beak = Path().apply { moveTo(w * 0.44f, h * 0.48f); lineTo(w * 0.56f, h * 0.48f); lineTo(w * 0.50f, h * 0.56f); close() }
    drawPath(beak, Color(0xFFF4A259))
    drawOval(Color(0xFFF4A259), Offset(w * 0.32f, h * 0.82f), Size(w * 0.14f, h * 0.07f))
    drawOval(Color(0xFFF4A259), Offset(w * 0.54f, h * 0.82f), Size(w * 0.14f, h * 0.07f))
    drawFaceEyes(w, h * 0.42f, sleeping)
}

private fun DrawScope.drawLion(w: Float, h: Float, scale: Float, wiggle: Float, sleeping: Boolean) {
    // Tail tuft
    drawLine(Color(0xFFE3A84B), Offset(w * 0.25f, h * 0.72f), Offset(w * (0.12f + wiggle * 0.03f), h * 0.58f), strokeWidth = 6f, cap = StrokeCap.Round)
    drawCircle(Color(0xFFB56A36), radius = w * 0.045f, center = Offset(w * (0.12f + wiggle * 0.03f), h * 0.57f))
    // Body
    drawOval(Color(0xFFF2BA5E), Offset(w * 0.25f, h * 0.56f), Size(w * 0.50f, h * 0.31f * scale))
    // Fluffy Mane
    drawCircle(Color(0xFFC47338), radius = w * 0.28f, center = Offset(w * 0.50f, h * 0.45f))
    // Round ears & face
    drawCircle(Color(0xFFF2BA5E), radius = w * 0.07f, center = Offset(w * 0.31f, h * 0.27f))
    drawCircle(Color(0xFFF2BA5E), radius = w * 0.07f, center = Offset(w * 0.69f, h * 0.27f))
    drawOval(Color(0xFFF6C875), Offset(w * 0.30f, h * 0.30f), Size(w * 0.40f, h * 0.32f))
    drawCircle(Color(0xFF2D2622), radius = w * 0.025f, center = Offset(w * 0.50f, h * 0.51f))
    drawFaceEyes(w, h * 0.44f, sleeping)
}

private fun DrawScope.drawWolf(w: Float, h: Float, scale: Float, wiggle: Float, sleeping: Boolean) {
    // Bushy wolf tail
    val tail = Path().apply {
        moveTo(w * 0.24f, h * 0.74f)
        quadraticTo(w * 0.08f, h * (0.60f + wiggle * 0.05f), w * 0.18f, h * 0.49f)
        quadraticTo(w * 0.26f, h * 0.58f, w * 0.27f, h * 0.72f)
        close()
    }
    drawPath(tail, Color(0xFF8C96A6))
    drawOval(Color(0xFF9BA5B4), Offset(w * 0.25f, h * 0.56f), Size(w * 0.50f, h * 0.31f * scale))
    drawOval(Color(0xFFE7ECF2), Offset(w * 0.37f, h * 0.60f), Size(w * 0.26f, h * 0.22f))
    // Sharp ears
    val lEar = Path().apply { moveTo(w * 0.28f, h * 0.41f); lineTo(w * 0.30f, h * 0.19f); lineTo(w * 0.44f, h * 0.33f); close() }
    val rEar = Path().apply { moveTo(w * 0.72f, h * 0.41f); lineTo(w * 0.70f, h * 0.19f); lineTo(w * 0.56f, h * 0.33f); close() }
    drawPath(lEar, Color(0xFF808B9C))
    drawPath(rEar, Color(0xFF808B9C))
    // Head & snout mask
    drawOval(Color(0xFF9BA5B4), Offset(w * 0.26f, h * 0.30f), Size(w * 0.48f, h * 0.37f))
    drawOval(Color(0xFFE7ECF2), Offset(w * 0.36f, h * 0.47f), Size(w * 0.28f, h * 0.16f))
    drawCircle(Color(0xFF2D2622), radius = w * 0.026f, center = Offset(w * 0.50f, h * 0.52f))
    drawFaceEyes(w, h * 0.44f, sleeping)
}

private fun DrawScope.drawElephant(w: Float, h: Float, scale: Float, wiggle: Float, sleeping: Boolean) {
    // Big fanning ears
    drawOval(Color(0xFF98A9BD), Offset(w * 0.12f, h * (0.31f + wiggle * 0.02f)), Size(w * 0.24f, h * 0.32f))
    drawOval(Color(0xFF98A9BD), Offset(w * 0.64f, h * (0.31f - wiggle * 0.02f)), Size(w * 0.24f, h * 0.32f))
    drawOval(Color(0xFFE7B8BF), Offset(w * 0.16f, h * (0.36f + wiggle * 0.02f)), Size(w * 0.15f, h * 0.22f))
    drawOval(Color(0xFFE7B8BF), Offset(w * 0.69f, h * (0.36f - wiggle * 0.02f)), Size(w * 0.15f, h * 0.22f))
    // Body & head
    drawOval(Color(0xFFAAB9CC), Offset(w * 0.24f, h * 0.54f), Size(w * 0.52f, h * 0.33f * scale))
    drawOval(Color(0xFFAAB9CC), Offset(w * 0.26f, h * 0.28f), Size(w * 0.48f, h * 0.38f))
    // Curled trunk
    val trunk = Path().apply {
        moveTo(w * 0.50f, h * 0.49f)
        quadraticTo(w * 0.53f, h * 0.65f, w * (0.61f + wiggle * 0.04f), h * 0.63f)
    }
    drawPath(trunk, color = Color(0xFF98A9BD), style = Stroke(width = 14f, cap = StrokeCap.Round))
    drawFaceEyes(w, h * 0.43f, sleeping)
}

private fun DrawScope.drawFaceEyes(w: Float, eyeY: Float, sleeping: Boolean) {
    val ink = Color(0xFF2D2622)
    if (sleeping) {
        drawLine(ink, Offset(w * 0.35f, eyeY), Offset(w * 0.43f, eyeY), strokeWidth = 4f, cap = StrokeCap.Round)
        drawLine(ink, Offset(w * 0.57f, eyeY), Offset(w * 0.65f, eyeY), strokeWidth = 4f, cap = StrokeCap.Round)
    } else {
        drawCircle(ink, radius = w * 0.028f, center = Offset(w * 0.39f, eyeY))
        drawCircle(ink, radius = w * 0.028f, center = Offset(w * 0.61f, eyeY))
        drawCircle(Color.White, radius = w * 0.01f, center = Offset(w * 0.40f, eyeY - w * 0.01f))
        drawCircle(Color.White, radius = w * 0.01f, center = Offset(w * 0.62f, eyeY - w * 0.01f))
    }
    drawOval(Color(0x99F29E8E), topLeft = Offset(w * 0.30f, eyeY + w * 0.04f), size = Size(w * 0.07f, w * 0.035f))
    drawOval(Color(0x99F29E8E), topLeft = Offset(w * 0.63f, eyeY + w * 0.04f), size = Size(w * 0.07f, w * 0.035f))
}
