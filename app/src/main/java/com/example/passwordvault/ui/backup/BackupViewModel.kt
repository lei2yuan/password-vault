package com.example.passwordvault.ui.backup

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.passwordvault.data.backup.BackupCipher
import com.example.passwordvault.data.transfer.PlainTableCodec
import com.example.passwordvault.data.transfer.TableFormat
import com.example.passwordvault.domain.model.BackupSummary
import com.example.passwordvault.domain.model.ImportMode
import com.example.passwordvault.domain.model.PlainImportPreview
import com.example.passwordvault.domain.repository.VaultRepository
import com.example.passwordvault.domain.validator.EntryValidator
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** 导出格式：加密备份（默认）或明文表格 */
enum class ExportFormat(val label: String, val extension: String, val mimeType: String) {
    ENCRYPTED("加密备份 .pvb", "pvb", "application/octet-stream"),
    XLSX("Excel .xlsx", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    CSV("CSV .csv", "csv", "text/csv")
}

data class BackupUiState(
    val exportFormat: ExportFormat = ExportFormat.ENCRYPTED,
    val exportPassword: String = "",
    val confirmPassword: String = "",
    val exportPasswordVisible: Boolean = false,
    val importPassword: String = "",
    val importPasswordVisible: Boolean = false,
    val pendingSummary: BackupSummary? = null,
    val showModeDialog: Boolean = false,
    val showReplaceConfirm: Boolean = false,
    /** 明文表格导入预览（非空时显示确认弹窗） */
    val plainImportPreview: PlainImportPreview? = null,
    val isBusy: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val repository: VaultRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    private var pendingBytes: ByteArray = ByteArray(0)
    private var pendingPassword: String = ""
    private var pendingPlainBytes: ByteArray = ByteArray(0)

    fun selectExportFormat(format: ExportFormat) =
        _uiState.update { it.copy(exportFormat = format, error = null) }

    fun onExportPasswordChange(v: String) = _uiState.update { it.copy(exportPassword = v, error = null) }
    fun onConfirmPasswordChange(v: String) = _uiState.update { it.copy(confirmPassword = v, error = null) }
    fun onImportPasswordChange(v: String) = _uiState.update { it.copy(importPassword = v, error = null) }
    fun toggleExportPasswordVisible() = _uiState.update { it.copy(exportPasswordVisible = !it.exportPasswordVisible) }
    fun toggleImportPasswordVisible() = _uiState.update { it.copy(importPasswordVisible = !it.importPasswordVisible) }
    fun clearError() = _uiState.update { it.copy(error = null) }
    fun consumeMessage() = _uiState.update { it.copy(message = null) }

    /** 校验加密备份的导出密码；通过后由界面发起 SAF 创建文件 */
    fun validateEncryptedExport(): Boolean {
        val s = _uiState.value
        val err = EntryValidator.validateBackupPassword(s.exportPassword)
            ?: if (s.exportPassword != s.confirmPassword) "两次输入的备份密码不一致" else null
        if (err != null) {
            _uiState.update { it.copy(error = err) }
            return false
        }
        return true
    }

    /** 用户通过 SAF 选定加密备份导出路径后调用 */
    fun exportTo(uri: Uri) {
        val password = _uiState.value.exportPassword
        if (EntryValidator.validateBackupPassword(password) != null) {
            _uiState.update { it.copy(error = "请先设置至少 8 位的备份密码") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null) }
            runCatching {
                val bytes = repository.exportBackup(password).getOrThrow()
                writeUri(uri, bytes)
                bytes.size
            }.fold(
                onSuccess = { size ->
                    _uiState.update {
                        it.copy(
                            isBusy = false, exportPassword = "", confirmPassword = "",
                            message = "加密备份已导出（${size / 1024} KB），请妥善保存文件与密码"
                        )
                    }
                },
                onFailure = { e -> _uiState.update { it.copy(isBusy = false, error = e.message ?: "导出失败") } }
            )
        }
    }

