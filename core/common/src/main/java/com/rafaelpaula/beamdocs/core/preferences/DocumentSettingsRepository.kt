package com.rafaelpaula.beamdocs.core.preferences

import kotlinx.coroutines.flow.Flow

const val FREE_MONTHLY_SCAN_PAGE_LIMIT = 20

data class ScanPageQuota(
    val usedPages: Int,
    val limitPages: Int = FREE_MONTHLY_SCAN_PAGE_LIMIT
) {
    val remainingPages: Int = (limitPages - usedPages).coerceAtLeast(0)
}

enum class FolderViewMode {
    LIST,
    GRID
}

interface DocumentSettingsRepository {
    val scanCountFlow: Flow<Int>
    val scanPageQuotaFlow: Flow<ScanPageQuota>
    val folderViewModeFlow: Flow<FolderViewMode>
    val folderViewModeUserChangedFlow: Flow<Boolean>

    suspend fun incrementScanCount()
    suspend fun addScannedPages(pageCount: Int)
    suspend fun setFolderViewMode(mode: FolderViewMode)
}
