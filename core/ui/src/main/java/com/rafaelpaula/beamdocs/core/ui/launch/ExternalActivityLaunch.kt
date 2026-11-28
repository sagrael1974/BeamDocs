package com.rafaelpaula.beamdocs.core.ui.launch

import android.content.ActivityNotFoundException

/**
 * Starts an external activity (a system picker, for example) and translates the one failure
 * that means "no app on this device can handle it".
 *
 * `ActivityResultLauncher.launch` throws [ActivityNotFoundException] synchronously when no app
 * handles the intent, and then its result callback never runs. This is the single place that
 * decides which exception counts as "no handler": only [ActivityNotFoundException] calls
 * [onNoHandler]; any other exception propagates as the same instance and [onNoHandler] is not
 * called. Taking [launch] as a lambda keeps `:core:ui` free of the activity-result dependency.
 *
 * Returns true when [launch] returned normally, false when it found no handler.
 */
fun launchOrNoHandler(launch: () -> Unit, onNoHandler: () -> Unit): Boolean {
    try {
        launch()
    } catch (_: ActivityNotFoundException) {
        onNoHandler()
        return false
    }
    return true
}
