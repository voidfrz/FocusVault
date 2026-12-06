package com.focusvault.wallet.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val FocusVaultDarkColorScheme = darkColorScheme(
    primary = EmeraldAccent,
    onPrimary = ObsidianBg,
    primaryContainer = EmeraldSoft,
    onPrimaryContainer = CrispWhite,
    secondary = ElectricBlue,
    onSecondary = CrispWhite,
    secondaryContainer = ElectricBlueSoft,
    onSecondaryContainer = CrispWhite,
    tertiary = AmberGold,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = CrispWhite,
    surface = CharcoalSurface,
    onSurface = CrispWhite,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = SlateMuted,
    outline = SlateBorder,
    error = CrimsonAlert,
    onError = CrispWhite,
    errorContainer = CrimsonSoft,
    onErrorContainer = CrispWhite
)

@Composable
fun FocusVaultTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FocusVaultDarkColorScheme,
        typography = FocusVaultTypography,
        content = content
    )
}
