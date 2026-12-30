package com.example.passwordvault.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 语义色板：暗色与亮色共用同一套命名，UI 组件只引用下方别名，
 * 切换主题时由 [LocalVaultPalette] 统一提供对应色值，无需逐个页面改动。
 */
data class VaultPalette(
    val space900: Color,
    val space800: Color,
    val space700: Color,
    val space600: Color,
    val space500: Color,
    val cyan400: Color,
    val blue500: Color,
    val purple500: Color,
    val violet400: Color,
    val mint400: Color,
    val warning400: Color,
    val danger500: Color,
    val dangerGradientEnd: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textDisabled: Color,
    val textOnGradient: Color
)

/** 暗色模式：深空蓝背景 + 霓虹强调色（对应 UI 设计规范 2.1 / 2.2） */
val DarkVaultPalette = VaultPalette(
    space900 = Color(0xFF070B1E),
    space800 = Color(0xFF0B1026),
    space700 = Color(0xFF121A3A),
    space600 = Color(0xFF1B2550),
    space500 = Color(0xFF263263),
    cyan400 = Color(0xFF4CC9F0),
    blue500 = Color(0xFF4361EE),
    purple500 = Color(0xFF7209B7),
    violet400 = Color(0xFFB5179E),
    mint400 = Color(0xFF52E8C4),
    warning400 = Color(0xFFFFD166),
    danger500 = Color(0xFFFF4D6D),
    dangerGradientEnd = Color(0xFFE53962),
    textPrimary = Color(0xFFF5F7FF),
    textSecondary = Color(0xFFB8C0E0),
    textDisabled = Color(0xFF6B759C),
    textOnGradient = Color(0xFFFFFFFF)
)

/** 亮色模式：浅蓝白底 + 加深后的同系青蓝紫，保证文字与按钮对比度 */
val LightVaultPalette = VaultPalette(
    space900 = Color(0xFFF4F7FF),
    space800 = Color(0xFFEAF0FF),
    space700 = Color(0xFFFFFFFF),
    space600 = Color(0xFFDCE4F7),
    space500 = Color(0xFFC7D3EE),
    cyan400 = Color(0xFF0891B2),
    blue500 = Color(0xFF3B5BDB),
    purple500 = Color(0xFF7B2CBF),
    violet400 = Color(0xFFA21CAF),
    mint400 = Color(0xFF0D9488),
    warning400 = Color(0xFFC27803),
    danger500 = Color(0xFFE11D48),
    dangerGradientEnd = Color(0xFFBE123C),
    textPrimary = Color(0xFF101937),
    textSecondary = Color(0xFF4A5878),
    textDisabled = Color(0xFF8793B0),
    textOnGradient = Color(0xFFFFFFFF)
)

val LocalVaultPalette = staticCompositionLocalOf { DarkVaultPalette }

// 背景层级别名
val Space900: Color
    @Composable get() = LocalVaultPalette.current.space900
val Space800: Color
    @Composable get() = LocalVaultPalette.current.space800
val Space700: Color
    @Composable get() = LocalVaultPalette.current.space700
val Space600: Color
    @Composable get() = LocalVaultPalette.current.space600
val Space500: Color
    @Composable get() = LocalVaultPalette.current.space500

// 霓虹强调色别名
val Cyan400: Color
    @Composable get() = LocalVaultPalette.current.cyan400
val Blue500: Color
    @Composable get() = LocalVaultPalette.current.blue500
val Purple500: Color
    @Composable get() = LocalVaultPalette.current.purple500
val Violet400: Color
    @Composable get() = LocalVaultPalette.current.violet400
val Mint400: Color
    @Composable get() = LocalVaultPalette.current.mint400
val Warning400: Color
    @Composable get() = LocalVaultPalette.current.warning400
val Danger500: Color
    @Composable get() = LocalVaultPalette.current.danger500

// 文字别名
val TextPrimary: Color
    @Composable get() = LocalVaultPalette.current.textPrimary
val TextSecondary: Color
    @Composable get() = LocalVaultPalette.current.textSecondary
val TextDisabled: Color
    @Composable get() = LocalVaultPalette.current.textDisabled
val TextOnGradient: Color
    @Composable get() = LocalVaultPalette.current.textOnGradient
