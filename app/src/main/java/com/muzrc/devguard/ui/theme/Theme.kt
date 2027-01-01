package com.muzrc.devguard.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val AmoledDarkColorScheme = darkColorScheme(
    primary = AccentPrimary,
    onPrimary = AmoledBlack,
    primaryContainer = Color(0xFF0A2430),
    onPrimaryContainer = TextPrimary,
    secondary = SemanticSuccess,
    onSecondary = AmoledBlack,
    secondaryContainer = Color(0xFF0A291C),
    onSecondaryContainer = TextPrimary,
    tertiary = SemanticWarning,
    onTertiary = AmoledBlack,
    tertiaryContainer = Color(0xFF2E2208),
    onTertiaryContainer = TextPrimary,
    background = AmoledBlack,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = SurfaceDark,
    surfaceContainer = SurfaceDark,
    surfaceContainerHigh = SurfaceElevated,
    surfaceContainerHighest = Color(0xFF1F2630),
    outline = OutlineDark,
    outlineVariant = Color(0xFF1C2128),
    error = SemanticDanger,
    onError = AmoledBlack,
    errorContainer = Color(0xFF2E1115),
    onErrorContainer = TextPrimary
)

@Composable
fun DevGuardTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = false
            insetsController.isAppearanceLightNavigationBars = false
        }
    }

    MaterialTheme(
        colorScheme = AmoledDarkColorScheme,
        typography = DevGuardTypography,
        content = content
    )
}
