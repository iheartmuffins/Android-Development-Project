package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = VenueTealContainer,
    onPrimary = VenueTealDark,
    primaryContainer = VenueEmerald,
    onPrimaryContainer = VenueEmeraldContainer,
    secondary = VenueAmberContainer,
    onSecondary = VenueAmberDark,
    secondaryContainer = VenueAmber,
    onSecondaryContainer = VenueAmberContainer,
    tertiary = VenueEmeraldSoft,
    onTertiary = VenueTealDark,
    tertiaryContainer = VenueTealDark,
    onTertiaryContainer = VenueTealContainer,
    background = Slate900,
    surface = Slate800,
    surfaceVariant = Slate700,
    onBackground = Slate50,
    onSurface = Slate50,
    onSurfaceVariant = Slate300,
    outline = Slate600,
    outlineVariant = Slate700,
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF7F1D1D),
    errorContainer = Color(0xFF991B1B),
    onErrorContainer = StatusErrorContainer
)

private val LightColorScheme = lightColorScheme(
    primary = VenueEmerald,
    onPrimary = Color.White,
    primaryContainer = VenueEmeraldContainer,
    onPrimaryContainer = VenueEmeraldDark,
    secondary = VenueAmber,
    onSecondary = Color.White,
    secondaryContainer = VenueAmberContainer,
    onSecondaryContainer = VenueAmberDark,
    tertiary = VenueTeal,
    onTertiary = Color.White,
    tertiaryContainer = VenueTealContainer,
    onTertiaryContainer = VenueTealDark,
    background = Slate100,
    surface = Color.White,
    surfaceVariant = Slate200,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Slate50,
    surfaceContainer = Slate100,
    surfaceContainerHigh = Slate200,
    surfaceContainerHighest = Slate200,
    onBackground = Slate900,
    onSurface = Slate900,
    onSurfaceVariant = Slate600,
    outline = Slate600,
    outlineVariant = Slate450,
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorContainer,
    onErrorContainer = Color(0xFF991B1B)
)

@Composable
fun VenueOpsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false, // Use our handcrafted brand colors for crisp visual identity
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
