package com.clearvoice.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ClearVoiceColorScheme = darkColorScheme(
    primary = SignalTeal,
    onPrimary = OceanDeep,
    secondary = Mist,
    onSecondary = OceanDeep,
    background = OceanDeep,
    onBackground = Foam,
    surface = OceanMid,
    onSurface = Foam,
    error = AlertCoral,
    onError = Foam,
)

@Composable
fun ClearVoiceTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ClearVoiceColorScheme,
        typography = ClearVoiceTypography,
        content = content,
    )
}
