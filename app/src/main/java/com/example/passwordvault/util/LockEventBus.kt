package com.example.passwordvault.util

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/** 自动锁定或手动锁定事件，供导航层清空返回栈 */
@Singleton
class LockEventBus @Inject constructor() {
    // 不缓存事件：锁定是瞬时信号，若无人订阅就丢弃，避免陈旧事件在解锁成功后被消费
    private val _events = MutableSharedFlow<Unit>(replay = 0, extraBufferCapacity = 0)
    val events: SharedFlow<Unit> = _events.asSharedFlow()

    /** 挂起发射，保证活跃订阅者必定收到；无订阅者时不缓存陈旧事件 */
    suspend fun emit() {
        _events.emit(Unit)
    }
}
