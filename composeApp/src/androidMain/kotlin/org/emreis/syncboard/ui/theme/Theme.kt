package org.emreis.syncboard.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val FusionwaveColorScheme = darkColorScheme(
    primary = NeonPink,
    secondary = CyanGlow,
    background = DeepSpace,
    surface = LightCharcoal,
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onBackground = SoftText,
    onSurface = SoftText
)

@Composable
fun ProjectFusionTheme(
    content: @Composable () -> Unit
) {
    val colorScheme = FusionwaveColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}