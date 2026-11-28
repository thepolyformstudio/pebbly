package com.pebbly.app.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class PebblyColors(
    val canvas: Color,
    val card: Color,
    val cardAlt: Color,
    val ink: Color,
    val mutedText: Color,
    val hairlineBorder: Color,
    val sageMint: Color,
    val honeyAmber: Color,
    val softLavender: Color,
    val goldenMarigold: Color,
    val skyPeriwinkle: Color,
    val isTwilight: Boolean
)

val DaylightColors = PebblyColors(
    canvas = Color(0xFFFAF6F0),
    card = Color(0xFFFFFFFF),
    cardAlt = Color(0xFFF3ECE1),
    ink = Color(0xFF2D2622),
    mutedText = Color(0xFF7A6F66),
    hairlineBorder = Color(0xFFE6DDD0),
    sageMint = Color(0xFF6BBF8E),
    honeyAmber = Color(0xFFF4A259),
    softLavender = Color(0xFF9B8CE8),
    goldenMarigold = Color(0xFFF6C453),
    skyPeriwinkle = Color(0xFF72B4EB),
    isTwilight = false
)

val TwilightColors = PebblyColors(
    canvas = Color(0xFF1C1821),
    card = Color(0xFF27222F),
    cardAlt = Color(0xFF322B3C),
    ink = Color(0xFFF4EFEA),
    mutedText = Color(0xFFB7AEC2),
    hairlineBorder = Color(0xFF3D3548),
    sageMint = Color(0xFF6BBF8E),
    honeyAmber = Color(0xFFF4A259),
    softLavender = Color(0xFF9B8CE8),
    goldenMarigold = Color(0xFFF6C453),
    skyPeriwinkle = Color(0xFF72B4EB),
    isTwilight = true
)

val LocalPebblyColors = staticCompositionLocalOf { DaylightColors }

private val PebblyShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val PebblyTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, lineHeight = 16.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp)
)

@Composable
fun PebblyTheme(
    twilightMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val pebblyColors = if (twilightMode) TwilightColors else DaylightColors
    val materialScheme = if (twilightMode) {
        darkColorScheme(
            primary = pebblyColors.honeyAmber,
            onPrimary = Color(0xFF1C1821),
            secondary = pebblyColors.sageMint,
            onSecondary = Color(0xFF1C1821),
            tertiary = pebblyColors.softLavender,
            background = pebblyColors.canvas,
            onBackground = pebblyColors.ink,
            surface = pebblyColors.card,
            onSurface = pebblyColors.ink,
            surfaceVariant = pebblyColors.cardAlt,
            onSurfaceVariant = pebblyColors.mutedText,
            outline = pebblyColors.hairlineBorder
        )
    } else {
        lightColorScheme(
            primary = pebblyColors.honeyAmber,
            onPrimary = Color.White,
            secondary = pebblyColors.sageMint,
            onSecondary = Color.White,
            tertiary = pebblyColors.softLavender,
            background = pebblyColors.canvas,
            onBackground = pebblyColors.ink,
            surface = pebblyColors.card,
            onSurface = pebblyColors.ink,
            surfaceVariant = pebblyColors.cardAlt,
            onSurfaceVariant = pebblyColors.mutedText,
            outline = pebblyColors.hairlineBorder
        )
    }

    CompositionLocalProvider(LocalPebblyColors provides pebblyColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            shapes = PebblyShapes,
            typography = PebblyTypography,
            content = content
        )
    }
}
