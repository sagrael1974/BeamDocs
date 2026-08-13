package com.rafaelpaula.beamdocs.core.platform

/**
 * Application version values read from the build, not hardcoded in UI.
 * Only the `app` module can read `BuildConfig`, so it provides this contract.
 */
data class AppVersionInfo(
    val versionName: String,
    val versionCode: Int
)
