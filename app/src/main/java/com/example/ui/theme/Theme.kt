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

private val GeminiDarkColorScheme = darkColorScheme(
    primary = GeminiBlueDark,
    onPrimary = GeminiOnBlueDark,
    primaryContainer = GeminiBlueContainerDark,
    onPrimaryContainer = GeminiOnBlueContainerDark,
    secondary = GeminiVioletDark,
    onSecondary = GeminiOnVioletDark,
    secondaryContainer = GeminiVioletContainerDark,
    onSecondaryContainer = GeminiOnVioletContainerDark,
    tertiary = GeminiRoseDark,
    onTertiary = Color(0xFF601410),
    background = GeminiDarkBg,
    onBackground = GeminiTextPrimaryDark,
    surface = GeminiDarkSurface,
    onSurface = GeminiTextPrimaryDark,
    surfaceVariant = GeminiDarkSurfaceHigh,
    onSurfaceVariant = GeminiTextSecondaryDark,
    surfaceContainerLow = GeminiDarkSurface,
    surfaceContainer = GeminiDarkSurfaceHigh,
    surfaceContainerHigh = GeminiDarkSurfaceHighest,
    outline = GeminiDarkOutline,
    outlineVariant = GeminiDarkOutlineVariant
)

private val GeminiLightColorScheme = lightColorScheme(
    primary = GeminiBlueLight,
    onPrimary = Color.White,
    primaryContainer = GeminiBlueContainerLight,
    onPrimaryContainer = GeminiOnBlueContainerLight,
    secondary = GeminiVioletLight,
    onSecondary = Color.White,
    secondaryContainer = GeminiVioletContainerLight,
    onSecondaryContainer = GeminiOnVioletContainerLight,
    tertiary = GeminiRoseLight,
    onTertiary = Color.White,
    background = GeminiLightBg,
    onBackground = GeminiTextPrimaryLight,
    surface = GeminiLightSurface,
    onSurface = GeminiTextPrimaryLight,
    surfaceVariant = GeminiLightSurfaceHigh,
    onSurfaceVariant = GeminiTextSecondaryLight,
    surfaceContainerLow = GeminiLightSurface,
    surfaceContainer = GeminiLightSurfaceHigh,
    surfaceContainerHigh = GeminiLightSurfaceHighest,
    outline = GeminiLightOutline,
    outlineVariant = GeminiLightOutlineVariant
)

val PrettyAiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

enum class ThemePreference {
    SYSTEM,
    DARK,
    LIGHT
}

@Composable
fun PrettyAiTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> GeminiDarkColorScheme
        else -> GeminiLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AuraTypography,
        shapes = PrettyAiShapes,
        content = content
    )
}
