package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.rafaelpaula.beamdocs.applock.AppLockGate
import com.rafaelpaula.beamdocs.applock.AppLockViewModel
import com.rafaelpaula.beamdocs.applock.DeviceCredential
import com.rafaelpaula.beamdocs.core.security.AppLockGateMode
import com.rafaelpaula.beamdocs.core.security.AppLockGatePolicy
import com.rafaelpaula.beamdocs.core.security.AppLockUiState
import com.rafaelpaula.beamdocs.core.security.AppLockUnlockTap

/**
 * The lock gate is drawn above the scan-flow covers. A gate that another
 * surface can cover is a privacy hole of its own, and an import that finishes
 * while the lock arms would otherwise strand the app under its own overlay.
 *
 * The device lock can be set or removed while the app is away, so it is read when the gate appears
 * and on every resume, and never saved. [AppLockGatePolicy] decides; this only applies its answer.
 */
@Composable
internal fun AppLockOverlay(
    appLockState: AppLockUiState,
    appLockViewModel: AppLockViewModel,
    deviceCredential: DeviceCredential
) {
    val context = LocalContext.current
    var gateMode by remember(deviceCredential) {
        mutableStateOf(AppLockGatePolicy.mode(deviceCredential.isAvailable()))
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        gateMode = AppLockGatePolicy.mode(deviceCredential.isAvailable())
    }
    val appUnlockLauncher = rememberAppUnlockLauncher(appLockViewModel)
    AppLockGate(
        isLocked = true,
        mode = gateMode,
        authenticationPromptPending = appLockState.authenticationPromptPending,
        onUnlockClick = {
            val tap = AppLockGatePolicy.unlockTap(
                prompt = deviceCredential.confirmIntent(),
                isStartFailure = ::isActivityStartFailure
            ) { prompt ->
                appLockViewModel.onAuthenticationPromptShown()
                appUnlockLauncher.launch(prompt)
            }
            when (tap) {
                AppLockUnlockTap.PromptLaunched -> Unit
                AppLockUnlockTap.PromptNotStarted -> appLockViewModel.onAuthenticationPromptFinished()
                AppLockUnlockTap.DeviceLockRequired -> gateMode = AppLockGateMode.DeviceLockRequired
            }
        },
        onSetDeviceLockClick = {
            // A plain start: the setup screen must have no result that could reach the unlock launcher.
            AppLockGatePolicy.startLockSetup(
                candidates = deviceCredential.lockSetupIntents(),
                isStartFailure = ::isActivityStartFailure,
                start = context::startActivity
            )
        }
    )
}

/** What a start throws when no activity takes the intent or this app may not open it. */
private fun isActivityStartFailure(failure: RuntimeException): Boolean =
    failure is ActivityNotFoundException || failure is SecurityException

/** The credential prompt result feeds straight back into App Lock. */
@Composable
private fun rememberAppUnlockLauncher(
    appLockViewModel: AppLockViewModel
) = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult()
) { result ->
    appLockViewModel.onAuthenticationPromptFinished()
    if (result.resultCode == Activity.RESULT_OK) {
        appLockViewModel.onUnlockSucceeded()
    } else {
        appLockViewModel.refreshLockState()
    }
}
