package com.pebbly.app.feature.home

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pebbly.app.R
import com.pebbly.app.core.database.PetSpecies
import com.pebbly.app.core.designsystem.LocalPebblyColors
import com.pebbly.app.domain.habit.CompanionActivityState
import com.pebbly.app.domain.habit.TrickMotionType
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

@DrawableRes
fun PetSpecies.drawableRes(): Int = when (this) {
    PetSpecies.PUPPY -> R.drawable.pet_3d_puppy
    PetSpecies.CAT -> R.drawable.pet_3d_cat
    PetSpecies.DRAGON -> R.drawable.pet_3d_dragon
    PetSpecies.PENGUIN -> R.drawable.pet_3d_penguin
    PetSpecies.LION -> R.drawable.pet_3d_lion
    PetSpecies.WOLF -> R.drawable.pet_3d_wolf
    PetSpecies.ELEPHANT -> R.drawable.pet_3d_elephant
}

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
    lastTrickMotion: TrickMotionType? = null,
    lastTrickNonce: Long = 0L,
    onPetTap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalPebblyColors.current
    val density = LocalDensity.current
    val transition = rememberInfiniteTransition(label = "habitat_3d_motion")

    // Normalized position in the habitat space [0..1]
    var stageWidthPx by remember { mutableFloatStateOf(900f) }
    var stageHeightPx by remember { mutableFloatStateOf(640f) }
    var petNormX by remember { mutableFloatStateOf(0.50f) }
    var petNormY by remember { mutableFloatStateOf(0.72f) }
    var targetNormX by remember { mutableFloatStateOf(0.50f) }
    var targetNormY by remember { mutableFloatStateOf(0.72f) }
    var facingRight by remember { mutableStateOf(true) }
    var isMoving by remember { mutableStateOf(false) }
    var walkClock by remember { mutableFloatStateOf(0f) }
    var lastTouchMillis by remember { mutableLongStateOf(0L) }
    var touchRipplePos by remember { mutableStateOf<Offset?>(null) }

    // Trick animation driver (0f..1f)
    val trickProgress = remember { Animatable(0f) }
    val activeTrick = remember(lastTrickNonce) { lastTrickMotion }
    LaunchedEffect(lastTrickNonce) {
        if (lastTrickNonce > 0L && lastTrickMotion != null) {
            trickProgress.snapTo(0f)
            trickProgress.animateTo(1f, animationSpec = tween(durationMillis = 920))
            trickProgress.snapTo(0f)
        }
    }

    // Continuous 60fps roaming & touch-following physics loop
    LaunchedEffect(species, activityState, isSleeping) {
        var nextWanderMillis = System.currentTimeMillis() + 1800L
        while (isActive) {
            val now = System.currentTimeMillis()
            if (isSleeping) {
                targetNormX = 0.50f
                targetNormY = 0.74f
            } else if (now - lastTouchMillis >= 4200L) {
                touchRipplePos = null
                if (now >= nextWanderMillis) {
                    val rangeX = when (activityState) {
                        CompanionActivityState.DEEP_FOCUS_BUDDY -> 0.42f..0.58f
                        CompanionActivityState.DROWSY_STROLL -> 0.34f..0.66f
                        else -> 0.16f..0.84f
                    }
                    val rangeY = when (activityState) {
                        CompanionActivityState.DEEP_FOCUS_BUDDY -> 0.66f..0.76f
                        CompanionActivityState.DROWSY_STROLL -> 0.60f..0.78f
                        else -> 0.48f..0.84f
                    }
                    targetNormX = Random.nextFloat() * (rangeX.endInclusive - rangeX.start) + rangeX.start
                    targetNormY = Random.nextFloat() * (rangeY.endInclusive - rangeY.start) + rangeY.start
                    val pauseMs = when (activityState) {
                        CompanionActivityState.PLAYFUL_BOUNCE -> 2200L
                        CompanionActivityState.ON_ADVENTURE -> 2400L
                        CompanionActivityState.PATROLLING -> 3200L
                        else -> 4600L
                    }
                    nextWanderMillis = now + pauseMs
                }
            }

            val dx = targetNormX - petNormX
            val dy = targetNormY - petNormY
            val dist = hypot(dx, dy)
            val touchActive = now - lastTouchMillis < 4200L
            val speed = when {
                isSleeping -> 0.03f
                touchActive -> 0.11f
                activityState == CompanionActivityState.PLAYFUL_BOUNCE -> 0.085f
                activityState == CompanionActivityState.PATROLLING -> 0.055f
                else -> 0.03f
            }

            if (dist > 0.006f) {
                isMoving = true
                if (abs(dx) > 0.004f) facingRight = dx >= 0f
                val step = minOf(dist, speed * 0.16f)
                petNormX += (dx / dist) * step
                petNormY += (dy / dist) * step
                walkClock += if (touchActive || activityState == CompanionActivityState.PLAYFUL_BOUNCE) 0.42f else 0.28f
            } else {
                isMoving = false
            }
            delay(16L)
        }
    }

    val breatheScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (isSleeping) 1.018f else 1.045f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (activityState == CompanionActivityState.PLAYFUL_BOUNCE) 950 else 1500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe_3d"
    )

    val idleBobPx by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (isSleeping || isMoving) 0f else if (activityState == CompanionActivityState.PLAYFUL_BOUNCE) -10f else -4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idle_bob"
    )

    val bgGradient = if (colors.isTwilight) {
        Brush.verticalGradient(listOf(Color(0xFF1D182B), Color(0xFF2B2438), Color(0xFF362E45)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFD9EEFC), Color(0xFFF3EBDD), Color(0xFFEBDCCB)))
    }

    val floorTopFraction = 0.44f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(bgGradient)
            .onSizeChanged { size ->
                stageWidthPx = size.width.toFloat().coerceAtLeast(1f)
                stageHeightPx = size.height.toFloat().coerceAtLeast(1f)
            }
            .pointerInput(isSleeping) {
                detectTapGestures { offset ->
                    val nx = (offset.x / stageWidthPx).coerceIn(0.14f, 0.86f)
                    val ny = (offset.y / stageHeightPx).coerceIn(0.46f, 0.86f)
                    targetNormX = nx
                    targetNormY = ny
                    lastTouchMillis = System.currentTimeMillis()
                    touchRipplePos = Offset(nx * stageWidthPx, ny * stageHeightPx)
                }
            }
            .pointerInput(isSleeping) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val pos = change.position
                    val nx = (pos.x / stageWidthPx).coerceIn(0.14f, 0.86f)
                    val ny = (pos.y / stageHeightPx).coerceIn(0.46f, 0.86f)
                    targetNormX = nx
                    targetNormY = ny
                    lastTouchMillis = System.currentTimeMillis()
                    touchRipplePos = Offset(nx * stageWidthPx, ny * stageHeightPx)
                }
            }
            .semantics {
                contentDescription = "$petName 3D habitat, ${species.displayName}, energy $energyPercent percent, " +
                    activityState.badgeLabel
            }
    ) {
        // 3D Room Perspective Floor & Cozy Horizon
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val floorY = h * floorTopFraction

            // Floor plane with warm wooden depth gradient
            drawRect(
                brush = Brush.verticalGradient(
                    colors = if (colors.isTwilight) {
                        listOf(Color(0xFF2F283D), Color(0xFF231D2E))
                    } else {
                        listOf(Color(0xFFE7D7C2), Color(0xFFD9C3A8))
                    },
                    startY = floorY,
                    endY = h
                ),
                topLeft = Offset(0f, floorY),
                size = Size(w, h - floorY)
            )

            // Perspective floorboards
            val boardColor = if (colors.isTwilight) Color(0x22FFFFFF) else Color(0x269B7B58)
            for (i in 1..6) {
                val topX = w * (i / 7f)
                val botX = w * 0.5f + (topX - w * 0.5f) * 1.48f
                drawLine(boardColor, Offset(topX, floorY), Offset(botX, h), strokeWidth = 2f)
            }

            // Cozy woven oval rug if equipped (or soft play mat by default)
            val rugColor = if ("cozy_rug" in equippedDecorIds) {
                Color(0xFFE3B178).copy(alpha = 0.55f)
            } else {
                Color(0xFFFFFFFF).copy(alpha = if (colors.isTwilight) 0.08f else 0.35f)
            }
            drawOval(
                color = rugColor,
                topLeft = Offset(w * 0.18f, h * 0.58f),
                size = Size(w * 0.64f, h * 0.30f)
            )

            // Live Touch Target Ring when guiding the pet
            touchRipplePos?.let { p ->
                drawCircle(
                    color = colors.honeyAmber.copy(alpha = 0.45f),
                    radius = 22f,
                    center = p
                )
                drawCircle(
                    color = colors.honeyAmber.copy(alpha = 0.85f),
                    radius = 9f,
                    center = p
                )
            }
        }

        // Real-time Open-Meteo Weather Window
        WeatherWindowCard(
            isRainy = isWeatherRainy,
            isTwilight = colors.isTwilight,
            tempCelsius = temperatureCelsius,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 10.dp)
        )

        // Hint badge top-right
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 12.dp, top = 10.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.card.copy(alpha = 0.88f))
                .border(1.dp, colors.hairlineBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                text = "👆 Touch room to guide • Tap ${petName} for tricks",
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = colors.ink
            )
        }

        // Decor items
        if ("fairy_lights" in equippedDecorIds) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp),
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
        if ("plant_monstera" in equippedDecorIds) {
            Text(
                text = "🪴",
                fontSize = 30.sp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 14.dp)
            )
        }
        if ("bookshelf" in equippedDecorIds) {
            Text(
                text = "📚",
                fontSize = 26.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, bottom = 14.dp)
            )
        }

        // Compute 3D perspective size & pixel position from (petNormX, petNormY)
        val depthRatio = ((petNormY - 0.46f) / (0.86f - 0.46f)).coerceIn(0f, 1f)
        val depthScale = 0.78f + depthRatio * 0.34f
        val basePetSizeDp = 126.dp
        val petBoxSizePx = with(density) { (basePetSizeDp * depthScale).toPx() }
        val anchorX = (petNormX * stageWidthPx - petBoxSizePx * 0.5f).roundToInt()
        val anchorY = (petNormY * stageHeightPx - petBoxSizePx * 0.88f).roundToInt()

        // Trick motion transform values
        val t = trickProgress.value
        val walkStrideHop = if (isMoving && !isSleeping) -abs(sin(walkClock)) * 18f else 0f
        val walkTiltDeg = if (isMoving && !isSleeping) sin(walkClock) * 5f else 0f

        var trickTransX = 0f
        var trickTransY = 0f
        var trickRotZ = 0f
        var trickRotY = 0f
        var trickScale = 1f
        if (t > 0f && activeTrick != null) {
            val s = sin(t * PI).toFloat()
            when (activeTrick) {
                TrickMotionType.SPIN_FLIP -> {
                    trickRotZ = 360f * t
                    trickTransY = -s * 120f
                }
                TrickMotionType.HIGH_LEAP -> {
                    trickTransY = -s * 145f
                    trickScale = 1f + 0.12f * s
                }
                TrickMotionType.ROLL_OVER -> {
                    trickRotY = 360f * t
                    trickRotZ = sin(t * 2f * PI).toFloat() * 24f
                    trickTransY = -s * 48f
                }
                TrickMotionType.WING_FLARE -> {
                    trickTransY = -s * 130f
                    trickScale = 1f + 0.16f * s
                    trickRotZ = sin(t * 3f * PI).toFloat() * 14f
                }
                TrickMotionType.SLIDE_GLIDE -> {
                    trickTransX = sin(t * 2f * PI).toFloat() * 140f
                    trickRotZ = -sin(t * 2f * PI).toFloat() * 16f
                    trickTransY = -abs(sin(t * 2f * PI)).toFloat() * 24f
                }
                TrickMotionType.ROAR_STOMP -> {
                    trickTransY = -abs(sin(t * 3f * PI)).toFloat() * 68f
                    trickScale = 1f + 0.20f * s
                }
                TrickMotionType.TRUNK_SPRAY -> {
                    trickTransY = -abs(sin(t * 2f * PI)).toFloat() * 60f
                    trickRotZ = sin(t * 2f * PI).toFloat() * 14f
                    trickScale = 1f + 0.14f * s
                }
            }
        }

        val totalLiftPx = -(walkStrideHop + idleBobPx + trickTransY)
        val shadowScale = (1f - (totalLiftPx / 240f).coerceIn(0f, 0.55f)) * depthScale

        // Soft 3D ground contact shadow under paws
        Canvas(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (petNormX * stageWidthPx - 48f * shadowScale + trickTransX).roundToInt(),
                        y = (petNormY * stageHeightPx - 12f).roundToInt()
                    )
                }
                .size(96.dp, 26.dp)
        ) {
            drawOval(
                color = Color.Black.copy(alpha = (0.24f * shadowScale).coerceIn(0.08f, 0.30f)),
                size = Size(size.width * shadowScale.coerceAtLeast(0.4f), size.height * shadowScale.coerceAtLeast(0.4f))
            )
        }

        // Interactive 3D Companion Sprite + Gear + Name Badge
        Column(
            modifier = Modifier
                .offset { IntOffset(anchorX, anchorY) }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onPetTap() },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val badgeText = when {
                isOnAdventure -> "🎒 Exploring (~2h)"
                activityBadge.isNotBlank() -> activityBadge
                else -> activityState.badgeLabel
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.card.copy(alpha = 0.90f))
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (isSleeping) "💤 $badgeText" else badgeText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                    maxLines = 1
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(basePetSizeDp * depthScale)
                    .graphicsLayer {
                        cameraDistance = 12f * density.density
                        translationX = trickTransX
                        translationY = walkStrideHop + idleBobPx + trickTransY
                        rotationZ = (if (isSleeping) -10f else walkTiltDeg) + trickRotZ
                        rotationY = trickRotY
                        scaleX = (if (facingRight) 1f else -1f) * breatheScale * trickScale
                        scaleY = (if (isSleeping) 0.92f else 1f) * breatheScale * trickScale
                    }
            ) {
                PetCompanionCanvas(
                    species = species,
                    isSleeping = isSleeping,
                    breatheScale = 1f,
                    wigglePhase = 0f,
                    equippedGearId = equippedGearId,
                    hasRug = false,
                    isDeepFocus = activityState == CompanionActivityState.DEEP_FOCUS_BUDDY,
                    size = basePetSizeDp * depthScale
                )
            }

            // Sparkly particle burst during trick animation
            if (t > 0f && activeTrick != null) {
                val burstEmoji = when (activeTrick) {
                    TrickMotionType.TRUNK_SPRAY -> "🌸 ✨ 🌸"
                    TrickMotionType.WING_FLARE -> "🔥 ✨ 🔥"
                    TrickMotionType.SLIDE_GLIDE -> "❄️ 💨 ❄️"
                    TrickMotionType.ROAR_STOMP -> "☀️ 💥 ☀️"
                    else -> "✨ ⭐ ✨"
                }
                Text(
                    text = burstEmoji,
                    fontSize = 16.sp,
                    modifier = Modifier.offset(y = (-24).dp)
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
    val sleepFilter = if (isSleeping) {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.55f) })
    } else null

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = breatheScale
                scaleY = breatheScale
            },
        contentAlignment = Alignment.Center
    ) {
        if (hasRug) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawOval(
                    color = Color(0xFFE3B178).copy(alpha = 0.45f),
                    topLeft = Offset(size.toPx() * 0.1f, size.toPx() * 0.78f),
                    size = Size(size.toPx() * 0.8f, size.toPx() * 0.18f)
                )
            }
        }

        Image(
            painter = painterResource(id = species.drawableRes()),
            contentDescription = species.displayName,
            contentScale = ContentScale.Fit,
            colorFilter = sleepFilter,
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        )

        // Optional accessory badge
        when (equippedGearId) {
            "gear_sprout_hat" -> Text("🌱", fontSize = (size.value * 0.20f).sp, modifier = Modifier.align(Alignment.TopCenter))
            "gear_star_glasses" -> Text("🕶️", fontSize = (size.value * 0.18f).sp, modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp))
            "gear_cozy_scarf" -> Text("🧣", fontSize = (size.value * 0.20f).sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp))
        }

        if (isDeepFocus && !isSleeping) {
            Text("📖", fontSize = (size.value * 0.22f).sp, modifier = Modifier.align(Alignment.BottomEnd))
        }
        if (isSleeping) {
            Text("Zzz", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFBBA8E8), modifier = Modifier.align(Alignment.TopEnd))
        }
    }
}
