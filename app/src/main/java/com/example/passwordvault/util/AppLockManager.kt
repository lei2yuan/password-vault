package com.example.passwordvault.util

import com.example.passwordvault.data.crypto.KeyVault
import com.example.passwordvault.data.datastore.SettingsStore
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** 自动锁定管理：记录前台交互时间，回前台时根据设置清空内存 DEK */
@Singleton
class AppLockManager @Inject constructor(
    private val keyVault: KeyVault,
    private val settingsStore: SettingsStore
) {
    private var lastActiveAt: Long = System.currentTimeMillis()

    /** 进后台时保险箱是否已经解锁；未解锁时回前台无需再发锁定事件 */
    private var unlockedWhenBackgrounded: Boolean = false

    /**
     * 解锁成功后的短暂宽限期：
     * 部分机型在 BiometricPrompt 弹出/关闭时会触发一次 Activity onStop/onStart，
     * 若自动锁定设为「立即」，这一次抖动会把刚解锁的首页立刻锁回解锁页。
     */
    private var unlockGraceUntil: Long = 0L

    fun recordInteraction() {
        lastActiveAt = System.currentTimeMillis()
    }

    /** 主密码 / 生物识别解锁成功后调用：重置空闲计时并开启宽限期 */
    fun recordUnlock() {
        val now = System.currentTimeMillis()
        lastActiveAt = now
        unlockGraceUntil = now + 2_000L
    }

    fun onBackground() {
        if (System.currentTimeMillis() < unlockGraceUntil) return
        unlockedWhenBackgrounded = keyVault.isUnlocked()
        lastActiveAt = System.currentTimeMillis()
    }

    suspend fun onForeground(): Boolean {
        val now = System.currentTimeMillis()
        if (now < unlockGraceUntil) {
            lastActiveAt = now
            return false
        }
        // 进后台时本来就没解锁（例如停留在解锁页），回前台不应产生锁定事件
        if (!unlockedWhenBackgrounded) return false
        val autoLockMinutes = settingsStore.observeVaultSettings().first().autoLockMinutes
        val elapsed = now - lastActiveAt
        val shouldLock = autoLockMinutes <= 0 || elapsed >= autoLockMinutes * 60_000L
        if (shouldLock) keyVault.lock()
        return shouldLock
    }

    fun lockNow() = keyVault.lock()
}
