package com.example.passwordvault.ui.generator

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.passwordvault.domain.model.GeneratorOptions
import com.example.passwordvault.domain.repository.VaultRepository
import com.example.passwordvault.domain.usecase.GeneratePasswordUseCase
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

data class GeneratorUiState(
    val length: Int = 16,
    val uppercase: Boolean = true,
    val lowercase: Boolean = true,
    val digits: Boolean = true,
    val symbols: Boolean = true,
    val password: String = "",
    val error: String? = null,
    val message: String? = null
)

@HiltViewModel
class GeneratorViewModel @Inject constructor(
    private val generatePassword: GeneratePasswordUseCase,
    private val repository: VaultRepository,
    private val sharedState: GeneratorSharedState,
    private val copyHelper: CopyHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(GeneratorUiState())
    val uiState: StateFlow<GeneratorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val opts = repository.observeSettings().first().generatorOptions
            _uiState.value = GeneratorUiState(
                length = opts.length.coerceIn(8, 64),
                uppercase = opts.uppercase, lowercase = opts.lowercase,
                digits = opts.digits, symbols = opts.symbols
            )
            regenerate()
        }
    }

    fun onLengthChange(length: Int) {
        val clamped = length.coerceIn(8, 64)
        _uiState.update { it.copy(length = clamped, error = null) }
        persistOptions()
        regenerate()
    }

    fun toggleUppercase() = toggle { copy(uppercase = !uppercase) }
    fun toggleLowercase() = toggle { copy(lowercase = !lowercase) }
    fun toggleDigits() = toggle { copy(digits = !digits) }
    fun toggleSymbols() = toggle { copy(symbols = !symbols) }

    private fun toggle(transform: GeneratorUiState.() -> GeneratorUiState) {
        _uiState.update { it.transform().copy(error = null) }
        persistOptions()
        regenerate()
    }

    fun regenerate() {
        val s = _uiState.value
        val options = GeneratorOptions(s.length, s.uppercase, s.lowercase, s.digits, s.symbols)
        runCatching { generatePassword(options) }.fold(
            onSuccess = { pwd -> _uiState.update { it.copy(password = pwd, error = null) } },
            onFailure = { _uiState.update { it.copy(error = "至少选择一种字符类型", password = "") } }
        )
    }

    fun copy(scope: CoroutineScope) {
        val pwd = _uiState.value.password
        if (pwd.isEmpty()) return
        copyHelper.copyRaw("生成的密码", pwd, scope)
        _uiState.update { it.copy(message = "密码已复制，30 秒后自动清除") }
    }

    fun usePassword() {
        val pwd = _uiState.value.password
        if (pwd.isEmpty()) return
        sharedState.submit(pwd)
    }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }

    private fun persistOptions() {
        val s = _uiState.value
        viewModelScope.launch {
            repository.updateSettings {
                copy(generatorOptions = GeneratorOptions(
                    s.length, s.uppercase, s.lowercase, s.digits, s.symbols
                ))
            }
        }
    }
}
