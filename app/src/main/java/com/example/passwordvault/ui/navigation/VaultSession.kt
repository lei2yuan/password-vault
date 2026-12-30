package com.example.passwordvault.ui.navigation

import com.example.passwordvault.data.crypto.KeyVault
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** 全局解锁状态；导航层据此决定展示初始化/解锁页还是主界面 */
@Singleton
class VaultSession @Inject constructor(private val keyVault: KeyVault) {
    private val _unlocked = MutableStateFlow(keyVault.isUnlocked())
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    /** 清空全部数据后的锁屏：下次解锁应强制回到首页，而不是恢复旧返回栈 */
    private var resetToHome = false

    fun isInitialized(): Boolean = keyVault.isInitialized()

    fun refresh() {
        _unlocked.value = keyVault.isUnlocked()
    }

    fun lock() {
        keyVault.lock()
        _unlocked.value = false
    }

    fun lockAndResetToHome() {
        lock()
        resetToHome = true
    }

    fun consumeResetToHome(): Boolean {
        val value = resetToHome
        resetToHome = false
        return value
    }
}
