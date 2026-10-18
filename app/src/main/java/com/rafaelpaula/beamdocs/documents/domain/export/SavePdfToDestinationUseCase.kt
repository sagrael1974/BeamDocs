package com.rafaelpaula.beamdocs.documents.domain.export

import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

class SavePdfToDestinationUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val pdfAccess: DocumentPdfAccess,
    private val destinationWriter: PdfDestinationWriter
) {
    suspend operator fun invoke(
        documentId: Long,
        destination: OperationalUri
    ): SavePdfToDestinationResult = withContext(Dispatchers.IO) {
        documentsRepository.getDocument(documentId)
            ?: return@withContext SavePdfToDestinationResult.DocumentMissing
        val read = pdfAccess.withPdf(documentId, DocumentPdfPurpose.EXPORT) { readablePdf ->
            if (!readablePdf.exists() || !readablePdf.isFile || !readablePdf.canRead()) {
                return@withPdf SavePdfToDestinationResult.SourceUnavailable
            }
            destinationWriter.writePdf(destination, readablePdf)
        }
        (read as? DocumentPdfReadResult.Read)?.value ?: SavePdfToDestinationResult.SourceUnavailable
    }

    companion object {
        const val DEFAULT_EXPORT_FILE_NAME = "beamdocs-export.pdf"
        const val PDF_MIME_TYPE = "application/pdf"
    }
}

interface PdfDestinationWriter {
    fun writePdf(destination: OperationalUri, sourcePdf: File): SavePdfToDestinationResult
}

sealed interface SavePdfToDestinationResult {
    data object Success : SavePdfToDestinationResult
    data object DocumentMissing : SavePdfToDestinationResult
    data object SourceUnavailable : SavePdfToDestinationResult
    data object WriteFailed : SavePdfToDestinationResult
}
