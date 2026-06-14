package com.rafaelpaula.beamdocs.core.privacy

import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PrivacyLogger @Inject constructor() {
    fun debug(code: SafeErrorCode, metadata: PrivacyMetadata = PrivacyMetadata.empty()) {
        Timber.d(format(code, metadata))
    }

    fun warn(code: SafeErrorCode, metadata: PrivacyMetadata = PrivacyMetadata.empty()) {
        Timber.w(format(code, metadata))
    }

    fun error(code: SafeErrorCode, metadata: PrivacyMetadata = PrivacyMetadata.empty()) {
        Timber.e(format(code, metadata))
    }

    private fun format(code: SafeErrorCode, metadata: PrivacyMetadata): String =
        if (metadata.isEmpty()) {
            "privacy_event=${code.value}"
        } else {
            "privacy_event=${code.value} metadata=${metadata.asLogString()}"
        }
}
