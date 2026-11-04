package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import org.junit.Assert.assertEquals
import org.junit.Test

class LegacyArtifactLocatorResolverTest {

    private val id = ArtifactId("3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d")
    private val pdfRef = DocumentPdfRef(id)
    private val resolver = LegacyArtifactLocatorResolver()

    @Test
    fun `a legacy path is read as legacy`() {
        assertEquals(
            ArtifactLocator.Legacy("/data/SecureDocuments/invoice.bdpdf"),
            resolver.classify("/data/SecureDocuments/invoice.bdpdf", ArtifactKind.DOCUMENT_PDF)
        )
    }

    @Test
    fun `an encoded ref is read as a ref`() {
        assertEquals(
            ArtifactLocator.Ref(pdfRef),
            resolver.classify("dpdf:${id.value}", ArtifactKind.DOCUMENT_PDF)
        )
    }

    /**
     * A value that decodes as a ref is never a file name, so a ref of the wrong kind must not fall
     * back to the legacy branch — that would resolve the wrong artifact instead of nothing.
     */
    @Test
    fun `a ref of another kind is absent rather than a legacy path`() {
        assertEquals(
            ArtifactLocator.Absent,
            resolver.classify("dthumb:${id.value}", ArtifactKind.DOCUMENT_PDF)
        )
    }

    @Test
    fun `nothing stored is absent`() {
        assertEquals(ArtifactLocator.Absent, resolver.classify(null, ArtifactKind.DOCUMENT_PDF))
        assertEquals(ArtifactLocator.Absent, resolver.classify("   ", ArtifactKind.DOCUMENT_PDF))
    }
}
