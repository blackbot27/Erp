package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Cyan400,
    onPrimary = Navy950,
    primaryContainer = Navy700,
    onPrimaryContainer = Color.White,
    secondary = Cyan500,
    onSecondary = Navy950,
    secondaryContainer = Navy800,
    onSecondaryContainer = Slate100,
    tertiary = Emerald600,
    onTertiary = Color.White,
    background = Navy950,
    onBackground = Slate50,
    surface = Navy900,
    onSurface = Slate50,
    surfaceVariant = Navy800,
    onSurfaceVariant = Slate200,
    outline = Navy700,
    error = Crimson600,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = Navy900,
    onPrimary = Color.White,
    primaryContainer = Slate200,
    onPrimaryContainer = Navy900,
    secondary = Cyan500,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Cyan900,
    tertiary = Emerald600,
    onTertiary = Color.White,
    background = Slate50,
    onBackground = Navy900,
    surface = Color.White,
    onSurface = Navy900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate700,
    outline = Slate200,
    error = Crimson600,
    onError = Color.White
)

@Composable
fun MerchaiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = MerchaiTypography,
        content = content
    )
}
