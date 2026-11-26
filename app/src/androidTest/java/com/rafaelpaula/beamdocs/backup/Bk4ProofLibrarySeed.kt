package com.rafaelpaula.beamdocs.backup

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentCommitResult
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionCommit
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionOutcome
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionOutput
import com.rafaelpaula.beamdocs.documents.data.artifact.RevisionSignature
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionMemoryRuleEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionPreferenceEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentReminderEntity
import com.rafaelpaula.beamdocs.documents.data.local.FolderEntity
import com.rafaelpaula.beamdocs.documents.data.local.FolderPreferenceEntity
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentTypeSource
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.signatures.data.SignatureRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElement
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElements
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElementsCodec
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableElementContent
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureInkColor
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureStroke
import com.rafaelpaula.beamdocs.signatures.domain.model.StrokePoint
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * BK4: a full DQ10 library (groups A-C) of synthetic data, written through the production
 * committers: every `nameSource`, `requiresSignature`, both `sourceType`s, a manual and an `AUTO`
 * type, an edited revision with an embedded signature, a pinned folder, a favourite, two reminders
 * (one at the default time, `reminderTime = null`), learning rules, a correction and a folder
 * preference, and a saved signature that differs from the embedded one.
 */
internal class Bk4ProofLibrarySeed(
    private val wiring: BdbakDeviceRestoreWiring,
    private val context: Context,
    private val database: AppDatabase,
    private val store: EncryptedSecureDocumentStore,
    private val signatures: SignatureRepository
) {

    /** Seeds the library; returns how many documents an export must carry. */
    suspend fun seed(): Int {
        val folders = database.folderDao()
        val pinned = folders.insertFolder(FolderEntity(name = "BK4 pinned folder", createdAt = T, isPinned = true))
        val plain = folders.insertFolder(FolderEntity(name = "BK4 folder", createdAt = T + 1))

        val generated = document(
            DocumentEntity(
                fileName = "BK4 generated scan.pdf", fileUri = "", thumbnailUri = null, createdAt = T + 10, pageCount = 1,
                folderId = pinned, isFavorite = true, nameSource = DocumentNameSource.GENERATED, sourceType = SOURCE_TYPE_SCAN
            )
        )
        val manual = document(
            DocumentEntity(
                fileName = "BK4 manual invoice.pdf", fileUri = "", thumbnailUri = null, createdAt = T + 20, pageCount = 1,
                folderId = plain, nameSource = DocumentNameSource.USER, requiresSignature = true, sourceType = SOURCE_TYPE_IMPORT,
                analysisType = DocumentType.INVOICE.name, category = DocumentType.INVOICE.categoryKey, typeSource = DocumentTypeSource.USER
            )
        )
        document(
            DocumentEntity(
                fileName = "BK4 smart scan.pdf", fileUri = "", thumbnailUri = null, createdAt = T + 30, pageCount = 1,
                nameSource = DocumentNameSource.SMART_APPLIED, sourceType = SOURCE_TYPE_SCAN,
                analysisType = DocumentType.MEDICAL.name, category = DocumentType.MEDICAL.categoryKey, typeSource = DocumentTypeSource.AUTO
            )
        )
        val signed = document(
            DocumentEntity(
                fileName = "BK4 signed form.pdf", fileUri = "", thumbnailUri = null, createdAt = T + 40, pageCount = 1,
                folderId = plain, nameSource = DocumentNameSource.USER, requiresSignature = true, sourceType = SOURCE_TYPE_IMPORT
            )
        )
        editedRevision(signed)

        val reminders = database.documentReminderDao()
        reminders.upsert(
            DocumentReminderEntity(
                reminderId = "bk4-reminder-default-time", documentId = generated, title = "BK4 renewal", dueDate = "2027-04-01",
                reminderTime = null, reminderOption = DocumentReminderOption.ONE_DAY, source = DocumentReminderSource.MANUAL,
                isPending = false, createdAt = T, updatedAt = T
            )
        )
        reminders.upsert(
            DocumentReminderEntity(
                reminderId = "bk4-reminder-timed", documentId = manual, title = "BK4 payment due", dueDate = "2027-05-15",
                reminderTime = "18:45", reminderOption = DocumentReminderOption.THREE_DAYS, source = DocumentReminderSource.OCR_SUGGESTED,
                isPending = false, createdAt = T, updatedAt = T
            )
        )

        learning(plain)
        requireNotNull(signatures.saveAsDefault(savedSignature())) { "the saved signature was not stored" }
        return DOCUMENTS
    }

    private suspend fun learning(folder: Long) {
        val learning = database.documentCorrectionPreferenceDao()
        learning.insertRule(rule(FOLDER, "$folder", positive = 4, negative = 1, createdAt = T + 100, lastUsedAt = T + 500))
        learning.insertRule(rule(TITLE, TITLE_KEY, positive = 2, negative = 0, createdAt = T + 200, lastUsedAt = T + 800))
        learning.insertPreference(
            DocumentCorrectionPreferenceEntity(
                analysisType = TYPE, normalizedIssuerKey = ISSUER, folderId = folder, count = 3, createdAt = T + 110, lastUsedAt = T + 600
            )
        )
        database.folderPreferenceDao().upsertPreference(
            FolderPreferenceEntity(category = DocumentType.INVOICE.categoryKey, folderId = folder, count = 6, lastUsedAt = T + 750)
        )
    }

    private fun rule(kind: String, targetKey: String, positive: Int, negative: Int, createdAt: Long, lastUsedAt: Long) =
        DocumentCorrectionMemoryRuleEntity(
            ruleId = "$TYPE|$ISSUER|$NO_KEY|$kind|$targetKey",
            analysisType = TYPE, normalizedIssuerKey = ISSUER, normalizedTitleKey = NO_KEY,
            targetKind = kind, targetKey = targetKey, positiveCount = positive, negativeCount = negative,
            createdAt = createdAt, lastUsedAt = lastUsedAt
        )

    /** Commits [row] with its own synthetic PDF the way a save does; returns its id. */
    private suspend fun document(row: DocumentEntity): Long {
        val secured = securedPdf(row.fileName)
        var id = 0L
        val committed = wiring.committer(database, store).commit(secured, thumbnailSourcePath = null) { pdfRef, _ ->
            id = database.documentsDao().insert(row.copy(fileUri = pdfRef))
        }
        check(committed is DocumentCommitResult.Committed) { "a seeded document was not committed" }
        return id
    }

    /** Revision 1 of [documentId]: a stamped current PDF, one text and one embedded signature. */
    private suspend fun editedRevision(documentId: Long) {
        val row = requireNotNull(database.documentsDao().getById(documentId))
        val source = ArtifactRefCodec.decodeOrNull(row.fileUri, ArtifactKind.DOCUMENT_PDF) as DocumentPdfRef
        val outcome = wiring.revisionCommitter(database, store).commit(
            DocumentRevisionCommit(
                documentId = documentId,
                expectedRevision = row.revisionNumber,
                output = DocumentRevisionOutput.Edited(
                    currentPdfSourcePath = securedPdf("BK4 signed form, stamped"),
                    thumbnailSourcePath = null,
                    signature = RevisionSignature.New(embeddedSignaturePng()),
                    payload = { revision, snapshot ->
                        EditableDocumentElementsCodec.encode(
                            EditableDocumentElements(
                                source = source,
                                revision = revision,
                                pageCount = row.pageCount,
                                layout = PageLayout.identity(row.pageCount),
                                elements = listOf(
                                    EditableDocumentElement(
                                        id = 1,
                                        content = EditableElementContent.Text("BK4 filled", TextStampKind.Text),
                                        placement = SignaturePlacement(0, .1f, .2f, .3f, true),
                                        aspectRatio = 4f
                                    ),
                                    EditableDocumentElement(
                                        id = 2,
                                        content = EditableElementContent.Signature(requireNotNull(snapshot)),
                                        placement = SignaturePlacement(0, .5f, .6f, .3f, true),
                                        aspectRatio = 2f
                                    )
                                )
                            )
                        )
                    }
                ),
                clearsSignatureRequest = true
            )
        )
        check(outcome is DocumentRevisionOutcome.Committed) { "the edited revision was not committed" }
    }

    /** A one-page PDF whose content, and so its hash, is unique to [label]; returned as a store path. */
    private fun securedPdf(label: String): String {
        val plain = File(context.filesDir, "bk4-seed-${label.hashCode()}.pdf")
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        page.canvas.drawColor(Color.WHITE)
        page.canvas.drawText(label, 72f, 72f, Paint().apply { color = Color.BLACK; textSize = 18f })
        document.finishPage(page)
        plain.outputStream().use(document::writeTo)
        document.close()
        return store.encryptedDocumentFrom(plain)
    }

    private fun embeddedSignaturePng(): ByteArray {
        val bitmap = Bitmap.createBitmap(120, 60, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawLine(10f, 40f, 110f, 20f, Paint().apply { color = Color.BLUE; strokeWidth = 4f })
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            bitmap.recycle()
            out.toByteArray()
        }
    }

    private fun savedSignature() = SignatureSource.Drawn(
        DrawnSignature(
            strokes = listOf(
                SignatureStroke(
                    listOf(StrokePoint(0.1f, 0.5f, 1f, 0L), StrokePoint(0.5f, 0.3f, 1f, 16L), StrokePoint(0.9f, 0.6f, 1f, 32L))
                )
            ),
            aspectRatio = 2f,
            inkColor = SignatureInkColor.Black
        )
    )

    private companion object {
        const val DOCUMENTS = 4
        const val T = 1_761_000_000_000L
        const val TYPE = "INVOICE"
        const val ISSUER = "BK4 SYNTHETIC ISSUER"
        const val NO_KEY = "__NONE__"
        const val FOLDER = "FOLDER"
        const val TITLE = "TITLE"
        const val TITLE_KEY = "BK4 synthetic title {date}"
    }
}
