package com.rafaelpaula.beamdocs.core.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector
import com.rafaelpaula.beamdocs.core.ui.icons.actions.BeamActionIcons
import com.rafaelpaula.beamdocs.core.ui.icons.documents.BeamDocumentIcons
import com.rafaelpaula.beamdocs.core.ui.icons.navigation.BeamNavigationIcons
import com.rafaelpaula.beamdocs.core.ui.icons.organization.BeamOrganizationIcons

/**
 * Public, semantic registry for BeamDocs vector icons.
 *
 * Icons deliberately contain geometry only. Components own their tint, size,
 * surface, touch target, state treatment and animation.
 */
object BeamIcons {
    val Home: ImageVector get() = BeamNavigationIcons.Home
    val Favorite: ImageVector get() = BeamNavigationIcons.Favorite
    val Settings: ImageVector get() = BeamNavigationIcons.Settings
    val Scan: ImageVector get() = BeamNavigationIcons.Scan

    val Folder: ImageVector get() = BeamOrganizationIcons.Folder
    val FolderSelected: ImageVector get() = BeamOrganizationIcons.FolderSelected
    val FolderPlus: ImageVector get() = BeamOrganizationIcons.FolderPlus

    val Document: ImageVector get() = BeamDocumentIcons.Document
    val Search: ImageVector get() = BeamDocumentIcons.Search
    val Reminder: ImageVector get() = BeamDocumentIcons.Reminder

    val MoreVertical: ImageVector get() = BeamActionIcons.MoreVertical
    val MoreHorizontal: ImageVector get() = BeamActionIcons.MoreHorizontal
}
