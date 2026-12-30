package com.example.passwordvault.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passwordvault.domain.model.AppThemeMode
import com.example.passwordvault.ui.components.CardShape
import com.example.passwordvault.ui.components.GradientButton
import com.example.passwordvault.ui.components.NeonCard
import com.example.passwordvault.ui.components.SectionTitle
import com.example.passwordvault.ui.components.VaultBottomNav
import com.example.passwordvault.ui.components.VaultConfirmDialog
import com.example.passwordvault.ui.components.VaultSwitchRow
import com.example.passwordvault.ui.components.VaultTab
import com.example.passwordvault.ui.components.VaultTextField
import com.example.passwordvault.ui.theme.Cyan400
import com.example.passwordvault.ui.theme.Danger500
import com.example.passwordvault.ui.theme.NeonGradient
import com.example.passwordvault.ui.theme.Space600
import com.example.passwordvault.ui.theme.Space700
import com.example.passwordvault.ui.theme.Space900
import com.example.passwordvault.ui.theme.TextPrimary
import com.example.passwordvault.ui.theme.TextSecondary
import com.example.passwordvault.ui.theme.Warning400

private val AUTO_LOCK_OPTIONS = listOf(
    0 to "立即", 1 to "1 分钟", 5 to "5 分钟", 15 to "15 分钟", 30 to "30 分钟"
)
private val CLIPBOARD_OPTIONS = listOf(30, 60, 120, 300)

