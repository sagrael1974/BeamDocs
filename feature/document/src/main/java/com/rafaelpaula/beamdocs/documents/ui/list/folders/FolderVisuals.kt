package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.core.ui.theme.BeamFolderTone
import com.rafaelpaula.beamdocs.folders.domain.model.FolderColorSlot
import com.rafaelpaula.beamdocs.folders.domain.model.folderColorSlotOf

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
