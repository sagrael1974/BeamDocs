package com.rafaelpaula.beamdocs.signatures.policy

import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SigningEntryPolicyTest {
    private val limit = SigningEntryPolicy.signingPageLimit

    @Test
    fun `page count within limit is allowed`() {
        assertNull(SigningEntryPolicy.evaluate(pageCount = 28, fileSizeBytes = null))
    }

    @Test
    fun `page count at the limit is allowed`() {
        assertNull(SigningEntryPolicy.evaluate(pageCount = limit, fileSizeBytes = null))
    }

    @Test
    fun `page count over the limit reports actual count and limit`() {
        assertEquals(
            SigningUnavailableReason.TooManyPages(actual = 45, limit = limit),
            SigningEntryPolicy.evaluate(pageCount = 45, fileSizeBytes = null)
        )
    }

    @Test
    fun `just over the limit is rejected`() {
        assertEquals(
            SigningUnavailableReason.TooManyPages(actual = limit + 1, limit = limit),
            SigningEntryPolicy.evaluate(pageCount = limit + 1, fileSizeBytes = null)
        )
    }

    @Test
    fun `file over the size limit is too large`() {
        assertEquals(
            SigningUnavailableReason.TooLarge,
            SigningEntryPolicy.evaluate(pageCount = 2, fileSizeBytes = 60L * 1024L * 1024L)
        )
    }

    @Test
    fun `file at the size limit is allowed`() {
        assertNull(
            SigningEntryPolicy.evaluate(pageCount = 2, fileSizeBytes = 50L * 1024L * 1024L)
        )
    }

    @Test
    fun `size limit takes precedence over page count`() {
        assertEquals(
            SigningUnavailableReason.TooLarge,
            SigningEntryPolicy.evaluate(pageCount = 45, fileSizeBytes = 60L * 1024L * 1024L)
        )
    }

    @Test
    fun `unknown file size falls back to page-count gate`() {
        assertNull(SigningEntryPolicy.evaluate(pageCount = 2, fileSizeBytes = null))
    }
}
