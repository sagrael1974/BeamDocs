package com.rafaelpaula.beamdocs.documents.domain.classifier

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.ResolveTargetFolderUseCase
import com.rafaelpaula.beamdocs.testutils.common.quality.FolderObservation
import com.rafaelpaula.beamdocs.testutils.common.quality.FolderQualityCorpus
import com.rafaelpaula.beamdocs.testutils.common.quality.FolderQualityFixture
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityCorpusGuards
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityEvaluation
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityFolder
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityMemoryState
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityReport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Runs the folder libraries of the quality plan (`docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md`)
 * against today's folder decision and prints the privacy-safe report.
 *
 * There is no single domain folder decision yet (slice 5 adds it), so [observe] reproduces the
 * order `DocumentDetailEnrichmentLoader.load` uses for a document without a folder: policy gate,
 * category preference, alias match through [ResolveTargetFolderUseCase], then a new-folder
 * proposal at high confidence. Correction memory lives in `:data:documents`; cases that depend on
 * it are reported as `NOT_EVALUATED` instead of being guessed.
 */
class FolderQualityReportTest {

    @Test
    fun `folder quality report is privacy safe and covers every library`() = runTest {
        val rows = FolderQualityCorpus.contract.map { fixture ->
            val observation = observe(fixture, fixture.library.folders)
            val permutations = FolderQualityCorpus.permutations(fixture.library.folders)
                .map { observe(fixture, it) }
            QualityEvaluation.evaluateFolder(fixture, observation, permutations)
        }
        val report = QualityReport(emptyList(), emptyList(), rows).render()

        println(report)

        assertEquals(FolderQualityCorpus.contract.size, rows.size)
        assertEquals(
            emptyList<String>(),
            QualityCorpusGuards.reportViolations(report, emptyList(), FolderQualityCorpus.contract)
        )
    }

    private suspend fun observe(fixture: FolderQualityFixture, folders: List<QualityFolder>): FolderObservation {
        if (fixture.library.memory != QualityMemoryState.None) return FolderObservation.NotEvaluated
        val confidence = if (fixture.highConfidence) HIGH_CONFIDENCE else MEDIUM_CONFIDENCE
        val folderConfidence = FolderSuggestionConfidence.fromAnalysisConfidence(confidence)
        val allowed = FolderSuggestionPolicy.computeFolderSuggestion(fixture.categoryKey, folderConfidence)
            as? FolderSuggestion.Allowed
            ?: return FolderObservation.None
        fixture.library.categoryPreference[allowed.categoryKey]
            ?.let { id -> folders.firstOrNull { it.id == id } }
            ?.let { return FolderObservation.Existing(it.id) }
        ResolveTargetFolderUseCase(LibraryFoldersRepository(folders))(
            category = fixture.categoryKey,
            confidence = confidence,
            proposedName = null,
            allowCategoryAliasWhenProposalMissing = true
        )?.let { return FolderObservation.Existing(it) }
        return if (folderConfidence == FolderSuggestionConfidence.HIGH) {
            FolderObservation.Proposed(allowed.categoryKey)
        } else {
            FolderObservation.None
        }
    }

    /** Read-only library: any write means the decision tried to create or change a folder. */
    private class LibraryFoldersRepository(folders: List<QualityFolder>) : FoldersRepository {
        private val items = folders.map { FolderItem(id = it.id, name = it.name, createdAt = 0L) }

        override fun getFolders(): Flow<List<FolderItem>> = flowOf(items)
        override suspend fun getFolderById(id: Long): FolderItem? = items.firstOrNull { it.id == id }
        override suspend fun getPreferredFolderForCategory(category: String): FolderItem? = null
        override suspend fun createFolder(name: String): Long = error("reading a suggestion created a folder")
        override suspend fun deleteFolder(id: Long) = error("unexpected write")
        override suspend fun deleteFolderKeepingDocuments(id: Long) = error("unexpected write")
        override suspend fun renameFolder(id: Long, newName: String) = error("unexpected write")
        override suspend fun setFolderPinned(folderId: Long, pinned: Boolean) = error("unexpected write")
        override suspend fun recordFolderPreference(category: String?, folderId: Long?) = error("unexpected write")
    }

    private companion object {
        const val HIGH_CONFIDENCE = 0.91f
        const val MEDIUM_CONFIDENCE = 0.5f
    }
}