    /** 导出明文表格（xlsx / csv）。调用前界面必须已完成明文风险二次确认 */
    fun exportPlainTo(uri: Uri, format: ExportFormat) {
        val tableFormat = when (format) {
            ExportFormat.XLSX -> TableFormat.XLSX
            ExportFormat.CSV -> TableFormat.CSV
            ExportFormat.ENCRYPTED -> return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null) }
            runCatching {
                val bytes = repository.exportPlainTable(tableFormat).getOrThrow()
                writeUri(uri, bytes)
                bytes.size
            }.fold(
                onSuccess = { size ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            message = "已导出 ${format.extension.uppercase()} 明文表格（${size / 1024} KB），请勿长期留存或分享"
                        )
                    }
                },
                onFailure = { e -> _uiState.update { it.copy(isBusy = false, error = e.message ?: "导出失败") } }
            )
        }
    }

    /** 保存导入模板（xlsx，仅表头与填写说明，不含任何用户数据） */
    fun writeImportTemplate(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null) }
            runCatching {
                writeUri(uri, PlainTableCodec.buildImportTemplate())
            }.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(isBusy = false, message = "导入模板已保存，按模板填写后再回来选择文件导入")
                    }
                },
                onFailure = { e -> _uiState.update { it.copy(isBusy = false, error = e.message ?: "模板保存失败") } }
            )
        }
    }

    /**
     * 用户选定文件后自动识别类型：
     * - `{` 开头 → 加密备份，校验备份密码并展示摘要；
     * - 其余（.xlsx / .csv / .txt）→ 明文表格，解析并展示导入预览。
     */
    fun inspectSelectedFile(uri: Uri) {
        val password = _uiState.value.importPassword
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null) }
            val bytes = try {
                readBytes(uri)
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false, error = e.message ?: "无法读取所选文件") }
                return@launch
            }
            val firstNonSpace = bytes.firstOrNull { !it.toInt().toChar().isWhitespace() }
            if (firstNonSpace == '{'.code.toByte()) {
                // 加密备份：必须输入备份密码
                if (password.isEmpty()) {
                    _uiState.update { it.copy(isBusy = false, error = "这是加密备份文件，请先输入备份密码") }
                    return@launch
                }
                repository.inspectBackup(bytes, password).fold(
                    onSuccess = { summary ->
                        pendingBytes = bytes
                        pendingPassword = password
                        _uiState.update {
                            it.copy(isBusy = false, importPassword = "", pendingSummary = summary, showModeDialog = true)
                        }
                    },
                    onFailure = { e ->
                        pendingBytes = ByteArray(0)
                        pendingPassword = ""
                        _uiState.update { it.copy(isBusy = false, error = e.message ?: "备份解析失败") }
                    }
                )
            } else {
                // 明文表格（xlsx / csv / txt）：解析并给出导入预览，不需要密码
                repository.previewPlainImport(bytes).fold(
                    onSuccess = { preview ->
                        pendingPlainBytes = bytes
                        _uiState.update { it.copy(isBusy = false, plainImportPreview = preview) }
                    },
                    onFailure = { e ->
                        pendingPlainBytes = ByteArray(0)
                        _uiState.update { it.copy(isBusy = false, error = e.message ?: "文件解析失败") }
                    }
                )
            }
        }
    }

    private suspend fun readBytes(uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(BackupCipher.MAX_BACKUP_BYTES + 1)
            var total = 0
            while (total < buffer.size) {
                val read = input.read(buffer, total, buffer.size - total)
                if (read <= 0) break
                total += read
            }
            if (total > BackupCipher.MAX_BACKUP_BYTES) error("文件超过 10 MB 限制")
            buffer.copyOf(total)
        } ?: error("无法读取所选文件")
    }

    private suspend fun writeUri(uri: Uri, bytes: ByteArray) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(bytes)
            out.flush()
        } ?: error("无法写入所选位置，请检查存储空间")
    }

    fun dismissModeDialog() {
        pendingBytes = ByteArray(0)
        pendingPassword = ""
        _uiState.update { it.copy(showModeDialog = false, pendingSummary = null) }
    }

    fun dismissReplaceConfirm() = _uiState.update { it.copy(showReplaceConfirm = false) }
    fun requestReplaceImport() = _uiState.update { it.copy(showModeDialog = false, showReplaceConfirm = true) }

    fun confirmImport(mode: ImportMode) {
        if (pendingBytes.isEmpty()) {
            _uiState.update { it.copy(error = "备份数据已失效，请重新选择文件") }
            return
        }
        val bytes = pendingBytes
        val password = pendingPassword
        pendingBytes = ByteArray(0)
        pendingPassword = ""
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, showReplaceConfirm = false) }
            repository.importBackup(bytes, password, mode).fold(
                onSuccess = { result ->
                    _uiState.update {
                        it.copy(
                            isBusy = false, pendingSummary = null,
                            message = if (mode == ImportMode.REPLACE) "已覆盖导入 ${result.importedEntries} 条记录"
                            else "已合并导入 ${result.importedEntries} 条记录"
                        )
                    }
                },
                onFailure = { e -> _uiState.update { it.copy(isBusy = false, error = e.message ?: "导入失败，现有数据未改变") } }
            )
        }
    }

    fun dismissPlainImport() {
        pendingPlainBytes = ByteArray(0)
        _uiState.update { it.copy(plainImportPreview = null) }
    }

    /** 确认导入明文表格：仅在当前已解锁会话内加密写入数据库，明文文件不会被复制或保留 */
    fun confirmPlainImport() {
        if (pendingPlainBytes.isEmpty()) {
            _uiState.update { it.copy(plainImportPreview = null, error = "待导入数据已失效，请重新选择文件") }
            return
        }
        val bytes = pendingPlainBytes
        pendingPlainBytes = ByteArray(0)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, plainImportPreview = null) }
            repository.importPlainTable(bytes).fold(
                onSuccess = { result ->
                    val extras = buildList {
                        if (result.skippedRows > 0) add("跳过 ${result.skippedRows} 条重复/无效行")
                        if (result.createdCategories > 0) add("新建分类 ${result.createdCategories} 个")
                    }
                    val suffix = if (extras.isEmpty()) "" else "（${extras.joinToString("，")}）"
                    _uiState.update {
                        it.copy(isBusy = false, message = "已导入 ${result.importedEntries} 条账号$suffix，并自动加密存储")
                    }
                },
                onFailure = { e -> _uiState.update { it.copy(isBusy = false, error = e.message ?: "导入失败，现有数据未改变") } }
            )
        }
    }
}
