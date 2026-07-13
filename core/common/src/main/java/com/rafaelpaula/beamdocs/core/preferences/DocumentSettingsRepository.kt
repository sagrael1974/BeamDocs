package com.rafaelpaula.beamdocs.core.preferences

import kotlinx.coroutines.flow.Flow

enum class FolderViewMode {
    LIST,
    GRID
}

interface DocumentSettingsRepository {
    val scanCountFlow: Flow<Int>
    val folderViewModeFlow: Flow<FolderViewMode>
    val folderViewModeUserChangedFlow: Flow<Boolean>

    suspend fun incrementScanCount()
    suspend fun setFolderViewMode(mode: FolderViewMode)
}
