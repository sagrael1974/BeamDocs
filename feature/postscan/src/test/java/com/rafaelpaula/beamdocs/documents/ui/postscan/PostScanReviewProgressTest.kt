package com.rafaelpaula.beamdocs.documents.ui.postscan

import androidx.compose.runtime.mutableStateOf
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostScanReviewProgressTest {

    @Test
    fun `folder creation keeps the review busy until its result is consumed`() {
        val progress = progress()

        progress.isCreatingFolder = true

        assertTrue(progress.isBusy)

        progress.createdFolderId = 42L
        assertTrue(progress.isBusy)

        progress.createdFolderId = null
        progress.finishFolderCreation()

        assertFalse(progress.isBusy)
    }

    @Test
    fun `folder creation failure releases the review without changing exit state`() {
        val progress = progress()
        progress.isCreatingFolder = true

        progress.finishFolderCreation()

        assertFalse(progress.isBusy)
        assertFalse(progress.isSaving)
        assertFalse(progress.isLeaving)
    }

    private fun progress() = PostScanReviewProgress(
        savingState = mutableStateOf(false),
        leavingState = mutableStateOf(false),
        creatingFolderState = mutableStateOf(false),
        createdFolderIdState = mutableStateOf(null),
        exitDiscardDialogState = mutableStateOf(false)
    )
}
