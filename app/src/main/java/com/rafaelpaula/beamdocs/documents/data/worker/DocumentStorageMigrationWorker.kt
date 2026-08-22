package com.rafaelpaula.beamdocs.documents.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.rafaelpaula.beamdocs.documents.domain.migration.DocumentStorageMigrationResult
import com.rafaelpaula.beamdocs.documents.domain.migration.MigrateExistingDocumentStorageUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

@HiltWorker
class DocumentStorageMigrationWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val migrateExistingDocumentStorage: MigrateExistingDocumentStorageUseCase
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result =
        DocumentStorageMigrationWorkerResultPolicy.toWorkResult(
            migrateExistingDocumentStorage()
        )

    companion object {
        const val UNIQUE_WORK_NAME = "document_storage_migration"
        const val KEY_MIGRATED = "migrated"
        const val KEY_SKIPPED = "skipped"
        const val KEY_FAILED = "failed"
        const val KEY_PLAINTEXT_LEFTOVERS = "plaintext_leftovers"
        private const val MIGRATION_BACKOFF_SECONDS = 30L

        fun createRequest(): OneTimeWorkRequest =
            OneTimeWorkRequestBuilder<DocumentStorageMigrationWorker>()
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    MIGRATION_BACKOFF_SECONDS,
                    TimeUnit.SECONDS
                )
                .build()
    }
}

internal object DocumentStorageMigrationWorkerResultPolicy {
    fun toWorkResult(result: DocumentStorageMigrationResult): ListenableWorker.Result {
        val output = result.toOutputData()
        return if (result.hasIssues) {
            ListenableWorker.Result.failure(output)
        } else {
            ListenableWorker.Result.success(output)
        }
    }

    private fun DocumentStorageMigrationResult.toOutputData(): Data =
        workDataOf(
            DocumentStorageMigrationWorker.KEY_MIGRATED to migrated,
            DocumentStorageMigrationWorker.KEY_SKIPPED to skipped,
            DocumentStorageMigrationWorker.KEY_FAILED to failed,
            DocumentStorageMigrationWorker.KEY_PLAINTEXT_LEFTOVERS to plaintextLeftovers
        )
}
