package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = NothingWhite,
    onPrimary = NothingBlack,
    secondary = NothingDarkTextSecondary,
    onSecondary = NothingWhite,
    background = NothingBlack,
    onBackground = NothingWhite,
    surface = NothingDarkSurface,
    onSurface = NothingWhite,
    surfaceVariant = NothingDarkCard,
    onSurfaceVariant = NothingWhite,
    outline = NothingDarkBorder,
    error = NothingRed,
    onError = NothingWhite
)

private val LightColorScheme = lightColorScheme(
    primary = NothingBlack,
    onPrimary = NothingWhite,
    secondary = NothingLightTextSecondary,
    onSecondary = NothingBlack,
    background = NothingLightSurface,
    onBackground = NothingBlack,
    surface = NothingLightCard,
    onSurface = NothingBlack,
    surfaceVariant = NothingLightCard,
    onSurfaceVariant = NothingBlack,
    outline = NothingLightBorder,
    error = NothingRed,
    onError = NothingWhite
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
