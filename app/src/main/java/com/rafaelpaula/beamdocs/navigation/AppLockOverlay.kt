package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.rafaelpaula.beamdocs.applock.AppLockGate
import com.rafaelpaula.beamdocs.applock.AppLockViewModel
import com.rafaelpaula.beamdocs.applock.createAppLockCredentialIntent
import com.rafaelpaula.beamdocs.core.security.AppLockUiState

/**
 * The lock gate is drawn above the scan-flow covers. A gate that another
 * surface can cover is a privacy hole of its own, and an import that finishes
 * while the lock arms would otherwise strand the app under its own overlay.
 */
@Composable
internal fun AppLockOverlay(
    appLockState: AppLockUiState,
    appLockViewModel: AppLockViewModel
) {
    val context = LocalContext.current
    val appUnlockLauncher = rememberAppUnlockLauncher(appLockViewModel)
    AppLockGate(
        isLocked = true,
        authenticationPromptPending = appLockState.authenticationPromptPending,
        onUnlockClick = {
            val intent = context.createAppLockCredentialIntent() ?: return@AppLockGate
            appLockViewModel.onAuthenticationPromptShown()
            appUnlockLauncher.launch(intent)
        }
    )
}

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
