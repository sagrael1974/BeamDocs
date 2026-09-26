package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.documents.domain.classifier.AliasMatch
import com.rafaelpaula.beamdocs.documents.domain.classifier.CategoryFolderAliases
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderDecisionPolicy
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestion
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionConfidence
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionPolicy
import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.documents.domain.model.findByProposedName
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Resolves the folder the user confirmed for a Smart Organization suggestion.
 *
 * The confirmed name wins: an existing folder of that name is reused, and a name the user chose
 * that is not a category alias is created as-is. Only a category name (an alias in any language)
 * is redirected to the single existing alias folder, so a language change never creates a
 * duplicate; when several alias folders fit, nothing is picked and nothing is created.
 *
 * A confirmed suggestion of an existing folder ([suggestedFolder]) is that folder, by ID: it moves
 * there even after a rename, and when the folder is gone nothing is picked and nothing is created.
 */
class ResolveTargetFolderUseCase @Inject constructor(
    private val foldersRepository: FoldersRepository
) {
    suspend operator fun invoke(
        category: String?,
        confidence: Float?,
        proposedName: String?,
        suggestedFolder: SuggestedExistingFolder? = null,
        creationFailureHandling: FolderCreationFailureHandling = FolderCreationFailureHandling.Propagate
    ): Long? {
        val folderableCategory = FolderSuggestionPolicy.computeFolderSuggestion(
            categoryKey = category,
            confidence = FolderSuggestionConfidence.fromAnalysisConfidence(confidence)
        ).allowedCategoryKey() ?: return null
        val normalizedProposal = proposedName?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val folders = foldersRepository.getFolders().first()
        if (suggestedFolder != null && normalizedProposal == suggestedFolder.name.trim()) {
            return folders.firstOrNull { it.id == suggestedFolder.id }?.id
        }
        folders.findByProposedName(normalizedProposal)?.let { return it.id }
        if (CategoryFolderAliases.matches(folderableCategory, normalizedProposal)) {
            when (val match = FolderDecisionPolicy.matchAlias(folderableCategory, folders)) {
                is AliasMatch.Unique -> return match.folder.id
                AliasMatch.Ambiguous -> return null
                AliasMatch.None -> Unit
            }
        }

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

/** The existing folder a Smart suggestion showed: its ID and the name it was shown under. */
data class SuggestedExistingFolder(val id: Long, val name: String)

enum class FolderCreationFailureHandling {
    Propagate,
    ReturnNull
}
