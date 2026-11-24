package com.rafaelpaula.beamdocs.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutput
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutputCleaner
import com.rafaelpaula.beamdocs.settings.usecase.LoadSavedSignatureBitmapUseCase
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * State for Settings › My signature.
 *
 * Decoding the saved signature reads an encrypted file, but the dispatcher for it belongs to
 * [LoadSavedSignatureBitmapUseCase], not to this ViewModel: the caller does not pick where file
 * access runs. This flow therefore stays on the ViewModel scope's dispatcher and the use case
 * switches for the decode.
 */
@HiltViewModel
class SignatureSettingsViewModel @Inject constructor(
    private val signatureRepository: SavedSignatureRepository,
    private val loadSavedSignatureBitmap: LoadSavedSignatureBitmapUseCase,
    private val scannerOutputCleaner: ScannerOutputCleaner,
) : ViewModel() {
    private val _events = Channel<SignatureSettingsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val _isImportingSignature = MutableStateFlow(false)

    val savedSignature: StateFlow<SignatureItem?> = signatureRepository.savedSignatureFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val signatureSettingsState: StateFlow<SignatureSettingsUiState> = combine(
        savedSignature,
        _isImportingSignature
    ) { item, importing ->
        item to importing
    }
        .map { (item, importing) ->
            SignatureSettingsUiState(
                savedSignature = item,
                signatureBitmap = loadSavedSignatureBitmap(item),
                isImportingSignature = importing
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = SignatureSettingsUiState()
        )

    fun deleteSignature() {
        viewModelScope.launch {
            signatureRepository.deleteDefaultSignature()
        }
    }

    fun saveSignatureFromImage(uri: OperationalUri) {
        saveSignature(SignatureSource.Image(uri))
    }

    /** A one-page scan from the ML Kit scanner: once saved, its plaintext result file is removed (SEC2i). */
    fun saveSignatureFromPdf(output: ScannerOutput) {
        saveSignature(SignatureSource.Pdf(output.uri)) { scannerOutputCleaner.discard(output) }
    }

    /** Called only once the drawing is confirmed; a closed drawing never reaches the repository. */
    fun saveDrawnSignature(signature: DrawnSignature) {
        saveSignature(SignatureSource.Drawn(signature))
    }

    private fun saveSignature(source: SignatureSource, onSaved: suspend () -> Unit = {}) {
        viewModelScope.launch {
            _isImportingSignature.value = true
            try {
                if (signatureRepository.saveAsDefault(source) == null) {
                    _events.send(SignatureSettingsEvent.ShowError(R.string.signature_error_save))
                } else {
                    onSaved()
                }
            } finally {
                _isImportingSignature.value = false
            }
        }
    }
}
