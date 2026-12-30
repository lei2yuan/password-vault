package com.example.passwordvault.ui.generator

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** 生成器回传密码的共享状态：不经过导航参数传递明文 */
@Singleton
class GeneratorSharedState @Inject constructor() {
    private val _generated = MutableStateFlow<String?>(null)
    val generated = _generated.asStateFlow()

    fun submit(password: String) {
        _generated.value = password
    }

    fun consume(): String? {
        val value = _generated.value
        _generated.value = null
        return value
    }
}
