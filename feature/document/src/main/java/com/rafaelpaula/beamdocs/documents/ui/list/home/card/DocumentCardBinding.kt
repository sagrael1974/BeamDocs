package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchMatch
import androidx.compose.runtime.Stable
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentCardDate
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.callback.noOp
import com.rafaelpaula.beamdocs.core.ui.callback.noOp1
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDocumentRowStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.ThumbnailCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.isScopedToOneFolder
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter

/**
 * Sizing of one document card. The thumbnail is clamped to the shared contract, so a caller may ask
 * for any size without breaking the row rhythm.
 */
@Stable
internal data class DocumentCardMetrics(
    val thumbnailSize: Dp = BeamUi.documentCardThumbnailSize,
    val verticalPadding: Dp = BeamUi.documentCardVerticalPadding
) {
    val stableThumbnailSize: Dp
        get() = thumbnailSize.coerceIn(
            minimumValue = BeamUi.documentThumbnailMinSize,
            maximumValue = BeamUi.documentThumbnailMaxSize
        )

    val outerMinHeight: Dp
        get() = maxOf(
            BeamUi.documentCardOuterMinHeight,
            stableThumbnailSize + verticalPadding + verticalPadding
        )

    /** The minimum the design's container asks for; a row, which has none of its own, keeps [outerMinHeight]. */
    fun outerMinHeight(style: BeamDocumentRowStyle): Dp = style.minHeight ?: outerMinHeight
}

/**
 * The gap above a card's menu slot that puts the slot's centre on the thumbnail's centre, so the
 * menu stands on one line down the list whatever the text column holds. A thumbnail smaller than
 * the slot gets no gap rather than a negative one.
 */
internal fun documentCardMenuTopInset(
    thumbnailSize: Dp,
    touchTarget: Dp = BeamUi.minTouchTarget
): Dp = (maxOf(thumbnailSize, touchTarget) - touchTarget) / 2

/**
 * What a card says beside its document: its due date and, on a flat search result, the date its
 * list is sorted by (Szukaj in B). The date is decided by the list-item builder, never by the card.
 */
@Stable
internal data class DocumentCardStatus(
    val reminder: DocumentReminderUiModel? = null,
    val date: DocumentCardDate? = null,
    /**
     * Where the Search query matches the document (szukaj-b P5). Only the Search hosts pass one, read
     * for the current Search; every other caller passes none and draws neither highlight nor line.
     */
    val searchMatch: DocumentSearchMatch? = null
) {
    /** Flags only: a reminder names its document (P5-AC5). */
    override fun toString(): String =
        "[document-card-status reminder=${reminder != null} date=${date != null} match=$searchMatch]"
}

/** Selection state of one document card. */
@Stable
internal data class DocumentCardSelection(
    val isSelected: Boolean = false,
    val isSelectionMode: Boolean = false
)

/** Everything a document card can report back, grouped so the card stays within the limit. */
@Stable
internal data class DocumentCardCallbacks(
    val onClick: () -> Unit,
    val onLongClick: () -> Unit,
    val onAction: (DocumentsAction) -> Unit,
    val onMenuExpandedChange: (Boolean) -> Unit = noOp1(),
    val onPressStart: () -> Unit = noOp(),
    val thumbnails: ThumbnailCallbacks = ThumbnailCallbacks()
)

/**
 * The named surface a document card renders on. Any difference between surfaces MUST be a
 * property of this type, never an extra parameter beside it. A new member requires an entry in
 * BeamDocs_UI_System.md.
 */
internal enum class DocumentCardPresentation(
    val showsFavoriteMarker: Boolean,
    val menuScope: DocumentCardMenuScope,
    /**
     * Whether a card-style card names its folder in a badge (S3-B3a1). False on a list scoped to
     * one folder, where every card would repeat the same name. The row style keeps its folder
     * label on every surface: Quiet Professional does not read this.
     */
    val showsFolder: Boolean = true
) {
    /** Home, Folders, search: the favorite state still carries information. */
    Standard(showsFavoriteMarker = true, menuScope = DocumentCardMenuScope.Full),

    /** The Terminy tab, which hosts the reminder actions and nothing else. */
    RemindersList(showsFavoriteMarker = true, menuScope = DocumentCardMenuScope.Reminder),

    /** A list scoped to one folder: a folder drill-down or the unfiled list. As [Standard], no folder badge. */
    FolderScoped(showsFavoriteMarker = true, menuScope = DocumentCardMenuScope.Full, showsFolder = false)
}

/**
 * Whether a list's cards show their folder (S3-B3a1): a list scoped to one folder
 * ([isScopedToOneFolder], the one owner of that condition) takes
 * [DocumentCardPresentation.FolderScoped]. Every other list keeps [base], so the `Bez folderu` chip
 * of `Wszystkie`, a quick filter over the whole library, keeps the badge.
 */
internal fun documentCardPresentationForList(
    base: DocumentCardPresentation,
    currentFilter: FolderFilter,
    documentListFilter: DocumentListFilter?
): DocumentCardPresentation {
    return if (isScopedToOneFolder(currentFilter, documentListFilter) && base == DocumentCardPresentation.Standard) {
        DocumentCardPresentation.FolderScoped
    } else {
        base
    }
}

/**
 * How much of the card menu a surface can honour.
 *
 * The full menu is not a property of the card but of its host: signing, moving,
 * sharing and deleting need the dialogs, the folder sheet and the platform share
 * plumbing that live on `DocumentsRoute`. A surface outside that route can only
 * offer what it can actually carry out - a menu item that silently does nothing
 * is worse than an absent one.
 */
internal enum class DocumentCardMenuScope {
    /** Every action; the host is `DocumentsRoute`. */
    Full,

    /** Only the two due-date actions. */
    Reminder
}
