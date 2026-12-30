package com.example.passwordvault.ui.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passwordvault.domain.model.ImportMode
import com.example.passwordvault.ui.components.CardShape
import com.example.passwordvault.ui.components.DangerButton
import com.example.passwordvault.ui.components.GradientButton
import com.example.passwordvault.ui.components.NeonCard
import com.example.passwordvault.ui.components.SectionTitle
import com.example.passwordvault.ui.components.SecondaryButton
import com.example.passwordvault.ui.components.VaultConfirmDialog
import com.example.passwordvault.ui.components.VaultTextField
import com.example.passwordvault.ui.components.VaultTopBar
import com.example.passwordvault.ui.theme.Cyan400
import com.example.passwordvault.ui.theme.Danger500
import com.example.passwordvault.ui.theme.NeonGradient
import com.example.passwordvault.ui.theme.Space700
import com.example.passwordvault.ui.theme.Space900
import com.example.passwordvault.ui.theme.Space600
import com.example.passwordvault.ui.theme.TextPrimary
import com.example.passwordvault.ui.theme.TextSecondary
import com.example.passwordvault.ui.theme.Warning400
import com.example.passwordvault.util.DateTimeUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupScreen(
    onBack: () -> Unit,
    viewModel: BackupViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showPlainExportConfirm by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ExportFormat.ENCRYPTED.mimeType)
    ) { uri -> if (uri != null) viewModel.exportTo(uri) }

    val xlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ExportFormat.XLSX.mimeType)
    ) { uri -> if (uri != null) viewModel.exportPlainTo(uri, ExportFormat.XLSX) }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ExportFormat.CSV.mimeType)
    ) { uri -> if (uri != null) viewModel.exportPlainTo(uri, ExportFormat.CSV) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.inspectSelectedFile(uri) }

    val templateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ExportFormat.XLSX.mimeType)
    ) { uri -> if (uri != null) viewModel.writeImportTemplate(uri) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        containerColor = Space900,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { VaultTopBar("备份与导入", onBack) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(Modifier.height(12.dp))
            NeonCard(highlight = true) {
                Text("数据导出与一键导入", color = Cyan400, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "推荐使用“加密备份 .pvb”：文件使用备份密码经 PBKDF2 派生密钥后 AES-GCM 加密，不含任何明文。" +
                        "如需用 Excel / WPS 查看或迁移，也可导出 .xlsx / .csv 明文表格；导入支持加密备份与明文表格（自动识别）。",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 20.sp
                )
            }
            Spacer(Modifier.height(18.dp))

            // ---------------- 导出 ----------------
            SectionTitle("导出")
            NeonCard {
                Text("导出格式", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                ExportFormat.entries.forEach { format ->
                    ExportFormatRow(
                        format = format,
                        selected = state.exportFormat == format,
                        onClick = { viewModel.selectExportFormat(format) }
                    )
                }
                Spacer(Modifier.height(8.dp))

                if (state.exportFormat == ExportFormat.ENCRYPTED) {
                    VaultTextField(
                        state.exportPassword, viewModel::onExportPasswordChange,
                        "设置备份密码（至少 8 位）", isPassword = true,
                        passwordVisible = state.exportPasswordVisible,
                        onTogglePassword = viewModel::toggleExportPasswordVisible
                    )
                    Spacer(Modifier.height(12.dp))
                    VaultTextField(
                        state.confirmPassword, viewModel::onConfirmPasswordChange,
                        "确认备份密码", isPassword = true,
                        passwordVisible = state.exportPasswordVisible,
                        onTogglePassword = viewModel::toggleExportPasswordVisible
                    )
                    Spacer(Modifier.height(16.dp))
                    GradientButton(
                        text = "导出加密备份",
                        brush = NeonGradient,
                        loading = state.isBusy,
                        onClick = {
                            if (viewModel.validateEncryptedExport()) {
                                exportLauncher.launch("password-vault-backup-${timeStamp()}.pvb")
                            }
                        }
                    )
                } else {
                    Text(
                        "明文导出提醒：${state.exportFormat.label} 中的网站名称、网址、账号、密码、备注全部为可读明文，" +
                            "任何拿到文件的人都能直接查看。导出前会再次确认；请勿长期保存、上传网盘共享或通过聊天工具随意发送。",
                        color = Warning400, fontSize = 13.sp, lineHeight = 20.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    GradientButton(
                        text = "导出${state.exportFormat.label}",
                        brush = NeonGradient,
                        loading = state.isBusy,
                        onClick = { showPlainExportConfirm = true }
                    )
                }
            }
            Spacer(Modifier.height(18.dp))

            // ---------------- 导入 ----------------
            SectionTitle("导入")
            NeonCard {
                Text(
                    "支持两种文件，自动识别：\n" +
                        "• 加密备份 .pvb：需在下方输入备份密码，校验通过后可选择合并或覆盖导入；\n" +
                        "• 明文表格 .xlsx / .csv / .txt：无需密码，一键导入并自动加密存入库中，重复账号自动跳过。",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 20.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "明文表格列名（第一行表头）：网站名称、网址、账号、密码、备注、分类、收藏。也兼容 Chrome / Edge 导出的密码 CSV（name, url, username, password, note）以及带“网站/账号/密码”等常见中文表头；没有表头时默认按“网站名称, 账号, 密码, 备注”四列读取。",
                    color = TextSecondary, fontSize = 12.sp, lineHeight = 18.sp
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "第一次导入建议先下载模板：模板已放好正确表头，并附带「填写说明」工作表（含必填项、示例与注意事项），按列填完再导入，避免表头写错或漏列。",
                    color = Cyan400.copy(alpha = 0.9f), fontSize = 12.sp, lineHeight = 18.sp
                )
                Spacer(Modifier.height(10.dp))
                SecondaryButton(
                    text = "下载导入模板（.xlsx）",
                    enabled = !state.isBusy,
                    onClick = { templateLauncher.launch("密码记录-导入模板.xlsx") }
                )
                Spacer(Modifier.height(14.dp))
                VaultTextField(
                    state.importPassword, viewModel::onImportPasswordChange,
                    "备份密码（仅 .pvb 加密备份需要，明文表格留空即可）", isPassword = true,
                    passwordVisible = state.importPasswordVisible,
                    onTogglePassword = viewModel::toggleImportPasswordVisible
                )
                Spacer(Modifier.height(16.dp))
                SecondaryButton(
                    text = "选择文件导入（.pvb / .xlsx / .csv）",
                    enabled = !state.isBusy,
                    onClick = { importLauncher.launch(arrayOf("*/*")) }
                )
            }

            if (state.error != null) {
                Spacer(Modifier.height(14.dp))
                Text(state.error!!, color = Danger500, fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "安全提示：加密备份请勿与备份密码存放在同一公开位置；导入失败不会破坏现有数据。使用完明文表格后建议立即删除。",
                color = Warning400, fontSize = 12.sp, lineHeight = 18.sp
            )
            Spacer(Modifier.height(32.dp))
        }
    }

    // 明文导出二次确认
    if (showPlainExportConfirm) {
        VaultConfirmDialog(
            title = "导出明文表格？",
            message = "即将导出的 ${state.exportFormat.label} 中，账号、密码、备注均为明文，任何获得该文件的人都可以直接阅读。请确认设备与环境安全，并在使用后及时删除文件。",
            confirmText = "我已知晓，继续导出",
            onConfirm = {
                showPlainExportConfirm = false
                val stamp = timeStamp()
                when (state.exportFormat) {
                    ExportFormat.XLSX -> xlsxLauncher.launch("password-vault-账号清单-$stamp.xlsx")
                    ExportFormat.CSV -> csvLauncher.launch("password-vault-账号清单-$stamp.csv")
                    ExportFormat.ENCRYPTED -> Unit
                }
            },
            onDismiss = { showPlainExportConfirm = false }
        )
    }

    // 加密备份校验成功后的导入方式选择
    state.pendingSummary?.let { summary ->
        AlertDialog(
            onDismissRequest = viewModel::dismissModeDialog,
            containerColor = Space700,
            shape = CardShape,
            title = { Text("备份校验成功", color = TextPrimary, fontSize = 18.sp) },
            text = {
                Column {
                    Text("导出时间：${DateTimeUtils.format(summary.exportedAt)}", color = TextSecondary, fontSize = 14.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("账号条目：${summary.entryCount} 条", color = TextPrimary, fontSize = 14.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("分类数量：${summary.categoryCount} 个", color = TextPrimary, fontSize = 14.sp)
                    Spacer(Modifier.height(14.dp))
                    Text("请选择导入方式", color = Cyan400, fontSize = 13.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmImport(ImportMode.MERGE) }) {
                    Text("合并导入", color = Cyan400)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::requestReplaceImport) {
                    Text("覆盖导入", color = Danger500)
                }
            }
        )
    }

    if (state.showReplaceConfirm) {
        VaultConfirmDialog(
            title = "确认覆盖现有数据？",
            message = "覆盖导入会清除当前设备上所有账号与分类，并用备份内容替换，此操作不可撤销。建议先导出当前备份。",
            confirmText = "确认覆盖",
            onConfirm = { viewModel.confirmImport(ImportMode.REPLACE) },
            onDismiss = viewModel::dismissReplaceConfirm
        )
    }

    // 明文表格导入预览确认
    state.plainImportPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = viewModel::dismissPlainImport,
            containerColor = Space700,
            shape = CardShape,
            title = { Text("确认导入明文表格", color = TextPrimary, fontSize = 18.sp) },
            text = {
                Column {
                    Text("读取数据行：${preview.totalRows} 行", color = TextSecondary, fontSize = 14.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("可导入：${preview.importableCount} 条", color = TextPrimary, fontSize = 14.sp)
                    if (preview.duplicateCount > 0) {
                        Spacer(Modifier.height(4.dp))
                        Text("重复跳过：${preview.duplicateCount} 条（网站名称、账号、密码完全相同）", color = TextSecondary, fontSize = 13.sp)
                    }
                    if (preview.ignoredCount > 0) {
                        Spacer(Modifier.height(4.dp))
                        Text("无效跳过：${preview.ignoredCount} 行（缺少账号/密码或字段超长）", color = TextSecondary, fontSize = 13.sp)
                    }
                    if (preview.newCategoryNames.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text("将新建分类：${preview.newCategoryNames.joinToString("、")}", color = TextSecondary, fontSize = 13.sp)
                    }
                    if (preview.sampleTitles.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("示例：${preview.sampleTitles.joinToString("、")}${if (preview.importableCount > preview.sampleTitles.size) " 等" else ""}",
                            color = TextSecondary, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("导入后的数据会立即用本机密钥加密存储，明文文件不会被复制或保留。", color = Cyan400, fontSize = 12.sp, lineHeight = 18.sp)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.confirmPlainImport() },
                    enabled = preview.importableCount > 0 && !state.isBusy
                ) {
                    Text("确认导入", color = if (preview.importableCount > 0) Cyan400 else TextSecondary)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissPlainImport) {
                    Text("取消", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ExportFormatRow(
    format: ExportFormat,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = Cyan400, unselectedColor = TextSecondary)
        )
        Spacer(Modifier.width(4.dp))
        Column {
            Text(format.label, color = if (selected) Cyan400 else TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(
                when (format) {
                    ExportFormat.ENCRYPTED -> "推荐 · 需设置备份密码，文件中无明文"
                    ExportFormat.XLSX -> "Excel / WPS 可直接打开 · 明文，仅用于迁移或自行整理"
                    ExportFormat.CSV -> "通用文本表格 · 明文，可被其他密码管理器或脚本读取"
                },
                color = TextSecondary, fontSize = 12.sp
            )
        }
    }
}

private fun timeStamp(): String =
    SimpleDateFormat("yyyyMMdd-HHmm", Locale.CHINA).format(Date())
