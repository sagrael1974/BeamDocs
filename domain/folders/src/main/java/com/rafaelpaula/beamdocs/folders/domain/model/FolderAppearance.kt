package com.rafaelpaula.beamdocs.folders.domain.model

/**
 * The colour slot of a folder (S3-B3a1, Rafael 2026-12-09, decision D4): one of six, chosen
 * automatically from the folder id and from nothing else. The slot is a number only; the colours
 * belong to the UI theme, and one mapping in the document feature joins the two. Unfiled documents
 * have no slot and use the neutral pair. Folders with ids six apart share a slot by design.
 */
enum class FolderColorSlot { One, Two, Three, Four, Five, Six }

/**
 * The slot of [folderId]: `floorMod(id - 1, 6)`, so ids 1..6 take the six slots in order and id 7
 * starts again at the first. Any id, including 0 and a negative one, gets a valid slot.
 * (observed) An id is not kept across a restore, so a restored folder may get another colour.
 */
fun folderColorSlotOf(folderId: Long): FolderColorSlot {
    val slots = FolderColorSlot.entries
    return slots[Math.floorMod(folderId - 1, slots.size.toLong()).toInt()]
}
