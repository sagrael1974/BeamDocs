package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.EditingBaseStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRevisionSnapshot
import com.rafaelpaula.beamdocs.documents.domain.repository.SelectedDocumentPdf
import com.rafaelpaula.beamdocs.signatures.data.RevisionSaveDeviceHarness.Companion.SIGNATURE_HEIGHT
import com.rafaelpaula.beamdocs.signatures.data.RevisionSaveDeviceHarness.Companion.SIGNATURE_REF
import com.rafaelpaula.beamdocs.signatures.data.RevisionSaveDeviceHarness.Companion.SIGNATURE_WIDTH
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionLoadOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionSaveOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.onSourcePage
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Page tools R3b on a device, through the production save and editing base: a reopened layout is
 * not applied a second time (AC3), and signature-field detection on a moved and turned page finds
 * the display page and geometry the save stamps on (AC4). The fixtures are synthetic, generated here
 * and deleted. Detection uses a controlled recognizer answer; real ML Kit recognition is not part of
 * this test.
 */
@RunWith(AndroidJUnit4::class)
class FillOnPageLayoutInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dispatchers = CoroutineDispatchers(Dispatchers.Main, Dispatchers.IO, Dispatchers.Default)
    private val logger = PrivacyLogger()
    private lateinit var directory: File
    private lateinit var harness: RevisionSaveDeviceHarness
    private lateinit var source: File

    @Before
    fun setUp() {
        PDFBoxResourceLoader.init(context)
        directory = File(context.cacheDir, "fill-on-page-layout").apply {
            deleteRecursively()
            mkdirs()
        }
        harness = RevisionSaveDeviceHarness(context, File(directory, "harness"))
    }

    @After
    fun tearDown() {
        harness.cleanUp()
        directory.deleteRecursively()
    }

    /** AC3: layout saved, Fill reopened, a signature added and saved; the layout is applied once. */
    @Test
    fun a_signature_saved_on_a_reopened_layout_does_not_apply_the_layout_twice() = runBlocking {
        source = PageLayoutFixtures(directory).write(ProbePageKind.VECTOR, pageCount = 3)
        harness.open(source, pageCount = 3)
        assertTrue(harness.save(REORDERED_AND_TURNED, emptyList()) is RevisionSaveOutcome.Saved)

        val reopened = (harness.load() as RevisionLoadOutcome.Loaded).revision
        assertEquals(REORDERED_AND_TURNED, reopened.layout)
        // The editor places on display page 3 and maps it back at its save boundary (K2).
        val onDisplayThird = SignaturePlacement(2, 0.15f, 0.6f, 0.35f).onSourcePage(reopened.layout)
        assertEquals("display page 3 shows source page 2", 1, onDisplayThird.pageIndex)
        // The harness checks the source stays byte for byte on every save.
        val second = harness.save(reopened.layout, reopened.elements + signature(onDisplayThird))
        assertTrue("second save: $second", second is RevisionSaveOutcome.Saved)

        val (first, current) = harness.published.map { it.pdf }
        assertEquals(REORDERED_AND_TURNED, harness.payloadOf(harness.published.last(), revision = 2).layout)
        val expected = REORDERED_AND_TURNED.displayOrder.map { source -> (source + 1) to REORDERED_AND_TURNED.extraRotationOf(source) }
        assertEquals("the first save applied the layout once", expected, pagesOf(first))
        assertEquals("the second save applied it once again from the source, not on top", expected, pagesOf(current))
        assertTrue("the signature is on display page 3", signatureBoundsOrNull(current, 2) != null)
        listOf(0, 1).forEach { assertNull("display page ${it + 1} is unsigned", signatureBoundsOrNull(current, it)) }
    }

    /**
     * AC4: source page 1 has an off-centre field and is moved to display position 4 and turned.
     * Detection on the editing base suggests display page 4 in that page's frame; accepted, the
     * signature is saved on source page 1 and stands on the field in the saved PDF.
     */
    @Test
    fun a_field_on_a_moved_and_turned_page_is_suggested_and_signed_on_its_display_page() = runBlocking {
        source = File(directory, "field.pdf").also(::writeFieldPdf)
        harness.open(source, pageCount = 4)
        assertTrue(harness.save(FIELD_LAST_AND_TURNED, emptyList()) is RevisionSaveOutcome.Saved)

        val repository = signingRepository(FIELD_LAST_AND_TURNED)
        var found: Pair<Int, SignatureFieldSuggestion>? = null
        var basePage: Bitmap? = null
        // Last page first, as the scan policy does; display indices throughout.
        for (display in 3 downTo 0) {
            val preview = requireNotNull(repository.renderPage(DOCUMENT_ID, display)) { "no preview for $display" }
            val suggestion = repository.findSignatureField(preview) ?: continue
            found = display to suggestion
            basePage = BitmapFactory.decodeByteArray(preview.pngBytes, 0, preview.pngBytes.size)
            break
        }
        val (display, suggestion) = requireNotNull(found) { "no field found" }
        assertEquals("the field is suggested on display page 4", 3, display)
        val base = requireNotNull(basePage)
        assertTrue("the displayed page is turned", base.width > base.height)
        val fieldOnBase = requireNotNull(base.boundsOf(::isField)).relativeTo(base)
        // The suggestion's rule, in the displayed page's frame: 24 px right of the field, 3.5 % above it.
        assertNear("suggested left", fieldOnBase.right + FIELD_GAP_PX / base.width, suggestion.xPercent, EXACT)
        assertNear("suggested top", fieldOnBase.top - FIELD_RISE, suggestion.yPercent, EXACT)
        base.recycle()

        val accepted = SignaturePlacement(display, suggestion.xPercent, suggestion.yPercent, suggestion.widthPercent)
        val saved = accepted.onSourcePage(FIELD_LAST_AND_TURNED)
        assertEquals("the save keeps source page 1", 0, saved.pageIndex)
        assertTrue(harness.save(FIELD_LAST_AND_TURNED, listOf(signature(saved))) is RevisionSaveOutcome.Saved)
        assertEquals(0, harness.payloadOf(harness.published.last(), revision = 2).elements.single().placement.pageIndex)

        val output = renderPage(harness.published.last().pdf, 3)
        try {
            val field = requireNotNull(output.boundsOf(::isField)) { "field missing on display page 4" }.relativeTo(output)
            val stamp = requireNotNull(output.boundsOf(::isSignature)) { "signature missing on display page 4" }.relativeTo(output)
            // The saved page has the frame detection saw: the field sits where it was found.
            assertNear("field left", fieldOnBase.left, field.left, TOLERANCE)
            assertNear("field top", fieldOnBase.top, field.top, TOLERANCE)
            // The signature stands where the suggestion put it: right of the field, at its height.
            assertNear("signature left", suggestion.xPercent, stamp.left, TOLERANCE)
            assertNear("signature top", suggestion.yPercent, stamp.top, TOLERANCE)
            assertNear("signature width", suggestion.widthPercent, stamp.right - stamp.left, TOLERANCE)
            assertTrue("right of the field", stamp.left >= field.right)
            assertTrue("at the field's height", stamp.top <= field.bottom && stamp.bottom >= field.top)
        } finally {
            output.recycle()
        }
    }

    private fun signingRepository(layout: PageLayout) = PdfSigningRepository(
        DerivedEditingBaseProvider(
            pdfAccess = SourceAccess(),
            layouts = { CommittedLayout.Applied(1, layout) },
            writer = PageLayoutEditingBaseWriter(
                PageLayoutPdfWriter(
                    PdfBoxInitializer(context, logger),
                    OverlaySigningStrategy(PdfBoxInitializer(context, logger), dispatchers),
                    dispatchers
                )
            ),
            store = EditingBaseStore { File(directory, EditingBaseStore.DIRECTORY) },
            privacyLogger = logger,
            dispatchers = dispatchers
        ),
        FieldMarkRecognizer,
        logger,
        dispatchers
    )

    /** Four A4 pages; only source page 1 has the field mark, off-centre on the left. */
    private fun writeFieldPdf(target: File) {
        PDDocument().use { document ->
            repeat(4) { index ->
                val page = PDPage(PDRectangle.A4)
                document.addPage(page)
                PDPageContentStream(document, page).use { stream ->
                    stream.beginText()
                    stream.setFont(PDType1Font.HELVETICA, 12f)
                    stream.newLineAtOffset(56f, PDRectangle.A4.height - 80f)
                    stream.showText("Synthetic page ${index + 1}")
                    stream.endText()
                    if (index == 0) {
                        stream.setNonStrokingColor(1f, 0f, 1f)
                        stream.addRect(70f, 180f, 120f, 18f)
                        stream.fill()
                    }
                }
            }
            document.save(target)
        }
    }

    /** Each output page as (source page number from its text, `/Rotate`), in display order. */
    private fun pagesOf(pdf: File): List<Pair<Int, Int>> = PDDocument.load(pdf).use { document ->
        (0 until document.numberOfPages).map { index ->
            val text = PDFTextStripper().apply { startPage = index + 1; endPage = index + 1 }.getText(document)
            val number = requireNotNull(Regex("probe page (\\d+)").find(text)) { "page ${index + 1} has no marker" }
            number.groupValues[1].toInt() to document.getPage(index).rotation
        }
    }

    private fun signatureBoundsOrNull(pdf: File, pageIndex: Int): Bounds? = renderPage(pdf, pageIndex).let { page ->
        try {
            page.boundsOf(::isSignature)
        } finally {
            page.recycle()
        }
    }

    private fun signature(placement: SignaturePlacement) = RevisionElement(
        id = 9L,
        content = StampContent.Signature(SIGNATURE_REF),
        placement = placement,
        aspectRatio = SIGNATURE_WIDTH.toFloat() / SIGNATURE_HEIGHT
    )

    private fun Bounds.relativeTo(bitmap: Bitmap) =
        Bounds(left / bitmap.width, top / bitmap.height, right / bitmap.width, bottom / bitmap.height)

    private inner class SourceAccess : DocumentPdfAccess {
        override suspend fun <T> withPdf(documentId: Long, purpose: DocumentPdfPurpose, block: suspend (File) -> T): DocumentPdfReadResult<T> {
            assertEquals("the base is built from the raw source", DocumentPdfPurpose.EDITOR, purpose)
            return DocumentPdfReadResult.Read(block(source))
        }
        override suspend fun pdfPath(documentId: Long, purpose: DocumentPdfPurpose): String? = throw UnsupportedOperationException()
        override suspend fun select(documentId: Long, purpose: DocumentPdfPurpose): SelectedDocumentPdf? = throw UnsupportedOperationException()
        override suspend fun revisionSnapshot(documentId: Long): DocumentRevisionSnapshot? = throw UnsupportedOperationException()
    }

    private companion object {
        const val DOCUMENT_ID = RevisionSaveDeviceHarness.DOCUMENT_ID
        const val TOLERANCE = 0.02f
        const val EXACT = 0.005f
        const val FIELD_GAP_PX = 24f
        const val FIELD_RISE = 0.035f

        /** Display order 3-1-2, the second source page turned. */
        val REORDERED_AND_TURNED: PageLayout = requireNotNull(PageLayout.of(listOf(2, 0, 1), listOf(0, 90, 0)))

        /** Source page 1 displayed last and turned a quarter clockwise. */
        val FIELD_LAST_AND_TURNED: PageLayout = requireNotNull(PageLayout.of(listOf(1, 2, 3, 0), listOf(90, 0, 0, 0)))
    }
}

/** The field mark of the synthetic fixtures: pure magenta. */
internal fun isField(r: Int, g: Int, b: Int): Boolean = r > 200 && b > 200 && g < 80

/** The harness signature: a blue and a green half. */
internal fun isSignature(r: Int, g: Int, b: Int): Boolean = (b > 150 && r < 100 && g < 100) || (g > 120 && r < 100 && b < 100)

/**
 * A controlled recognizer: it reads the field mark's box from the rendered pixels and answers it as
 * a line with a signature keyword, so the test proves geometry and page, not text recognition.
 */
internal object FieldMarkRecognizer : SignatureFieldTextRecognizer {
    override suspend fun recognize(page: Bitmap): List<RecognizedTextLine> {
        val mark = page.boundsOf(::isField) ?: return emptyList()
        val box = Rect(mark.left.toInt(), mark.top.toInt(), mark.right.toInt(), mark.bottom.toInt())
        return listOf(RecognizedTextLine("Signature", box))
    }
}

/** For tests that never detect a field. */
internal object UnsupportedTextRecognizer : SignatureFieldTextRecognizer {
    override suspend fun recognize(page: Bitmap): List<RecognizedTextLine>? = throw UnsupportedOperationException()
}
