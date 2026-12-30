package com.example.passwordvault.data.datastore

import com.example.passwordvault.data.db.dao.SettingDao
import com.example.passwordvault.data.db.entity.SettingEntity
import com.example.passwordvault.domain.model.AppThemeMode
import com.example.passwordvault.domain.model.GeneratorOptions
import com.example.passwordvault.domain.model.VaultSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** 应用设置读写；全部存储在 Room settings 表，敏感密钥不在此处保存 */
@Singleton
class SettingsStore @Inject constructor(private val settingDao: SettingDao) {

    companion object {
        const val BIOMETRIC_ENABLED = "security.biometric_enabled"
        const val AUTO_LOCK_MINUTES = "security.auto_lock_minutes"
        const val CLIPBOARD_CLEAR_SECONDS = "security.clipboard_clear_seconds"
        const val PASSWORD_VISIBLE_DEFAULT = "security.password_visible_default"
        const val TRASH_RETENTION_DAYS = "backup.recycle_retention_days"
        const val GENERATOR_LENGTH = "generator.length"
        const val GENERATOR_UPPERCASE = "generator.uppercase"
        const val GENERATOR_LOWERCASE = "generator.lowercase"
        const val GENERATOR_DIGITS = "generator.digits"
        const val GENERATOR_SYMBOLS = "generator.symbols"
        const val APP_DATABASE_VERSION = "app.database_version"
        const val APP_THEME_MODE = "app.theme_mode"
    }

    fun observeVaultSettings(): Flow<VaultSettings> = settingDao.observeAll().map { rows ->
        val map = rows.associate { it.key to it.value }
        val themeMode = runCatching { AppThemeMode.valueOf(map[APP_THEME_MODE] ?: "") }
            .getOrDefault(AppThemeMode.DARK)
        VaultSettings(
            biometricEnabled = map[BIOMETRIC_ENABLED]?.toBooleanStrictOrNull() ?: false,
            autoLockMinutes = map[AUTO_LOCK_MINUTES]?.toIntOrNull() ?: 5,
            clipboardClearSeconds = map[CLIPBOARD_CLEAR_SECONDS]?.toIntOrNull() ?: 30,
            passwordVisibleDefault = map[PASSWORD_VISIBLE_DEFAULT]?.toBooleanStrictOrNull() ?: false,
            trashRetentionDays = map[TRASH_RETENTION_DAYS]?.toIntOrNull() ?: 30,
            themeMode = themeMode,
            generatorOptions = GeneratorOptions(
                length = map[GENERATOR_LENGTH]?.toIntOrNull() ?: 16,
                uppercase = map[GENERATOR_UPPERCASE]?.toBooleanStrictOrNull() ?: true,
                lowercase = map[GENERATOR_LOWERCASE]?.toBooleanStrictOrNull() ?: true,
                digits = map[GENERATOR_DIGITS]?.toBooleanStrictOrNull() ?: true,
                symbols = map[GENERATOR_SYMBOLS]?.toBooleanStrictOrNull() ?: true
            )
        )
    }

    suspend fun put(key: String, value: String) {
        settingDao.put(SettingEntity(key, value, System.currentTimeMillis()))
    }

    suspend fun putAll(values: Map<String, String>) {
        val now = System.currentTimeMillis()
        settingDao.putAll(values.map { (k, v) -> SettingEntity(k, v, now) })
    }

    suspend fun clear() = settingDao.deleteAll()

    suspend fun ensureDefaults() {
        val existing = settingDao.get(APP_DATABASE_VERSION)
        if (existing == null) {
            putAll(
                mapOf(
                    BIOMETRIC_ENABLED to "false",
                    AUTO_LOCK_MINUTES to "5",
                    CLIPBOARD_CLEAR_SECONDS to "30",
                    PASSWORD_VISIBLE_DEFAULT to "false",
                    TRASH_RETENTION_DAYS to "30",
                    APP_THEME_MODE to AppThemeMode.DARK.name,
                    GENERATOR_LENGTH to "16",
                    GENERATOR_UPPERCASE to "true",
                    GENERATOR_LOWERCASE to "true",
                    GENERATOR_DIGITS to "true",
                    GENERATOR_SYMBOLS to "true",
                    APP_DATABASE_VERSION to "1"
                )
            )
        }
    }
}
