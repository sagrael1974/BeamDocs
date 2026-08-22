package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem

data class FolderHubCreatedFolderEvent(
    val folder: FolderItem,
    val version: Int
)
