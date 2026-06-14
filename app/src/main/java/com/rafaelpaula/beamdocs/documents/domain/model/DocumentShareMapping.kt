package com.rafaelpaula.beamdocs.documents.domain.model

import com.rafaelpaula.beamdocs.core.file.ShareableDocument

fun DocumentItem.toShareableDocument(): ShareableDocument =
    ShareableDocument(
        id = id,
        fileName = fileName,
        fileUri = fileUri
    )
