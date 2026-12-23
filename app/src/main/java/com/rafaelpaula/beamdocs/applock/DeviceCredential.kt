package com.rafaelpaula.beamdocs.applock

import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.rafaelpaula.beamdocs.core.ui.R

/**
 * The only place that asks Android about the device's own screen lock. App Lock uses that lock and
 * creates no PIN of its own. Guard: `DeviceCredentialOwnershipTest`.
 */
interface DeviceCredential {
    /** Whether the device has a secure lock now. A device without a keyguard service has none. */
    fun isAvailable(): Boolean

    /** Android's prompt that confirms the device lock, or null when there is none to confirm. */
    fun confirmIntent(): Intent?

    /** The screens where the user can set a device lock, the most direct one first. */
    fun lockSetupIntents(): List<Intent>
}

class AndroidDeviceCredential(private val context: Context) : DeviceCredential {
    private val keyguardManager: KeyguardManager?
        get() = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager

    override fun isAvailable(): Boolean = keyguardManager?.isDeviceSecure == true

    override fun confirmIntent(): Intent? =
        keyguardManager?.createConfirmDeviceCredentialIntent(
            context.getString(R.string.app_lock_prompt_title),
            context.getString(R.string.app_lock_prompt_body)
        )

    override fun lockSetupIntents(): List<Intent> = listOf(
        Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD),
        Intent(Settings.ACTION_SECURITY_SETTINGS),
        Intent(Settings.ACTION_SETTINGS)
    )
}

@Composable
fun rememberDeviceCredential(): DeviceCredential {
    val context = LocalContext.current
    return remember(context) { AndroidDeviceCredential(context) }
}
