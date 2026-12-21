package com.rafaelpaula.beamdocs.core.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector
import com.rafaelpaula.beamdocs.core.ui.icons.actions.BeamActionIcons
import com.rafaelpaula.beamdocs.core.ui.icons.documents.BeamDocumentIcons
import com.rafaelpaula.beamdocs.core.ui.icons.navigation.BeamNavigationIcons
import com.rafaelpaula.beamdocs.core.ui.icons.operations.BeamDocumentOperationIcons
import com.rafaelpaula.beamdocs.core.ui.icons.organization.BeamFolderGlyphIcons
import com.rafaelpaula.beamdocs.core.ui.icons.organization.BeamOrganizationIcons
import com.rafaelpaula.beamdocs.core.ui.icons.status.BeamStatusIcons
import com.rafaelpaula.beamdocs.core.ui.icons.storage.BeamStorageIcons

/**
 * Public, semantic registry for BeamDocs vector icons.
 *
 * Icons deliberately contain geometry only. Components own their tint, size,
 * surface, touch target, state treatment and animation.
 */
object BeamIcons {
    val Home: ImageVector get() = BeamNavigationIcons.Home
    val HomeActive: ImageVector get() = BeamNavigationIcons.HomeActive
    val Favorite: ImageVector get() = BeamNavigationIcons.Favorite
    val FavoriteActive: ImageVector get() = BeamNavigationIcons.FavoriteActive
    val FavoriteFilled: ImageVector get() = BeamNavigationIcons.FavoriteFilled
    val Settings: ImageVector get() = BeamNavigationIcons.Settings
    val SettingsActive: ImageVector get() = BeamNavigationIcons.SettingsActive
    val Scan: ImageVector get() = BeamNavigationIcons.Scan

    val Folder: ImageVector get() = BeamOrganizationIcons.Folder
    val FolderSelected: ImageVector get() = BeamOrganizationIcons.FolderSelected
    val FolderSelectedActive: ImageVector get() = BeamOrganizationIcons.FolderSelectedActive
    val FolderPlus: ImageVector get() = BeamOrganizationIcons.FolderPlus
    val Pin: ImageVector get() = BeamOrganizationIcons.Pin

    // Folder-topic glyphs (S3-B3a2); which folder gets which is the document feature's mapping.
    val Receipt: ImageVector get() = BeamFolderGlyphIcons.Receipt
    val Contract: ImageVector get() = BeamFolderGlyphIcons.Contract
    val Percent: ImageVector get() = BeamFolderGlyphIcons.Percent
    val Heart: ImageVector get() = BeamFolderGlyphIcons.Heart
    val Wallet: ImageVector get() = BeamFolderGlyphIcons.Wallet
    val Umbrella: ImageVector get() = BeamFolderGlyphIcons.Umbrella
    val Envelope: ImageVector get() = BeamFolderGlyphIcons.Envelope
    val Car: ImageVector get() = BeamFolderGlyphIcons.Car
    val Briefcase: ImageVector get() = BeamFolderGlyphIcons.Briefcase
    val ShieldCheck: ImageVector get() = BeamFolderGlyphIcons.ShieldCheck

    val Document: ImageVector get() = BeamDocumentIcons.Document
    val DocumentActive: ImageVector get() = BeamDocumentIcons.DocumentActive
    val PagesStack: ImageVector get() = BeamDocumentIcons.PagesStack
    val Search: ImageVector get() = BeamDocumentIcons.Search
    val Reminder: ImageVector get() = BeamDocumentIcons.Reminder
    val DueDate: ImageVector get() = BeamDocumentIcons.DueDate
    val DueDateActive: ImageVector get() = BeamDocumentIcons.DueDateActive
    val NotificationTime: ImageVector get() = BeamDocumentIcons.NotificationTime

    val MoreVertical: ImageVector get() = BeamActionIcons.MoreVertical
    val MoreHorizontal: ImageVector get() = BeamActionIcons.MoreHorizontal
    val Add: ImageVector get() = BeamActionIcons.Add
    val Minus: ImageVector get() = BeamActionIcons.Minus
    val External: ImageVector get() = BeamActionIcons.External
    val Back: ImageVector get() = BeamActionIcons.Back
    val Forward: ImageVector get() = BeamActionIcons.Forward
    val ChevronLeft: ImageVector get() = BeamActionIcons.ChevronLeft
    val ChevronRight: ImageVector get() = BeamActionIcons.ChevronRight
    val ChevronUp: ImageVector get() = BeamActionIcons.ChevronUp
    val ChevronDown: ImageVector get() = BeamActionIcons.ChevronDown
    val Close: ImageVector get() = BeamActionIcons.Close
    val Copy: ImageVector get() = BeamActionIcons.Copy
    val Check: ImageVector get() = BeamActionIcons.Check
    val Sparkle: ImageVector get() = BeamActionIcons.Sparkle
    val Theme: ImageVector get() = BeamActionIcons.Theme
    val Language: ImageVector get() = BeamActionIcons.Language
    val Bug: ImageVector get() = BeamActionIcons.Bug
    val Info: ImageVector get() = BeamActionIcons.Info
    val Policy: ImageVector get() = BeamActionIcons.Policy
    val Filter: ImageVector get() = BeamActionIcons.Filter
    val Tune: ImageVector get() = BeamActionIcons.Tune
    val Sort: ImageVector get() = BeamActionIcons.Sort
    val Reorder: ImageVector get() = BeamActionIcons.Reorder
    val Selection: ImageVector get() = BeamActionIcons.Selection

    val PdfDocument: ImageVector get() = BeamDocumentOperationIcons.PdfDocument
    val SearchableDocument: ImageVector get() = BeamDocumentOperationIcons.SearchableDocument
    val Import: ImageVector get() = BeamDocumentOperationIcons.Import
    val Export: ImageVector get() = BeamDocumentOperationIcons.Export
    val Share: ImageVector get() = BeamDocumentOperationIcons.Share
    val Print: ImageVector get() = BeamDocumentOperationIcons.Print
    val Edit: ImageVector get() = BeamDocumentOperationIcons.Edit
    val Delete: ImageVector get() = BeamDocumentOperationIcons.Delete
    val Signature: ImageVector get() = BeamDocumentOperationIcons.Signature
    val Ocr: ImageVector get() = BeamDocumentOperationIcons.Ocr

    val Backup: ImageVector get() = BeamStorageIcons.Backup
    val Restore: ImageVector get() = BeamStorageIcons.Restore
    val Archive: ImageVector get() = BeamStorageIcons.Archive
    val Lock: ImageVector get() = BeamStorageIcons.Lock
    val Unlock: ImageVector get() = BeamStorageIcons.Unlock
    val PasswordShow: ImageVector get() = BeamStorageIcons.PasswordShow
    val PasswordHide: ImageVector get() = BeamStorageIcons.PasswordHide

    val Warning: ImageVector get() = BeamStatusIcons.Warning
    val Error: ImageVector get() = BeamStatusIcons.Error
    val Success: ImageVector get() = BeamStatusIcons.Success
    val Processing: ImageVector get() = BeamStatusIcons.Processing
}
