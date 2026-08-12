package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.backup.data.AutoRestoreValidEntry
import com.rafaelpaula.beamdocs.backup.data.BackupManifestDocument
import com.rafaelpaula.beamdocs.backup.data.DataAutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.data.ExternalPdfBackupReader
import com.rafaelpaula.beamdocs.backup.domain.RestoreBackupSourceType
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.util.concurrent.atomic.AtomicInteger

class RunAutoRestoreUseCaseTest {

    @Test
    fun folderRestoreAcceptsMoreThanFreeCapacityWithoutApplyingCreationLimit() = runTest {
        val reader = mock<ExternalPdfBackupReader>()
        val documentsRepository = mock<DocumentsRepository>()
        val foldersRepository = mock<FoldersRepository>()
        val documentStore = mock<SecureDocumentStore>()
        val ocrScheduler = mock<OcrScheduler>()
        val savedCount = AtomicInteger()
        val savedWrites = mutableListOf<Pair<String, Boolean>>()
        val selectedRef = restoreRef(entryCount = 61)

        whenever(reader.isSameManifest(selectedRef)).thenReturn(true)
        whenever(foldersRepository.getFolders()).thenReturn(flowOf(emptyList()))
        whenever(foldersRepository.createFolder("Receipts")).thenReturn(7L)
        whenever(documentStore.savePdf(any(), any())).thenAnswer { invocation ->
            "plain/${invocation.getArgument<String>(1)}"
        }
        whenever(documentStore.validatePdf(any())).thenReturn(PdfValidationResult.Valid(pageCount = 1, sizeBytes = 1))
        whenever(documentStore.generateThumbnail(any())).thenAnswer { invocation ->
            "thumbnail/${invocation.getArgument<String>(0)}.jpg"
        }
        whenever(documentStore.securePdf(any())).thenAnswer { invocation ->
            "secure/${invocation.getArgument<String>(0)}"
        }
        whenever(
            documentsRepository.saveDocument(
                fileName = any(),
                fileUri = any(),
                thumbnailUri = any(),
                pageCount = any(),
                fileSizeBytes = anyOrNull(),
                requiresSignature = any(),
                sourceType = any(),
                isPending = any()
            )
        ).thenAnswer { invocation ->
            savedWrites += invocation.getArgument<String>(6) to invocation.getArgument<Boolean>(7)
            savedCount.incrementAndGet().toLong()
        }

        val result = RunAutoRestoreUseCase(
            reader = reader,
            documentsRepository = documentsRepository,
            foldersRepository = foldersRepository,
            documentStore = documentStore,
            ocrScheduler = ocrScheduler
        )(selectedRef)

        assertEquals(61, result.restored)
        assertEquals(0, result.skipped)
        assertEquals(0, result.failed)
        assertEquals(61, savedCount.get())
        assertTrue(savedWrites.all { (sourceType, isPending) ->
            sourceType == SOURCE_TYPE_RESTORE && !isPending
        })
    }

    private fun restoreRef(entryCount: Int): DataAutoRestoreSelectedRef =
        DataAutoRestoreSelectedRef(
            sourceLabel = "Manual",
            sourceType = RestoreBackupSourceType.MANUAL,
            manifestIdentity = "manifest",
            manifestUri = mock(),
            sourceFolderUri = mock(),
            backupUpdatedAt = 1L,
            entries = (1..entryCount).map { index ->
                AutoRestoreValidEntry(
                    manifestDocument = BackupManifestDocument(
                        documentId = index.toLong(),
                        folderId = null,
                        folderName = "Receipts",
                        relativePath = "documents/$index.pdf",
                        backupFileName = "document-$index.pdf",
                        mimeType = "application/pdf",
                        byteSize = 1L,
                        createdAt = index.toLong(),
                        backedUpAt = index.toLong()
                    ),
                    pdfUri = mock()
                )
            }
        )
}
