/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.ui.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * The one scheme the app uses: a white page, ink type and the Velocity indigo.
 * It is fixed and never derived from the system night mode, so the app stays
 * light even when the phone is in dark mode.
 */
private val SpartialLightScheme: ColorScheme = lightColorScheme(
    primary = VelocityColors.Indigo,
    onPrimary = Color.White,
    primaryContainer = VelocityColors.IndigoSoft,
    onPrimaryContainer = VelocityColors.Indigo,
    secondary = VelocityColors.IndigoBright,
    onSecondary = Color.White,
    secondaryContainer = VelocityColors.IndigoSoft,
    onSecondaryContainer = VelocityColors.Indigo,
    tertiary = VelocityColors.IndigoBright,
    onTertiary = Color.White,
    background = VelocityColors.Page,
    onBackground = VelocityColors.Ink,
    surface = VelocityColors.Page,
    onSurface = VelocityColors.Ink,
    surfaceVariant = VelocityColors.PageSoft,
    onSurfaceVariant = VelocityColors.InkSoft,
    surfaceContainer = VelocityColors.Page,
    surfaceContainerHigh = VelocityColors.PageSoft,
    surfaceContainerHighest = VelocityColors.PageSoft,
    surfaceContainerLow = VelocityColors.Page,
    surfaceContainerLowest = VelocityColors.Page,
    outline = VelocityColors.InkFaint,
    outlineVariant = VelocityColors.CardLine,
    error = SpartialDanger,
    onError = Color.White,
)

/**
 * Velocity is light-only: the scheme is always [SpartialLightScheme] and the
 * window is never re-tinted by the system dark mode. [darkTheme] stays in the
 * signature only so existing call sites and previews keep compiling; it is
 * ignored on purpose.
 *
 * System bar icons default to white here because the legacy screens still
 * paint their own dark canvas; the light Velocity screens switch the icons
 * themselves with [VelocityLightBars] / [VelocityVioletBars].
 */
@Composable
fun SpartialTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = SpartialLightScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SpartialTypography,
        content = content,
    )
}

/** Convenience for tests and previews. */
internal fun debugColorInt(value: androidx.compose.ui.graphics.Color): Int = value.toArgb()
