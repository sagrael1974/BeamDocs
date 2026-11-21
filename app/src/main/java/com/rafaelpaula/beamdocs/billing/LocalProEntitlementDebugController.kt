package com.rafaelpaula.beamdocs.billing

import android.content.Context
import android.content.pm.ApplicationInfo
import com.rafaelpaula.beamdocs.core.billing.ProEntitlementDebugController
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalProEntitlementDebugController @Inject constructor(
    @ApplicationContext context: Context
) : ProEntitlementDebugController {
    override val isAvailable: Boolean =
        context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    private val overrideEnabled = MutableStateFlow(false)

    override val overrideEnabledFlow: Flow<Boolean> = overrideEnabled.asStateFlow()

    override fun setOverrideEnabled(enabled: Boolean) {
        if (isAvailable) {
            overrideEnabled.value = enabled
        }
    }
}
