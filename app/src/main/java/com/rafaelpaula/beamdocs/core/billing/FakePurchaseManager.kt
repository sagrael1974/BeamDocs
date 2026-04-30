package com.rafaelpaula.beamdocs.core.billing

import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fake implementation of PurchaseManager for MVP.
 * Persists status in DataStore via SettingsRepository.
 */
@Singleton
class FakePurchaseManager @Inject constructor(
    private val settingsRepository: SettingsRepository
) : PurchaseManager {

    override val isProUnlockedFlow: Flow<Boolean> = settingsRepository.isProUnlockedFlow

    override suspend fun setProStatus(unlocked: Boolean) {
        settingsRepository.setProStatus(unlocked)
    }
}
