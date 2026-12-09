package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * The colour pair of a folder (S3-B3a1, decision D4): six slots and the neutral pair of unfiled
 * documents, each a (container, content) pair in light and dark. This is the one public door to
 * the folder pairs of `docs/design.md` -> Redesign B; the pairs themselves stay internal to this
 * module. Which slot a folder takes is not decided here: the domain owns the slot number and one
 * mapping in the document feature joins the two.
 *
 * The six slots read the folder pairs in the order `dom, finanse, auto, zdrowie, praca,
 * gwarancje`. [Neutral] returns the provided palette's `folderChipContainer` / `folderChipContent`
 * values themselves, which under Redesign B are the `bez-folderu` pair. Light or dark follows the
 * provided palette (`BeamColors.current.isDark`).
 */
enum class BeamFolderTone(internal val key: String?) {
    Dom("dom"),
    Finanse("finanse"),
    Auto("auto"),
    Zdrowie("zdrowie"),
    Praca("praca"),
    Gwarancje("gwarancje"),
    Neutral(null);

    /** The fill of the folder's container: a badge, a tray, a tile. */
    val container: Color
        @Composable
        @ReadOnlyComposable
        get() = pairIn(BeamColors.current).first

    /** Text and glyphs drawn on [container]; every pair holds AA (4.5:1) on its container. */
    val content: Color
        @Composable
        @ReadOnlyComposable
        get() = pairIn(BeamColors.current).second

    /** The (container, content) pair of this tone in [palette]'s mode. */
    internal fun pairIn(palette: BeamPalette): Pair<Color, Color> {
        val folderKey = key ?: return palette.folderChipContainer to palette.folderChipContent
        val folders = if (palette.isDark) RedesignBColor.folderDark else RedesignBColor.folderLight
        return folders.getValue(folderKey)
    }

    companion object {
        /** The six folder slots in order; slot `n` of the domain is `slots[n]`. */
        val slots: List<BeamFolderTone> = listOf(Dom, Finanse, Auto, Zdrowie, Praca, Gwarancje)
    }
}
