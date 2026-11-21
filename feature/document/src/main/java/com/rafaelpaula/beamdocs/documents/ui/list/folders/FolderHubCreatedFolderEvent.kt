package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem

data class FolderHubCreatedFolderEvent(
    val folder: FolderItem,
    val version: Int
)
