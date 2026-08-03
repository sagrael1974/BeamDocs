package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.render.SignatureOverlayGeometry
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * Signs by appending a content stream to the target page — every other page stays byte
 * for byte, and the text layer, links and file size survive. Only the signature image is
 * added, as an alpha-preserving XObject.
 *
 * Refuses inputs it can't place correctly (encrypted docs, rotated pages) by throwing, so
 * [signWithFallback] hands them to the rasterizer. Rotation handling is deliberately left
 * to the fallback for now — rotated pages are almost always scans, where raster loses no
 * text layer.
 */
class OverlaySigningStrategy @Inject constructor(
    private val pdfBoxInitializer: PdfBoxInitializer
) : SigningStrategy {

    override suspend fun sign(
        source: File,
        output: File,
        signature: Bitmap,
        placement: SignaturePlacement
    ) = withContext(Dispatchers.IO) {
        pdfBoxInitializer.ensureInitialized()

        PDDocument.load(source).use { document ->
            require(!document.isEncrypted) { "encrypted document" }
            require(placement.pageIndex in 0 until document.numberOfPages) { "page out of range" }

            val page = document.getPage(placement.pageIndex)
            val rotation = ((page.rotation % 360) + 360) % 360
            require(rotation == 0) { "rotated page not supported by overlay" }

            val crop = page.cropBox
            val rect = SignatureOverlayGeometry.toPdfRect(
                placement = placement,
                signatureWidthPx = signature.width,
                signatureHeightPx = signature.height,
                cropX = crop.lowerLeftX,
                cropY = crop.lowerLeftY,
                cropWidth = crop.width,
                cropHeight = crop.height
            )

            val image = LosslessFactory.createFromImage(document, signature)
            PDPageContentStream(
                document,
                page,
                PDPageContentStream.AppendMode.APPEND,
                true,
                true
            ).use { contentStream ->
                contentStream.drawImage(image, rect.x, rect.y, rect.width, rect.height)
            }

            document.save(output)
        }
    }
}
