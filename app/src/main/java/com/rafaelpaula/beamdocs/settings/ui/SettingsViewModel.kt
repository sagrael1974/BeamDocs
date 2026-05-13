package com.rafaelpaula.beamdocs.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.billing.PurchaseManager
import com.rafaelpaula.beamdocs.signatures.data.SignatureRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import android.net.Uri
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val purchaseManager: PurchaseManager,
    private val signatureRepository: SignatureRepository
) : ViewModel() {
    private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val themeMode: StateFlow<ThemeMode> = repository.themeModeFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ThemeMode.SYSTEM
        )

    val isPro: StateFlow<Boolean> = purchaseManager.isProUnlockedFlow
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

    fun setProStatus(unlocked: Boolean) {
        viewModelScope.launch {
            purchaseManager.setProStatus(unlocked)
        }
    }

    val analyticsEnabled: StateFlow<Boolean> = repository.analyticsEnabledFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = true
        )

    fun setAnalyticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAnalyticsEnabled(enabled)
        }
    }

    val savedSignature: StateFlow<SignatureItem?> = signatureRepository.savedSignatureFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    fun deleteSignature() {
        viewModelScope.launch {
            signatureRepository.deleteDefaultSignature()
        }
    }

    fun saveSignatureFromImage(uri: Uri) {
        viewModelScope.launch {
            val saved = signatureRepository.saveSignatureFromImage(uri)
            if (saved == null) {
                _events.send(SettingsEvent.ShowError(R.string.signature_error_save))
            }
        }
    }

    fun saveSignatureFromPdf(uri: Uri) {
        viewModelScope.launch {
            val saved = signatureRepository.saveSignatureFromPdf(uri)
            if (saved == null) {
                _events.send(SettingsEvent.ShowError(R.string.signature_error_save))
            }
        }
    }
}

sealed interface SettingsEvent {
    data class ShowError(val messageRes: Int) : SettingsEvent
}
