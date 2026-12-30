package com.example.passwordvault.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import com.example.passwordvault.domain.model.AppThemeMode

/** 主按钮青蓝紫渐变：linear-gradient(135deg, #4CC9F0 0%, #4361EE 55%, #7209B7 100%) */
val NeonGradient: Brush
    @Composable get() = Brush.linearGradient(colors = listOf(Cyan400, Blue500, Purple500))

val NeonGradientHorizontal: Brush
    @Composable get() = Brush.horizontalGradient(colors = listOf(Cyan400, Blue500, Violet400))

val DangerGradient: Brush
    @Composable get() = Brush.horizontalGradient(
        colors = listOf(Danger500, LocalVaultPalette.current.dangerGradientEnd)
    )

val MintGradient: Brush
    @Composable get() = Brush.horizontalGradient(colors = listOf(Cyan400, Mint400))

private val DarkVaultColorScheme = darkColorScheme(
    primary = DarkVaultPalette.cyan400,
    onPrimary = DarkVaultPalette.textOnGradient,
    secondary = DarkVaultPalette.blue500,
    onSecondary = DarkVaultPalette.textOnGradient,
    tertiary = DarkVaultPalette.mint400,
    background = DarkVaultPalette.space800,
    onBackground = DarkVaultPalette.textPrimary,
    surface = DarkVaultPalette.space700,
    onSurface = DarkVaultPalette.textPrimary,
    surfaceVariant = DarkVaultPalette.space600,
    onSurfaceVariant = DarkVaultPalette.textSecondary,
    outline = DarkVaultPalette.space500,
    error = DarkVaultPalette.danger500,
    onError = DarkVaultPalette.textOnGradient
)

private val LightVaultColorScheme = lightColorScheme(
    primary = LightVaultPalette.cyan400,
    onPrimary = LightVaultPalette.textOnGradient,
    secondary = LightVaultPalette.blue500,
    onSecondary = LightVaultPalette.textOnGradient,
    tertiary = LightVaultPalette.mint400,
    background = LightVaultPalette.space900,
    onBackground = LightVaultPalette.textPrimary,
    surface = LightVaultPalette.space700,
    onSurface = LightVaultPalette.textPrimary,
    surfaceVariant = LightVaultPalette.space600,
    onSurfaceVariant = LightVaultPalette.textSecondary,
    outline = LightVaultPalette.space500,
    error = LightVaultPalette.danger500,
    onError = LightVaultPalette.textOnGradient
)

@Composable
fun PasswordVaultTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val palette = when (themeMode) {
        AppThemeMode.DARK -> DarkVaultPalette
        AppThemeMode.LIGHT -> LightVaultPalette
    }
    val colorScheme = when (themeMode) {
        AppThemeMode.DARK -> DarkVaultColorScheme
        AppThemeMode.LIGHT -> LightVaultColorScheme
    }
    CompositionLocalProvider(LocalVaultPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VaultTypography,
            content = content
        )
    }
}
