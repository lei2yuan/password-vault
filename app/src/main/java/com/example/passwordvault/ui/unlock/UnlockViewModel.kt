package com.example.passwordvault.ui.unlock

import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.passwordvault.data.crypto.KeyVault
import com.example.passwordvault.domain.repository.VaultRepository
import com.example.passwordvault.domain.validator.EntryValidator
import com.example.passwordvault.ui.navigation.VaultSession
import com.example.passwordvault.util.AppLockManager
import com.example.passwordvault.util.BiometricAuthHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UnlockUiState(
    val isSetup: Boolean = true,
    val password: String = "",
    val confirmPassword: String = "",
    val passwordVisible: Boolean = false,
    val confirmVisible: Boolean = false,
    val strengthLevel: Int = 0,
    val error: String? = null,
    val isBusy: Boolean = false,
    val biometricEnabled: Boolean = false,
    val biometricHint: String? = null
)

@HiltViewModel
class UnlockViewModel @Inject constructor(
    private val keyVault: KeyVault,
    private val repository: VaultRepository,
    private val session: VaultSession,
    private val biometricHelper: BiometricAuthHelper,
    private val appLockManager: AppLockManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        UnlockUiState(isSetup = !keyVault.isInitialized(), biometricEnabled = keyVault.canUseBiometric())
    )
    val uiState: StateFlow<UnlockUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeSettings().collect { settings ->
                _uiState.update {
                    it.copy(biometricEnabled = settings.biometricEnabled && keyVault.canUseBiometric())
                }
            }
        }
    }

    /** 清空所有数据后返回解锁页时，刷新初始化状态以重新显示“设置主密码” */
    fun refreshInitializationState() {
        val setup = !keyVault.isInitialized()
        if (setup != _uiState.value.isSetup) {
            _uiState.update {
                it.copy(
                    isSetup = setup,
                    biometricEnabled = keyVault.canUseBiometric(),
                    password = "", confirmPassword = "", error = null, isBusy = false
                )
            }
        }
    }

    /** 设备支持生物识别但尚未开启时，提示用户到设置中开启 */
    fun refreshBiometricHint(activity: FragmentActivity) {
        val hint = if (!_uiState.value.isSetup && biometricHelper.isAvailable(activity))
            "可在「设置」中开启指纹 / 人脸快速解锁" else null
        _uiState.update { it.copy(biometricHint = hint) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, error = null, strengthLevel = strengthOf(value)) }
    }

    fun onConfirmChange(value: String) {
        _uiState.update { it.copy(confirmPassword = value, error = null) }
    }

    fun togglePasswordVisible() = _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    fun toggleConfirmVisible() = _uiState.update { it.copy(confirmVisible = !it.confirmVisible) }
    fun clearError() = _uiState.update { it.copy(error = null) }

    fun submit() {
        val state = _uiState.value
        if (state.isBusy) return
        if (state.password.isEmpty()) {
            _uiState.update { it.copy(error = "请输入主密码") }
            return
        }
        if (state.isSetup) {
            val error = EntryValidator.validateMasterPassword(state.password)
            if (error != null) {
                _uiState.update { it.copy(error = error) }
                return
            }
            if (state.confirmPassword != state.password) {
                _uiState.update { it.copy(error = "两次输入的主密码不一致") }
                return
            }
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null) }
            val result = if (state.isSetup) {
                runCatching {
                    keyVault.setupMasterPassword(state.password)
                    repository.initializeDefaults()
                }
            } else {
                keyVault.unlockWithPassword(state.password)
            }
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(password = "", confirmPassword = "", isBusy = false) }
                    appLockManager.recordUnlock()
                    session.refresh()
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(isBusy = false, error = e.message ?: "操作失败，请重试")
                    }
                }
            )
        }
    }

    fun authenticateBiometric(activity: FragmentActivity) {
        if (_uiState.value.isBusy || _uiState.value.isSetup) return
        biometricHelper.authenticate(
            activity = activity,
            onSuccess = {
                keyVault.unlockWithBiometric().fold(
                    onSuccess = {
                        _uiState.update { it.copy(password = "", error = null, isBusy = false) }
                        appLockManager.recordUnlock()
                        session.refresh()
                    },
                    onFailure = { e ->
                        _uiState.update { it.copy(error = e.message ?: "生物识别解锁失败，请使用主密码") }
                    }
                )
            },
            onFallback = { message -> _uiState.update { it.copy(error = message) } }
        )
    }

    /** 仅作强度提示，不替代 PBKDF2 密钥派生 */
    private fun strengthOf(value: String): Int {
        if (value.isEmpty()) return 0
        var score = 0
        if (value.length >= 8) score++
        if (value.length >= 12) score++
        if (value.any { it.isUpperCase() } && value.any { it.isLowerCase() }) score++
        if (value.any { it.isDigit() }) score++
        if (value.any { !it.isLetterOrDigit() }) score++
        return score.coerceIn(1, 5)
    }
}
