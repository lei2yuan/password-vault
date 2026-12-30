package com.example.passwordvault.data.backup

import kotlinx.serialization.Serializable

/** 备份外层加密信封：所有敏感内容都在 ciphertext 中 */
@Serializable
data class BackupEnvelope(
    val format: String,
    val formatVersion: Int,
    val kdf: String,
    val iterations: Int,
    val salt: String,
    val iv: String,
    val ciphertext: String,
    val tag: String,
    val createdAt: Long
)

@Serializable
data class BackupPayload(
    val app: String = "PasswordVault",
    val backupVersion: Int = 1,
    val exportedAt: Long,
    val categories: List<BackupCategory> = emptyList(),
    val entries: List<BackupEntry> = emptyList(),
    val settings: Map<String, String> = emptyMap()
)

@Serializable
data class BackupCategory(
    val id: String,
    val name: String,
    val icon: String? = null,
    val color: String? = null,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

/** 条目的敏感字段保持与数据库一致的 AES-GCM 密文（Base64），外层再整体加密 */
@Serializable
data class BackupEntry(
    val id: String,
    val title: String,
    val urlCiphertext: String? = null,
    val urlIv: String? = null,
    val urlTag: String? = null,
    val usernameCiphertext: String,
    val usernameIv: String,
    val usernameTag: String,
    val passwordCiphertext: String,
    val passwordIv: String,
    val passwordTag: String,
    val notesCiphertext: String? = null,
    val notesIv: String? = null,
    val notesTag: String? = null,
    val categoryId: String? = null,
    val isFavorite: Boolean = false,
    val iconType: String = "LETTER",
    val createdAt: Long,
    val updatedAt: Long,
    val lastUsedAt: Long? = null,
    val deletedAt: Long? = null,
    val expireAt: Long? = null,
    val version: Int = 1
)

class BackupFormatException(message: String) : Exception(message)
class BackupPasswordException(message: String) : Exception(message)
