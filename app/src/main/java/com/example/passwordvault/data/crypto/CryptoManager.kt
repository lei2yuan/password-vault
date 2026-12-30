package com.example.passwordvault.data.crypto

import com.example.passwordvault.domain.model.EncryptedField
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/** 加解密失败时抛出，不返回任何明文 */
class CryptoException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * 字段级 AES-256-GCM 加密与 PBKDF2 慢哈希派生。
 * 每个字段使用独立 12 字节随机 IV，128 bit Tag，AAD 绑定条目 ID 与字段名防止密文搬运。
 */
@Singleton
class CryptoManager @Inject constructor() {
    companion object {
        private const val ALGORITHM = "AES"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KDF = "PBKDF2WithHmacSHA256"
        const val DEFAULT_ITERATIONS = 310_000
        const val SALT_BYTES = 16
        const val IV_BYTES = 12
        const val TAG_BYTES = 16
        private const val KEY_BITS = 256
        private const val GCM_TAG_BITS = 128

        private val SECURE_RANDOM = SecureRandom()

        fun randomBytes(size: Int): ByteArray = ByteArray(size).also { SECURE_RANDOM.nextBytes(it) }

        fun encodeBase64(data: ByteArray): String = Base64.getEncoder().encodeToString(data)

        fun decodeBase64(value: String): ByteArray = Base64.getDecoder().decode(value)

        /** 恒定时间比较，用于校验派生结果或 DEK 一致性 */
        fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean = MessageDigest.isEqual(a, b)
    }

    fun generateSalt(): ByteArray = randomBytes(SALT_BYTES)

    fun generateDek(): SecretKey = SecretKeySpec(randomBytes(KEY_BITS / 8), ALGORITHM)

    /** 使用 PBKDF2WithHmacSHA256 从密码派生 256bit AES 密钥 */
    fun deriveKey(password: String, salt: ByteArray, iterations: Int = DEFAULT_ITERATIONS): SecretKey {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            val factory = javax.crypto.SecretKeyFactory.getInstance(KDF)
            SecretKeySpec(factory.generateSecret(spec).encoded, ALGORITHM)
        } finally {
            spec.clearPassword()
        }
    }

    fun encryptField(plain: String, key: SecretKey, aad: String): EncryptedField {
        val combined = encrypt(plain.toByteArray(StandardCharsets.UTF_8), key, aad)
        val iv = combined.copyOfRange(0, IV_BYTES)
        val body = combined.copyOfRange(IV_BYTES, combined.size)
        val ciphertext = body.copyOfRange(0, body.size - TAG_BYTES)
        val tag = body.copyOfRange(body.size - TAG_BYTES, body.size)
        return EncryptedField(iv, ciphertext, tag)
    }

    fun decryptField(field: EncryptedField, key: SecretKey, aad: String): String {
        require(field.iv.size == IV_BYTES && field.tag.size == TAG_BYTES) { "密文参数长度不合法" }
        val combined = field.iv + field.ciphertext + field.tag
        return String(decrypt(combined, key, aad), StandardCharsets.UTF_8)
    }

    /** 返回 iv(12) || ciphertext || tag(16)，用于封装 DEK 或备份密文 */
    fun encrypt(plain: ByteArray, key: SecretKey, aad: String? = null): ByteArray {
        val iv = randomBytes(IV_BYTES)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        aad?.let { cipher.updateAAD(it.toByteArray(StandardCharsets.UTF_8)) }
        return iv + cipher.doFinal(plain)
    }

    fun decrypt(blob: ByteArray, key: SecretKey, aad: String? = null): ByteArray {
        if (blob.size <= IV_BYTES + TAG_BYTES) throw CryptoException("密文数据不完整")
        return try {
            val iv = blob.copyOfRange(0, IV_BYTES)
            val body = blob.copyOfRange(IV_BYTES, blob.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            aad?.let { cipher.updateAAD(it.toByteArray(StandardCharsets.UTF_8)) }
            cipher.doFinal(body)
        } catch (e: Exception) {
            throw CryptoException("解密失败：密钥错误或数据已损坏", e)
        }
    }
}
