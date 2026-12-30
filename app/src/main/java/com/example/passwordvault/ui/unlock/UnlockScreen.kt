package com.example.passwordvault.ui.unlock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passwordvault.ui.components.GradientButton
import com.example.passwordvault.ui.components.RobotMascot
import com.example.passwordvault.ui.components.VaultTextField
import com.example.passwordvault.ui.theme.Cyan400
import com.example.passwordvault.ui.theme.Danger500
import com.example.passwordvault.ui.theme.Mint400
import com.example.passwordvault.ui.theme.NeonGradient
import com.example.passwordvault.ui.theme.Space800
import com.example.passwordvault.ui.theme.Space900
import com.example.passwordvault.ui.theme.TextPrimary
import com.example.passwordvault.ui.theme.TextSecondary
import com.example.passwordvault.ui.theme.Warning400

@Composable
fun UnlockScreen(
    activity: FragmentActivity,
    viewModel: UnlockViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.refreshInitializationState()
        viewModel.refreshBiometricHint(activity)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Space900, Space800, Space900)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
            // 不使用 Arrangement.Center：小屏内容超出时可正常滚动，避免顶部被裁切
        ) {
            RobotMascot(size = 175.dp, happy = state.error == null)
            Spacer(Modifier.height(12.dp))
            Text("密码保险箱", color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("本地加密 · 安全存储", color = Cyan400, fontSize = 14.sp)
            Spacer(Modifier.height(32.dp))

            Text(
                text = if (state.isSetup) "设置主密码" else "解锁保险箱",
                color = TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(20.dp))

            VaultTextField(
                value = state.password,
                onValueChange = viewModel::onPasswordChange,
                label = if (state.isSetup) "设置密码（至少 8 位）" else "主密码",
                isPassword = true,
                passwordVisible = state.passwordVisible,
                onTogglePassword = viewModel::togglePasswordVisible
            )
            Spacer(Modifier.height(14.dp))

            if (state.isSetup) {
                VaultTextField(
                    value = state.confirmPassword,
                    onValueChange = viewModel::onConfirmChange,
                    label = "确认主密码",
                    isPassword = true,
                    passwordVisible = state.confirmVisible,
                    onTogglePassword = viewModel::toggleConfirmVisible
                )
                Spacer(Modifier.height(16.dp))
                StrengthBar(state.strengthLevel)
                Spacer(Modifier.height(16.dp))
            }

            if (state.error != null) {
                Text(
                    text = state.error!!,
                    color = Danger500,
                    fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth().padding(start = 8.dp)
                )
                Spacer(Modifier.height(12.dp))
            }

            GradientButton(
                text = if (state.isSetup) "创建保险箱" else "解锁",
                onClick = viewModel::submit,
                loading = state.isBusy,
                brush = NeonGradient,
                height = 54.dp
            )

            if (!state.isSetup && state.biometricEnabled) {
                Spacer(Modifier.height(14.dp))
                IconButton(
                    onClick = { viewModel.authenticateBiometric(activity) },
                    modifier = Modifier.size(64.dp)
                ) {
                    Icon(
                        Icons.Filled.Fingerprint,
                        contentDescription = "使用生物识别解锁",
                        tint = Cyan400,
                        modifier = Modifier.size(40.dp)
                    )
                }
                Text("指纹 / 人脸解锁", color = TextSecondary, fontSize = 12.sp)
            }

            if (state.biometricHint != null) {
                Spacer(Modifier.height(12.dp))
                Text(state.biometricHint!!, color = Cyan400, fontSize = 12.sp, textAlign = TextAlign.Center)
            }

            Spacer(Modifier.height(28.dp))
            Text(
                text = "忘记主密码后无法找回\n数据仅保存在本机，不会上传网络",
                color = TextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )
        }
    }
}

@Composable
private fun StrengthBar(level: Int) {
    val colors = listOf(Danger500, Warning400, Warning400, Mint400, Cyan400)
    Column(Modifier.fillMaxWidth()) {
        Text("密码强度", color = TextSecondary, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(5) { index ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .background(
                            color = if (index < level) colors[index] else com.example.passwordvault.ui.theme.Space500,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp)
                        )
                )
            }
        }
    }
}
