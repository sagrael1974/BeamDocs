package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem

/** Library rows as a list shows them: folder names and the readable thumbnail resolved in. */
internal fun List<DocumentItem>.toListUiModels(
    folderNamesById: Map<Long, String>,
    thumbnailMap: Map<Long, ResolvedThumbnail>
): List<DocumentUiModel> = map { doc ->
    doc.toUiModel()
        .withResolvedThumbnail(thumbnailMap[doc.id])
        .copy(folderName = doc.folderId?.let(folderNamesById::get))
}

private fun DocumentUiModel.withResolvedThumbnail(resolvedThumbnail: ResolvedThumbnail?): DocumentUiModel {
    if (resolvedThumbnail == null || resolvedThumbnail.ref != thumbnailRef) return this
    return copy(
        thumbnailUri = resolvedThumbnail.readablePath,
        thumbnailGeneration = resolvedThumbnail.generation
    )
}
