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
    private val settingsRepository: SettingsRepository,
    private val cacheCleaner: SensitiveOperationCacheCleaner
) : ViewModel() {
    val appLockEnabled: StateFlow<Boolean> = settingsRepository.appLockEnabledFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    private val _uiState = MutableStateFlow(AppLockUiState())
    val uiState: StateFlow<AppLockUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.appLockEnabledFlow.collect { enabled ->
                _uiState.value = _uiState.value.withAppLockSetting(
                    enabled = enabled,
                    nowMillis = System.currentTimeMillis()
                )
            }
        }
    }

    fun refreshLockState(nowMillis: Long = System.currentTimeMillis()) {
        _uiState.value = _uiState.value.copy(
            isLocked = BeamSecurityPolicy.shouldRequireUnlock(
                appLockEnabled = _uiState.value.appLockEnabled,
                nowMillis = nowMillis,
                lastUnlockedAtMillis = _uiState.value.lastUnlockedAtMillis,
                lastBackgroundedAtMillis = _uiState.value.lastBackgroundedAtMillis
            )
        )
    }

    fun onAppBackgrounded(
        nowMillis: Long = System.currentTimeMillis(),
        externalScannerActive: Boolean = false
    ) {
        val current = _uiState.value
        if (current.appLockEnabled) {
            _uiState.value = current
                .copy(lastBackgroundedAtMillis = nowMillis)
                .withCurrentLockPolicy(nowMillis)
            cacheCleaner.clearReadableCaches(includeExternalScannerCache = !externalScannerActive)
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
    val isInitializing: Boolean = true,
    val appLockEnabled: Boolean = false,
    val isLocked: Boolean = false,
    val authenticationPromptPending: Boolean = false,
    val lastUnlockedAtMillis: Long? = null,
    val lastBackgroundedAtMillis: Long? = null
) {
    private fun shouldBeLocked(nowMillis: Long): Boolean =
        BeamSecurityPolicy.shouldRequireUnlock(
            appLockEnabled = appLockEnabled,
            nowMillis = nowMillis,
            lastUnlockedAtMillis = lastUnlockedAtMillis,
            lastBackgroundedAtMillis = lastBackgroundedAtMillis
        )

    fun withCurrentLockPolicy(nowMillis: Long): AppLockUiState =
        copy(isLocked = shouldBeLocked(nowMillis))

    fun withAppLockSetting(enabled: Boolean, nowMillis: Long): AppLockUiState =
        copy(
            isInitializing = false,
            appLockEnabled = enabled,
            isLocked = copy(appLockEnabled = enabled).shouldBeLocked(nowMillis),
            lastBackgroundedAtMillis = if (enabled) lastBackgroundedAtMillis else null,
            authenticationPromptPending = if (enabled) authenticationPromptPending else false
        )
}
