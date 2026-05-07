package com.rafaelpaula.beamdocs.core.errors

import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ErrorTracker @Inject constructor(
    private val settingsRepository: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val crashlytics = FirebaseCrashlytics.getInstance()
    @Volatile
    private var diagnosticsEnabled = false

    init {
        settingsRepository.analyticsEnabledFlow
            .onEach { enabled ->
                diagnosticsEnabled = enabled
                crashlytics.setCrashlyticsCollectionEnabled(enabled)
            }
            .launchIn(scope)
    }

    /** Log a non-fatal exception with optional context keys. */
    fun logNonFatal(throwable: Throwable, context: String? = null) {
        Timber.e(throwable, "NonFatal: $context")
        if (!diagnosticsEnabled) return
        context?.let { crashlytics.setCustomKey("context", it) }
        crashlytics.recordException(throwable)
    }

    /** Set a custom key for additional crash context. */
    fun setKey(key: String, value: String) {
        if (!diagnosticsEnabled) return
        crashlytics.setCustomKey(key, value)
    }
}
