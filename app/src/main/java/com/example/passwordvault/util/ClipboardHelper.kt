package com.example.passwordvault.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.security.MessageDigest
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 剪贴板安全复制：
 * 复制后记录内容哈希，到达设定时间后仅当剪贴板内容仍与记录一致才清空，
 * 避免误删用户期间复制的其他内容。不长期保存明文。
 */
@Singleton
class ClipboardHelper @Inject constructor(@ApplicationContext context: Context) {
    private val appContext: Context = context.applicationContext
    private val clipboard = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    // 使用应用级作用域，避免页面退出/ViewModel 销毁时取消剪贴板清除任务
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var clearJob: Job? = null
    private var lastCopiedHash: String? = null
    private var lastCopiedAt: Long = 0L
    private var clearDelayMillis: Long = 30_000L

    /** 复制文本并安排定时清除；返回是否成功写入剪贴板 */
    fun copy(
        label: String,
        text: String,
        clearAfterSeconds: Int,
        scope: CoroutineScope
    ): Boolean {
        return runCatching {
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            lastCopiedHash = hash(text)
            lastCopiedAt = System.currentTimeMillis()
            clearDelayMillis = clearAfterSeconds.coerceIn(5, 600) * 1000L
            clearJob?.cancel()
            clearJob = appScope.launch {
                delay(clearDelayMillis)
                clearIfSame()
            }
            true
        }.getOrDefault(false)
    }

    /** 应用重启时检查上次复制是否已超时，若仍为同一内容则清除 */
    fun clearIfExpiredOnStart() {
        if (lastCopiedAt > 0 && System.currentTimeMillis() - lastCopiedAt >= clearDelayMillis) {
            clearIfSame()
        }
    }

    fun cancelPendingClear() {
        clearJob?.cancel()
        clearJob = null
        lastCopiedHash = null
    }

    private fun clearIfSame() {
        val expected = lastCopiedHash ?: return
        val current = currentClipText()?.let { hash(it) }
        if (current == expected) {
            runCatching { clipboard.setPrimaryClip(ClipData.newPlainText("", "")) }
        }
        lastCopiedHash = null
        clearJob = null
    }

    private fun currentClipText(): String? = runCatching {
        if (!clipboard.hasPrimaryClip()) return null
        clipboard.primaryClip?.getItemAt(0)?.coerceToText(appContext)?.toString()
    }.getOrNull()

    private fun hash(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(digest)
    }
}
