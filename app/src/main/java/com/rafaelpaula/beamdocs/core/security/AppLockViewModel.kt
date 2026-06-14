package com.rafaelpaula.beamdocs.core.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppLockViewModel @Inject constructor(
    settingsRepository: SettingsRepository
) : ViewModel() {
    val appLockEnabled: StateFlow<Boolean> = settingsRepository.appLockEnabledFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    private val _uiState = MutableStateFlow(AppLockUiState())
    val uiState: StateFlow<AppLockUiState> = _uiState.asStateFlow()

    fun refreshLockState(nowMillis: Long = System.currentTimeMillis()) {
        _uiState.value = _uiState.value.copy(
            isLocked = BeamSecurityPolicy.shouldRequireUnlock(
                appLockEnabled = appLockEnabled.value,
                nowMillis = nowMillis,
                lastUnlockedAtMillis = _uiState.value.lastUnlockedAtMillis,
                lastBackgroundedAtMillis = _uiState.value.lastBackgroundedAtMillis
            )
        )
    }

    fun onAppBackgrounded(nowMillis: Long = System.currentTimeMillis()) {
        if (appLockEnabled.value) {
            _uiState.value = _uiState.value.copy(lastBackgroundedAtMillis = nowMillis)
        }
    }

    fun onAppForegrounded(nowMillis: Long = System.currentTimeMillis()) {
        refreshLockState(nowMillis)
    }

    fun onUnlockSucceeded(nowMillis: Long = System.currentTimeMillis()) {
        _uiState.value = _uiState.value.copy(
            isLocked = false,
            lastUnlockedAtMillis = nowMillis,
            lastBackgroundedAtMillis = null
        )
    }

    fun onAuthenticationPromptShown() {
        _uiState.value = _uiState.value.copy(authenticationPromptPending = true)
    }

    fun onAuthenticationPromptFinished() {
        _uiState.value = _uiState.value.copy(authenticationPromptPending = false)
    }
}

data class AppLockUiState(
    val isLocked: Boolean = false,
    val authenticationPromptPending: Boolean = false,
    val lastUnlockedAtMillis: Long? = null,
    val lastBackgroundedAtMillis: Long? = null
)
