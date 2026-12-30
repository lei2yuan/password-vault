package com.example.passwordvault.ui.theme

import com.example.passwordvault.domain.model.AppThemeMode
import com.example.passwordvault.domain.model.VaultSettings
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** 明暗主题色板回归：保证两套色板对比度清晰、默认仍为原深空蓝设计 */
class VaultPaletteTest {

    private fun luminance(color: androidx.compose.ui.graphics.Color): Float =
        0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue

    @Test
    fun lightPalette_isBrighterThanDarkPalette() {
        assertThat(luminance(LightVaultPalette.space900))
            .isGreaterThan(luminance(DarkVaultPalette.space900))
        assertThat(luminance(LightVaultPalette.space700))
            .isGreaterThan(luminance(DarkVaultPalette.space700))
        assertThat(luminance(LightVaultPalette.textPrimary))
            .isLessThan(luminance(LightVaultPalette.space700))
        assertThat(luminance(DarkVaultPalette.textPrimary))
            .isGreaterThan(luminance(DarkVaultPalette.space700))
    }

    @Test
    fun darkPalette_preservesOriginalDesignColors() {
        assertThat(DarkVaultPalette.space900.hex()).isEqualTo("FF070B1E")
        assertThat(DarkVaultPalette.cyan400.hex()).isEqualTo("FF4CC9F0")
        assertThat(DarkVaultPalette.textPrimary.hex()).isEqualTo("FFF5F7FF")
        assertThat(VaultSettings().themeMode).isEqualTo(AppThemeMode.DARK)
    }

    @Test
    fun bothPalettes_haveDistinctAccentAndTextColors() {
        assertThat(LightVaultPalette.cyan400).isNotEqualTo(DarkVaultPalette.cyan400)
        assertThat(LightVaultPalette.textPrimary).isNotEqualTo(DarkVaultPalette.textPrimary)
        assertThat(LightVaultPalette.textSecondary).isNotEqualTo(LightVaultPalette.space700)
        assertThat(LightVaultPalette.danger500).isNotEqualTo(LightVaultPalette.space700)
    }

    private fun androidx.compose.ui.graphics.Color.hex(): String {
        fun ch(v: Float) = kotlin.math.round(v * 255).toInt()
        return "%08X".format(ch(alpha).shl(24) or ch(red).shl(16) or ch(green).shl(8) or ch(blue))
    }
}
