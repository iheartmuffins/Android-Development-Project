package com.example.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.auth.AuthEngine
import com.example.data.repository.UserProfileRepository
import com.example.data.settings.AppSettingsState
import com.example.data.settings.AppThemeMode
import com.example.data.settings.SettingsRepository
import com.example.data.settings.SlotDurationPreset
import com.example.ui.customer.MarketplaceSortOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ChangePasswordUiState(
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val userProfileRepository: UserProfileRepository
) : ViewModel() {

    val settingsState: StateFlow<AppSettingsState> = settingsRepository.settings

    private val _changePasswordState = MutableStateFlow(ChangePasswordUiState())
    val changePasswordState: StateFlow<ChangePasswordUiState> = _changePasswordState.asStateFlow()

    fun setThemeMode(mode: AppThemeMode) {
        settingsRepository.updateThemeMode(mode)
    }

    fun setCustomerDefaultSort(sortOption: MarketplaceSortOption) {
        settingsRepository.updateCustomerDefaultSort(sortOption)
    }

    fun setCustomerAutoShareContact(enabled: Boolean) {
        settingsRepository.updateCustomerAutoShareContact(enabled)
    }

    fun setOwnerDefaultCurrency(currency: String) {
        settingsRepository.updateOwnerDefaultCurrency(currency)
    }

    fun setOwnerDefaultSlotPreset(preset: SlotDurationPreset) {
        settingsRepository.updateOwnerDefaultSlotPreset(preset)
    }

    fun setOwnerDefaultBiddingEnabled(enabled: Boolean) {
        settingsRepository.updateOwnerDefaultBiddingEnabled(enabled)
    }

    fun setOwnerAutoShareContact(enabled: Boolean) {
        settingsRepository.updateOwnerAutoShareContact(enabled)
    }

    fun clearPasswordError() {
        _changePasswordState.value = _changePasswordState.value.copy(errorMessage = null)
    }

    fun changePassword(
        isOwnerAccount: Boolean,
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
        onSuccess: (String) -> Unit
    ) {
        _changePasswordState.value = ChangePasswordUiState(isSubmitting = true, errorMessage = null)
        viewModelScope.launch {
            val profile = if (isOwnerAccount) {
                userProfileRepository.getOwnerProfileOnce()
            } else {
                userProfileRepository.getCustomerProfileOnce()
            }

            if (profile == null) {
                _changePasswordState.value = ChangePasswordUiState(
                    isSubmitting = false,
                    errorMessage = "Account profile not found."
                )
                return@launch
            }

            val validationError = AuthEngine.validateChangePassword(
                currentPassword = currentPassword,
                newPassword = newPassword,
                confirmPassword = confirmPassword,
                storedHash = profile.passwordHash
            )
            if (validationError != null) {
                _changePasswordState.value = ChangePasswordUiState(
                    isSubmitting = false,
                    errorMessage = validationError
                )
                return@launch
            }

            val updatedHash = AuthEngine.hashPasswordSecure(newPassword)
            userProfileRepository.saveProfile(
                profile.copy(
                    passwordHash = updatedHash,
                    updatedAt = System.currentTimeMillis()
                )
            )
            _changePasswordState.value = ChangePasswordUiState(isSubmitting = false, errorMessage = null)
            onSuccess("Password updated successfully.")
        }
    }
}
