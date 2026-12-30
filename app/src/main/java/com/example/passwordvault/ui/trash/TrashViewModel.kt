package com.example.passwordvault.ui.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.passwordvault.domain.model.PasswordEntry
import com.example.passwordvault.domain.repository.VaultRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TrashUiState(
    val entries: List<PasswordEntry> = emptyList(),
    val retentionDays: Int = 30,
    val showDeleteOneDialog: Boolean = false,
    val showEmptyDialog: Boolean = false,
    val selectedId: String? = null,
    val isBusy: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

@HiltViewModel
class TrashViewModel @Inject constructor(
    private val repository: VaultRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TrashUiState())
    val uiState: StateFlow<TrashUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.purgeExpired()
            repository.observeSettings().collect { settings ->
                _uiState.update { it.copy(retentionDays = settings.trashRetentionDays) }
            }
        }
        viewModelScope.launch {
            repository.observeTrash().collect { list ->
                _uiState.update { it.copy(entries = list) }
            }
        }
    }

    fun requestDeleteOne(id: String) = _uiState.update { it.copy(showDeleteOneDialog = true, selectedId = id) }
    fun requestEmptyTrash() = _uiState.update { it.copy(showEmptyDialog = true) }
    fun dismissDialog() = _uiState.update { it.copy(showDeleteOneDialog = false, showEmptyDialog = false, selectedId = null) }
    fun consumeMessage() = _uiState.update { it.copy(message = null) }

    fun restore(id: String) {
        viewModelScope.launch {
            repository.restoreEntry(id).fold(
                onSuccess = { _uiState.update { it.copy(message = "已恢复条目") } },
                onFailure = { e -> _uiState.update { it.copy(error = e.message ?: "恢复失败") } }
            )
        }
    }

    fun restoreAll() {
        viewModelScope.launch {
            repository.restoreAllTrash().fold(
                onSuccess = { count -> _uiState.update { it.copy(message = "已恢复 $count 条记录") } },
                onFailure = { e -> _uiState.update { it.copy(error = e.message ?: "恢复失败") } }
            )
        }
    }

    fun confirmDeleteOne() {
        val id = _uiState.value.selectedId ?: return
        dismissDialog()
        viewModelScope.launch {
            repository.permanentlyDelete(id).fold(
                onSuccess = { _uiState.update { it.copy(message = "已彻底删除") } },
                onFailure = { e -> _uiState.update { it.copy(error = e.message ?: "删除失败") } }
            )
        }
    }

    fun confirmEmptyTrash() {
        dismissDialog()
        viewModelScope.launch {
            repository.emptyTrash().fold(
                onSuccess = { _uiState.update { it.copy(message = "回收站已清空") } },
                onFailure = { e -> _uiState.update { it.copy(error = e.message ?: "清空失败") } }
            )
        }
    }
}
