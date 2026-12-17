package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ILieLightColorScheme = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = PureWhite,
    primaryContainer = IceBlueContainer,
    onPrimaryContainer = ElectricBlueDark,
    secondary = ElectricBlueLight,
    onSecondary = PureWhite,
    secondaryContainer = SoftBlueTint,
    onSecondaryContainer = DeepNavy,
    tertiary = OnlineGreen,
    onTertiary = PureWhite,
    background = SilverCanvas,
    onBackground = DeepNavy,
    surface = PureWhite,
    onSurface = DeepNavy,
    surfaceVariant = SilverSurfaceVariant,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = SoftBlueTint,
    surfaceContainer = SilverCanvas,
    surfaceContainerHigh = SilverSurfaceVariant,
    outline = SubtleBorder,
    outlineVariant = Color(0xFFCBD5E1),
    error = LikeRed,
    onError = PureWhite
)

private val ILieDarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = PureWhite,
    primaryContainer = Color(0xFF0A2E5C),
    onPrimaryContainer = Color(0xFFCCE4FF),
    secondary = ElectricBlueLight,
    onSecondary = PureWhite,
    secondaryContainer = MidnightSurfaceVariant,
    onSecondaryContainer = OffWhiteText,
    tertiary = OnlineGreen,
    onTertiary = PureWhite,
    background = MidnightBackground,
    onBackground = OffWhiteText,
    surface = MidnightSurface,
    onSurface = OffWhiteText,
    surfaceVariant = MidnightSurfaceVariant,
    onSurfaceVariant = CoolGrayText,
    outline = MidnightBorder,
    outlineVariant = Color(0xFF475569),
    error = LikeRed,
    onError = PureWhite
)

@Composable
fun ILieTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ILieDarkColorScheme else ILieLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = ILieTypography,
        shapes = ILieShapes,
        content = content
    )
}
