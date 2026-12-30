package com.example.passwordvault.domain.repository

import com.example.passwordvault.data.transfer.TableFormat
import com.example.passwordvault.domain.model.BackupImportResult
import com.example.passwordvault.domain.model.BackupSummary
import com.example.passwordvault.domain.model.Category
import com.example.passwordvault.domain.model.ImportMode
import com.example.passwordvault.domain.model.PasswordEntry
import com.example.passwordvault.domain.model.PlainImportPreview
import com.example.passwordvault.domain.model.PlainImportResult
import com.example.passwordvault.domain.model.VaultSettings
import kotlinx.coroutines.flow.Flow

interface VaultRepository {
    suspend fun initializeDefaults()

    fun observeEntries(categoryId: String? = null, query: String = ""): Flow<List<PasswordEntry>>
    fun observeTrash(): Flow<List<PasswordEntry>>
    suspend fun getEntry(id: String): PasswordEntry?
    suspend fun hasDuplicate(title: String, username: String, excludeId: String? = null): Boolean
    suspend fun saveEntry(entry: PasswordEntry): Result<String>
    suspend fun setFavorite(id: String, favorite: Boolean): Result<Unit>
    suspend fun touchLastUsed(id: String)
    suspend fun moveToTrash(id: String): Result<Unit>
    suspend fun restoreEntry(id: String): Result<Unit>
    suspend fun restoreAllTrash(): Result<Int>
    suspend fun permanentlyDelete(id: String): Result<Unit>
    suspend fun emptyTrash(): Result<Unit>
    suspend fun purgeExpired(): Result<Unit>

    fun observeCategories(): Flow<List<Category>>
    suspend fun createCategory(name: String): Result<Category>
    suspend fun renameCategory(id: String, name: String): Result<Unit>
    suspend fun deleteCategory(id: String): Result<Unit>
    suspend fun reorderCategories(orderedIds: List<String>): Result<Unit>

    fun observeSettings(): Flow<VaultSettings>
    suspend fun updateSettings(transform: VaultSettings.() -> VaultSettings)

    /** 返回加密后的备份文件字节，由调用方通过 SAF 写入用户选定位置 */
    suspend fun exportBackup(password: String): Result<ByteArray>
    suspend fun inspectBackup(bytes: ByteArray, password: String): Result<BackupSummary>
    suspend fun importBackup(bytes: ByteArray, password: String, mode: ImportMode): Result<BackupImportResult>

    /** 明文表格导出（xlsx / csv），文件内含明文密码，调用方必须先向用户确认风险 */
    suspend fun exportPlainTable(format: TableFormat): Result<ByteArray>
    suspend fun previewPlainImport(bytes: ByteArray): Result<PlainImportPreview>
    suspend fun importPlainTable(bytes: ByteArray): Result<PlainImportResult>

    suspend fun changeMasterPassword(oldPassword: String, newPassword: String): Result<Unit>
    suspend fun enableBiometric(): Result<Unit>
    suspend fun disableBiometric()
    suspend fun clearAllData(): Result<Unit>
}
