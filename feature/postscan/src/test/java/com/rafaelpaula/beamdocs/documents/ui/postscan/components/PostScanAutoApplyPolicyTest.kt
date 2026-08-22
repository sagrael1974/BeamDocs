package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PostScanAutoApplyPolicyTest {

    // --- postScanShouldAutoApplyName (decision A, plan §19) -----------------

    @Test
    fun `recognized document with issuer and date auto-applies`() {
        assertTrue(
            shouldAutoApply(
                name = "Invoice 2026",
                isRecognizedType = true,
                hasIssuer = true,
                hasDateOrNumber = true
            )
        )
    }

    @Test
    fun `a document number satisfies the date-or-number arm`() {
        // hasDateOrNumber is true when either is present.
        assertTrue(
            shouldAutoApply(
                name = "Invoice 2026",
                isRecognizedType = true,
                hasIssuer = true,
                hasDateOrNumber = true
            )
        )
    }

    @Test
    fun `non-payment document auto-applies on the same footing (decision A)`() {
        // The whole point of A: a recognized contract/letter with issuer+date
        // is not penalised for lacking the payment-type structure boost.
        assertTrue(
            shouldAutoApply(
                name = "Mietvertrag 2026",
                isRecognizedType = true,
                hasIssuer = true,
                hasDateOrNumber = true
            )
        )
    }

    @Test
    fun `missing issuer blocks auto-apply`() {
        assertFalse(
            shouldAutoApply(
                name = "Invoice 2026",
                isRecognizedType = true,
                hasIssuer = false,
                hasDateOrNumber = true
            )
        )
    }

    @Test
    fun `missing date and number blocks auto-apply`() {
        assertFalse(
            shouldAutoApply(
                name = "Invoice 2026",
                isRecognizedType = true,
                hasIssuer = true,
                hasDateOrNumber = false
            )
        )
    }

    @Test
    fun `unrecognized type blocks auto-apply`() {
        assertFalse(
            shouldAutoApply(
                name = "Invoice 2026",
                isRecognizedType = false,
                hasIssuer = true,
                hasDateOrNumber = true
            )
        )
    }

    @Test
    fun `learned title auto-applies regardless of analysis components`() {
        // Principle 5: the user's own prior decision outranks the rule.
        assertTrue(
            shouldAutoApply(
                name = "My Own Title",
                nameIsLearnedTitle = true,
                isRecognizedType = false,
                hasIssuer = false,
                hasDateOrNumber = false
            )
        )
    }

    @Test
    fun `no name never auto-applies even with full components`() {
        // Covers privacy suppression: kept-private has no name.
        assertFalse(
            shouldAutoApply(
                name = null,
                nameIsLearnedTitle = true,
                isRecognizedType = true,
                hasIssuer = true,
                hasDateOrNumber = true
            )
        )
    }

    @Test
    fun `disabled flag never auto-applies`() {
        assertFalse(
            shouldAutoApply(
                name = "Invoice 2026",
                autoApplyEnabled = false,
                isRecognizedType = true,
                hasIssuer = true,
                hasDateOrNumber = true
            )
        )
        // ...and not even a learned title slips through when disabled.
        assertFalse(
            shouldAutoApply(
                name = "My Own Title",
                autoApplyEnabled = false,
                nameIsLearnedTitle = true
            )
        )
    }

    // --- postScanAutoSelectableFolderId ------------------------------------

    @Test
    fun `matches an existing folder case-insensitively`() {
        val id = PostScanAutoApplyPolicy.postScanAutoSelectableFolderId(
            suggestion = suggestion(folderName = "invoices"),
            folders = listOf(
                FolderItem(id = 8L, name = "Invoices", createdAt = 1L),
                FolderItem(id = 9L, name = "Taxes", createdAt = 1L)
            )
        )
        assertEquals(8L, id)
    }

    @Test
    fun `returns null when no folder matches and never signals creation`() {
        val id = PostScanAutoApplyPolicy.postScanAutoSelectableFolderId(
            suggestion = suggestion(folderName = "Contracts"),
            folders = listOf(FolderItem(id = 8L, name = "Invoices", createdAt = 1L))
        )
        assertNull(id)
    }

    @Test
    fun `returns null when there is no proposed folder`() {
        val id = PostScanAutoApplyPolicy.postScanAutoSelectableFolderId(
            suggestion = suggestion(folderName = null),
            folders = listOf(FolderItem(id = 8L, name = "Invoices", createdAt = 1L))
        )
        assertNull(id)
    }

    private fun shouldAutoApply(
        name: String?,
        autoApplyEnabled: Boolean = true,
        nameIsLearnedTitle: Boolean = false,
        isRecognizedType: Boolean = false,
        hasIssuer: Boolean = false,
        hasDateOrNumber: Boolean = false
    ): Boolean = PostScanAutoApplyPolicy.postScanShouldAutoApplyName(
        suggestion = suggestion(name = name),
        autoApplyEnabled = autoApplyEnabled,
        nameIsLearnedTitle = nameIsLearnedTitle,
        isRecognizedType = isRecognizedType,
        hasIssuer = hasIssuer,
        hasDateOrNumber = hasDateOrNumber
    )

    private fun suggestion(
        name: String? = null,
        folderName: String? = null
    ): PostScanSmartSuggestion = PostScanSmartSuggestion(
        name = name,
        folderName = folderName,
        trust = PostScanSmartTrust.HIGH,
        isAnalyzing = false,
        namePrivacyKeptPrivate = false
    )
}
