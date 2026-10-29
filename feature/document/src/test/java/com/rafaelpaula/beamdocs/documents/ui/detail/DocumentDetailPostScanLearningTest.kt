package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.usecase.CheckDocumentCreationCapacityUseCase
import com.rafaelpaula.beamdocs.documents.domain.usecase.PostScanReviewResult
import com.rafaelpaula.beamdocs.documents.domain.usecase.PostScanReviewSaved
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify

/**
 * The learning that follows a completed post-scan save runs in its own coroutine. A failure there is
 * logged; that coroutine being cancelled is not a failure and logs nothing.
 */
class DocumentDetailPostScanLearningTest {

    private val errorTracker: ErrorTracker = mock()
    private val smartOrganization: DocumentSmartOrganizationCommands = mock()

    @Test
    fun `cancelled save learning logs nothing`() = runTest {
        smartOrganization.stub {
            onBlocking { recordPostScanSaveLearning(any(), any(), anyOrNull(), any()) } doSuspendableAnswer {
                currentCoroutineContext().job.cancel()
                throw IllegalStateException("db closed")
            }
        }

        saveAndLearn()

        verify(errorTracker, never()).logNonFatal(any(), anyOrNull())
    }

    @Test
    fun `failed save learning is logged`() = runTest {
        smartOrganization.stub {
            onBlocking { recordPostScanSaveLearning(any(), any(), anyOrNull(), any()) } doSuspendableAnswer {
                throw IllegalStateException("db closed")
            }
        }

        saveAndLearn()

        verify(errorTracker).logNonFatal(any(), eq("post_scan_review_learning_failed"))
    }

    private suspend fun TestScope.saveAndLearn() {
        val saved = PostScanReviewResult.Saved(
            PostScanReviewSaved(folderLearning = mock(), correctedTitle = null, shouldRecordFolderLearning = true)
        )
        val actions = DocumentDetailPostScanActions(
            postScanReviewCommands = mock { onBlocking { save(any()) } doReturn saved },
            smartOrganization = smartOrganization,
            checkDocumentCreationCapacity = mock<CheckDocumentCreationCapacityUseCase> {
                onBlocking { resolveLimit() } doReturn DocumentCreationLimit.Unlimited
            },
            repository = mock(),
            deleteDocument = mock(),
            errorTracker = errorTracker,
            dispatchers = mock()
        )

        actions.save(
            scope = backgroundScope,
            events = DocumentDetailEventEmitter(),
            doc = PENDING_DOCUMENT,
            action = DocumentDetailAction.SavePostScanReview(name = "Invoice", folderId = null, requiresSignature = false)
        )
        // advanceUntilIdle() does not wait for backgroundScope, where the learning runs.
        runCurrent()
    }

    private companion object {
        val PENDING_DOCUMENT = DocumentDetailUiModel(
            id = 10L,
            fileName = "document.pdf",
            displayName = "Document",
            formattedDate = "01 Mar 2026, 10:00",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "pdf:11111111-1111-4111-8111-111111111111",
            ocrStatus = OcrStatus.DONE,
            extractedText = null
        )
    }
}
