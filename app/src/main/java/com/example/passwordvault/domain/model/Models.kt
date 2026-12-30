package com.example.passwordvault.domain.model

/** 密码条目领域模型；敏感字段（username/password/notes/url）仅在解锁后驻留内存 */
data class PasswordEntry(
    val id: String = "",
    val title: String = "",
    val url: String? = null,
    val username: String = "",
    val password: String = "",
    val notes: String? = null,
    val categoryId: String? = null,
    val isFavorite: Boolean = false,
    val iconType: String = "LETTER",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val lastUsedAt: Long? = null,
    val deletedAt: Long? = null,
    val expireAt: Long? = null,
    val version: Int = 1
)

data class Category(
    val id: String = "",
    val name: String = "",
    val icon: String? = null,
    val color: String? = null,
    val sortOrder: Int = 0,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null
)

data class GeneratorOptions(
    val length: Int = 16,
    val uppercase: Boolean = true,
    val lowercase: Boolean = true,
    val digits: Boolean = true,
    val symbols: Boolean = true
)

/** 手动外观模式：暗色 / 亮色，持久化在 Room settings 表 */
enum class AppThemeMode { DARK, LIGHT }

data class VaultSettings(
    val biometricEnabled: Boolean = false,
    val autoLockMinutes: Int = 5,
    val clipboardClearSeconds: Int = 30,
    val passwordVisibleDefault: Boolean = false,
    val trashRetentionDays: Int = 30,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val generatorOptions: GeneratorOptions = GeneratorOptions()
)

enum class ImportMode { MERGE, REPLACE }

data class BackupSummary(
    val exportedAt: Long,
    val entryCount: Int,
    val categoryCount: Int,
    val backupVersion: Int
)

data class BackupExportResult(
    val fileName: String,
    val entryCount: Int,
    val categoryCount: Int
)

data class BackupImportResult(
    val importedEntries: Int,
    val importedCategories: Int,
    val mode: ImportMode
)

/** 明文表格导入预览：不包含密码等敏感内容，仅用于确认弹窗 */
data class PlainImportPreview(
    val totalRows: Int,
    val importableCount: Int,
    val duplicateCount: Int,
    val ignoredCount: Int,
    val newCategoryNames: List<String>,
    val sampleTitles: List<String>
)

data class PlainImportResult(
    val importedEntries: Int,
    val skippedRows: Int,
    val createdCategories: Int
)

/** 加密后的单个字段：version || iv || ciphertext || tag 由 CryptoManager 拆分存储 */
data class EncryptedField(
    val iv: ByteArray,
    val ciphertext: ByteArray,
    val tag: ByteArray
)
