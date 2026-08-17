package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognizer
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject

interface FinalPreSaveHeaderRecognitionUseCase {
    suspend operator fun invoke(
        pdfPath: String,
        createdAtMillis: Long
    ): PreSaveHeaderRecognitionResult
}

class DefaultFinalPreSaveHeaderRecognitionUseCase @Inject constructor(
    private val documentStore: SecureDocumentStore,
    private val recognizer: PreSaveHeaderRecognizer
) : FinalPreSaveHeaderRecognitionUseCase {
    override suspend operator fun invoke(
        pdfPath: String,
        createdAtMillis: Long
    ): PreSaveHeaderRecognitionResult =
        documentStore.withReadablePdfSuspending(pdfPath, ReadablePdfPurpose.OCR) { readablePdf ->
            recognizer.recognize(
                readablePdfPath = readablePdf.absolutePath,
                createdAtMillis = createdAtMillis
            )
        } ?: PreSaveHeaderRecognitionResult(status = PreSaveHeaderRecognitionStatus.NO_SIGNAL)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class FinalPreSaveHeaderRecognitionModule {
    @Binds
    abstract fun bindFinalPreSaveHeaderRecognitionUseCase(
        impl: DefaultFinalPreSaveHeaderRecognitionUseCase
    ): FinalPreSaveHeaderRecognitionUseCase
}
