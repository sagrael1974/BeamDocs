package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.data.RevisionSaveDeviceHarness.Companion.SIGNATURE_HEIGHT
import com.rafaelpaula.beamdocs.signatures.data.RevisionSaveDeviceHarness.Companion.SIGNATURE_REF
import com.rafaelpaula.beamdocs.signatures.data.RevisionSaveDeviceHarness.Companion.SIGNATURE_WIDTH
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionSaveOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Page tools R2 on a device (`docs/codex/PAGE_TOOLS_PLAN.md` -> R2): the production layout function
 * changes only page dictionaries and the page tree, and a revision save with a layout places stamps
 * by the K2 mapping, upright in the visible frame, without raster. Fixtures are synthetic, generated
 * here and deleted afterwards. The T3 repeat reports counts and megabytes only.
 */
@RunWith(AndroidJUnit4::class)
class PageLayoutSaveInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dispatchers = CoroutineDispatchers(Dispatchers.Main, Dispatchers.IO, Dispatchers.Default)
    private lateinit var directory: File
    private lateinit var fixtures: PageLayoutFixtures
    private lateinit var harness: RevisionSaveDeviceHarness

    @Before
    fun setUp() {
        PDFBoxResourceLoader.init(context)
        directory = File(context.cacheDir, "page-layout-save").apply {
            deleteRecursively()
            mkdirs()
        }
        fixtures = PageLayoutFixtures(directory)
        harness = RevisionSaveDeviceHarness(context, File(directory, "harness"))
    }

    @After
    fun tearDown() {
        harness.cleanUp()
        directory.deleteRecursively()
    }

    /** I1: a turn changes `/Rotate` only; four quarter turns return to the start. */
    @Test
    fun rotation_changes_only_the_rotate_entry_and_four_turns_return_to_the_start() = runBlocking {
        val source = fixtures.write(ProbePageKind.VECTOR, pageCount = 2)
        var current = source
        repeat(4) { turn ->
            val next = File(directory, "turn_$turn.pdf")
            writer().write(current, next, layout(listOf(0, 1), listOf(90, 0)), emptyList())
            PDDocument.load(source).use { original ->
                PDDocument.load(next).use { turned ->
                    assertEquals((turn + 1) * 90 % 360, turned.getPage(0).rotation)
                    assertEquals(0, turned.getPage(1).rotation)
                    assertSamePages(original, turned, displayOrder = listOf(0, 1))
                }
            }
            current = next
        }
    }

    /** I2: a reorder moves pages in the page tree and keeps what they inherited from it. */
    @Test
    fun reorder_rearranges_the_page_tree_and_keeps_inherited_attributes() = runBlocking {
        val source = File(directory, "inherited.pdf").also(::writeInheritedTextPdf)
        val output = File(directory, "reordered.pdf")

        writer().write(source, output, MOVED, emptyList())

        PDDocument.load(source).use { original ->
            PDDocument.load(output).use { moved ->
                assertSamePages(original, moved, displayOrder = MOVED.displayOrder)
                for (display in 0 until moved.numberOfPages) {
                    val page = moved.getPage(display)
                    assertEquals(90, page.rotation)
                    assertEquals(INHERITED_CROP.lowerLeftX, page.cropBox.lowerLeftX, 0.01f)
                    assertEquals(INHERITED_CROP.width, page.cropBox.width, 0.01f)
                    assertEquals(PDRectangle.A4.height, page.mediaBox.height, 0.01f)
                    assertNotNull("resources stay reachable", page.resources?.fontNames?.firstOrNull())
                    assertTrue("no raster image was added", page.resources.xObjectNames.none())
                }
            }
        }
    }

    /** A malformed page tree that lists one page object twice is refused rather than turned twice. */
    @Test
    fun a_page_object_listed_twice_is_refused() {
        val source = File(directory, "shared_page.pdf")
        PDDocument().use { document ->
            val page = textPage(document, PDRectangle.A4, 0).also(document::addPage)
            val root = document.pages.cosObject
            root.setItem(COSName.KIDS, COSArray().apply { add(page.cosObject); add(page.cosObject) })
            root.setInt(COSName.COUNT, 2)
            document.save(source)
        }
        val output = File(directory, "shared_page_out.pdf")

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { writer().write(source, output, layout(listOf(1, 0), listOf(0, 90)), emptyList()) }
        }
    }

    /** I3: K2 —a signature on source page 2 under the layout 3-1-2 sits in the same place on displayed page 3. */
    @Test
    fun a_signature_travels_with_its_moved_page() = runBlocking {
        val source = File(directory, "blank.pdf").also { writeBlankPdf(it, PDRectangle.A4, pageCount = 3) }
        val element = signature(sourcePage = 1)

        harness.open(source, pageCount = 3)
        assertTrue(harness.save(PageLayout.identity(3), listOf(element)) is RevisionSaveOutcome.Saved)
        val inSourceOrder = signatureBounds(harness.published.last().pdf, pageIndex = 1)
        harness.open(source, pageCount = 3)
        assertTrue(harness.save(MOVED, listOf(element)) is RevisionSaveOutcome.Saved)
        val moved = harness.published.last()

        val onDisplayedThird = signatureBounds(moved.pdf, pageIndex = 2)
        val tolerance = RENDER_WIDTH * TOLERANCE_FRACTION + 2f
        assertNear("left", inSourceOrder.left, onDisplayedThird.left, tolerance)
        assertNear("top", inSourceOrder.top, onDisplayedThird.top, tolerance)
        assertNear("right", inSourceOrder.right, onDisplayedThird.right, tolerance)
        assertNear("bottom", inSourceOrder.bottom, onDisplayedThird.bottom, tolerance)
        listOf(0, 1).forEach { assertNoSignature(moved.pdf, it) }
        assertEquals("the payload keeps the source page", 1, harness.payloadOf(moved, revision = 1).elements.single().placement.pageIndex)
    }

    /** I4: P3-a in two saves — turn an empty page, then sign it without turning it again. */
    @Test
    fun a_page_turned_in_one_save_is_signed_upright_in_the_next() = runBlocking {
        val source = File(directory, "text.pdf").also { writeTextPdf(it, PDRectangle.A4, rotation = 0) }
        val turned = layout(listOf(0, 1), listOf(0, 90))
        harness.open(source, pageCount = 2)

        assertEquals(RevisionSaveOutcome.Saved(1, null), harness.save(turned, emptyList()).withoutDocument())
        assertEquals(RevisionSaveOutcome.Saved(2, null), harness.save(turned, listOf(signature(sourcePage = 1))).withoutDocument())

        val output = harness.published.last().pdf
        PDDocument.load(output).use { assertEquals(90, it.getPage(1).rotation) }
        assertSignatureUpright(output, pageIndex = 1)
        assertTextLayerKept(output, pageIndex = 1)
    }

    /** I5: a true landscape page and a page with `/Rotate 90` under the source layout, by overlay. */
    @Test
    fun landscape_and_rotated_pages_are_signed_upright_by_overlay() = runBlocking {
        listOf(PDRectangle(842f, 595f) to 0, PDRectangle.A4 to 90).forEach { (size, rotation) ->
            val source = File(directory, "shape_$rotation.pdf").also { writeTextPdf(it, size, rotation) }
            harness.open(source, pageCount = 2)

            assertTrue(harness.save(PageLayout.identity(2), listOf(signature(sourcePage = 1))) is RevisionSaveOutcome.Saved)

            val output = harness.published.last().pdf
            assertSignatureUpright(output, pageIndex = 1)
            assertTextLayerKept(output, pageIndex = 1)
        }
    }

    /** I6: an encrypted source with a layout is refused, never rastered, and leaves no output. */
    @Test
    fun an_encrypted_source_with_a_layout_is_refused_without_output() = runBlocking {
        val source = File(directory, "encrypted.pdf").also { writeBlankPdf(it, PDRectangle.A4, pageCount = 3, encrypted = true) }
        harness.open(source, pageCount = 3)

        assertEquals(RevisionSaveOutcome.UnreadablePdf, harness.save(MOVED, emptyList()))
        assertEquals(RevisionSaveOutcome.UnreadablePdf, harness.save(MOVED, listOf(signature(sourcePage = 1))))

        assertTrue("nothing published", harness.published.isEmpty())
        assertTrue("no output file left", harness.outputDirectory.listFiles().isNullOrEmpty())
    }

    /** C2: a source `/Rotate` that is not a quarter turn is refused under a layout, never rastered. */
    @Test
    fun a_source_rotation_that_is_not_a_quarter_turn_is_refused_with_a_layout() = runBlocking {
        val source = File(directory, "rotate45.pdf").also { writeBlankPdf(it, PDRectangle.A4, pageCount = 2, rotation = 45) }
        harness.open(source, pageCount = 2)

        assertEquals(RevisionSaveOutcome.UnreadablePdf, harness.save(layout(listOf(1, 0), listOf(0, 0)), emptyList()))
        assertEquals(RevisionSaveOutcome.UnreadablePdf, harness.save(layout(listOf(1, 0), listOf(0, 0)), listOf(signature(sourcePage = 1))))

        assertTrue("nothing published", harness.published.isEmpty())
        assertTrue("no output file left", harness.outputDirectory.listFiles().isNullOrEmpty())
    }

    /** I7: T3 through the production renderer: 150 scan pages, the last one to the front and turned. */
    @Test
    fun a_large_scan_saves_with_its_last_page_moved_to_the_front_and_turned() {
        val pages = PdfProcessingPolicy.MAX_PDF_PAGES
        val marked = pages - 1
        val source = fixtures.write(ProbePageKind.IMAGE, pages, markedSource = marked)
        assertTrue(PdfProcessingPolicy.isWithinFileSizeLimit(source.length()))
        val layout = layout(listOf(marked) + (0 until marked), List(pages) { if (it == marked) 90 else 0 })
        harness.open(source, pageCount = pages)

        val (outcome, peak) = PeakMemory.measure { runBlocking { harness.save(layout, emptyList()) } }

        assertTrue("saved without OOM", outcome is RevisionSaveOutcome.Saved)
        val thumbnail = BitmapFactory.decodeFile(requireNotNull(harness.published.single().thumbnail).absolutePath)
        val red = thumbnail.boundsOf { r, g, b -> r > 150 && g < 100 && b < 100 }
        val report = "PAGE_LAYOUT_R2_T3 pages=$pages source_kb=${source.length() / 1024} " +
            "peak_java_mb=${peak.peakJavaBytes / MB} peak_native_mb=${peak.peakNativeBytes / MB} " +
            "heap_max_mb=${Runtime.getRuntime().maxMemory() / MB}\n"
        InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let { File(it, "page-layout-r2-t3.txt").writeText(report) }
        println(report)
        assertTrue("thumbnail is the turned page", thumbnail.width > thumbnail.height)
        assertNotNull("thumbnail shows the moved page", red)
        assertTrue("turned clockwise: the marker is top right", red!!.left + red.right > thumbnail.width && red.top + red.bottom < thumbnail.height)
        thumbnail.recycle()
    }

    private fun writer() = PageLayoutPdfWriter(
        PdfBoxInitializer(context, PrivacyLogger()),
        OverlaySigningStrategy(PdfBoxInitializer(context, PrivacyLogger()), dispatchers),
        dispatchers
    )

    private fun assertSamePages(original: PDDocument, output: PDDocument, displayOrder: List<Int>) {
        assertEquals(original.numberOfPages, output.numberOfPages)
        displayOrder.forEachIndexed { display, sourceIndex ->
            val before = original.getPage(sourceIndex)
            val after = output.getPage(display)
            assertArrayEquals("content stream of source page $sourceIndex", before.contents.readBytes(), after.contents.readBytes())
            assertEquals(before.mediaBox.width, after.mediaBox.width, 0.01f)
            assertEquals(before.mediaBox.height, after.mediaBox.height, 0.01f)
            // Line breaks may follow the turn; the characters of the text layer stay.
            assertEquals(textOf(original, sourceIndex).filterNot(Char::isWhitespace), textOf(output, display).filterNot(Char::isWhitespace))
        }
    }

    private fun writeTextPdf(target: File, size: PDRectangle, rotation: Int, pageCount: Int = 2) {
        PDDocument().use { document ->
            repeat(pageCount) { index -> document.addPage(textPage(document, size, index).apply { this.rotation = rotation }) }
            document.save(target)
        }
    }

    /** Three pages whose Resources, MediaBox, CropBox and `/Rotate` live only on the page tree root. */
    private fun writeInheritedTextPdf(target: File) {
        PDDocument().use { document ->
            val pages = List(3) { index -> textPage(document, PDRectangle.A4, index).also(document::addPage) }
            val root = document.pages.cosObject
            root.setItem(COSName.RESOURCES, pages.first().cosObject.getDictionaryObject(COSName.RESOURCES))
            root.setItem(COSName.MEDIA_BOX, PDRectangle.A4.cosArray)
            root.setItem(COSName.CROP_BOX, INHERITED_CROP.cosArray)
            root.setInt(COSName.ROTATE, 90)
            pages.forEach { page ->
                listOf(COSName.RESOURCES, COSName.MEDIA_BOX, COSName.CROP_BOX, COSName.ROTATE).forEach(page.cosObject::removeItem)
            }
            document.save(target)
        }
    }

    private fun textPage(document: PDDocument, size: PDRectangle, index: Int): PDPage = PDPage(size).also { page ->
        PDPageContentStream(document, page).use { stream ->
            stream.beginText()
            stream.setFont(PDType1Font.HELVETICA, 12f)
            stream.newLineAtOffset(56f, size.height - 80f)
            stream.showText("Synthetic page ${index + 1} text layer")
            stream.endText()
        }
    }

    private fun textOf(document: PDDocument, pageIndex: Int): String =
        PDFTextStripper().apply { startPage = pageIndex + 1; endPage = pageIndex + 1 }.getText(document)

    private fun assertTextLayerKept(pdf: File, pageIndex: Int) {
        PDDocument.load(pdf).use { document ->
            val text = textOf(document, pageIndex).filterNot(Char::isWhitespace)
            assertTrue("text layer kept on page $pageIndex: '$text'", text.contains("Syntheticpage${pageIndex + 1}"))
        }
    }

    private fun signatureBounds(pdf: File, pageIndex: Int): Bounds = renderPage(pdf, pageIndex).let { page ->
        try {
            requireNotNull(page.boundsOf(::isSignature)) { "no signature on page $pageIndex" }
        } finally {
            page.recycle()
        }
    }

    private fun assertNoSignature(pdf: File, pageIndex: Int) {
        val page = renderPage(pdf, pageIndex)
        try {
            assertNull("page $pageIndex stays unsigned", page.boundsOf(::isSignature))
        } finally {
            page.recycle()
        }
    }

    /** Blue half left of the green half, at the placement in the visible frame of the page. */
    private fun assertSignatureUpright(pdf: File, pageIndex: Int) {
        val page = renderPage(pdf, pageIndex)
        try {
            val blue = requireNotNull(page.boundsOf { r, g, b -> b > 150 && r < 100 && g < 100 }) { "blue half missing" }
            val green = requireNotNull(page.boundsOf { r, g, b -> g > 120 && r < 100 && b < 100 }) { "green half missing" }
            val expectedLeft = PLACEMENT_X * page.width
            val expectedTop = PLACEMENT_Y * page.height
            val expectedWidth = PLACEMENT_WIDTH * page.width
            val expectedHeight = expectedWidth * SIGNATURE_HEIGHT / SIGNATURE_WIDTH
            val tolerance = page.width * TOLERANCE_FRACTION + 2f
            assertNear("left", expectedLeft, blue.left, tolerance)
            assertNear("top", expectedTop, minOf(blue.top, green.top), tolerance)
            assertNear("right", expectedLeft + expectedWidth, green.right, tolerance)
            assertNear("bottom", expectedTop + expectedHeight, maxOf(blue.bottom, green.bottom), tolerance)
            assertTrue("blue half left of the green half", blue.right <= green.left + tolerance)
        } finally {
            page.recycle()
        }
    }

    private fun isSignature(r: Int, g: Int, b: Int): Boolean = (b > 150 && r < 100 && g < 100) || (g > 120 && r < 100 && b < 100)

    private fun signature(sourcePage: Int) = RevisionElement(
        id = sourcePage + 1L,
        content = StampContent.Signature(SIGNATURE_REF),
        placement = SignaturePlacement(sourcePage, PLACEMENT_X, PLACEMENT_Y, PLACEMENT_WIDTH),
        aspectRatio = SIGNATURE_WIDTH.toFloat() / SIGNATURE_HEIGHT
    )

    private fun RevisionSaveOutcome.withoutDocument(): RevisionSaveOutcome =
        if (this is RevisionSaveOutcome.Saved) RevisionSaveOutcome.Saved(revision, null) else this

    private fun layout(order: List<Int>, rotations: List<Int>) = requireNotNull(PageLayout.of(order, rotations))

    private companion object {
        const val PLACEMENT_X = 0.15f
        const val PLACEMENT_Y = 0.6f
        const val PLACEMENT_WIDTH = 0.35f
        const val TOLERANCE_FRACTION = 0.015f
        const val MB = 1024L * 1024L
        val MOVED: PageLayout = requireNotNull(PageLayout.of(listOf(2, 0, 1), listOf(0, 0, 0)))
        val INHERITED_CROP = PDRectangle(20f, 20f, 555f, 802f)
    }
}
