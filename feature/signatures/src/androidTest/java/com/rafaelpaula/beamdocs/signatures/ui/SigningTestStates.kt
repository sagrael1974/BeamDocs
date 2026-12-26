package com.rafaelpaula.beamdocs.signatures.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableRevision
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import java.util.Locale

/** The activity with its resources in another locale, still wrapping the activity. */
internal fun localizedContext(base: Context, locale: Locale): Context {
    val configuration = Configuration(base.resources.configuration).apply { setLocale(locale) }
    val localized: Resources = base.createConfigurationContext(configuration).resources
    return object : ContextWrapper(base) {
        override fun getResources(): Resources = localized
    }
}

/** Id of the signature in [signedSigningState]. */
internal const val TestSignatureId = 1L

/**
 * A loaded one-page session with a 4:1 signature at 30 %/70 %, 36 % wide, selected - the state a
 * session is in right after a signature was chosen on a document opened without elements.
 */
internal fun signedSigningState(): SignDocumentUiState {
    val ref = "files/default.png"
    return SignDocumentUiState(
        isLoading = false,
        signaturePreview = Bitmap.createBitmap(400, 100, Bitmap.Config.ARGB_8888),
        signaturePath = ref,
        pageCount = 1,
        elements = listOf(
            SigningElement(
                id = TestSignatureId,
                content = StampContent.Signature(ref),
                placement = SignaturePlacement(pageIndex = 0, xPercent = 0.3f, yPercent = 0.7f, widthPercent = 0.36f),
                aspectRatio = 4f
            )
        ),
        selectedElementId = TestSignatureId,
        nextElementId = TestSignatureId + 1,
        opened = EditableRevision(revision = 0L, elements = emptyList(), signaturePng = null, PageLayout.identity(20))
    )
}

/**
 * A session over [state] whose callbacks do nothing, for composables that only read it. [onSource] hears
 * which signature source was asked for.
 */
internal fun inertSigningSession(
    state: SignDocumentUiState,
    selectionAnchor: SigningSelectionAnchor = SigningSelectionAnchor(),
    onSource: (String) -> Unit = {}
): SignDocumentSession = SignDocumentSession(
    state = state,
    onDrawSignature = { onSource("draw") },
    onUseSavedSignature = { onSource("saved") },
    onScanSignature = { onSource("scan") },
    onPickSignature = { onSource("photo") },
    elements = SigningSessionElements(
        actions = SigningElementActions(onSelect = {}, onPlace = { _, _ -> }, onMove = { _, _ -> }, onResize = { _, _ -> }),
        onRemove = {},
        onArm = {},
        onClearSelection = {},
        onAddCheckMark = {},
        textDraft = SigningTextDraftActions(onOpen = {}, onTextChange = {}, onMove = {}, onApply = {}, onCancel = {}),
        textPreview = { null }
    ),
    onPageAspectRatio = {},
    pageChanged = {},
    onSave = {},
    exit = SigningExitActions(onClose = {}, onSave = {}, onDiscard = {}, onKeepEditing = {}),
    onCancel = {},
    onSetPromoteOnSave = {},
    selectionAnchor = selectionAnchor
)
