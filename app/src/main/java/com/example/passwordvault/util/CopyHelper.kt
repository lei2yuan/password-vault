package com.example.passwordvault.util

import com.example.passwordvault.data.datastore.SettingsStore
import com.example.passwordvault.domain.model.PasswordEntry
import com.example.passwordvault.domain.repository.VaultRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

enum class CopyField { USERNAME, PASSWORD }

/** 统一复制逻辑：更新最近使用时间并按设置安排剪贴板清除 */
@Singleton
class CopyHelper @Inject constructor(
    private val clipboardHelper: ClipboardHelper,
    private val settingsStore: SettingsStore,
    private val repository: VaultRepository
) {
    suspend fun copyEntryField(entry: PasswordEntry, field: CopyField, scope: CoroutineScope): String {
        val text = when (field) {
            CopyField.USERNAME -> entry.username
            CopyField.PASSWORD -> entry.password
        }
        val seconds = settingsStore.observeVaultSettings().first().clipboardClearSeconds
        val ok = clipboardHelper.copy("密码保险箱", text, seconds, scope)
        if (ok) repository.touchLastUsed(entry.id)
        return if (!ok) "复制失败，请重试" else when (field) {
            CopyField.PASSWORD -> "密码已复制，${seconds} 秒后自动清除"
            CopyField.USERNAME -> "账号已复制，${seconds} 秒后自动清除"
        }
    }

    fun copyRaw(label: String, text: String, scope: CoroutineScope): Boolean =
        clipboardHelper.copy(label, text, 30, scope)
}
