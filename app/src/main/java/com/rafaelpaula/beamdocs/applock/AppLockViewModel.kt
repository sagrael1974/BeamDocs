package com.rafaelpaula.beamdocs.applock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import com.rafaelpaula.beamdocs.core.security.AppLockUiState
import com.rafaelpaula.beamdocs.core.security.SensitiveOperationCacheCleaner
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
    private var trustedExternalActivityInProgress = false

    // The `externalScannerActive` value of the background the armed marker skipped, or null when
    // none was skipped since the last arm. Kept past the foreground that consumes the marker, so
    // a scanner start that failed late can still apply that background (I3s).
    private var skippedBackgroundScannerActive: Boolean? = null

    init {
        viewModelScope.launch {
            settingsRepository.appLockEnabledFlow.collect { enabled ->
                _uiState.value = _uiState.value.withAppLockSetting(enabled = enabled)
            }
        }
    }

    fun refreshLockState() {
        _uiState.value = _uiState.value.withCurrentLockPolicy()
    }

    fun onAppBackgrounded(
        externalScannerActive: Boolean = false,
        configurationChangeInProgress: Boolean = false
    ) {
        if (configurationChangeInProgress) return
        if (trustedExternalActivityInProgress) {
            skippedBackgroundScannerActive = externalScannerActive
            return
        }
        applyBackgroundPolicy(externalScannerActive)
    }

    // The lock state is set before the cleaner runs, so a cleaner failure still leaves it locked.
    private fun applyBackgroundPolicy(externalScannerActive: Boolean) {
        val current = _uiState.value
        if (current.appLockEnabled) {
            _uiState.value = current
                .copy(backgroundedSinceUnlock = true)
                .withCurrentLockPolicy()
            cacheCleaner.clearReadableCaches(includeExternalScannerCache = !externalScannerActive)
        }
    }

    fun onAppForegrounded() {
        if (trustedExternalActivityInProgress) {
            trustedExternalActivityInProgress = false
            return
        }
        refreshLockState()
    }

    fun onTrustedExternalActivityStarted() {
        trustedExternalActivityInProgress = true
        skippedBackgroundScannerActive = null
    }

    /**
     * The scanner launch returned but the scanner never started (I3s). Disarms the marker and,
     * when the marker already skipped a background since its arm, applies that background now.
     * Only the scanner result calls this, always after its own arm.
     */
    fun onTrustedExternalActivityNotStarted() {
        trustedExternalActivityInProgress = false
        val skipped = skippedBackgroundScannerActive ?: return
        skippedBackgroundScannerActive = null
        applyBackgroundPolicy(externalScannerActive = skipped)
    }

    fun onUnlockSucceeded() {
        _uiState.value = _uiState.value.copy(
            isLocked = false,
            unlockedInThisProcess = true,
            backgroundedSinceUnlock = false
        )
    }

    fun onAuthenticationPromptShown() {
        _uiState.value = _uiState.value.copy(authenticationPromptPending = true)
    }

    fun onAuthenticationPromptFinished() {
        _uiState.value = _uiState.value.copy(authenticationPromptPending = false)
    }
}
