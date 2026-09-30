package com.rafaelpaula.beamdocs.documents.domain.naming

import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT

/** PostScan imports keep the editable file name and review folders only. Detail is separate. */
object PostScanNamingPolicy {
    fun allowsNameSuggestion(sourceType: String): Boolean = sourceType != SOURCE_TYPE_IMPORT
}
