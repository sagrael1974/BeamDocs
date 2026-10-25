package com.rafaelpaula.beamdocs.signing.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect

/**
 * The in-place signing surface as seen by a *host* screen (today: document detail).
 *
 * Signing lives in `:feature:signatures`, the host in `:feature:document`, and one
 * feature must not depend on another. So the host only knows this contract; the
 * composition root binds the real implementation through [LocalInPlaceSigningUi].
 *
 * The host owns the shared PDF viewer and the editor's chrome — the top row with close
 * and Save, the tool bar and the source sheet — and draws them itself. This contract
 * hands back what only signing can draw: the per-page overlay, the selected element's
 * toolbar over the page, the source sheet body and the row of context above the tool bar,
 * all driven by one [InPlaceSigningSession].
 *
 * Every composable here is pinned to the UI applier: the Compose applier inference
 * cannot resolve an open composable across module boundaries and crashes on the
 * caller's side without the explicit target.
 *
 * No parameter here may carry a default value. The Compose compiler gives the
 * *override* an extra `$default` mask parameter while the abstract method keeps
 * none, so the override silently stops overriding and the generated
 * `ComposeDefaultImpls` bridge throws `AbstractMethodError` at runtime. Callers
 * pass every argument explicitly instead.
 */
interface InPlaceSigningUi {

    /**
     * Starts (and keeps alive) an editing session for [documentId]. Call this only
     * while signing is active; the session owns the signing ViewModel, its event
     * collection, the scan/image pickers and the draw and text dialogs.
     *
     * [currentPageIndex] seeds the entry page once — ongoing page changes go through
     * [InPlaceSigningSession.onPageChanged].
     *
     * [onRevisionSaved] is the terminal success path: the edits are now the current
     * revision of the same document, whose id it carries. The host leaves editing,
     * shows the document again and confirms the save. [onExit] is the cancel/back-out
     * path (nothing was saved).
     */
    @Composable
    @ComposableTarget("androidx.compose.ui.UiComposable")
    fun rememberSession(
        documentId: Long,
        currentPageIndex: Int?,
        snackbarHostState: SnackbarHostState,
        onExit: () -> Unit,
        onRevisionSaved: (Long) -> Unit,
    ): InPlaceSigningSession

    /**
     * The draggable/resizable elements of [pageIndex], meant for the viewer's page
     * overlay slot. The host decides *which* page gets the overlay (the visible one).
     * Nothing but the elements sits over the page. [scale] is the page's current zoom,
     * which the overlay sits inside: touch targets, the selection frame and the move slop
     * divide by it to keep their size on screen.
     */
    @Composable
    @ComposableTarget("androidx.compose.ui.UiComposable")
    fun PageOverlay(
        session: InPlaceSigningSession,
        pageIndex: Int,
        scale: Float,
    )

    /**
     * Source picker (draw / saved / gallery / photo) for the host's source sheet.
     * [onSourceChosen] runs as soon as the user picks one, before its result arrives, so
     * the host can close the sheet under the dialog or picker that source opens.
     */
    @Composable
    @ComposableTarget("androidx.compose.ui.UiComposable")
    fun SourceSheetContent(
        session: InPlaceSigningSession,
        onSourceChosen: () -> Unit,
        modifier: Modifier,
    )

    /**
     * The selected element's actions. [SelectionToolbarMode.Floating] is a toolbar next to
     * the element: the host lays it over the whole area the pages are shown in, outside the
     * page's zoom, so it can follow the element through pan and zoom without the page
     * cutting it off. [SelectionToolbarMode.Docked] is the same actions standing still in
     * the host's column beside a page too narrow to carry them. It shows nothing while no
     * element on the visible page is selected.
     *
     * [onChangeSignature] is the selected signature's Change: the host owns the source
     * sheet, so it decides how to reopen it.
     */
    @Composable
    @ComposableTarget("androidx.compose.ui.UiComposable")
    fun SelectionToolbar(
        session: InPlaceSigningSession,
        mode: SelectionToolbarMode,
        onChangeSignature: () -> Unit,
        modifier: Modifier,
    )

    /**
     * What the editor says about the session right now, for the space above the host's
     * tool bar: the armed tool's prompt, the keep-this-signature choice and a reached
     * element limit - or, while [InPlaceSigningSession.isEditingText], the text field. For
     * an unavailable session it is the reason and a way back out, and the host then shows
     * no tool bar.
     */
    @Composable
    @ComposableTarget("androidx.compose.ui.UiComposable")
    fun ContextRow(
        session: InPlaceSigningSession,
        modifier: Modifier,
    )
}

/** Where the host shows the selected element's actions: next to it, or in its column. */
enum class SelectionToolbarMode { Floating, Docked }

/** What the host's tool bar adds directly. The signature comes through the source sheet. */
enum class SigningAddKind { Text, Date, CheckMark }

/**
 * Opaque handle to a running signing session. The host reads only what it needs to
 * drive its own chrome; everything else stays inside the signing feature.
 */
@Stable
interface InPlaceSigningSession {
    /** The session is still resolving the document and its committed elements. */
    val isLoading: Boolean

    /**
     * The document cannot be edited (over the page or size limit, or unreadable).
     * The context row explains why, so the host offers no tools and no source sheet.
     */
    val isUnavailable: Boolean

    /** The elements differ from the opened revision and nothing blocks a save. Drives Save. */
    val canSave: Boolean

    /** A save is in flight: Save shows progress, and closing aborts the save instead. */
    val isSaving: Boolean

    /** The text, date and check mark tools can add: loaded, editable and under the limits. */
    val canAddElement: Boolean

    /** The tool the next tap on the page adds with, if one is armed. The host shows it selected. */
    val armedTool: SigningAddKind?

    /**
     * A text or date is being typed: the context row is the field above the keyboard, so the
     * host hides its tool bar, and the page above the keyboard keeps [editingBounds] at its size
     * on screen. Save waits for Done.
     */
    val isEditingText: Boolean

    /**
     * Where what is being typed sits on its page, as fractions of the page's size: the element
     * once there is one, else the point a new one waits at. The host keeps it in place and in
     * view while the keyboard opens and closes. Geometry only, never the text. Null while
     * nothing is typed.
     */
    val editingBounds: Rect? get() = null

    /** Reports the viewer's authoritative visible page; decides what gets edited. */
    fun onPageChanged(pageIndex: Int)

    /**
     * Arms [kind] so that the next tap on the page adds it there, or disarms it when it is the
     * armed tool already. A successful insertion disarms it again.
     */
    fun armTool(kind: SigningAddKind)

    /** Saves the elements as the document's next revision. */
    fun save()

    /**
     * Back or close. Leaves editing when nothing would be lost; with unsaved changes or typed
     * text the session asks first - Save, Discard or keep editing - in its own dialog. A save
     * in flight is aborted instead, and the session stays.
     */
    fun close()
}

/**
 * Bound once in the composition root. `null` means signing is not installed in this
 * build — hosts must degrade instead of crashing.
 */
val LocalInPlaceSigningUi = staticCompositionLocalOf<InPlaceSigningUi?> { null }
