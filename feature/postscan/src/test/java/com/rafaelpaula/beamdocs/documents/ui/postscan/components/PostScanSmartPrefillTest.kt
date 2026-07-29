package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostScanSmartPrefillTest {

    @Test
    fun `post scan smart review strip does not expose ignore on the main screen`() {
        val source = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/components/SmartReviewStrip.kt"
        )

        assertFalse(source.contains("R.string.smart_ignore"))
    }

    @Test
    fun `post scan review separates document info from smart suggestion sheet`() {
        val source = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt"
        )

        assertTrue(source.contains("var showSmartSuggestionSheet"))
        assertTrue(source.contains("onReview = { showSmartSuggestionSheet = true }"))
        assertTrue(source.contains("onDocumentInfo = { showDetailsSheet = true }"))
    }

    @Test
    fun `post scan smart sheet exposes name folder apply cancel and ignore controls`() {
        val source = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt"
        )
        val sheetSource = source.substringAfter("private fun PostScanSmartSuggestionSheet(")
            .substringBefore("@Composable\nprivate fun PostScanDetailsCard(")

        assertTrue(sheetSource.contains("R.string.smart_edit_title"))
        assertTrue(sheetSource.contains("R.string.smart_postscan_sheet_body"))
        assertTrue(sheetSource.contains("R.string.review_document_name_label"))
        assertTrue(sheetSource.contains("R.string.review_folder_label"))
        assertTrue(sheetSource.contains("R.string.no_folder"))
        assertTrue(sheetSource.contains("R.string.smart_apply"))
        assertTrue(sheetSource.contains("R.string.cancel"))
        assertTrue(sheetSource.contains("R.string.smart_ignore"))
        assertFalse(sheetSource.contains("R.string.smart_category"))
        assertFalse(sheetSource.contains("R.string.smart_detected_type_value"))
    }

    @Test
    fun `new visible suggestion moves empty post scan smart state to suggested`() {
        val state = postScanSmartStateForSuggestionAvailability(
            current = PostScanSmartSuggestionState.None,
            hasVisibleSuggestion = true
        )

        assertEquals(PostScanSmartSuggestionState.Suggested, state)
        assertTrue(postScanAllowsSmartStrip(state))
        assertTrue(postScanAllowsProposedFolder(state))
    }

    @Test
    fun `dismissed post scan smart state hides strip and proposed folder`() {
        val state = postScanSmartStateForSuggestionAvailability(
            current = PostScanSmartSuggestionState.Dismissed,
            hasVisibleSuggestion = true
        )

        assertEquals(PostScanSmartSuggestionState.Dismissed, state)
        assertFalse(postScanAllowsSmartStrip(state))
        assertFalse(postScanAllowsProposedFolder(state))
        assertEquals(
            null,
            postScanSaveProposedFolderName(
                state = state,
                selectedFolderId = null,
                proposedFolderName = "Invoices"
            )
        )
    }

    @Test
    fun `auto prefill undo role wins over review suggestion`() {
        val role = postScanSmartStripRole(
            state = PostScanSmartSuggestionState.AutoApplied,
            hasAutoPrefillUndo = true,
            hasReviewSuggestion = true
        )

        assertEquals(PostScanSmartStripRole.AutoPrefillUndo, role)
    }

    @Test
    fun `dismissed smart state hides review suggestion role`() {
        val role = postScanSmartStripRole(
            state = PostScanSmartSuggestionState.Dismissed,
            hasAutoPrefillUndo = false,
            hasReviewSuggestion = true
        )

        assertEquals(PostScanSmartStripRole.Hidden, role)
    }

    @Test
    fun `visible suggestion uses review role when undo is unavailable`() {
        val role = postScanSmartStripRole(
            state = PostScanSmartSuggestionState.Suggested,
            hasAutoPrefillUndo = false,
            hasReviewSuggestion = true
        )

        assertEquals(PostScanSmartStripRole.ReviewSuggestion, role)
    }

    @Test
    fun `smart strip stays hidden without undo or review suggestion`() {
        val role = postScanSmartStripRole(
            state = PostScanSmartSuggestionState.Suggested,
            hasAutoPrefillUndo = false,
            hasReviewSuggestion = false
        )

        assertEquals(PostScanSmartStripRole.Hidden, role)
    }

    @Test
    fun `explicit no folder keeps smart strip available but blocks proposed folder save`() {
        val state = postScanSmartStateForSuggestionAvailability(
            current = PostScanSmartSuggestionState.ExplicitNoFolder,
            hasVisibleSuggestion = true
        )

        assertEquals(PostScanSmartSuggestionState.ExplicitNoFolder, state)
        assertTrue(postScanAllowsSmartStrip(state))
        assertFalse(postScanAllowsProposedFolder(state))
        assertEquals(
            null,
            postScanSaveProposedFolderName(
                state = state,
                selectedFolderId = null,
                proposedFolderName = "Invoices"
            )
        )
    }

    @Test
    fun `document info hides proposed folder label after suggestion is dismissed`() {
        val presentation = postScanDocumentInfoFolderPresentation(
            state = PostScanSmartSuggestionState.Dismissed,
            selectedFolderName = null,
            proposedFolderName = "Invoices"
        )

        assertEquals(null, presentation.selectedFolderName)
        assertEquals(null, presentation.proposedFolderName)
        assertFalse(presentation.hasProposedFolder)
    }

    @Test
    fun `document info shows no proposed folder after explicit no-folder choice`() {
        val presentation = postScanDocumentInfoFolderPresentation(
            state = PostScanSmartSuggestionState.ExplicitNoFolder,
            selectedFolderName = null,
            proposedFolderName = "Invoices"
        )

        assertEquals(null, presentation.selectedFolderName)
        assertEquals(null, presentation.proposedFolderName)
        assertFalse(presentation.hasProposedFolder)
    }

    @Test
    fun `document info prefers manually selected folder over smart proposal`() {
        val presentation = postScanDocumentInfoFolderPresentation(
            state = PostScanSmartSuggestionState.Suggested,
            selectedFolderName = "Receipts",
            proposedFolderName = "Invoices"
        )

        assertEquals("Receipts", presentation.selectedFolderName)
        assertEquals(null, presentation.proposedFolderName)
        assertFalse(presentation.hasProposedFolder)
    }

    @Test
    fun `suggested state saves proposed folder only when no real folder is selected`() {
        assertEquals(
            "Invoices",
            postScanSaveProposedFolderName(
                state = PostScanSmartSuggestionState.Suggested,
                selectedFolderId = null,
                proposedFolderName = "Invoices"
            )
        )
        assertEquals(
            null,
            postScanSaveProposedFolderName(
                state = PostScanSmartSuggestionState.Suggested,
                selectedFolderId = 8L,
                proposedFolderName = "Invoices"
            )
        )
    }

    @Test
    fun `undo clears proposed folder before post scan save`() {
        val patch = postScanUndoPatch(
            nameAutoFilled = true,
            folderAutoFilled = true,
            currentName = "Invoice 2026",
            currentFolderId = 8L,
            baselineName = "Scan 2026-07-28",
            baselineFolderId = null
        )
        val stateAfterUndo = if (patch.clearProposedFolder) {
            PostScanSmartSuggestionState.Dismissed
        } else {
            PostScanSmartSuggestionState.AutoApplied
        }

        assertTrue(patch.clearProposedFolder)
        assertEquals(
            null,
            postScanSaveProposedFolderName(
                state = stateAfterUndo,
                selectedFolderId = patch.folderId,
                proposedFolderName = "Invoices"
            )
        )
    }

    @Test
    fun `manual folder selection blocks later smart folder auto apply`() {
        assertFalse(
            postScanShouldAutoApplyFolder(
                hasAutoPrefilledFolder = false,
                folderSelectionIsExplicit = true,
                suggestedFolderName = "Invoices"
            )
        )
        assertEquals(
            null,
            postScanSaveProposedFolderName(
                state = PostScanSmartSuggestionState.Suggested,
                selectedFolderId = 42L,
                proposedFolderName = "Invoices"
            )
        )
    }

    @Test
    fun `applying smart sheet patches draft name as smart applied state`() {
        val patch = postScanApplySmartSuggestionPatch(
            currentName = "Scan 2026-07-28",
            draftName = "Invoice 2026",
            suggestedName = "Invoice 2026",
            selectedFolderOption = PostScanSmartFolderOption.NoFolder,
            proposedFolderName = "Invoices"
        )

        assertEquals("Invoice 2026", patch.name)
        assertEquals(null, patch.folderId)
        assertEquals(PostScanSmartSuggestionState.ExplicitNoFolder, patch.smartState)
        assertTrue(patch.nameApplied)
        assertTrue(patch.nameAccepted)
        assertTrue(patch.folderApplied)
        assertEquals("Invoices", patch.handledProposedFolderName)
        assertEquals(
            null,
            postScanSaveProposedFolderName(
                state = patch.smartState,
                selectedFolderId = patch.folderId,
                proposedFolderName = "Invoices"
            )
        )
    }

    @Test
    fun `applying smart sheet existing folder patches only draft folder id`() {
        val patch = postScanApplySmartSuggestionPatch(
            currentName = "Scan 2026-07-28",
            draftName = "",
            suggestedName = "Invoice 2026",
            selectedFolderOption = PostScanSmartFolderOption.Existing(42L),
            proposedFolderName = "Invoices"
        )

        assertEquals("Scan 2026-07-28", patch.name)
        assertEquals(42L, patch.folderId)
        assertEquals(PostScanSmartSuggestionState.AutoApplied, patch.smartState)
        assertFalse(patch.nameApplied)
        assertFalse(patch.nameAccepted)
        assertTrue(patch.folderApplied)
        assertEquals(null, patch.handledProposedFolderName)
        assertEquals(
            null,
            postScanSaveProposedFolderName(
                state = patch.smartState,
                selectedFolderId = patch.folderId,
                proposedFolderName = "Invoices"
            )
        )
    }

    @Test
    fun `applying smart sheet proposed folder keeps proposed folder active for later save`() {
        val patch = postScanApplySmartSuggestionPatch(
            currentName = "Scan 2026-07-28",
            draftName = "Invoice 2026",
            suggestedName = "Invoice 2026",
            selectedFolderOption = PostScanSmartFolderOption.Proposed,
            proposedFolderName = "Invoices"
        )

        assertEquals("Invoice 2026", patch.name)
        assertEquals(null, patch.folderId)
        assertEquals(PostScanSmartSuggestionState.AutoApplied, patch.smartState)
        assertTrue(patch.nameApplied)
        assertTrue(patch.nameAccepted)
        assertTrue(patch.folderApplied)
        assertEquals("Invoices", patch.handledProposedFolderName)
        assertEquals(
            "Invoices",
            postScanSaveProposedFolderName(
                state = patch.smartState,
                selectedFolderId = patch.folderId,
                proposedFolderName = "Invoices"
            )
        )
    }

    @Test
    fun `accepting an already prefilled smart name still marks name accepted`() {
        val patch = postScanApplySmartSuggestionPatch(
            currentName = "Invoice 2026",
            draftName = "Invoice 2026",
            suggestedName = "Invoice 2026",
            selectedFolderOption = PostScanSmartFolderOption.Proposed,
            proposedFolderName = null
        )

        assertEquals("Invoice 2026", patch.name)
        assertFalse(patch.nameApplied)
        assertTrue(patch.nameAccepted)
    }

    @Test
    fun `editing smart sheet name away from suggestion does not mark smart accepted`() {
        val patch = postScanApplySmartSuggestionPatch(
            currentName = "Scan 2026-07-28",
            draftName = "My own title",
            suggestedName = "Invoice 2026",
            selectedFolderOption = PostScanSmartFolderOption.NoFolder,
            proposedFolderName = null
        )

        assertEquals("My own title", patch.name)
        assertTrue(patch.nameApplied)
        assertFalse(patch.nameAccepted)
    }

    @Test
    fun `save payload keeps smart applied when accepted name was already in draft`() {
        assertTrue(
            postScanSmartNameApplied(
                hasAutoPrefilledName = true,
                titleCorrectionIsExplicit = false
            )
        )
    }

    @Test
    fun `save payload treats edited smart sheet name as user title`() {
        assertFalse(
            postScanSmartNameApplied(
                hasAutoPrefilledName = false,
                titleCorrectionIsExplicit = true
            )
        )
    }

    @Test
    fun `save payload persists no folder decision fingerprint without proposed folder`() {
        assertEquals(
            "Invoices",
            postScanSmartFolderNameToPersist(
                acceptedSmartFolderName = "Invoices",
                rawSuggestedFolderName = "Invoices",
                hasAutoPrefilledFolder = true,
                folderSelectionIsExplicit = true,
                state = PostScanSmartSuggestionState.ExplicitNoFolder
            )
        )
        assertEquals(
            null,
            postScanSaveProposedFolderName(
                state = PostScanSmartSuggestionState.ExplicitNoFolder,
                selectedFolderId = null,
                proposedFolderName = "Invoices"
            )
        )
    }

    @Test
    fun `save payload does not persist proposed folder when user picked different existing folder`() {
        assertEquals(
            null,
            postScanSmartFolderNameToPersist(
                acceptedSmartFolderName = null,
                rawSuggestedFolderName = "Invoices",
                hasAutoPrefilledFolder = true,
                folderSelectionIsExplicit = true,
                state = PostScanSmartSuggestionState.AutoApplied
            )
        )
    }

    @Test
    fun `post scan smart sheet apply does not call final save action`() {
        val source = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt"
        )
        val sheetSource = source.substringAfter("private fun PostScanSmartSuggestionSheet(")
            .substringBefore("@Composable\nprivate fun PostScanDetailsCard(")

        assertTrue(sheetSource.contains("onApply("))
        assertFalse(sheetSource.contains("SavePostScanReview"))
    }

    @Test
    fun `post scan smart sheet ignore is separate from cancel`() {
        val source = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt"
        )
        val sheetSource = source.substringAfter("private fun PostScanSmartSuggestionSheet(")
            .substringBefore("@Composable\nprivate fun PostScanDetailsCard(")

        assertTrue(sheetSource.contains("onIgnore: () -> Unit"))
        assertTrue(sheetSource.contains("onClick = onIgnore"))
        assertTrue(sheetSource.contains("onClick = onDismiss"))
    }

    @Test
    fun `post scan smart ignore persists through detail smart suggestion action`() {
        val source = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt"
        )

        assertTrue(source.contains("DocumentDetailAction.IgnoreSmartSuggestion("))
        assertTrue(source.contains("suggestedName = suggestedName"))
        assertTrue(source.contains("onIgnoreSmartSuggestion(rawSuggestedFolderName, learnedTitleProposal ?: smartCardSuggestedName)"))
        assertTrue(source.contains("smartSuggestionState = PostScanSmartSuggestionState.Dismissed"))
    }

    @Test
    fun `undo of name and folder restores both baselines`() {
        val patch = postScanUndoPatch(
            nameAutoFilled = true,
            folderAutoFilled = true,
            currentName = "Invoice 2026",
            currentFolderId = 8L,
            baselineName = "Scan 2026-07-28",
            baselineFolderId = null
        )

        assertEquals("Scan 2026-07-28", patch.name)
        assertEquals(null, patch.folderId)
        assertTrue(patch.clearProposedFolder)
    }

    @Test
    fun `name-only auto-prefill keeps selected folder but clears proposed folder`() {
        val patch = postScanUndoPatch(
            nameAutoFilled = true,
            folderAutoFilled = false,
            currentName = "Invoice 2026",
            currentFolderId = 42L,
            baselineName = "Scan 2026-07-28",
            baselineFolderId = null
        )

        assertEquals("Scan 2026-07-28", patch.name)
        assertEquals(42L, patch.folderId)
        assertTrue(patch.clearProposedFolder)
    }

    @Test
    fun `folder-only auto-prefill keeps a manually edited name`() {
        val patch = postScanUndoPatch(
            nameAutoFilled = false,
            folderAutoFilled = true,
            currentName = "My renamed doc",
            currentFolderId = 8L,
            baselineName = "Scan 2026-07-28",
            baselineFolderId = 3L
        )

        assertEquals("My renamed doc", patch.name)
        assertEquals(3L, patch.folderId)
        assertTrue(patch.clearProposedFolder)
    }

    @Test
    fun `nothing auto-filled leaves the whole form untouched`() {
        val patch = postScanUndoPatch(
            nameAutoFilled = false,
            folderAutoFilled = false,
            currentName = "My renamed doc",
            currentFolderId = 42L,
            baselineName = "Scan 2026-07-28",
            baselineFolderId = null
        )

        assertEquals("My renamed doc", patch.name)
        assertEquals(42L, patch.folderId)
        assertFalse(patch.clearProposedFolder)
    }

    private fun source(relativePath: String): String =
        repositoryRoot.resolve(relativePath.replace("/", File.separator)).readText()

    companion object {
        private val repositoryRoot: File = generateSequence(
            File(checkNotNull(System.getProperty("user.dir"))).absoluteFile
        ) { parent ->
            parent.parentFile
        }.filterNotNull()
            .first { root -> root.resolve("settings.gradle.kts").isFile }
    }
}
