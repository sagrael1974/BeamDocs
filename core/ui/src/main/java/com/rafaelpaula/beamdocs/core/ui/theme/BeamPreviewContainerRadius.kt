package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.unit.Dp

/**
 * The preview container's corner (`docs/design.md` -> Redesign B -> `previewContainer`, 36 dp), first
 * used by the PostScan preview in Redesign B (postscan-b P3). This is the one public door to it; the
 * value lives in `RedesignBShape.kt` and no other file writes it. Detail and the viewer keep
 * `BeamRadius.md`.
 */
val BeamPreviewContainerRadius: Dp get() = RedesignBRadius.previewContainer
