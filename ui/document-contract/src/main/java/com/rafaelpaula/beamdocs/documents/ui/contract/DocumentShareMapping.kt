package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import com.rafaelpaula.beamdocs.core.file.ShareableDocument
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentDisplayNameResolver

/**
 * The document as the share, open-with and print paths need it, or `null` when it has no readable
 * file: sharing hands a path to `FileProvider`, so a document whose artifact the data layer could
 * not resolve has nothing to hand over (slice 4C-4). Every caller already treats a missing intent
 * as "file unavailable", which is the same outcome.
 *
 * Only single-document reads carry [DocumentItem.currentPdfPath]; a list row never does, so the list share
 * path re-reads the row it is about to share.
 *
 * The display name is the list title, resolved from the same inputs the list uses, so a shared copy
 * goes by the name the user sees in BeamDocs.
 */
fun DocumentItem.toShareableDocument(): ShareableDocument? =
    currentPdfPath?.let { path ->
        ShareableDocument(
            id = id,
            fileName = fileName,
            displayName = DocumentDisplayNameResolver.resolve(
                document = this,
                displayName = DisplayNameFormatter.fromPdfFileName(fileName)
            ),
            pdfPath = path
        )
    }
