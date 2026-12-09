package com.rafaelpaula.beamdocs.documents.ui.list.folders

import androidx.compose.ui.graphics.vector.ImageVector
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamFolderTone
import com.rafaelpaula.beamdocs.folders.domain.model.FolderColorSlot
import com.rafaelpaula.beamdocs.folders.domain.model.FolderGlyph
import com.rafaelpaula.beamdocs.folders.domain.model.folderColorSlotOf
import com.rafaelpaula.beamdocs.folders.domain.model.folderGlyphOf

/**
 * The tone of a folder (S3-B3a1): the one mapping from a folder id to its [BeamFolderTone]. The
 * domain picks the slot from the id alone ([folderColorSlotOf]); the theme owns the colours. No
 * document, unfiled, takes the neutral pair. Nothing else computes a slot.
 */
internal fun folderToneOf(folderId: Long?): BeamFolderTone {
    if (folderId == null) return BeamFolderTone.Neutral
    return toneOfSlot(folderId)
}

/**
 * The tone of a document's folder as its card draws it: the folder's tone while the card can name
 * the folder, the neutral pair when it cannot. A folder id whose name is not resolved (the folders
 * have not loaded yet, or the id points at no folder) is drawn as unfiled, so the badge text
 * (`Bez folderu`) and its colour never disagree.
 */
internal fun documentFolderToneOf(folderId: Long?, folderName: String?): BeamFolderTone =
    folderToneOf(folderId.takeIf { folderName != null })

/**
 * The look of a folder's squircle on its tile and hero (S3-B3a2): the tone from the id, the glyph
 * from the name ([folderGlyphOf]). No folder (`Bez folderu`, [folderId] null) is the neutral tone
 * with the archive glyph and has no name-based glyph. Unlike [documentFolderToneOf], a tile or hero
 * always knows its folder, so the tone follows the id alone.
 */
internal fun folderVisualsOf(folderId: Long?, folderName: String?): FolderVisuals {
    if (folderId == null) return FolderVisuals(BeamFolderTone.Neutral, BeamIcons.Archive)
    return FolderVisuals(folderToneOf(folderId), folderGlyphVector(folderGlyphOf(folderName.orEmpty())))
}

/** A folder's tone and glyph vector, as [BeamFolderSquircle][com.rafaelpaula.beamdocs.core.ui.components.BeamFolderSquircle] draws them. */
internal data class FolderVisuals(val tone: BeamFolderTone, val glyph: ImageVector)

/** The one choice of vector per [FolderGlyph] (`:core:ui` does not know the domain's glyphs). */
internal fun folderGlyphVector(glyph: FolderGlyph): ImageVector = when (glyph) {
    FolderGlyph.Receipt -> BeamIcons.Receipt
    FolderGlyph.Contract -> BeamIcons.Contract
    FolderGlyph.Percent -> BeamIcons.Percent
    FolderGlyph.Pencil -> BeamIcons.Edit
    FolderGlyph.Heart -> BeamIcons.Heart
    FolderGlyph.Wallet -> BeamIcons.Wallet
    FolderGlyph.Umbrella -> BeamIcons.Umbrella
    FolderGlyph.Envelope -> BeamIcons.Envelope
    FolderGlyph.Car -> BeamIcons.Car
    FolderGlyph.Briefcase -> BeamIcons.Briefcase
    FolderGlyph.House -> BeamIcons.Home
    FolderGlyph.ShieldCheck -> BeamIcons.ShieldCheck
    FolderGlyph.Folder -> BeamIcons.Folder
}

private fun toneOfSlot(folderId: Long): BeamFolderTone {
    return when (folderColorSlotOf(folderId)) {
        FolderColorSlot.One -> BeamFolderTone.slots[0]
        FolderColorSlot.Two -> BeamFolderTone.slots[1]
        FolderColorSlot.Three -> BeamFolderTone.slots[2]
        FolderColorSlot.Four -> BeamFolderTone.slots[3]
        FolderColorSlot.Five -> BeamFolderTone.slots[4]
        FolderColorSlot.Six -> BeamFolderTone.slots[5]
    }
}
