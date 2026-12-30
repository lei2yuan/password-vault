package com.example.passwordvault.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** 字号与字重遵循 UI 设计规范第 3 节，密码内容使用等宽字体；颜色随明暗主题切换 */
val VaultTypography: Typography
    @Composable get() = Typography(
        displaySmall = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, color = TextPrimary),
        headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TextPrimary),
        headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary),
        titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary),
        titleMedium = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary),
        bodyLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal, color = TextPrimary),
        bodyMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, color = TextPrimary),
        bodySmall = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, color = TextSecondary),
        labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary),
        labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextSecondary),
        labelSmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, color = TextSecondary)
    )

val PasswordMonospace = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 17.sp,
    fontWeight = FontWeight.Medium
)
