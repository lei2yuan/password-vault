package com.example.passwordvault.data.backup

import com.example.passwordvault.data.crypto.CryptoException
import com.example.passwordvault.data.crypto.CryptoManager
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 加密备份编解码器。
 * 密码 → PBKDF2WithHmacSHA256(310000) → AES-256-GCM 加密完整 JSON 载荷 → 信封结构。
 * 不解密单个条目密文，只整体加密/解密，确保备份文件与日志中绝无明文账号/密码/备注。
 */
@Singleton
class BackupCipher @Inject constructor(private val crypto: CryptoManager) {
    companion object {
        const val FORMAT = "password-vault-backup"
        const val FORMAT_VERSION = 1
        const val BACKUP_VERSION = 1
        const val MAX_BACKUP_BYTES = 10 * 1024 * 1024
        private const val AAD = "password-vault-backup:v1"
        private val JSON = Json { ignoreUnknownKeys = true; explicitNulls = false }
    }

    fun encrypt(payload: BackupPayload, password: String): ByteArray {
        val salt = crypto.generateSalt()
        val iterations = CryptoManager.DEFAULT_ITERATIONS
        val key = crypto.deriveKey(password, salt, iterations)
        val plaintext = JSON.encodeToString(payload).toByteArray(StandardCharsets.UTF_8)
        val combined = crypto.encrypt(plaintext, key, AAD)
        val iv = combined.copyOfRange(0, CryptoManager.IV_BYTES)
        val body = combined.copyOfRange(CryptoManager.IV_BYTES, combined.size)
        val ciphertext = body.copyOfRange(0, body.size - CryptoManager.TAG_BYTES)
        val tag = body.copyOfRange(body.size - CryptoManager.TAG_BYTES, body.size)
        val envelope = BackupEnvelope(
            format = FORMAT,
            formatVersion = FORMAT_VERSION,
            kdf = "PBKDF2WithHmacSHA256",
            iterations = iterations,
            salt = CryptoManager.encodeBase64(salt),
            iv = CryptoManager.encodeBase64(iv),
            ciphertext = CryptoManager.encodeBase64(ciphertext),
            tag = CryptoManager.encodeBase64(tag),
            createdAt = payload.exportedAt
        )
        return JSON.encodeToString(envelope).toByteArray(StandardCharsets.UTF_8)
    }

    fun decrypt(bytes: ByteArray, password: String): BackupPayload {
        if (bytes.isEmpty() || bytes.size > MAX_BACKUP_BYTES) {
            throw BackupFormatException("文件格式不正确或文件过大")
        }
        val envelope = runCatching {
            JSON.decodeFromString<BackupEnvelope>(String(bytes, StandardCharsets.UTF_8))
        }.getOrElse { throw BackupFormatException("文件格式不正确") }

        if (envelope.format != FORMAT) throw BackupFormatException("文件格式不正确")
        if (envelope.formatVersion > FORMAT_VERSION) throw BackupFormatException("当前版本不支持该备份")
        if (envelope.kdf != "PBKDF2WithHmacSHA256") throw BackupFormatException("不支持的加密算法")
        if (envelope.iterations !in 100_000..2_000_000) throw BackupFormatException("备份参数不合法")

        val key = crypto.deriveKey(
            password,
            CryptoManager.decodeBase64(envelope.salt),
            envelope.iterations
        )
        val blob = CryptoManager.decodeBase64(envelope.iv) +
            CryptoManager.decodeBase64(envelope.ciphertext) +
            CryptoManager.decodeBase64(envelope.tag)
        val plainBytes = try {
            crypto.decrypt(blob, key, AAD)
        } catch (e: CryptoException) {
            throw BackupPasswordException("备份密码错误或文件已损坏")
        } catch (e: IllegalArgumentException) {
            throw BackupFormatException("文件格式不正确")
        }
        val payload = runCatching {
            JSON.decodeFromString<BackupPayload>(String(plainBytes, StandardCharsets.UTF_8))
        }.getOrElse { throw BackupFormatException("备份内容无法解析") }

        if (payload.backupVersion > BACKUP_VERSION) throw BackupFormatException("当前版本不支持该备份")
        if (payload.entries.size > 100_000 || payload.categories.size > 1_000) {
            throw BackupFormatException("备份数据量超出允许范围")
        }
        if (payload.entries.any { it.title.length > 50 || it.passwordCiphertext.length > 2_000 }) {
            throw BackupFormatException("备份数据字段不合法")
        }
        return payload
    }
}
