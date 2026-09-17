package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.documents.domain.classifier.CategoryFolderAliases
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestion
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionConfidence
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionPolicy
import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.documents.domain.model.findByProposedName
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Resolves a Smart Organization target to a matching existing folder or creates
 * the supplied proposal when no match exists. Existing multilingual category
 * aliases always win over creating a duplicate folder.
 */
class ResolveTargetFolderUseCase @Inject constructor(
    private val foldersRepository: FoldersRepository
) {
    suspend operator fun invoke(
        category: String?,
        confidence: Float?,
        proposedName: String?,
        allowCategoryAliasWhenProposalMissing: Boolean = false,
        creationFailureHandling: FolderCreationFailureHandling = FolderCreationFailureHandling.Propagate
    ): Long? {
        val folderableCategory = FolderSuggestionPolicy.computeFolderSuggestion(
            categoryKey = category,
            confidence = FolderSuggestionConfidence.fromAnalysisConfidence(confidence)
        ).allowedCategoryKey() ?: return null
        val normalizedProposal = proposedName?.trim()?.takeIf { it.isNotBlank() }
        if (normalizedProposal == null && !allowCategoryAliasWhenProposalMissing) return null
        val folders = foldersRepository.getFolders().first()
        val existing = folders.findByProposedName(normalizedProposal)
            ?: folders.firstOrNull { folder ->
                CategoryFolderAliases.matches(folderableCategory, folder.name)
            }
        if (existing != null) return existing.id
        if (normalizedProposal == null) return null

        return try {
            foldersRepository.createFolder(normalizedProposal)
        } catch (error: FolderException) {
            if (creationFailureHandling == FolderCreationFailureHandling.ReturnNull) {
                null
            } else {
                throw error
            }
        }
    }

    private fun FolderSuggestion.allowedCategoryKey(): String? =
        (this as? FolderSuggestion.Allowed)?.categoryKey
}

enum class FolderCreationFailureHandling {
    Propagate,
    ReturnNull
}
