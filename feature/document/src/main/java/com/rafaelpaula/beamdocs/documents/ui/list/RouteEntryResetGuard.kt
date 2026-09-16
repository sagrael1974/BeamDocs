package com.rafaelpaula.beamdocs.documents.ui.list

/**
 * Tells a new route entry, which resets the surface's query, filters and selection, from the same
 * entry rebuilt by a configuration change such as a rotation, which keeps them. Returning to a tab
 * restores its entry too, but that surface left composition without a configuration change, so it
 * still resets.
 */
internal class RouteEntryResetGuard {
    private var rebuiltByConfigurationChange = false

    fun onSurfaceDisposed(changingConfigurations: Boolean) {
        rebuiltByConfigurationChange = changingConfigurations
    }

    /** Answers once per entry: the flag is consumed, so the next real entry resets again. */
    fun shouldResetOnEntry(): Boolean {
        val reset = !rebuiltByConfigurationChange
        rebuiltByConfigurationChange = false
        return reset
    }
}
