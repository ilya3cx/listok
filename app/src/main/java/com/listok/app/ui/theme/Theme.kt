package com.listok.app.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColors = darkColorScheme(
    primary = Lime,
    onPrimary = LimeInk,
    primaryContainer = LimeMuted,
    onPrimaryContainer = Lime,
    secondary = PeachSoft,
    onSecondary = PeachInk,
    secondaryContainer = PeachInk,
    onSecondaryContainer = PeachSoft,
    tertiary = Peach,
    onTertiary = PeachInk,
    tertiaryContainer = PeachInk,
    onTertiaryContainer = PeachSoft,
    background = Ink,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceDarkHigh,
    onSurfaceVariant = TextSecondary,
    outline = BorderDark,
    outlineVariant = BorderDark,
    inverseSurface = SurfaceDarkHigh,
    inverseOnSurface = TextPrimary,
    inversePrimary = Lime,
)

private val LightColors = lightColorScheme(
    primary = Green,
    onPrimary = MilkySurface,
    primaryContainer = GreenContainer,
    onPrimaryContainer = Forest,
    secondary = Honey,
    onSecondary = Forest,
    secondaryContainer = HoneySoft,
    onSecondaryContainer = Forest,
    tertiary = Terracotta,
    onTertiary = MilkySurface,
    tertiaryContainer = TerracottaSoft,
    onTertiaryContainer = Terracotta,
    background = Milky,
    onBackground = Forest,
    surface = MilkySurface,
    onSurface = Forest,
    surfaceVariant = Sage,
    onSurfaceVariant = ForestSoft,
    outline = SageDeep,
    outlineVariant = Sage,
)

@Composable
fun ListokTheme(
    darkTheme: Boolean = true,
    accent: AccentOption = AccentOptions.first(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) {
        DarkColors.copy(
            primary = accent.color,
            onPrimary = accent.onAccent,
            primaryContainer = accent.container,
            onPrimaryContainer = accent.color,
            inversePrimary = accent.color,
            background = accent.background,
            surface = accent.surface,
            surfaceVariant = accent.surfaceHigh,
            outline = accent.border,
            outlineVariant = accent.border,
            inverseSurface = accent.surfaceHigh,
        )
    } else {
        LightColors.copy(
            primary = accent.color,
            primaryContainer = accent.container,
            onPrimaryContainer = accent.color,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ListokTypography,
        shapes = ListokShapes,
        content = content,
    )
}
