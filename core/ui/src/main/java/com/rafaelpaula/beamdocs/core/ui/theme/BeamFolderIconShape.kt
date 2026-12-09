package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Shape

/**
 * The folder icon shape (S3-B3a2, `docs/design.md` -> Redesign B -> Folder appearance): circular
 * corners of 29/100 of the side. This is the one public door to it; the value lives in
 * `RedesignBShape.kt` and no other file writes it. Screens draw it through `BeamFolderSquircle`.
 */
val BeamFolderIconShape: Shape get() = RedesignBFolderIconShape
