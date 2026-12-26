package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * What the Fill and Sign editor draws on the page itself, in Redesign B (`docs/design.md` -> Redesign B
 * -> Signing on paper; wypelnij-b A, 2026-12-26): the selected element's toolbar and its frame. The page
 * is light paper in both themes, so these are the light roles in both and never follow the theme.
 * [BeamColors.onPaper] is the Quiet Professional pair, whose toolbar is grey and whose accent is Sage.
 * This is the one public door to them; the values live in `RedesignBColor.kt`.
 */
object BeamSigningOnPaper {
    /** The element toolbar and its arrow: `surface`, white. */
    val toolbar: Color get() = role("surface")

    /** The toolbar's icons, Done included: `primary`, sapphire. */
    val onToolbar: Color get() = role("primary")

    /** The line around the toolbar and its arrow, which sets it off the white paper: `primary`, as the frame. */
    val toolbarEdge: Color get() = role("primary")

    /** The selection frame and the resize knob's ring: `primary`, sapphire. */
    val frame: Color get() = role("primary")

    /** The knob inside its ring: `on-primary`, white. */
    val knob: Color get() = role("on-primary")

    private fun role(key: String): Color = RedesignBColor.light.getValue(key)
}
