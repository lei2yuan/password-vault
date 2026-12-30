package com.example.passwordvault.ui.search

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** 首页与搜索页共享搜索词，避免把可能敏感的关键词放入导航参数 */
@Singleton
class SearchQueryHolder @Inject constructor() {
    private val _query = MutableStateFlow("")
    val query = _query.asStateFlow()

    fun set(value: String) {
        _query.value = value
    }

    fun clear() {
        _query.value = ""
    }
}
