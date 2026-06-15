package com.rafaelpaula.beamdocs.core.billing

import kotlinx.coroutines.flow.Flow

/**
 * Release-safe Pro access boundary.
 *
 * Implementations may read the current entitlement and start an upgrade flow,
 * but production callers must not manually mutate Pro state.
 */
interface ProAccessManager {
    val isProUnlockedFlow: Flow<Boolean>

    suspend fun requestUpgrade(source: ProUpgradeSource): ProUpgradeResult
}

enum class ProUpgradeSource {
    PAYWALL
}

enum class ProUpgradeResult {
    Started,
    BillingUnavailable
}
