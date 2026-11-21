package com.rafaelpaula.beamdocs.billing

import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.billing.ProEntitlementDebugController
import com.rafaelpaula.beamdocs.core.billing.ProUpgradeResult
import com.rafaelpaula.beamdocs.core.billing.ProUpgradeSource
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local entitlement reader used until Google Play Billing is implemented.
 * Upgrade requests do not unlock Pro in release builds.
 */
@Singleton
class LocalProAccessManager @Inject constructor(
    settingsRepository: SettingsRepository,
    debugController: ProEntitlementDebugController
) : ProAccessManager {

    override val isProUnlockedFlow: Flow<Boolean> = combine(
        settingsRepository.isProUnlockedFlow,
        debugController.overrideEnabledFlow
    ) { storedEntitlement, debugOverride ->
        storedEntitlement || debugOverride
    }

    override suspend fun requestUpgrade(source: ProUpgradeSource): ProUpgradeResult =
        ProUpgradeResult.BillingUnavailable
}
