package com.rafaelpaula.beamdocs.navigation

import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.settings.ui.AppLockCredentialResult
import com.rafaelpaula.beamdocs.settings.ui.SettingsPlatformHost

private const val PRIVACY_POLICY_URL = "https://sagrael1974.github.io/beamdocs-privacy/"

/**
 * Builds the platform capabilities the root Settings route asks for.
 *
 * This is the shell's side of the Settings boundary: it owns the Context, the Intents and the
 * credential launcher, and reports outcomes back as plain values. It decides nothing — whether a
 * confirmed credential enables App Lock is still the feature's call.
 *
 * Both external destinations report themselves as trusted only after their start succeeded (see
 * [startTrustedExternal]), so returning from them does not trip the App Lock gate, and a start that
 * failed leaves the next real background locking as usual.
 */
@Composable
internal fun rememberSettingsPlatformHost(
    onTrustedExternalActivityStarted: () -> Unit
): SettingsPlatformHost {
    val context = LocalContext.current
    // The launcher is created once, so the callback that consumes its result is held in a slot the
    // request fills in just before launching.
    val pendingCredentialResult = remember { mutableStateOf<((AppLockCredentialResult) -> Unit)?>(null) }
    val credentialLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        pendingCredentialResult.value?.invoke(AppLockCredentialResult.Completed(result.resultCode))
        pendingCredentialResult.value = null
    }

    return remember(context, credentialLauncher, onTrustedExternalActivityStarted) {
        SettingsPlatformHost(
            isDeviceCredentialAvailable = { context.keyguardManager()?.isDeviceSecure == true },
            requestDeviceCredential = { onResult ->
                val intent = context.createAppLockCredentialIntent()
                if (intent == null) {
                    onResult(AppLockCredentialResult.Unavailable)
                } else {
                    pendingCredentialResult.value = onResult
                    credentialLauncher.launch(intent)
                }
            },
            openPrivacyPolicy = { launchPrivacyPolicy(context, onTrustedExternalActivityStarted) },
            openStoreListing = { launchStoreListing(context, onTrustedExternalActivityStarted) },
        )
    }
}

/**
 * Opens the privacy policy in a browser. The marker is armed only after the start returned; a
 * start that throws propagates unchanged and arms nothing.
 */
internal fun launchPrivacyPolicy(context: Context, onTrustedExternalActivityStarted: () -> Unit) {
    startTrustedExternal(
        start = {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL)))
            true
        },
        onStarted = onTrustedExternalActivityStarted
    )
}

/**
 * Opens the store listing: the `market://` link first, the Play web page when no app handles
 * it. The marker is armed once, after whichever start returned; when both fail, the web
 * start's exception propagates unchanged and nothing is armed.
 */
internal fun launchStoreListing(context: Context, onTrustedExternalActivityStarted: () -> Unit) {
    startTrustedExternal(
        start = {
            try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${context.packageName}"))
                )
            } catch (_: ActivityNotFoundException) {
                context.startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}")
                    )
                )
            }
            true
        },
        onStarted = onTrustedExternalActivityStarted
    )
}

private fun Context.createAppLockCredentialIntent(): Intent? =
    keyguardManager()?.createConfirmDeviceCredentialIntent(
        getString(R.string.app_lock_prompt_title),
        getString(R.string.app_lock_prompt_body)
    )

private fun Context.keyguardManager(): KeyguardManager? =
    getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
