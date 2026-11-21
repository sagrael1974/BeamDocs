package com.rafaelpaula.beamdocs.applock

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import com.rafaelpaula.beamdocs.core.security.BeamSecurityPolicy

@Composable
fun SecureWindowForRoute(
    route: String?,
    appLockEnabled: Boolean = false,
    screenshotsAllowed: Boolean = false
) {
    val activity = LocalContext.current.findActivity()
    val requireSecureWindow = BeamSecurityPolicy.requiresSecureWindow(
        route = route,
        appLockEnabled = appLockEnabled,
        screenshotsAllowed = screenshotsAllowed
    )

    DisposableEffect(activity, requireSecureWindow) {
        if (activity != null) {
            if (requireSecureWindow) {
                activity.window.setFlags(
                    WindowManager.LayoutParams.FLAG_SECURE,
                    WindowManager.LayoutParams.FLAG_SECURE
                )
            } else {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }

        onDispose {
            if (activity != null && requireSecureWindow) {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
