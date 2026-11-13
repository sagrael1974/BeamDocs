package com.rafaelpaula.beamdocs.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** BK4: the comparison the uninstall proof relies on, and that it reports names, never values. */
class BdbakContentFingerprintTest {

    private fun library(
        nameSource: String = "GENERATED",
        time: String? = null,
        savedSignature: String? = "aa11",
        embeddedSignature: String? = "bb22"
    ) = BdbakContentFingerprint.Builder()
        .field("documents.count", 1)
        .field("documents[0].title", "Synthetic\ttitle\nwith \\ escapes")
        .field("documents[0].nameSource", nameSource)
        .field("documents[0].embeddedSignature.sha256", embeddedSignature)
        .field("reminders[0].time", time)
        .field("savedSignature.sha256", savedSignature)
        .build()

    @Test
    fun equalLibrariesHaveNoMismatch() {
        assertEquals(emptyList<String>(), library().mismatchedFields(library()))
    }

    @Test
    fun aChangedValueIsReportedByItsFieldNameOnly() {
        val mismatches = library().mismatchedFields(library(nameSource = "USER"))

        assertEquals(listOf("documents[0].nameSource"), mismatches)
        assertFalse("no value leaks into the report", mismatches.joinToString().contains("USER"))
        assertFalse(mismatches.joinToString().contains("GENERATED"))
    }

    @Test
    fun nullAndAValueDifferInBothDirections() {
        assertEquals(listOf("reminders[0].time"), library(time = null).mismatchedFields(library(time = "09:00")))
        assertEquals(listOf("reminders[0].time"), library(time = "09:00").mismatchedFields(library(time = null)))
    }

    @Test
    fun aLostSavedSignatureCannotHideBehindTheEmbeddedOne() {
        assertEquals(listOf("savedSignature.sha256"), library().mismatchedFields(library(savedSignature = null)))
        assertEquals(
            listOf("documents[0].embeddedSignature.sha256"),
            library().mismatchedFields(library(embeddedSignature = null))
        )
    }

    @Test
    fun aFieldOnOneSideOnlyIsAMismatch() {
        val extra = BdbakContentFingerprint.Builder()
            .field("documents.count", 1)
            .field("learning.rules.count", 3)
            .build()
        val fewer = BdbakContentFingerprint.Builder().field("documents.count", 1).build()

        assertEquals(listOf("learning.rules.count"), extra.mismatchedFields(fewer))
        assertEquals(listOf("learning.rules.count"), fewer.mismatchedFields(extra))
    }

    @Test
    fun encodeAndDecodeRoundTripValuesNullsAndEscapes() {
        val original = library(time = null)

        val decoded = BdbakContentFingerprint.decode(original.encode())

        assertEquals(emptyList<String>(), original.mismatchedFields(decoded))
        assertEquals(original.encode(), decoded.encode())
        assertTrue("reminders[0].time" in decoded)
        assertEquals(6, decoded.size)
    }

    @Test
    fun aMalformedLineFailsWithItsLineNumberButNotItsContent() {
        val failure = assertThrows(IllegalArgumentException::class.java) {
            BdbakContentFingerprint.decode("documents.count\t1\nsecret.field\tvalue\\x\n")
        }

        assertEquals("malformed fingerprint line 2", failure.message)
    }

    @Test
    fun aDuplicateOrInvalidFieldNameIsRefused() {
        assertThrows(IllegalArgumentException::class.java) {
            BdbakContentFingerprint.Builder().field("a", 1).field("a", 2)
        }
        assertThrows(IllegalArgumentException::class.java) {
            BdbakContentFingerprint.Builder().field("a\tb", 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            BdbakContentFingerprint.decode("a\t1\na\t2\n")
        }
    }
}
