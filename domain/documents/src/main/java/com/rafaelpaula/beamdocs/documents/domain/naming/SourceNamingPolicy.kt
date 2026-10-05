package com.rafaelpaula.beamdocs.documents.domain.naming

import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT

/**
 * Imports keep the name of the file the user picked: PostScan and Detail review only their
 * folder. Scans keep every name proposal.
 */
object SourceNamingPolicy {
    fun allowsNameSuggestion(sourceType: String): Boolean = sourceType != SOURCE_TYPE_IMPORT
}
