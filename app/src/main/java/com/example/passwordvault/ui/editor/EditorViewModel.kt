package com.example.passwordvault.ui.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.passwordvault.domain.model.PasswordEntry
import com.example.passwordvault.domain.repository.VaultRepository
import com.example.passwordvault.domain.validator.EntryValidator
import com.example.passwordvault.ui.generator.GeneratorSharedState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EditorUiState(
    val entryId: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val title: String = "",
    val url: String = "",
    val username: String = "",
    val password: String = "",
    val notes: String = "",
    val categoryId: String? = null,
    val isFavorite: Boolean = false,
    val passwordVisible: Boolean = false,
    val titleError: String? = null,
    val urlError: String? = null,
    val usernameError: String? = null,
    val passwordError: String? = null,
    val notesError: String? = null,
    val showDuplicateDialog: Boolean = false,
    val showDiscardDialog: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val hasUnsavedChanges: Boolean = false
)

@HiltViewModel
class EditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: VaultRepository,
    private val generatorSharedState: GeneratorSharedState
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    init {
        val entryId: String? = savedStateHandle.get<String>("entryId")
        if (entryId != null) {
            viewModelScope.launch {
                _uiState.update { it.copy(isLoading = true) }
                runCatching { repository.getEntry(entryId) }.fold(
                    onSuccess = { entry ->
                        if (entry == null) {
                            _uiState.update { it.copy(isLoading = false, error = "条目不存在") }
                        } else {
                            _uiState.update {
                                it.copy(
                                    isLoading = false, entryId = entry.id, title = entry.title,
                                    url = entry.url.orEmpty(), username = entry.username,
                                    password = entry.password, notes = entry.notes.orEmpty(),
                                    categoryId = entry.categoryId, isFavorite = entry.isFavorite,
                                    hasUnsavedChanges = false
                                )
                            }
                        }
                    },
                    onFailure = { e -> _uiState.update { it.copy(isLoading = false, error = e.message) } }
                )
            }
        }
        // 接收生成器回填
        viewModelScope.launch {
            generatorSharedState.generated.collect { password ->
                if (password != null) {
                    _uiState.update {
                        it.copy(password = password, passwordError = null, hasUnsavedChanges = true)
                    }
                    generatorSharedState.consume()
                }
            }
        }
    }

    fun onTitleChange(v: String) = _uiState.update {
        it.copy(title = v, titleError = null, hasUnsavedChanges = true)
    }
    fun onUrlChange(v: String) = _uiState.update {
        it.copy(url = v, urlError = null, hasUnsavedChanges = true)
    }
    fun onUsernameChange(v: String) = _uiState.update {
        it.copy(username = v, usernameError = null, hasUnsavedChanges = true)
    }
    fun onPasswordChange(v: String) = _uiState.update {
        it.copy(password = v, passwordError = null, hasUnsavedChanges = true)
    }
    fun onNotesChange(v: String) = _uiState.update {
        it.copy(notes = v, notesError = null, hasUnsavedChanges = true)
    }
    fun onCategoryChange(id: String?) = _uiState.update {
        it.copy(categoryId = id, hasUnsavedChanges = true)
    }
    fun onFavoriteChange(v: Boolean) = _uiState.update {
        it.copy(isFavorite = v, hasUnsavedChanges = true)
    }
    fun togglePasswordVisible() = _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    fun dismissDuplicateDialog() = _uiState.update { it.copy(showDuplicateDialog = false) }
    fun dismissDiscardDialog() = _uiState.update { it.copy(showDiscardDialog = false) }
    fun requestDiscardConfirm() {
        if (_uiState.value.hasUnsavedChanges) _uiState.update { it.copy(showDiscardDialog = true) }
    }
    fun consumeError() = _uiState.update { it.copy(error = null) }

    fun requestSave() {
        val s = _uiState.value
        val errors = EntryValidator.validate(s.title, s.url, s.username, s.password, s.notes)
        _uiState.update {
            it.copy(
                titleError = errors.title, urlError = errors.url,
                usernameError = errors.username, passwordError = errors.password,
                notesError = errors.notes
            )
        }
        if (!errors.isValid) return
        viewModelScope.launch {
            runCatching {
                repository.hasDuplicate(s.title, s.username, s.entryId)
            }.fold(
                onSuccess = { duplicate ->
                    if (duplicate) _uiState.update { it.copy(showDuplicateDialog = true) }
                    else doSave()
                },
                onFailure = { e -> _uiState.update { it.copy(error = e.message) } }
            )
        }
    }

    fun confirmSaveAfterDuplicate() {
        _uiState.update { it.copy(showDuplicateDialog = false) }
        doSave()
    }

    private fun doSave() {
        val s = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            val entry = PasswordEntry(
                id = s.entryId.orEmpty(),
                title = s.title.trim(),
                url = EntryValidator.normalizeUrl(s.url),
                username = s.username.trim(),
                password = s.password,
                notes = s.notes.ifBlank { null },
                categoryId = s.categoryId,
                isFavorite = s.isFavorite,
                createdAt = 0L,
                updatedAt = 0L
            )
            repository.saveEntry(entry).fold(
                onSuccess = { _uiState.update { it.copy(isSaving = false, saved = true, hasUnsavedChanges = false) } },
                onFailure = { e -> _uiState.update { it.copy(isSaving = false, error = e.message ?: "保存失败，请重试") } }
            )
        }
    }
}
