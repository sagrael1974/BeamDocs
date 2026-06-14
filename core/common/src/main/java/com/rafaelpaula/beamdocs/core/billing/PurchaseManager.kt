package com.rafaelpaula.beamdocs.core.billing

import kotlinx.coroutines.flow.Flow

/**
 * Central interface for handling PRO status and billing logic.
 */
interface PurchaseManager {
    /** Observable flow of the user's PRO status. */
    val isProUnlockedFlow: Flow<Boolean>

    /** For testing/MVP: Manually set the PRO status. */
    suspend fun setProStatus(unlocked: Boolean)
}
