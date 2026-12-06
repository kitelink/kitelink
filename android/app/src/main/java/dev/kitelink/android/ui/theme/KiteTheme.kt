package dev.kitelink.android.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class KiteSemanticColors(
    val latencyFast: Color,
    val latencyMedium: Color,
    val latencySlow: Color,
    val connectedDot: Color,
)

val LocalKiteColors = staticCompositionLocalOf {
    KiteSemanticColors(
        latencyFast = Color(0xFF34D399),
        latencyMedium = Color(0xFFFBBF24),
        latencySlow = Color(0xFFF87171),
        connectedDot = Color(0xFF34D399),
    )
}

private val FallbackDarkColors = darkColorScheme(
    primary = Color(0xFF828AFC),
    onPrimary = Color(0xFF0E134A),
    primaryContainer = Color(0xFF282E73),
    onPrimaryContainer = Color(0xFFDEE0FF),
    secondary = Color(0xFFC2C4DD),
    onSecondary = Color(0xFF2B2E43),
    secondaryContainer = Color(0xFF42455A),
    onSecondaryContainer = Color(0xFFDFE1F9),
    surface = Color(0xFF111218),
    onSurface = Color(0xFFE3E2EA),
    onSurfaceVariant = Color(0xFFC5C6D0),
)

private val FallbackLightColors = lightColorScheme(
    primary = Color(0xFF6D74F4),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE1E2FF),
    onPrimaryContainer = Color(0xFF0A115A),
    secondary = Color(0xFF5A5D72),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDFE1F9),
    onSecondaryContainer = Color(0xFF171A2C),
    surface = Color(0xFFFAF8FF),
    onSurface = Color(0xFF1A1B21),
    onSurfaceVariant = Color(0xFF46464F),
)

private val KiteShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val KiteTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.25).sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp,
    ),
)

@Composable
fun KiteLinkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && darkTheme -> dynamicDarkColorScheme(context)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !darkTheme -> dynamicLightColorScheme(context)
        darkTheme -> FallbackDarkColors
        else -> FallbackLightColors
    }

    val semantic = if (darkTheme) {
        KiteSemanticColors(
            latencyFast = Color(0xFF4ADE80),
            latencyMedium = Color(0xFFFBBF24),
            latencySlow = Color(0xFFF87171),
            connectedDot = Color(0xFF4ADE80),
        )
    } else {
        KiteSemanticColors(
            latencyFast = Color(0xFF0F766E),
            latencyMedium = Color(0xFFB45309),
            latencySlow = Color(0xFFDC2626),
            connectedDot = Color(0xFF0F766E),
        )
    }

    CompositionLocalProvider(LocalKiteColors provides semantic) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = KiteShapes,
            typography = KiteTypography,
            content = content,
        )
    }
}
