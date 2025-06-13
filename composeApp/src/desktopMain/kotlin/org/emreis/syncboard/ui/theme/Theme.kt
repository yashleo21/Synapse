package org.emreis.syncboard.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// We are creating a dark-only theme for our "Fusionwave" aesthetic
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
    MaterialTheme(
        colorScheme = FusionwaveColorScheme,
        typography = Typography,
        content = content
    )
}