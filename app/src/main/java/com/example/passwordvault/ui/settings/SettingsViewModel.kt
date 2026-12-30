package com.example.passwordvault.ui.settings

import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.passwordvault.domain.model.AppThemeMode
import com.example.passwordvault.domain.model.VaultSettings
import com.example.passwordvault.domain.repository.VaultRepository
import com.example.passwordvault.domain.validator.EntryValidator
import com.example.passwordvault.ui.navigation.VaultSession
import com.example.passwordvault.util.BiometricAuthHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: VaultSettings = VaultSettings(),
    val oldMasterPassword: String = "",
    val newMasterPassword: String = "",
    val confirmMasterPassword: String = "",
    val showChangePasswordDialog: Boolean = false,
    val showClearAllDialog: Boolean = false,
    val isBusy: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val cleared: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: VaultRepository,
    private val session: VaultSession,
    private val biometricHelper: BiometricAuthHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeSettings().collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
    }

    fun isBiometricAvailable(activity: FragmentActivity): Boolean = biometricHelper.isAvailable(activity)

    fun biometricAvailabilityError(activity: FragmentActivity): String? =
        biometricHelper.availabilityError(activity)

    fun toggleBiometric(activity: FragmentActivity, enabled: Boolean) {
        if (enabled) {
            // 开启前先进行生物识别认证，确认机主在场
            biometricHelper.authenticate(
                activity = activity,
                title = "开启生物识别解锁",
                subtitle = "验证指纹或人脸后启用",
                onSuccess = {
                    viewModelScope.launch {
                        repository.enableBiometric().fold(
                            onSuccess = { _uiState.update { it.copy(message = "已开启生物识别解锁") } },
                            onFailure = { e -> _uiState.update { it.copy(error = e.message ?: "开启失败") } }
                        )
                    }
                },
                onFallback = { err -> if (err != null) _uiState.update { it.copy(error = err) } }
            )
        } else {
            viewModelScope.launch {
                repository.disableBiometric()
                _uiState.update { it.copy(message = "已关闭生物识别解锁") }
            }
        }
    }

    fun setAutoLockMinutes(minutes: Int) {
        viewModelScope.launch { repository.updateSettings { copy(autoLockMinutes = minutes) } }
    }

    fun setClipboardSeconds(seconds: Int) {
        viewModelScope.launch { repository.updateSettings { copy(clipboardClearSeconds = seconds) } }
    }

    fun setPasswordVisibleDefault(visible: Boolean) {
        viewModelScope.launch { repository.updateSettings { copy(passwordVisibleDefault = visible) } }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { repository.updateSettings { copy(themeMode = mode) } }
    }

    fun openChangePassword() = _uiState.update {
        it.copy(showChangePasswordDialog = true, oldMasterPassword = "", newMasterPassword = "", confirmMasterPassword = "", error = null)
    }
    fun dismissChangePassword() = _uiState.update { it.copy(showChangePasswordDialog = false) }
    fun openClearAllDialog() = _uiState.update { it.copy(showClearAllDialog = true) }
    fun dismissClearAllDialog() = _uiState.update { it.copy(showClearAllDialog = false) }
    fun consumeMessage() = _uiState.update { it.copy(message = null) }
    fun clearError() = _uiState.update { it.copy(error = null) }

    fun onOldMasterChange(v: String) = _uiState.update { it.copy(oldMasterPassword = v, error = null) }
    fun onNewMasterChange(v: String) = _uiState.update { it.copy(newMasterPassword = v, error = null) }
    fun onConfirmMasterChange(v: String) = _uiState.update { it.copy(confirmMasterPassword = v, error = null) }

    fun confirmChangeMasterPassword() {
        val s = _uiState.value
        val err = EntryValidator.validateMasterPassword(s.newMasterPassword)
            ?: if (s.newMasterPassword != s.confirmMasterPassword) "两次输入的新主密码不一致" else null
        if (err != null) {
            _uiState.update { it.copy(error = err) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null) }
            repository.changeMasterPassword(s.oldMasterPassword, s.newMasterPassword).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(isBusy = false, showChangePasswordDialog = false,
                            oldMasterPassword = "", newMasterPassword = "", confirmMasterPassword = "",
                            message = "主密码已修改，数据仍可正常解密")
                    }
                },
                onFailure = { e -> _uiState.update { it.copy(isBusy = false, error = e.message ?: "修改失败") } }
            )
        }
    }

    fun confirmClearAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null) }
            repository.clearAllData().fold(
                onSuccess = {
                    session.lock()
                    _uiState.update { it.copy(isBusy = false, showClearAllDialog = false, cleared = true) }
                },
                onFailure = { e -> _uiState.update { it.copy(isBusy = false, error = e.message ?: "清空失败") } }
            )
        }
    }
}
