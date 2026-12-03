package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val BackroomsColorScheme = darkColorScheme(
    primary = SodiumYellow,
    onPrimary = VoidBlack,
    primaryContainer = LiminalSurfaceElevated,
    onPrimaryContainer = FluorescentCream,
    secondary = PartypooperBlue,
    onSecondary = FluorescentCream,
    tertiary = EmergencyCrimson,
    onTertiary = FluorescentCream,
    background = VoidBlack,
    onBackground = FluorescentCream,
    surface = LiminalSurface,
    onSurface = FluorescentCream,
    surfaceVariant = LiminalSurfaceElevated,
    onSurfaceVariant = MutedAmber,
    error = EmergencyCrimson,
    onError = FluorescentCream
)

@Composable
fun BackroomsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BackroomsColorScheme,
        typography = BackroomsTypography,
        content = content
    )
}
