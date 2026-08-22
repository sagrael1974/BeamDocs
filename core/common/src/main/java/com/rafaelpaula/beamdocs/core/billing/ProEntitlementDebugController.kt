package com.rafaelpaula.beamdocs.core.billing

import kotlinx.coroutines.flow.Flow

/**
 * In-memory QA override for debuggable builds.
 *
 * Release behavior must remain a no-op and ProAccessManager remains the only
 * production entitlement source for feature gates.
 */
interface ProEntitlementDebugController {
    val isAvailable: Boolean
    val overrideEnabledFlow: Flow<Boolean>

    fun setOverrideEnabled(enabled: Boolean)
}
