package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.render.SignatureOverlayGeometry
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.util.Matrix
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * Signs by appending one content stream per stamp to its page — every other page stays byte
 * for byte, and the text layer, links and file size survive. Only the stamp images are
 * added, as alpha-preserving XObjects, in list order, so a later stamp covers an earlier one.
 *
 * Handles page rotation (0/90/180/270) via a content-stream transform so each stamp reads
 * upright wherever the viewer sees the placement. Refuses inputs it genuinely can't
 * place — encrypted documents, or the rare rotation that isn't a quarter turn — by
 * throwing, so [signWithFallback] hands them to the rasterizer.
 */
class OverlaySigningStrategy @Inject constructor(
    private val pdfBoxInitializer: PdfBoxInitializer,
    private val dispatchers: CoroutineDispatchers
) : SigningStrategy {

    override suspend fun sign(
        source: File,
        output: File,
        stamps: List<StampSource>
    ) = withContext(dispatchers.io) {
        pdfBoxInitializer.ensureInitialized()

        PDDocument.load(source).use { document ->
            require(!document.isEncrypted) { "encrypted document" }
            drawStamps(document, stamps)
            document.save(output)
        }
    }

    /**
     * Draws [stamps] onto the pages of the already open [document], in list order, each placed in
     * the visible frame of its page (the page's `/Rotate` and CropBox at the time of drawing).
     * Throws what [sign] throws for a page it cannot place on; saving is the caller's.
     */
    fun drawStamps(document: PDDocument, stamps: List<StampSource>) {
        for (stamp in stamps) {
            stamp.withBitmap { bitmap -> drawStamp(document, bitmap, stamp.placement) }
        }
    }

    private fun drawStamp(document: PDDocument, stamp: Bitmap, placement: SignaturePlacement) {
        require(placement.pageIndex in 0 until document.numberOfPages) { "page out of range" }

        val page = document.getPage(placement.pageIndex)
        // Only quarter-turn rotations are handled; anything else falls back to raster.
        require(page.rotation % 90 == 0) { "unsupported page rotation ${page.rotation}" }

        val crop = page.cropBox
        val (visibleWidth, visibleHeight) = SignatureOverlayGeometry.visibleSize(
            rotation = page.rotation,
            cropWidth = crop.width,
            cropHeight = crop.height
        )
        // Rect is in visible space (no crop offset); the matrix folds in crop + rotation.
        val rect = SignatureOverlayGeometry.toPdfRect(
            placement = placement,
            signatureWidthPx = stamp.width,
            signatureHeightPx = stamp.height,
            cropX = 0f,
            cropY = 0f,
            cropWidth = visibleWidth,
            cropHeight = visibleHeight
        )
        val matrix = SignatureOverlayGeometry.pagePlacementMatrix(
            rotation = page.rotation,
            cropX = crop.lowerLeftX,
            cropY = crop.lowerLeftY,
            cropWidth = crop.width,
            cropHeight = crop.height
        )

        // Embed only as many pixels as the placement needs at print resolution — a
        // full 1600px signature on a ~180pt-wide slot bloats the file for no visible
        // gain (native 2 KB PDF -> 113 KB was almost all this image).
        val embedded = stamp.scaledForPlacement(rect.width)
        try {
            val image = LosslessFactory.createFromImage(document, embedded)
            PDPageContentStream(
                document,
                page,
                PDPageContentStream.AppendMode.APPEND,
                true,
                true
            ).use { contentStream ->
                contentStream.transform(Matrix(matrix.a, matrix.b, matrix.c, matrix.d, matrix.e, matrix.f))
                contentStream.drawImage(image, rect.x, rect.y, rect.width, rect.height)
            }
        } finally {
            if (embedded !== stamp) embedded.recycle()
        }
    }

    /** Downscale to the pixels needed at [TARGET_DPI] for [placementWidthPts]; never upscale. */
    private fun Bitmap.scaledForPlacement(placementWidthPts: Float): Bitmap {
        val targetWidthPx = (placementWidthPts / POINTS_PER_INCH * TARGET_DPI).toInt().coerceAtLeast(1)
        if (width <= targetWidthPx) return this
        val targetHeightPx = (height.toFloat() * targetWidthPx / width).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(this, targetWidthPx, targetHeightPx, true)
    }

    private companion object {
        const val TARGET_DPI = 240f
        const val POINTS_PER_INCH = 72f
    }
}
