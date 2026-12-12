package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * The paper a document page lies on in Redesign B (`docs/design.md` -> Redesign B -> `document-paper`:
 * white in light, a soft grey-blue in dark), first read by the PostScan preview (postscan-b P3 fix,
 * Rafael 2026-12-12: "popraw"). This is the one public door to the named role; the value lives in
 * `RedesignBColor.kt`. Light or dark follows the provided palette (`BeamColors.current.isDark`).
 * Detail, the viewer and the opening placeholder keep `surface`.
 */
val BeamDocumentPaper: Color
    @Composable
    @ReadOnlyComposable
    get() = (if (BeamColors.current.isDark) RedesignBColor.dark else RedesignBColor.light).getValue("document-paper")
