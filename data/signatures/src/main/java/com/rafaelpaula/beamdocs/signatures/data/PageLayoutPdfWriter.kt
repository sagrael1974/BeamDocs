package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSNumber
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageTree
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Collections
import java.util.IdentityHashMap
import javax.inject.Inject

/**
 * Writes the source with a page layout (page tools K1) and the stamps drawn on it: one opened
 * `PDDocument`, one save, no intermediate file and never a raster. Only page dictionaries and the
 * page tree change, so content streams, MediaBox and the text layer stay as they are in the source.
 *
 * It refuses by throwing what it cannot apply losslessly — an encrypted source, a page count other
 * than the layout's, a source `/Rotate` that is not a quarter turn — and the caller deletes the
 * output. There is no raster fallback for a layout.
 */
class PageLayoutPdfWriter @Inject constructor(
    private val pdfBoxInitializer: PdfBoxInitializer,
    private val overlaySigningStrategy: OverlaySigningStrategy,
    private val dispatchers: CoroutineDispatchers
) {
    /** [stamps] are placed on output (display) pages, in the visible frame after the layout. */
    suspend fun write(source: File, output: File, layout: PageLayout, stamps: List<StampSource>) =
        withContext(dispatchers.io) {
            pdfBoxInitializer.ensureInitialized()
            PDDocument.load(source).use { document ->
                require(!document.isEncrypted) { "encrypted document" }
                PdfPageLayout.apply(document, layout)
                overlaySigningStrategy.drawStamps(document, stamps)
                document.save(output)
            }
        }
}

/** The PDFBox operations of a page layout on an open document. */
internal object PdfPageLayout {

    /** Inheritable page attributes (PDF 32000-1, 7.7.3.4), pinned before a page leaves its parent. */
    private val inheritable = listOf(COSName.RESOURCES, COSName.MEDIA_BOX, COSName.CROP_BOX, COSName.ROTATE)

    fun apply(document: PDDocument, layout: PageLayout) {
        val pageCount = document.numberOfPages
        require(pageCount == layout.pageCount) { "layout does not match the page count" }
        val pages = (0 until pageCount).map { document.getPage(it) }
        // A malformed tree may list one page object twice; turning or moving it would affect both.
        val distinct = pages.mapTo(Collections.newSetFromMap(IdentityHashMap<Any, Boolean>())) { it.cosObject }
        require(distinct.size == pageCount) { "a page object appears more than once" }
        pages.forEach(::pinInherited)
        // PDFBox reads any other angle as 0; a layout must not silently straighten such a page.
        require(pages.all { it.rawRotation() % QUARTER_TURN == 0 }) { "source rotation is not a quarter turn" }
        pages.forEachIndexed { source, page ->
            page.rotation = Math.floorMod(page.rotation + layout.extraRotationOf(source), FULL_TURN)
        }
        val root = document.pages.cosObject
        val kids = COSArray()
        for (display in 0 until pageCount) {
            val dictionary = pages[layout.sourceIndexOf(display)].cosObject
            dictionary.setItem(COSName.PARENT, root)
            kids.add(dictionary)
        }
        root.setItem(COSName.KIDS, kids)
        root.setItem(COSName.COUNT, COSInteger.get(pageCount.toLong()))
    }

    private fun pinInherited(page: PDPage) {
        val dictionary = page.cosObject
        inheritable.forEach { key ->
            if (!dictionary.containsKey(key)) {
                PDPageTree.getInheritableAttribute(dictionary, key)?.let { dictionary.setItem(key, it) }
            }
        }
    }

    private fun PDPage.rawRotation(): Int =
        (cosObject.getDictionaryObject(COSName.ROTATE) as? COSNumber)?.intValue() ?: 0

    private const val QUARTER_TURN = 90
    private const val FULL_TURN = 360
}
