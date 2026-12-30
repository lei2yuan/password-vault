package com.example.passwordvault.data.crypto

import android.content.Context
import android.content.SharedPreferences
import java.security.InvalidKeyException
import javax.crypto.SecretKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/** 保险箱已锁定或密钥不可用，UI 应跳转解锁页 */
class VaultLockedException(message: String = "保险箱已锁定，请重新解锁") : Exception(message)

/**
 * 密钥保险库：
 * KEK 由主密码经 PBKDF2 派生，用于封装随机生成的 DEK；
 * Keystore 中不可导出的 AES 密钥同样封装 DEK，用于设备绑定校验和生物识别快速解锁。
 * SharedPreferences 仅保存盐、迭代次数与密文封装体，绝不保存主密码或明文 DEK。
 */
@Singleton
class KeyVault @Inject constructor(
    @ApplicationContext context: Context,
    private val crypto: CryptoManager,
    private val keyStore: KeyStoreManager
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("vault_key_meta", Context.MODE_PRIVATE)

    @Volatile
    private var dek: SecretKey? = null

    companion object {
        private const val AAD_MASTER = "password-vault:dek-wrap:v1"
        private const val KEY_SALT = "salt_b64"
        private const val KEY_ITERATIONS = "iterations"
        private const val KEY_WRAPPED_BY_PASSWORD = "wrapped_dek_password_b64"
        private const val KEY_WRAPPED_BY_DEVICE = "wrapped_dek_device_b64"
        private const val KEY_WRAPPED_BY_BIOMETRIC = "wrapped_dek_biometric_b64"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "lockout_until"
    }

    fun isInitialized(): Boolean =
        prefs.getString(KEY_WRAPPED_BY_PASSWORD, null) != null &&
            prefs.getString(KEY_WRAPPED_BY_DEVICE, null) != null

    fun isUnlocked(): Boolean = dek != null

    fun canUseBiometric(): Boolean =
        isInitialized() && prefs.getString(KEY_WRAPPED_BY_BIOMETRIC, null) != null

    /** 获取当前内存中的数据密钥；未解锁时抛 VaultLockedException */
    fun requireDek(): SecretKey = dek ?: throw VaultLockedException()

    fun lockoutRemainingMillis(): Long =
        (prefs.getLong(KEY_LOCKOUT_UNTIL, 0L) - System.currentTimeMillis()).coerceAtLeast(0L)

    /** 首次创建主密码与 DEK；若已初始化则拒绝覆盖 */
    fun setupMasterPassword(password: String) {
        require(!isInitialized()) { "主密码已设置" }
        val salt = crypto.generateSalt()
        val iterations = CryptoManager.DEFAULT_ITERATIONS
        val kek = crypto.deriveKey(password, salt, iterations)
        val newDek = crypto.generateDek()

        val wrappedByPassword = crypto.encrypt(newDek.encoded, kek, AAD_MASTER)
        val wrappedByDevice = keyStore.encrypt(newDek.encoded, keyStore.getOrCreateMainKey())

        prefs.edit()
            .putString(KEY_SALT, CryptoManager.encodeBase64(salt))
            .putInt(KEY_ITERATIONS, iterations)
            .putString(KEY_WRAPPED_BY_PASSWORD, CryptoManager.encodeBase64(wrappedByPassword))
            .putString(KEY_WRAPPED_BY_DEVICE, CryptoManager.encodeBase64(wrappedByDevice))
            .remove(KEY_WRAPPED_BY_BIOMETRIC)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .commit()

        dek = newDek
    }

    /** 主密码解锁：派生 KEK 解封 DEK，并与 Keystore 封装体做恒定时间一致性校验 */
    fun unlockWithPassword(password: String): Result<Unit> {
        val remaining = lockoutRemainingMillis()
        if (remaining > 0) {
            return Result.failure(SecurityException("错误次数过多，请 ${(remaining + 999) / 1000} 秒后再试"))
        }
        val saltB64 = prefs.getString(KEY_SALT, null)
        val wrappedPwdB64 = prefs.getString(KEY_WRAPPED_BY_PASSWORD, null)
        val wrappedDevB64 = prefs.getString(KEY_WRAPPED_BY_DEVICE, null)
        if (saltB64 == null || wrappedPwdB64 == null || wrappedDevB64 == null) {
            return Result.failure(VaultLockedException("未找到加密密钥，请导入备份或清除数据"))
        }
        return runCatching {
            val kek = crypto.deriveKey(
                password,
                CryptoManager.decodeBase64(saltB64),
                prefs.getInt(KEY_ITERATIONS, CryptoManager.DEFAULT_ITERATIONS)
            )
            val candidate = crypto.decrypt(CryptoManager.decodeBase64(wrappedPwdB64), kek, AAD_MASTER)
            val devicePlain = keyStore.decrypt(
                CryptoManager.decodeBase64(wrappedDevB64),
                keyStore.getOrCreateMainKey()
            )
            if (!CryptoManager.constantTimeEquals(candidate, devicePlain)) {
                throw CryptoException("密钥校验失败")
            }
            dek = SecretKeySpec(candidate, "AES")
            resetFailures()
        }.onFailure { e ->
            if (e is CryptoException || e is javax.crypto.AEADBadTagException) {
                registerFailure()
            }
        }
    }

    /**
     * 生物识别解锁：必须在 BiometricPrompt 认证成功回调中调用，
     * 由 Android Keystore 强制校验用户认证状态。
     */
    fun unlockWithBiometric(): Result<Unit> {
        val wrappedBioB64 = prefs.getString(KEY_WRAPPED_BY_BIOMETRIC, null)
            ?: return Result.failure(VaultLockedException("未开启生物识别解锁"))
        val wrappedDevB64 = prefs.getString(KEY_WRAPPED_BY_DEVICE, null)
            ?: return Result.failure(VaultLockedException("密钥缺失"))
        return runCatching {
            val bioPlain = keyStore.decrypt(
                CryptoManager.decodeBase64(wrappedBioB64),
                keyStore.getOrCreateBiometricKey()
            )
            val devicePlain = keyStore.decrypt(
                CryptoManager.decodeBase64(wrappedDevB64),
                keyStore.getOrCreateMainKey()
            )
            if (!CryptoManager.constantTimeEquals(bioPlain, devicePlain)) {
                throw CryptoException("生物识别密钥校验失败")
            }
            dek = SecretKeySpec(bioPlain, "AES")
            resetFailures()
        }.onFailure { e ->
            if (e is InvalidKeyException) {
                // 指纹/人脸变更导致密钥失效，清除生物识别封装，保留主密码路径
                disableBiometric()
            }
        }
    }

    /** 开启生物识别：用 Keystore 生物识别密钥封装当前 DEK（需在已解锁状态下调用） */
    fun enableBiometric() {
        val currentDek = requireDek()
        val wrapped = keyStore.encrypt(currentDek.encoded, keyStore.getOrCreateBiometricKey())
        prefs.edit().putString(KEY_WRAPPED_BY_BIOMETRIC, CryptoManager.encodeBase64(wrapped)).commit()
    }

    fun disableBiometric() {
        prefs.edit().remove(KEY_WRAPPED_BY_BIOMETRIC).commit()
        keyStore.deleteBiometricKey()
    }

    /** 修改主密码：验证旧密码后仅重新派生 KEK 并重封 DEK，无需重加密所有条目 */
    fun changeMasterPassword(oldPassword: String, newPassword: String): Result<Unit> {
        return runCatching {
            val currentDek = requireDek()
            val saltB64 = prefs.getString(KEY_SALT, null)
                ?: throw VaultLockedException("密钥元数据缺失")
            val wrappedPwdB64 = prefs.getString(KEY_WRAPPED_BY_PASSWORD, null)
                ?: throw VaultLockedException("密钥元数据缺失")
            val oldKek = crypto.deriveKey(
                oldPassword,
                CryptoManager.decodeBase64(saltB64),
                prefs.getInt(KEY_ITERATIONS, CryptoManager.DEFAULT_ITERATIONS)
            )
            val oldPlain = crypto.decrypt(CryptoManager.decodeBase64(wrappedPwdB64), oldKek, AAD_MASTER)
            if (!CryptoManager.constantTimeEquals(oldPlain, currentDek.encoded)) {
                throw CryptoException("旧主密码错误")
            }
            val newSalt = crypto.generateSalt()
            val newKek = crypto.deriveKey(newPassword, newSalt, CryptoManager.DEFAULT_ITERATIONS)
            val newWrapped = crypto.encrypt(currentDek.encoded, newKek, AAD_MASTER)
            prefs.edit()
                .putString(KEY_SALT, CryptoManager.encodeBase64(newSalt))
                .putInt(KEY_ITERATIONS, CryptoManager.DEFAULT_ITERATIONS)
                .putString(KEY_WRAPPED_BY_PASSWORD, CryptoManager.encodeBase64(newWrapped))
                .commit()
        }
    }

    fun lock() {
        dek = null
    }

    /** 清空所有数据：删除本地密钥封装体与 Keystore 密钥，回到首次设置流程 */
    fun clearAll() {
        lock()
        prefs.edit().clear().commit()
        keyStore.deleteAllKeys()
    }

    private fun registerFailure() {
        val attempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
        val delayMillis = when {
            attempts < 3 -> 0L
            attempts == 3 -> 30_000L
            attempts == 4 -> 60_000L
            attempts == 5 -> 180_000L
            else -> 600_000L
        }
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, attempts)
            .putLong(KEY_LOCKOUT_UNTIL, System.currentTimeMillis() + delayMillis)
            .commit()
    }

    private fun resetFailures() {
        prefs.edit().putInt(KEY_FAILED_ATTEMPTS, 0).putLong(KEY_LOCKOUT_UNTIL, 0L).commit()
    }
}
