package com.tiris.apsms.demo.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = Teal300,
    onPrimary = Color(0xFF003732),
    primaryContainer = Color(0xFF0C4F49),
    onPrimaryContainer = Color(0xFFB7F3EA),
    inversePrimary = Teal600,
    secondary = Amber300,
    onSecondary = Color(0xFF3D2600),
    secondaryContainer = Color(0xFF4E360D),
    onSecondaryContainer = Color(0xFFFFE2B8),
    tertiary = Blue300,
    onTertiary = Color(0xFF0E2A5C),
    tertiaryContainer = Color(0xFF1B3566),
    onTertiaryContainer = Color(0xFFD6E3FF),
    background = Color(0xFF111513),
    onBackground = Color(0xFFE5EAE5),
    surface = Color(0xFF191E1C),
    onSurface = Color(0xFFE5EAE5),
    surfaceVariant = Color(0xFF252B28),
    onSurfaceVariant = Color(0xFFB4BDB6),
    surfaceContainerLowest = Color(0xFF0D110F),
    surfaceContainerLow = Color(0xFF191E1C),
    surfaceContainer = Color(0xFF1F2522),
    surfaceContainerHigh = Color(0xFF292F2C),
    surfaceContainerHighest = Color(0xFF333A36),
    error = Coral300,
    onError = Color(0xFF5F1414),
    errorContainer = Color(0xFF4A1D1D),
    onErrorContainer = Color(0xFFFFDAD5),
    outline = Color(0xFF7F8882),
    outlineVariant = Color(0xFF333A36),
    inverseSurface = Color(0xFFE5EAE5),
    inverseOnSurface = Color(0xFF2A302D),
    scrim = Color(0xFF000000),
)

private val LightColorScheme = lightColorScheme(
    primary = Teal600,
    onPrimary = Color.White,
    primaryContainer = Teal100,
    onPrimaryContainer = Teal900,
    inversePrimary = Teal300,
    secondary = Amber600,
    onSecondary = Color.White,
    secondaryContainer = Amber100,
    onSecondaryContainer = Amber700,
    tertiary = Blue600,
    onTertiary = Color.White,
    tertiaryContainer = Blue100,
    onTertiaryContainer = Blue700,
    background = Color(0xFFF7F5F0),
    onBackground = Color(0xFF1B1F1E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1F1E),
    surfaceVariant = Color(0xFFEDEAE3),
    onSurfaceVariant = Color(0xFF5E6560),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBFAF6),
    surfaceContainer = Color(0xFFF4F2EC),
    surfaceContainerHigh = Color(0xFFEEECE5),
    surfaceContainerHighest = Color(0xFFE8E5DE),
    error = Coral600,
    onError = Color.White,
    errorContainer = Coral100,
    onErrorContainer = Coral900,
    outline = Color(0xFF9AA09A),
    outlineVariant = Color(0xFFE3E0D8),
    inverseSurface = Color(0xFF2E3230),
    inverseOnSurface = Color(0xFFF2F4F0),
    scrim = Color(0xFF000000),
)

@Composable
fun DemoAiSmsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Brand color is fixed by default so the assistant keeps a consistent identity;
    // dynamic color remains available behind an explicit opt-in.
    dynamicColor: Boolean = false,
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
    val accentColors = if (darkTheme) DarkSmsAccentColors else LightSmsAccentColors

    CompositionLocalProvider(LocalSmsAccentColors provides accentColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}
