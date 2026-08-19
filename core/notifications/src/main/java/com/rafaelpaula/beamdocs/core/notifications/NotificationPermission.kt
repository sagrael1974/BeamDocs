package com.rafaelpaula.beamdocs.core.notifications

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * The one place that decides whether BeamDocs may post a notification. The same rule used
 * to be written out three times - the reminder worker, post-scan review and the document
 * detail reminder sheet - and one copy hid the Android lookups behind fully qualified names,
 * so a change to the rule would have had to find all three by hand.
 */
object NotificationPermission {
    /** True when the platform needs no runtime grant, or the user granted POST_NOTIFICATIONS. */
    fun canPost(context: Context): Boolean = canPost(
        sdkInt = Build.VERSION.SDK_INT,
        isPermissionGranted = {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        }
    )

    /**
     * The decision itself, free of Android lookups so it can be unit tested. [isPermissionGranted]
     * is only asked on API 33+, where the runtime grant exists at all - below that the permission
     * is granted at install time and must not be queried.
     */
    internal fun canPost(sdkInt: Int, isPermissionGranted: () -> Boolean): Boolean =
        sdkInt < Build.VERSION_CODES.TIRAMISU || isPermissionGranted()
}
