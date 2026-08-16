package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.core.file.ShareableDocument
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem

fun DocumentItem.toShareableDocument(): ShareableDocument =
    ShareableDocument(
        id = id,
        fileName = fileName,
        fileUri = fileUri
    )
