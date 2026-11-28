package com.saura.madhav.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val MadhavDarkColorScheme = darkColorScheme(
    primary = MadhavGold,
    onPrimary = MadhavDark,

    secondary = MadhavOrange,
    onSecondary = MadhavDark,

    tertiary = MadhavRed,
    onTertiary = MadhavText,

    background = MadhavBackground,
    onBackground = MadhavText,

    surface = MadhavSurface,
    onSurface = MadhavText,

    surfaceVariant = MadhavDark,
    onSurfaceVariant = MadhavTextSecondary,

    outline = MadhavGoldDark
)

private val MadhavLightColorScheme = lightColorScheme(
    primary = MadhavGoldDark,
    onPrimary = MadhavText,

    secondary = MadhavOrangeDark,
    onSecondary = MadhavText,

    tertiary = MadhavRed,
    onTertiary = MadhavText,

    background = MadhavText,
    onBackground = MadhavDark,

    surface = MadhavText,
    onSurface = MadhavDark
)

@Composable
fun MadhavTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        MadhavDarkColorScheme
    } else {
        MadhavLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}