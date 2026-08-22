package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.file.Files

class PdfA4NormalizerTest {
    @Test
    fun `missing input returns open failed without creating output`() {
        val root = Files.createTempDirectory("beamdocs-a4-normalizer").toFile()
        val input = root.resolve("missing.pdf")
        val output = root.resolve("output.pdf")

        val result = PdfA4Normalizer(PdfPageFormatInspector()).normalize(input, output)

        assertEquals(
            PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.OPEN_FAILED),
            result
        )
        assertFalse(output.exists())
    }
}
