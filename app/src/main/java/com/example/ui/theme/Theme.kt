package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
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

@Immutable
data class NgaoExtendedColors(
    val safe: Color,
    val safeContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val cardBorder: Color,
    val cardSurface: Color,
)

private val LightExtendedColors = NgaoExtendedColors(
    safe = A16SecondaryLight,
    safeContainer = A16SecondaryContainerLight,
    info = A16PrimaryLight,
    infoContainer = A16PrimaryContainerLight,
    warning = A16WarningLight,
    warningContainer = A16WarningContainerLight,
    danger = A16DangerLight,
    dangerContainer = A16DangerContainerLight,
    cardBorder = A16LightOutlineVariant,
    cardSurface = A16LightSurface,
)

private val DarkExtendedColors = NgaoExtendedColors(
    safe = A16SecondaryDark,
    safeContainer = A16SecondaryContainerDark,
    info = A16PrimaryDark,
    infoContainer = A16PrimaryContainerDark,
    warning = A16WarningDark,
    warningContainer = A16WarningContainerDark,
    danger = A16DangerDark,
    dangerContainer = A16DangerContainerDark,
    cardBorder = A16DarkOutlineVariant,
    cardSurface = A16DarkSurfaceLow,
)

val LocalNgaoColors = staticCompositionLocalOf { LightExtendedColors }

private val A16LightColorScheme = lightColorScheme(
    primary = A16PrimaryLight,
    onPrimary = Color.White,
    primaryContainer = A16PrimaryContainerLight,
    onPrimaryContainer = A16OnPrimaryContainerLight,
    secondary = A16SecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = A16SecondaryContainerLight,
    onSecondaryContainer = A16OnSecondaryContainerLight,
    tertiary = A16WarningLight,
    onTertiary = Color.White,
    tertiaryContainer = A16WarningContainerLight,
    onTertiaryContainer = Color(0xFF3E2605),
    error = A16DangerLight,
    onError = Color.White,
    errorContainer = A16DangerContainerLight,
    onErrorContainer = Color(0xFF471217),
    background = A16LightBg,
    onBackground = A16TextPrimaryLight,
    surface = A16LightSurface,
    onSurface = A16TextPrimaryLight,
    surfaceVariant = A16LightSurfaceLow,
    onSurfaceVariant = A16TextSecondaryLight,
    surfaceContainerLowest = A16LightSurface,
    surfaceContainerLow = A16LightSurfaceLow,
    surfaceContainer = A16LightSurfaceContainer,
    surfaceContainerHigh = A16LightSurfaceHigh,
    outline = A16LightOutline,
    outlineVariant = A16LightOutlineVariant,
)

private val A16DarkColorScheme = darkColorScheme(
    primary = A16PrimaryDark,
    onPrimary = A16OnPrimaryDark,
    primaryContainer = A16PrimaryContainerDark,
    onPrimaryContainer = A16PrimaryDark,
    secondary = A16SecondaryDark,
    onSecondary = A16OnSecondaryDark,
    secondaryContainer = A16SecondaryContainerDark,
    onSecondaryContainer = A16SecondaryDark,
    tertiary = A16WarningDark,
    onTertiary = Color(0xFF352408),
    tertiaryContainer = A16WarningContainerDark,
    onTertiaryContainer = A16WarningDark,
    error = A16DangerDark,
    onError = Color(0xFF421217),
    errorContainer = A16DangerContainerDark,
    onErrorContainer = A16DangerDark,
    background = A16DarkBg,
    onBackground = A16TextPrimaryDark,
    surface = A16DarkSurface,
    onSurface = A16TextPrimaryDark,
    surfaceVariant = A16DarkSurfaceLow,
    onSurfaceVariant = A16TextSecondaryDark,
    surfaceContainerLowest = A16DarkBg,
    surfaceContainerLow = A16DarkSurfaceLow,
    surfaceContainer = A16DarkSurfaceContainer,
    surfaceContainerHigh = A16DarkSurfaceHigh,
    outline = A16DarkOutline,
    outlineVariant = A16DarkOutlineVariant,
)

@Composable
fun NgaoGuardTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> A16DarkColorScheme
        else -> A16LightColorScheme
    }

    val extendedColors = if (darkTheme) {
        DarkExtendedColors.copy(
            info = colorScheme.primary,
            infoContainer = colorScheme.primaryContainer,
            cardSurface = colorScheme.surfaceContainerLow,
            cardBorder = colorScheme.outlineVariant,
        )
    } else {
        LightExtendedColors.copy(
            info = colorScheme.primary,
            infoContainer = colorScheme.primaryContainer,
            cardSurface = colorScheme.surfaceContainerLow,
            cardBorder = colorScheme.outlineVariant,
        )
    }

    CompositionLocalProvider(LocalNgaoColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    NgaoGuardTheme(darkTheme = darkTheme, content = content)
}
