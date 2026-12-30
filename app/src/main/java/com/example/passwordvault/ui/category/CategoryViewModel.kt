package com.example.passwordvault.ui.category

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.passwordvault.domain.model.Category
import com.example.passwordvault.domain.repository.VaultRepository
import com.example.passwordvault.domain.validator.EntryValidator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CategoryUiState(
    val categories: List<Category> = emptyList(),
    val entryCounts: Map<String, Int> = emptyMap(),
    val dialogMode: DialogMode = DialogMode.NONE,
    val dialogInput: String = "",
    val editingId: String? = null,
    val deletingId: String? = null,
    val error: String? = null,
    val message: String? = null
)

enum class DialogMode { NONE, CREATE, RENAME, DELETE }

@HiltViewModel
class CategoryViewModel @Inject constructor(
    private val repository: VaultRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CategoryUiState())
    val uiState: StateFlow<CategoryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(repository.observeCategories(), repository.observeEntries()) { cats, entries ->
                cats to entries.groupingBy { it.categoryId.orEmpty() }.eachCount()
            }.collect { (cats, counts) ->
                _uiState.update { it.copy(categories = cats, entryCounts = counts) }
            }
        }
    }

    fun openCreate() = _uiState.update { it.copy(dialogMode = DialogMode.CREATE, dialogInput = "", editingId = null, error = null) }
    fun openRename(category: Category) = _uiState.update {
        it.copy(dialogMode = DialogMode.RENAME, dialogInput = category.name, editingId = category.id, error = null)
    }
    fun openDelete(category: Category) = _uiState.update {
        it.copy(dialogMode = DialogMode.DELETE, deletingId = category.id, error = null)
    }
    fun onDialogInputChange(value: String) = _uiState.update { it.copy(dialogInput = value, error = null) }
    fun dismissDialog() = _uiState.update { it.copy(dialogMode = DialogMode.NONE, error = null) }
    fun consumeMessage() = _uiState.update { it.copy(message = null) }

    fun confirmDialog() {
        val s = _uiState.value
        when (s.dialogMode) {
            DialogMode.CREATE -> viewModelScope.launch {
                repository.createCategory(s.dialogInput).fold(
                    onSuccess = { _uiState.update { it.copy(dialogMode = DialogMode.NONE, message = "分类已创建") } },
                    onFailure = { e -> _uiState.update { it.copy(error = e.message ?: "创建失败") } }
                )
            }
            DialogMode.RENAME -> {
                val err = EntryValidator.validateCategoryName(s.dialogInput)
                if (err != null) {
                    _uiState.update { it.copy(error = err) }
                    return
                }
                viewModelScope.launch {
                    val id = s.editingId ?: return@launch
                    repository.renameCategory(id, s.dialogInput).fold(
                        onSuccess = { _uiState.update { it.copy(dialogMode = DialogMode.NONE, message = "分类已更新") } },
                        onFailure = { e -> _uiState.update { it.copy(error = e.message ?: "重命名失败") } }
                    )
                }
            }
            DialogMode.DELETE -> {
                val id = s.deletingId ?: return
                viewModelScope.launch {
                    repository.deleteCategory(id).fold(
                        onSuccess = {
                            _uiState.update {
                                it.copy(dialogMode = DialogMode.NONE, message = "分类已删除，条目已移至未分类")
                            }
                        },
                        onFailure = { e -> _uiState.update { it.copy(error = e.message ?: "删除失败") } }
                    )
                }
            }
            DialogMode.NONE -> Unit
        }
    }

    /** 在新增/编辑页快速新建分类，回调返回新分类 ID */
    fun quickCreateCategory(name: String, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            repository.createCategory(name).fold(
                onSuccess = { onCreated(it.id) },
                onFailure = { e -> _uiState.update { it.copy(error = e.message ?: "创建分类失败") } }
            )
        }
    }

    fun moveUp(index: Int) = reorder(index, index - 1)
    fun moveDown(index: Int) = reorder(index, index + 1)

    private fun reorder(from: Int, to: Int) {
        val list = _uiState.value.categories
        if (to !in list.indices) return
        val ids = list.map { it.id }.toMutableList()
        val moved = ids.removeAt(from)
        ids.add(to, moved)
        viewModelScope.launch { repository.reorderCategories(ids) }
    }
}
