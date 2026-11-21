package com.rafaelpaula.beamdocs.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.billing.ProEntitlementDebugController
import com.rafaelpaula.beamdocs.core.platform.AppVersionInfo
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingSettings
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsHistory
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * State for the root Settings screen: appearance and naming, the two privacy switches that live on
 * the root list, and the debug/QA Pro override.
 *
 * These bands share one ViewModel because they share one route. App Lock and screenshots moved onto
 * the root screen with the Settings IA work, so a separate privacy ViewModel would have no screen
 * to serve — the Privacy route below it is informational and holds no state at all.
 *
 * Every flow here is a preference read; none of them touches a file, so all of them stay on the
 * ViewModel scope's default dispatcher.
 */
@HiltViewModel
class SettingsRootViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val namingSettings: DocumentNamingSettings,
    private val proAccessManager: ProAccessManager,
    private val proEntitlementDebugController: ProEntitlementDebugController,
    shadowStatsRepository: SmartNamingShadowStatsRepository,
    signatureRepository: SavedSignatureRepository,
    val appVersion: AppVersionInfo,
) : ViewModel() {

    val shadowStatsHistory: StateFlow<SmartNamingShadowStatsHistory?> = shadowStatsRepository.historyFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val themeMode: StateFlow<ThemeMode> = repository.themeModeFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ThemeMode.SYSTEM
        )

    val isPro: StateFlow<Boolean> = proAccessManager.isProUnlockedFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val language: StateFlow<String> = repository.languageFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = "system"
        )

    val documentNamingMode: StateFlow<DocumentNamingMode> = namingSettings.documentNamingModeFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DocumentNamingMode.PRIVATE
        )

    /**
     * Only whether a signature exists, never the signature itself: the root Settings row must not
     * pull the signature route's state, which decodes the saved bitmap just to render a subtitle.
     */
    val hasSavedSignature: StateFlow<Boolean> = signatureRepository.savedSignatureFlow
        .map { it != null }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val generalSettingsState: StateFlow<GeneralSettingsUiState> = combine(
        themeMode,
        language,
        documentNamingMode,
        hasSavedSignature
    ) { themeMode, language, documentNamingMode, hasSavedSignature ->
        GeneralSettingsUiState(
            themeMode = themeMode,
            currentLanguage = language,
            documentNamingMode = documentNamingMode,
            hasSavedSignature = hasSavedSignature
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GeneralSettingsUiState()
    )

    val analyticsEnabled: StateFlow<Boolean> = repository.analyticsEnabledFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = true
        )

    val appLockEnabled: StateFlow<Boolean> = repository.appLockEnabledFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val screenshotsAllowed: StateFlow<Boolean> = repository.screenshotsAllowedFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val privacySettingsState: StateFlow<PrivacySettingsUiState> = combine(
        appLockEnabled,
        screenshotsAllowed
    ) { appLockEnabled, screenshotsAllowed ->
        PrivacySettingsUiState(
            appLockEnabled = appLockEnabled,
            screenshotsAllowed = screenshotsAllowed
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PrivacySettingsUiState()
    )

    val debugProSettingsState: StateFlow<DebugProSettingsUiState> = combine(
        isPro,
        proEntitlementDebugController.overrideEnabledFlow
    ) { isPro, debugOverrideEnabled ->
        DebugProSettingsUiState(
            isPro = isPro,
            debugOverrideAvailable = proEntitlementDebugController.isAvailable,
            debugOverrideEnabled = debugOverrideEnabled
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DebugProSettingsUiState()
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setLanguage(lang: String) {
        viewModelScope.launch {
            repository.setLanguage(lang)
        }
    }

    fun setDocumentNamingMode(mode: DocumentNamingMode) {
        viewModelScope.launch {
            namingSettings.setDocumentNamingMode(mode)
        }
    }

    fun setAnalyticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAnalyticsEnabled(enabled)
        }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAppLockEnabled(enabled)
        }
    }

    fun setScreenshotsAllowed(enabled: Boolean) {
        viewModelScope.launch {
            repository.setScreenshotsAllowed(enabled)
        }
    }

    fun setDebugProOverrideEnabled(enabled: Boolean) {
        proEntitlementDebugController.setOverrideEnabled(enabled)
    }
}
