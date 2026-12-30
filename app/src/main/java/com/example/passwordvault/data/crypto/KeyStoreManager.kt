package com.example.passwordvault.data.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Android Keystore 密钥管理：生成不可导出的 AES-256-GCM 密钥，用于封装数据密钥 DEK。
 * - MAIN_ALIAS：主密码解锁路径使用，不需要用户认证，防止离线篡改 wrappedByDevice。
 * - BIOMETRIC_ALIAS：需要用户生物识别认证后才能用于解密，用于快速解锁。
 */
@Singleton
class KeyStoreManager @Inject constructor() {
    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val MAIN_ALIAS = "vault_wrap_main_v1"
        private const val BIOMETRIC_ALIAS = "vault_wrap_biometric_v1"
        private const val GCM_TAG_BITS = 128
        private const val IV_BYTES = 12
    }

    private val keyStore: KeyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }

    fun getOrCreateMainKey(): SecretKey = getOrCreate(MAIN_ALIAS, requireUserAuth = false)

    fun getOrCreateBiometricKey(): SecretKey = getOrCreate(BIOMETRIC_ALIAS, requireUserAuth = true)

    fun hasBiometricKey(): Boolean = keyStore.containsAlias(BIOMETRIC_ALIAS)

    fun deleteBiometricKey() {
        if (keyStore.containsAlias(BIOMETRIC_ALIAS)) keyStore.deleteEntry(BIOMETRIC_ALIAS)
    }

    fun deleteAllKeys() {
        listOf(MAIN_ALIAS, BIOMETRIC_ALIAS).forEach { alias ->
            if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
        }
    }

    /**
     * 使用 Keystore 密钥加密，返回 iv(12) || ciphertext || tag(16)。
     * Keystore 密钥默认 setRandomizedEncryptionRequired(true)，加密时禁止调用方提供 IV，
     * 必须由系统生成随机 IV，再通过 cipher.iv 取回并随密文一起保存；
     * 解密时仍须使用保存的 IV 构造 GCMParameterSpec。
     */
    fun encrypt(plain: ByteArray, key: SecretKey): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val output = cipher.doFinal(plain)
        val iv = cipher.iv
        require(iv.size == IV_BYTES) { "Keystore 生成的 IV 长度异常" }
        return iv + output
    }

    /** 使用 Keystore 密钥解密 iv(12) || ciphertext || tag(16) */
    fun decrypt(blob: ByteArray, key: SecretKey): ByteArray {
        require(blob.size > IV_BYTES + GCM_TAG_BITS / 8) { "密钥封装数据长度不合法" }
        val iv = blob.copyOfRange(0, IV_BYTES)
        val payload = blob.copyOfRange(IV_BYTES, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(payload)
    }

    private fun getOrCreate(alias: String, requireUserAuth: Boolean): SecretKey {
        if (keyStore.containsAlias(alias)) {
            val existing = keyStore.getKey(alias, null) as? SecretKey
            if (existing != null) return existing
            keyStore.deleteEntry(alias)
        }
        val specBuilder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)

        if (requireUserAuth) {
            specBuilder.setUserAuthenticationRequired(true)
                // 兼容 API 26+；生物识别认证成功后 120 秒内允许使用密钥
                .setUserAuthenticationValidityDurationSeconds(120)
        }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        generator.init(specBuilder.build())
        return generator.generateKey()
    }
}
