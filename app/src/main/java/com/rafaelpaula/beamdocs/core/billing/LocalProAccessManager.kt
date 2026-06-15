package com.rafaelpaula.beamdocs.core.billing

import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local entitlement reader used until Google Play Billing is implemented.
 * Upgrade requests do not unlock Pro in release builds.
 */
@Singleton
class LocalProAccessManager @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ProAccessManager {

    override val isProUnlockedFlow: Flow<Boolean> = settingsRepository.isProUnlockedFlow

    override suspend fun requestUpgrade(source: ProUpgradeSource): ProUpgradeResult =
        ProUpgradeResult.BillingUnavailable
}
