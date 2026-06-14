package com.rafaelpaula.beamdocs.documents.data.worker

import androidx.work.ListenableWorker
import com.rafaelpaula.beamdocs.documents.domain.migration.DocumentStorageMigrationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentStorageMigrationWorkerResultPolicyTest {

    @Test
    fun toWorkResult_returnsSuccessWithSafeCountsWhenMigrationHasNoIssues() {
        val result = DocumentStorageMigrationWorkerResultPolicy.toWorkResult(
            DocumentStorageMigrationResult(
                migrated = 2,
                skipped = 3,
                failed = 0,
                plaintextLeftovers = 0
            )
        )

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(2, result.outputData.getInt(DocumentStorageMigrationWorker.KEY_MIGRATED, -1))
        assertEquals(3, result.outputData.getInt(DocumentStorageMigrationWorker.KEY_SKIPPED, -1))
        assertEquals(0, result.outputData.getInt(DocumentStorageMigrationWorker.KEY_FAILED, -1))
        assertEquals(0, result.outputData.getInt(DocumentStorageMigrationWorker.KEY_PLAINTEXT_LEFTOVERS, -1))
    }

    @Test
    fun toWorkResult_returnsFailureWithSafeCountsWhenMigrationHasIssues() {
        val result = DocumentStorageMigrationWorkerResultPolicy.toWorkResult(
            DocumentStorageMigrationResult(
                migrated = 1,
                skipped = 0,
                failed = 1,
                plaintextLeftovers = 1
            )
        )

        assertTrue(result is ListenableWorker.Result.Failure)
        assertEquals(1, result.outputData.getInt(DocumentStorageMigrationWorker.KEY_MIGRATED, -1))
        assertEquals(1, result.outputData.getInt(DocumentStorageMigrationWorker.KEY_FAILED, -1))
        assertEquals(1, result.outputData.getInt(DocumentStorageMigrationWorker.KEY_PLAINTEXT_LEFTOVERS, -1))
    }
}
