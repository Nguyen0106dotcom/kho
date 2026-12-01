package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ForestGreen,
    onPrimary = Color.White,
    primaryContainer = MintLeafContainer,
    onPrimaryContainer = OnMintLeafContainer,
    secondary = SaffronAmber,
    onSecondary = Color.White,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = OnAmberContainer,
    tertiary = LagoonTeal,
    onTertiary = Color.White,
    tertiaryContainer = TealContainer,
    onTertiaryContainer = OnTealContainer,
    error = CrimsonAlert,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = OnCrimsonContainer,
    background = AlabasterCream,
    onBackground = DeepOliveInk,
    surface = CrispIvory,
    onSurface = DeepOliveInk,
    surfaceVariant = WarmSandSurface,
    onSurfaceVariant = MutedSageText,
    surfaceContainerLowest = CrispIvory,
    surfaceContainerLow = AlabasterCream,
    surfaceContainer = WarmSandSurface,
    surfaceContainerHigh = WarmStoneContainer,
    outline = WarmOutline,
    outlineVariant = SubtleOutline
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkMintPrimary,
    onPrimary = DarkOnMint,
    primaryContainer = DarkMintContainer,
    onPrimaryContainer = MintLeafContainer,
    secondary = DarkAmberSecondary,
    onSecondary = OnAmberContainer,
    secondaryContainer = DarkAmberContainer,
    onSecondaryContainer = AmberContainer,
    tertiary = DarkTealTertiary,
    onTertiary = OnTealContainer,
    tertiaryContainer = DarkTealContainer,
    onTertiaryContainer = TealContainer,
    error = DarkError,
    onError = OnCrimsonContainer,
    errorContainer = DarkErrorContainer,
    onErrorContainer = CrimsonContainer,
    background = DarkPineBg,
    onBackground = DarkOnSurface,
    surface = DarkPineSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkPineSurfaceHigh,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkPineBg,
    surfaceContainerLow = DarkPineSurface,
    surfaceContainer = DarkPineSurfaceHigh,
    surfaceContainerHigh = Color(0xFF2B3930),
    outline = DarkOutline,
    outlineVariant = Color(0xFF26312A)
)

val PantryShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KhoThucPhamTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PantryTypography,
        shapes = PantryShapes,
        content = content
    )
}