@Composable
fun SettingsScreen(
    onSelectTab: (VaultTab) -> Unit,
    onNavigateBackup: () -> Unit,
    onNavigateTrash: () -> Unit,
    onNavigateGenerator: () -> Unit,
    onNavigateAbout: () -> Unit,
    onNavigatePrivacy: () -> Unit,
    onCleared: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometricError = activity?.let { viewModel.biometricAvailabilityError(it) }
    val biometricAvailable = biometricError == null
    var showAutoLockDialog by remember { mutableStateOf(false) }
    var showClipboardDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }
    LaunchedEffect(state.cleared) { if (state.cleared) onCleared() }

    Scaffold(
        containerColor = Space900,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = { VaultBottomNav(VaultTab.SETTINGS, onSelectTab) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(Modifier.height(20.dp))
            Text("设置", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))

            SectionTitle("安全")
            NeonCard {
                SettingsClickRow("修改主密码", "验证旧密码后重新封装数据密钥",
                    onClick = viewModel::openChangePassword)
                androidx.compose.material3.HorizontalDivider(color = Space600)
                // 始终展示入口与不可用原因，避免用户误以为功能缺失
                VaultSwitchRow(
                    title = "生物识别解锁",
                    subtitle = biometricError ?: "指纹或人脸快速解锁（以系统向应用开放的方式为准）",
                    checked = state.settings.biometricEnabled,
                    enabled = biometricAvailable,
                    onCheckedChange = { enabled -> activity?.let { viewModel.toggleBiometric(it, enabled) } }
                )
                androidx.compose.material3.HorizontalDivider(color = Space600)
                SettingsClickRow(
                    "自动锁定",
                    "当前：${AUTO_LOCK_OPTIONS.firstOrNull { it.first == state.settings.autoLockMinutes }?.second ?: "5 分钟"}",
                    onClick = { showAutoLockDialog = true }
                )
                androidx.compose.material3.HorizontalDivider(color = Space600)
                SettingsClickRow(
                    "剪贴板自动清除",
                    "复制后 ${state.settings.clipboardClearSeconds} 秒清除",
                    onClick = { showClipboardDialog = true }
                )
                androidx.compose.material3.HorizontalDivider(color = Space600)
                VaultSwitchRow(
                    title = "密码默认隐藏",
                    subtitle = "关闭后列表将明文显示密码，请谨慎",
                    checked = !state.settings.passwordVisibleDefault,
                    onCheckedChange = { viewModel.setPasswordVisibleDefault(!it) }
                )
            }
            Spacer(Modifier.height(18.dp))

            SectionTitle("数据")
            NeonCard {
                SettingsClickRow("备份与导入", "加密备份 .pvb；支持 Excel / CSV 明文表格一键导入导出", onClick = onNavigateBackup)
                androidx.compose.material3.HorizontalDivider(color = Space600)
                SettingsClickRow("回收站", "恢复或彻底删除已删除条目", onClick = onNavigateTrash)
                androidx.compose.material3.HorizontalDivider(color = Space600)
                SettingsClickRow("清空所有数据", "删除本机全部加密数据与密钥",
                    titleColor = Danger500, onClick = viewModel::openClearAllDialog)
            }
            Spacer(Modifier.height(18.dp))

            SectionTitle("其他")
            NeonCard {
                SettingsClickRow(
                    "外观模式",
                    "当前：${if (state.settings.themeMode == AppThemeMode.DARK) "暗色模式" else "亮色模式"}",
                    onClick = { showThemeDialog = true }
                )
                androidx.compose.material3.HorizontalDivider(color = Space600)
                SettingsClickRow("密码生成规则", "长度与字符类型设置", onClick = onNavigateGenerator)
                androidx.compose.material3.HorizontalDivider(color = Space600)
                SettingsClickRow("隐私与安全", "本地存储与加密说明", onClick = onNavigatePrivacy)
                androidx.compose.material3.HorizontalDivider(color = Space600)
                SettingsClickRow("关于", "版本信息与使用提示", onClick = onNavigateAbout)
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (showAutoLockDialog) {
        ChoiceDialog(
            title = "自动锁定时间",
            options = AUTO_LOCK_OPTIONS.map { (value, label) -> value to label },
            selected = state.settings.autoLockMinutes,
            onSelect = { viewModel.setAutoLockMinutes(it); showAutoLockDialog = false },
            onDismiss = { showAutoLockDialog = false }
        )
    }
    if (showClipboardDialog) {
        ChoiceDialog(
            title = "复制后自动清除剪贴板",
            options = CLIPBOARD_OPTIONS.map { it to "${it} 秒" },
            selected = state.settings.clipboardClearSeconds,
            onSelect = { viewModel.setClipboardSeconds(it); showClipboardDialog = false },
            onDismiss = { showClipboardDialog = false }
        )
    }
    if (showThemeDialog) {
        ChoiceDialog(
            title = "外观模式",
            options = listOf(
                AppThemeMode.DARK to "暗色模式（深空蓝霓虹）",
                AppThemeMode.LIGHT to "亮色模式（浅色清爽）"
            ),
            selected = state.settings.themeMode,
            onSelect = { viewModel.setThemeMode(it); showThemeDialog = false },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (state.showChangePasswordDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissChangePassword,
            containerColor = Space700,
            shape = CardShape,
            title = { Text("修改主密码", color = TextPrimary, fontSize = 18.sp) },
            text = {
                Column {
                    Text("DEK 仅需重新封装，所有条目无需重新加密；旧密码将立即失效。",
                        color = TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(12.dp))
                    VaultTextField(state.oldMasterPassword, viewModel::onOldMasterChange, "当前主密码",
                        isPassword = true)
                    Spacer(Modifier.height(10.dp))
                    VaultTextField(state.newMasterPassword, viewModel::onNewMasterChange, "新主密码（至少 8 位）",
                        isPassword = true)
                    Spacer(Modifier.height(10.dp))
                    VaultTextField(state.confirmMasterPassword, viewModel::onConfirmMasterChange, "确认新主密码",
                        isPassword = true)
                    if (state.error != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(state.error!!, color = Danger500, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmChangeMasterPassword) {
                    Text("确认修改", color = Cyan400)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissChangePassword) {
                    Text("取消", color = TextSecondary)
                }
            }
        )
    }

    if (state.showClearAllDialog) {
        VaultConfirmDialog(
            title = "清空所有数据？",
            message = "将永久删除本机所有账号、分类、回收站条目和加密密钥，无法恢复。建议先导出加密备份。确定继续吗？",
            confirmText = "确认清空",
            loading = state.isBusy,
            onConfirm = viewModel::confirmClearAll,
            onDismiss = viewModel::dismissClearAllDialog
        )
    }
}

@Composable
private fun SettingsClickRow(
    title: String,
    subtitle: String,
    titleColor: Color = TextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = titleColor, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, color = TextSecondary, fontSize = 12.sp)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Cyan400)
    }
}

@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Space700,
        shape = CardShape,
        title = { Text(title, color = TextPrimary, fontSize = 18.sp) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, color = if (value == selected) Cyan400 else TextPrimary,
                            fontSize = 15.sp, modifier = Modifier.weight(1f))
                        if (value == selected) {
                            Text("当前", color = Cyan400, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭", color = Cyan400) } }
    )
}
