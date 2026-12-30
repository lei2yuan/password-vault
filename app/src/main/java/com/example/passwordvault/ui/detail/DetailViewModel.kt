package com.example.passwordvault.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.passwordvault.domain.model.Category
import com.example.passwordvault.domain.model.PasswordEntry
import com.example.passwordvault.domain.repository.VaultRepository
import com.example.passwordvault.util.CopyField
import com.example.passwordvault.util.CopyHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DetailUiState(
    val entry: PasswordEntry? = null,
    val categoryName: String? = null,
    val passwordVisible: Boolean = false,
    val isLoading: Boolean = true,
    val isDeleting: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val deleted: Boolean = false
)

@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: VaultRepository,
    private val copyHelper: CopyHelper
) : ViewModel() {

    private val entryId: String = savedStateHandle.get<String>("entryId").orEmpty()
    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            runCatching {
                val entry = repository.getEntry(entryId)
                val categoryName = entry?.categoryId?.let { id ->
                    repository.observeCategories().first().firstOrNull { it.id == id }?.name
                }
                entry to categoryName
            }.fold(
                onSuccess = { (entry, categoryName) ->
                    _uiState.update {
                        it.copy(entry = entry, categoryName = categoryName, isLoading = false,
                            error = if (entry == null) "条目不存在或已删除" else null)
                    }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.message ?: "读取失败") }
                }
            )
        }
    }

    fun togglePasswordVisible() = _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }

    fun toggleFavorite() {
        val entry = _uiState.value.entry ?: return
        viewModelScope.launch {
            repository.setFavorite(entry.id, !entry.isFavorite)
            reload()
        }
    }

    fun copy(field: CopyField, scope: CoroutineScope) {
        val entry = _uiState.value.entry ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(message = copyHelper.copyEntryField(entry, field, scope)) }
        }
    }

    fun moveToTrash() {
        val entry = _uiState.value.entry ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true) }
            repository.moveToTrash(entry.id).fold(
                onSuccess = { _uiState.update { it.copy(isDeleting = false, deleted = true) } },
                onFailure = { e -> _uiState.update { it.copy(isDeleting = false, error = e.message ?: "删除失败") } }
            )
        }
    }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }
}

/** 供分类展示的辅助映射 */
fun List<Category>.nameOf(id: String?): String? = firstOrNull { it.id == id }?.name
