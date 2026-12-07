package com.shellyble.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ShellyDarkColorScheme = darkColorScheme(
    primary = ShellyCyan,
    onPrimary = OnShellyCyan,
    primaryContainer = ShellyCyanContainer,
    onPrimaryContainer = OnShellyCyanContainer,
    secondary = ConnectedEmerald,
    onSecondary = OnShellyCyan,
    secondaryContainer = ConnectedEmeraldContainer,
    onSecondaryContainer = OnConnectedEmeraldContainer,
    tertiary = RelayAmber,
    onTertiary = OnShellyCyan,
    tertiaryContainer = RelayAmberContainer,
    onTertiaryContainer = OnRelayAmberContainer,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = SlateOutline,
    error = ErrorCoral,
    errorContainer = ErrorCoralContainer,
    onErrorContainer = OnErrorCoralContainer,
)

private val ShellyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

@Composable
fun ShellyBleTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ShellyDarkColorScheme,
        typography = ShellyTypography,
        shapes = ShellyShapes,
        content = content,
    )
}
