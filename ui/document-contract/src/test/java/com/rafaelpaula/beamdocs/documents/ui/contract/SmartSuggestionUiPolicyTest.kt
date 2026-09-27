package com.rafaelpaula.beamdocs.documents.ui.contract

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartSuggestionUiPolicyTest {

    @Test
    fun `high confidence name is applyable with apply-name presentation`() {
        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = 0.91f,
                suggestedName = "ING Vertrag 2026",
                currentName = "Scan 2026-07-06"
            )
        )

        assertEquals(SmartActionAvailability.Applyable, decision.name.availability)
        assertEquals(SmartPolicyReason.HighConfidence, decision.name.reason)
        assertEquals(SmartPresentation.ApplyName("ING Vertrag 2026"), decision.presentation)
        assertTrue(decision.shouldShow)
    }

    @Test
    fun `a stand-alone title is shown for review only and never applyable`() {
        val decision = SmartSuggestionUiPolicy.evaluate(
            input(analysisConfidence = null, suggestedName = "Świadectwo pracy", isStandaloneTitle = true)
        )

        assertEquals(SmartActionAvailability.ReviewOnly, decision.name.availability)
        assertEquals(SmartPresentation.ReviewMedium, decision.presentation)
        assertTrue(decision.shouldShow)
    }

    @Test
    fun `a stand-alone title unlocks no folder proposal`() {
        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = null,
                suggestedName = "Świadectwo pracy",
                proposedFolderName = "Praca",
                isStandaloneTitle = true
            )
        )

        assertFalse(decision.folder.isVisible)
        assertEquals(SmartPolicyReason.ConfidenceTooLow, decision.folder.reason)
    }

    @Test
    fun `the same name without the stand-alone origin stays hidden`() {
        val decision = SmartSuggestionUiPolicy.evaluate(
            input(analysisConfidence = null, suggestedName = "Świadectwo pracy")
        )

        assertFalse(decision.shouldShow)
        assertEquals(SmartPolicyReason.ConfidenceTooLow, decision.name.reason)
    }

    @Test
    fun `an ignored stand-alone title stays hidden`() {
        val shown = SmartSuggestionUiPolicy.evaluate(
            input(analysisConfidence = null, suggestedName = "Świadectwo pracy", isStandaloneTitle = true)
        )
        val ignoredKey = requireNotNull(shown.name.fingerprint).storageKey()

        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = null,
                suggestedName = "Świadectwo pracy",
                isStandaloneTitle = true,
                ignoredFingerprintKeys = setOf(ignoredKey)
            )
        )

        assertFalse(decision.shouldShow)
        assertEquals(SmartPolicyReason.PreviouslyIgnored, decision.name.reason)
    }

    @Test
    fun `medium confidence name is capped at review-only`() {
        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = 0.55f,
                suggestedName = "ING Vertrag 2026",
                currentName = "Scan 2026-07-06"
            )
        )

        assertEquals(SmartActionAvailability.ReviewOnly, decision.name.availability)
        assertEquals(SmartPolicyReason.MediumConfidence, decision.name.reason)
        assertEquals(SmartPresentation.ReviewMedium, decision.presentation)
    }

    @Test
    fun `below visible confidence hides the suggestion`() {
        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = 0.2f,
                suggestedName = "ING Vertrag 2026",
                currentName = "Scan 2026-07-06"
            )
        )

        assertEquals(SmartActionAvailability.Hidden, decision.name.availability)
        assertEquals(SmartPolicyReason.ConfidenceTooLow, decision.name.reason)
        assertEquals(SmartPresentation.None, decision.presentation)
        assertFalse(decision.shouldShow)
    }

    @Test
    fun `suggestion equal to current value is hidden even at high confidence`() {
        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = 0.91f,
                suggestedName = "  ING   Vertrag 2026 ",
                currentName = "ing vertrag 2026"
            )
        )

        assertEquals(SmartActionAvailability.Hidden, decision.name.availability)
        assertEquals(SmartPolicyReason.MatchesCurrentValue, decision.name.reason)
        assertEquals(SmartPresentation.None, decision.presentation)
    }

    @Test
    fun `previously ignored fingerprint stays hidden`() {
        val ignoredKey = SmartSuggestionFingerprint
            .forName("ING Vertrag 2026", analysisConfidence = 0.91f)
            .storageKey()

        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = 0.91f,
                suggestedName = "ING Vertrag 2026",
                currentName = "Scan 2026-07-06",
                ignoredFingerprintKeys = setOf(ignoredKey)
            )
        )

        assertEquals(SmartActionAvailability.Hidden, decision.name.availability)
        assertEquals(SmartPolicyReason.PreviouslyIgnored, decision.name.reason)
        assertEquals(SmartPresentation.None, decision.presentation)
    }

    @Test
    fun `previously accepted fingerprint stays hidden`() {
        val acceptedKey = SmartSuggestionFingerprint
            .forFolder("Invoices", analysisConfidence = 0.91f)
            .storageKey()

        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = 0.91f,
                suggestedName = null,
                proposedFolderName = "Invoices",
                acceptedFingerprintKeys = setOf(acceptedKey)
            )
        )

        assertEquals(SmartActionAvailability.Hidden, decision.folder.availability)
        assertEquals(SmartPolicyReason.PreviouslyAccepted, decision.folder.reason)
        assertEquals(SmartPresentation.None, decision.presentation)
    }

    @Test
    fun `ignore recorded at one band hides the suggestion after a re-score`() {
        // Slice 2 dropped the band from the key precisely so a decision made at
        // MEDIUM survives a re-score to HIGH. Reverses the pre-Slice-2 behaviour
        // where the same suggestion at a new band looked like a new suggestion.
        val ignoredMediumKey = SmartSuggestionFingerprint
            .forName("ING Vertrag 2026", analysisConfidence = 0.55f)
            .storageKey()

        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = 0.91f,
                suggestedName = "ING Vertrag 2026",
                currentName = "Scan 2026-07-06",
                ignoredFingerprintKeys = setOf(ignoredMediumKey)
            )
        )

        assertEquals(SmartActionAvailability.Hidden, decision.name.availability)
        assertEquals(SmartPolicyReason.PreviouslyIgnored, decision.name.reason)
    }

    @Test
    fun `key saved at high band hides suggestion read at medium band`() {
        val savedAtHigh = SmartSuggestionFingerprint
            .forName("ING Vertrag 2026", analysisConfidence = 0.91f)
            .storageKey()

        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = 0.55f,
                suggestedName = "ING Vertrag 2026",
                currentName = "Scan 2026-07-06",
                ignoredFingerprintKeys = setOf(savedAtHigh)
            )
        )

        assertEquals(SmartActionAvailability.Hidden, decision.name.availability)
        assertEquals(SmartPolicyReason.PreviouslyIgnored, decision.name.reason)
    }

    @Test
    fun `legacy band-scoped key still hides the suggestion`() {
        // A decision persisted before Slice 2 was stored in the old
        // field:band:source:hash format, which only legacyStorageKeys produces
        // now. evaluate must still consult those variants.
        val fingerprint = SmartSuggestionFingerprint
            .forName("ING Vertrag 2026", analysisConfidence = 0.91f)
        val legacyKey = fingerprint.legacyStorageKeys()
            .first { it.contains(":${SmartConfidenceBand.HIGH.name}:") }
        assertNotEquals(fingerprint.storageKey(), legacyKey)

        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = 0.91f,
                suggestedName = "ING Vertrag 2026",
                currentName = "Scan 2026-07-06",
                ignoredFingerprintKeys = setOf(legacyKey)
            )
        )

        assertEquals(SmartActionAvailability.Hidden, decision.name.availability)
        assertEquals(SmartPolicyReason.PreviouslyIgnored, decision.name.reason)
    }

    @Test
    fun `high confidence folder alone is applyable with apply-folder presentation`() {
        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = 0.91f,
                suggestedName = null,
                proposedFolderName = "Verträge"
            )
        )

        assertEquals(SmartActionAvailability.Hidden, decision.name.availability)
        assertEquals(SmartActionAvailability.Applyable, decision.folder.availability)
        assertEquals(SmartPresentation.ApplyFolder("Verträge"), decision.presentation)
    }

    @Test
    fun `folder proposal is hidden when document is already filed`() {
        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = 0.91f,
                suggestedName = null,
                proposedFolderName = "Verträge",
                currentFolderId = 42L
            )
        )

        assertEquals(SmartActionAvailability.Hidden, decision.folder.availability)
        assertEquals(SmartPolicyReason.AlreadyFiled, decision.folder.reason)
        assertEquals(SmartPresentation.None, decision.presentation)
    }

    @Test
    fun `matching name does not suppress an independent folder proposal`() {
        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = 0.91f,
                suggestedName = "Scan 2026-07-06",
                proposedFolderName = "Invoices"
            )
        )

        assertEquals(SmartPolicyReason.MatchesCurrentValue, decision.name.reason)
        assertEquals(SmartActionAvailability.Applyable, decision.folder.availability)
        assertEquals(SmartPresentation.ApplyFolder("Invoices"), decision.presentation)
    }

    @Test
    fun `already filed folder does not suppress an independent name proposal`() {
        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = 0.91f,
                suggestedName = "Invoice 2026",
                proposedFolderName = "Invoices",
                currentFolderId = 42L
            )
        )

        assertEquals(SmartActionAvailability.Applyable, decision.name.availability)
        assertEquals(SmartPolicyReason.AlreadyFiled, decision.folder.reason)
        assertEquals(SmartPresentation.ApplyName("Invoice 2026"), decision.presentation)
    }

    @Test
    fun `actionable name and folder route through combined review`() {
        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = 0.91f,
                suggestedName = "ING Vertrag 2026",
                currentName = "Scan 2026-07-06",
                proposedFolderName = "Verträge"
            )
        )

        assertEquals(SmartActionAvailability.Applyable, decision.name.availability)
        assertEquals(SmartActionAvailability.Applyable, decision.folder.availability)
        assertEquals(SmartPresentation.ReviewCombined, decision.presentation)
    }

    @Test
    fun `category is context-only metadata without CTA`() {
        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = 0.91f,
                suggestedName = null,
                category = "contract"
            )
        )

        assertEquals(SmartActionAvailability.ContextOnly, decision.category.availability)
        assertEquals(SmartPolicyReason.ContextMetadata, decision.category.reason)
        assertFalse(decision.category.isActionable)
        assertEquals(SmartPresentation.None, decision.presentation)
    }

    @Test
    fun `nothing is shown before ocr is done`() {
        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                ocrDone = false,
                analysisConfidence = 0.91f,
                suggestedName = "ING Vertrag 2026",
                currentName = "Scan 2026-07-06",
                proposedFolderName = "Verträge",
                category = "contract"
            )
        )

        assertEquals(SmartActionAvailability.Hidden, decision.name.availability)
        assertEquals(SmartActionAvailability.Hidden, decision.folder.availability)
        assertEquals(SmartActionAvailability.Hidden, decision.category.availability)
        assertEquals(SmartPresentation.None, decision.presentation)
    }

    @Test
    fun `a direct apply presentation is only offered when exactly one field is applyable`() {
        val presentations = listOf(
            // name only, folder only, both, medium name, medium folder
            input(analysisConfidence = 0.91f, suggestedName = "Name"),
            input(analysisConfidence = 0.91f, suggestedName = null, proposedFolderName = "Folder"),
            input(analysisConfidence = 0.91f, suggestedName = "Name", proposedFolderName = "Folder"),
            input(analysisConfidence = 0.55f, suggestedName = "Name"),
            input(analysisConfidence = 0.55f, suggestedName = null, proposedFolderName = "Folder")
        ).map(SmartSuggestionUiPolicy::evaluate)

        presentations.forEach { decision ->
            val applyableCount = listOf(decision.name, decision.folder)
                .count { it.availability == SmartActionAvailability.Applyable }
            val offersDirectApply = decision.presentation is SmartPresentation.ApplyName ||
                decision.presentation is SmartPresentation.ApplyFolder
            assertEquals(
                "presentation=${decision.presentation} applyableCount=$applyableCount",
                applyableCount == 1,
                offersDirectApply
            )
        }
    }

    @Test
    fun `combined suggestions never expose a direct apply even at high confidence`() {
        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = 0.99f,
                suggestedName = "Name",
                proposedFolderName = "Folder"
            )
        )

        assertEquals(SmartPresentation.ReviewCombined, decision.presentation)
    }

    @Test
    fun `ignoring the whole visible suggestion hides name and folder`() {
        val ignoredName = SmartSuggestionFingerprint
            .forName("Name", analysisConfidence = 0.91f)
            .storageKey()
        val ignoredFolder = SmartSuggestionFingerprint
            .forFolder("Folder", analysisConfidence = 0.91f)
            .storageKey()

        val decision = SmartSuggestionUiPolicy.evaluate(
            input(
                analysisConfidence = 0.91f,
                suggestedName = "Name",
                proposedFolderName = "Folder",
                ignoredFingerprintKeys = setOf(ignoredName, ignoredFolder)
            )
        )

        assertEquals(SmartActionAvailability.Hidden, decision.name.availability)
        assertEquals(SmartActionAvailability.Hidden, decision.folder.availability)
        assertEquals(SmartPresentation.None, decision.presentation)
    }

    @Test
    fun `fingerprint is stable for equivalent values and excludes plaintext`() {
        val first = SmartSuggestionFingerprint.forName("  ING   Vertrag ", analysisConfidence = 0.91f)
        val second = SmartSuggestionFingerprint.forName("ing vertrag", analysisConfidence = 0.95f)

        assertEquals(first.storageKey(), second.storageKey())
        assertFalse(first.storageKey().contains("vertrag", ignoreCase = true))
    }

    @Test
    fun `fingerprint key ignores band but still changes with field and source`() {
        val high = SmartSuggestionFingerprint.forName("ING Vertrag", analysisConfidence = 0.91f)
        val medium = SmartSuggestionFingerprint.forName("ING Vertrag", analysisConfidence = 0.55f)
        val folder = SmartSuggestionFingerprint.forFolder("ING Vertrag", analysisConfidence = 0.91f)
        val otherSource = SmartSuggestionFingerprint.forName(
            "ING Vertrag",
            analysisConfidence = 0.91f,
            source = "analysis_v2"
        )

        // Band no longer participates in the key (the point of Slice 2)...
        assertEquals(high.storageKey(), medium.storageKey())
        // ...but field and source still do.
        assertNotEquals(high.storageKey(), folder.storageKey())
        assertNotEquals(high.storageKey(), otherSource.storageKey())
    }

    private fun input(
        ocrDone: Boolean = true,
        analysisConfidence: Float?,
        suggestedName: String?,
        currentName: String = "Scan 2026-07-06",
        proposedFolderName: String? = null,
        currentFolderId: Long? = null,
        category: String? = null,
        ignoredFingerprintKeys: Set<String> = emptySet(),
        acceptedFingerprintKeys: Set<String> = emptySet(),
        isStandaloneTitle: Boolean = false
    ): SmartSuggestionUiInput = SmartSuggestionUiInput(
        ocrDone = ocrDone,
        analysisConfidence = analysisConfidence,
        suggestedName = suggestedName,
        currentName = currentName,
        proposedFolderName = proposedFolderName,
        currentFolderId = currentFolderId,
        category = category,
        ignoredFingerprintKeys = ignoredFingerprintKeys,
        acceptedFingerprintKeys = acceptedFingerprintKeys,
        isStandaloneTitle = isStandaloneTitle
    )
}
