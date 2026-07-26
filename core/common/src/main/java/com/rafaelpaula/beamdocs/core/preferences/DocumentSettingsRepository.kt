package com.rafaelpaula.beamdocs.core.preferences

import kotlinx.coroutines.flow.Flow

interface DocumentSettingsRepository {
    val scanCountFlow: Flow<Int>

    suspend fun incrementScanCount()
}
