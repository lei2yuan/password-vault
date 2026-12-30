package com.example.passwordvault.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.passwordvault.domain.model.Category
import com.example.passwordvault.domain.model.PasswordEntry
import com.example.passwordvault.domain.model.VaultSettings
import com.example.passwordvault.domain.repository.VaultRepository
import com.example.passwordvault.util.CopyField
import com.example.passwordvault.util.CopyHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val entries: List<PasswordEntry> = emptyList(),
    val categories: List<Category> = emptyList(),
    val selectedCategoryId: String? = null,
    val hasUncategorized: Boolean = false,
    val settings: VaultSettings = VaultSettings(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val message: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: VaultRepository,
    private val copyHelper: CopyHelper
) : ViewModel() {

    companion object {
        /** 首页“未分类”筛选哨兵值，不会与 UUID 分类 ID 冲突 */
        const val UNCATEGORIZED_ID = "__uncategorized__"
    }

    private val _state = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _state.asStateFlow()

    private val selectedCategory = MutableStateFlow<String?>(null)

    init {
        // 关键：条目、分类、当前选中分类、设置四个数据源一起 combine，
        // 任一变化（包括点击分类标签）都会重新计算过滤后的列表。
        viewModelScope.launch {
            combine(
                repository.observeEntries(),
                repository.observeCategories(),
                selectedCategory,
                repository.observeSettings()
            ) { allEntries, categories, rawCatId, settings ->
                val catId = when (rawCatId) {
                    null -> null
                    UNCATEGORIZED_ID -> UNCATEGORIZED_ID
                    else -> rawCatId.takeIf { id -> categories.any { it.id == id } }
                }
                val filtered = if (catId == null) {
                    allEntries
                } else {
                    allEntries.filter { entry ->
                        if (catId == UNCATEGORIZED_ID) entry.categoryId == null
                        else entry.categoryId == catId
                    }
                }.sortedWith(
                    compareByDescending<PasswordEntry> { it.isFavorite }
                        .thenByDescending { it.updatedAt }
                )
                HomeUiState(
                    entries = filtered,
                    categories = categories,
                    selectedCategoryId = catId,
                    hasUncategorized = allEntries.any { it.categoryId == null },
                    settings = settings,
                    isLoading = false
                )
            }.catch { e ->
                // 单条数据解密失败时不要把异常抛到协程导致 App 闪退，改为在首页给出明确提示
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = e.message ?: "读取本地数据失败，请重新解锁或检查备份"
                    )
                }
            }.collect { next ->
                // 保留 snackbar 等一次性消息，仅替换列表相关状态
                _state.update { prev ->
                    prev.copy(
                        entries = next.entries,
                        categories = next.categories,
                        selectedCategoryId = next.selectedCategoryId,
                        hasUncategorized = next.hasUncategorized,
                        settings = next.settings,
                        isLoading = false,
                        error = null
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.purgeExpired()
        }
    }

    fun selectCategory(id: String?) {
        selectedCategory.value = id
    }

    fun toggleFavorite(entry: PasswordEntry) {
        viewModelScope.launch {
            repository.setFavorite(entry.id, !entry.isFavorite)
        }
    }

    fun copy(entry: PasswordEntry, field: CopyField, scope: CoroutineScope) {
        viewModelScope.launch {
            val message = copyHelper.copyEntryField(entry, field, scope)
            _state.update { it.copy(message = message) }
        }
    }

    fun moveToTrash(id: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.moveToTrash(id).fold(
                onSuccess = {
                    _state.update { it.copy(message = "已移入回收站，可在回收站恢复") }
                    onSuccess()
                },
                onFailure = { e -> _state.update { it.copy(error = e.message ?: "删除失败") } }
            )
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }
    fun clearError() = _state.update { it.copy(error = null) }
}
