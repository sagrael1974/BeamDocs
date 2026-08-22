package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.core.file.ShareableDocument
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem

/**
 * The document as the share, open-with and print paths need it, or `null` when it has no readable
 * file: sharing hands a path to `FileProvider`, so a document whose artifact the data layer could
 * not resolve has nothing to hand over (slice 4C-4). Every caller already treats a missing intent
 * as "file unavailable", which is the same outcome.
 *
 * Only single-document reads carry [DocumentItem.pdfPath]; a list row never does, so the list share
 * path re-reads the row it is about to share.
 */
fun DocumentItem.toShareableDocument(): ShareableDocument? =
    pdfPath?.let { path ->
        ShareableDocument(
            id = id,
            fileName = fileName,
            pdfPath = path
        )
    }
