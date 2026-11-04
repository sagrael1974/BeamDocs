package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The read-side half of the ref seam. Since D3 group 1 it only decodes: a column that holds a ref
 * names that artifact, and anything else — a legacy path included — names nothing. The class has
 * no registry any more, so no read can mint or write anything.
 */
class DocumentArtifactRefsTest {

    private val id = ArtifactId("3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d")
    private val legacyPath = "/data/SecureDocuments/invoice.bdpdf"
    private val sessionId = "session-1"
    private val refs = DocumentArtifactRefs(locators = LegacyArtifactLocatorResolver())

    @Test
    fun `a column that already holds a ref decodes to it`() = runTest {
        val stored = ArtifactRefCodec.encode(DocumentPdfRef(id))

        assertEquals(DocumentPdfRef(id), refs.pdfRef(documentId = 7L, stored = stored))
    }

    @Test
    fun `a legacy column names nothing`() = runTest {
        assertNull(refs.pdfRef(documentId = 7L, stored = legacyPath))
    }

    @Test
    fun `a blank column resolves to nothing`() = runTest {
        assertNull(refs.pdfRef(documentId = 7L, stored = "   "))
        assertNull(refs.pdfRef(documentId = 7L, stored = null))
    }

    /** A ref read from the wrong column is not a file name, so it names nothing. */
    @Test
    fun `a well formed ref of another kind resolves to nothing`() = runTest {
        val stored = ArtifactRefCodec.encode(DocumentThumbnailRef(id))

        assertNull(refs.pdfRef(documentId = 7L, stored = stored))
    }

    @Test
    fun `a document with no row id resolves to nothing`() = runTest {
        assertNull(refs.pdfRef(documentId = 0L, stored = ArtifactRefCodec.encode(DocumentPdfRef(id))))
    }

    @Test
    fun `a legacy staged column names nothing`() = runTest {
        assertNull(refs.stagedPdfRef(sessionId = sessionId, stored = legacyPath))
    }

    @Test
    fun `a staged column that already holds a ref decodes to it`() = runTest {
        val stored = ArtifactRefCodec.encode(StagedPdfRef(id))

        assertEquals(StagedPdfRef(id), refs.stagedPdfRef(sessionId = sessionId, stored = stored))
    }

    @Test
    fun `a session with no id resolves to nothing`() = runTest {
        assertNull(refs.stagedPdfRef(sessionId = "", stored = ArtifactRefCodec.encode(StagedPdfRef(id))))
    }
}
