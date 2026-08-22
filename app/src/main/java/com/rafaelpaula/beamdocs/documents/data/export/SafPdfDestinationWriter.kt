package com.rafaelpaula.beamdocs.documents.data.export

import android.content.ContentResolver
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.domain.export.PdfDestinationWriter
import com.rafaelpaula.beamdocs.documents.domain.export.SavePdfToDestinationResult
import java.io.File
import javax.inject.Inject

class SafPdfDestinationWriter @Inject constructor(
    private val contentResolver: ContentResolver
) : PdfDestinationWriter {
    override fun writePdf(destination: OperationalUri, sourcePdf: File): SavePdfToDestinationResult =
        runCatching {
            contentResolver.openOutputStream(destination.unwrapForOperation(), "w")?.use { output ->
                sourcePdf.inputStream().use { input ->
                    input.copyTo(output)
                    output.flush()
                }
            } ?: return SavePdfToDestinationResult.WriteFailed
            SavePdfToDestinationResult.Success
        }.getOrDefault(SavePdfToDestinationResult.WriteFailed)
}
