package com.rafaelpaula.beamdocs.navigation

internal sealed interface StartupState {
    data object Loading : StartupState
    data object Locked : StartupState
    data object Welcome : StartupState
    data object Documents : StartupState
}

internal fun resolveStartupState(
    appLockInitializing: Boolean,
    appLocked: Boolean,
    welcomeSeen: Boolean?
): StartupState = when {
    appLockInitializing -> StartupState.Loading
    appLocked -> StartupState.Locked
    welcomeSeen == null -> StartupState.Loading
    !welcomeSeen -> StartupState.Welcome
    else -> StartupState.Documents
}
