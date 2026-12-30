package com.example.passwordvault

import com.example.passwordvault.util.LockEventBus
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * 锁定事件是瞬时信号：无人订阅且发射方被取消时不得缓存，
 * 否则陈旧的锁定事件会在用户解锁成功之后被消费，把刚打开的首页立刻锁回去。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LockEventBusTest {

    @Test
    fun cancelledEmitWithoutCollector_isNotBufferedForLaterUnlock() = runTest {
        val bus = LockEventBus()
        val emitter = launch { bus.emit() }
        runCurrent()

        var received = 0
        val collector = launch { bus.events.collect { received++ } }
        runCurrent()
        assertThat(received).isEqualTo(0)

        emitter.cancel()
        collector.cancel()
    }

    @Test
    fun emitWithCollector_deliversImmediately() = runTest {
        val bus = LockEventBus()
        var received = 0
        val collector = launch { bus.events.collect { received++ } }
        runCurrent()
        bus.emit()
        runCurrent()
        assertThat(received).isEqualTo(1)
        collector.cancel()
    }
}
