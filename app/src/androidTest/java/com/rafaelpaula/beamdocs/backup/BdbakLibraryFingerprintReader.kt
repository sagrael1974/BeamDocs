package com.rafaelpaula.beamdocs.backup

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.file.EncryptedPayloadKind
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentTypeSource
import com.rafaelpaula.beamdocs.signatures.data.SignatureRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElementsCodec
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableElementContent
import java.security.MessageDigest

/**
 * BK4: reads a library into a [BdbakContentFingerprint] (the DQ10 groups A-C), through the same
 * registry and encrypted store a restore writes to.
 *
 * Left out on purpose, as the expected differences of a restore: row ids, artifact refs and paths;
 * OCR text and an `AUTO` analysis (group D); thumbnails; preferences (E); drafts (F). Documents are
 * ordered by `createdAt` and title, so the seed gives each a distinct `createdAt`; everything that
 * points at a document or a folder points by its title or name.
 */
internal class BdbakLibraryFingerprintReader(
    private val wiring: BdbakDeviceRestoreWiring,
    private val database: AppDatabase,
    private val store: EncryptedSecureDocumentStore,
    private val signatures: SignatureRepository
) {

    suspend fun read(): BdbakContentFingerprint {
        val fingerprint = BdbakContentFingerprint.Builder()
        val folderNames = database.folderDao().getAllFoldersSnapshot().associate { it.id to it.name }
        val rows = database.documentsDao().getAllSnapshot()
        val documents = rows.filterNot { it.isPending }.sortedWith(compareBy({ it.createdAt }, { it.fileName }))
        val titles = documents.associate { it.id to it.fileName }

        fingerprint.field("documents.pending", rows.size - documents.size)
        fingerprint.field("documents.count", documents.size)
        documents.forEachIndexed { index, document -> document(fingerprint, "documents[$index]", document, folderNames) }
        folders(fingerprint)
        reminders(fingerprint, titles)
        learning(fingerprint, folderNames)
        val saved = signatures.getDefaultSignature()?.let { signatures.loadSignatureBytes(it.ref) }
        fingerprint.field("savedSignature.sha256", saved?.let(::sha256))
        return fingerprint.build()
    }

    private suspend fun document(
        fingerprint: BdbakContentFingerprint.Builder,
        key: String,
        row: DocumentEntity,
        folderNames: Map<Long, String>
    ) {
        fingerprint
            .field("$key.title", row.fileName)
            .field("$key.createdAt", row.createdAt)
            .field("$key.pageCount", row.pageCount)
            .field("$key.sourcePdf.sha256", sha256(wiring.restoredPdfBytes(database, store, row.fileUri)))
            .field("$key.currentPdf.sha256", row.currentPdfRef?.let { sha256(wiring.restoredPdfBytes(database, store, it)) })
            .field("$key.folder", row.folderId?.let { requireNotNull(folderNames[it]) { "$key names a missing folder" } })
            .field("$key.favourite", row.isFavorite)
            .field("$key.nameSource", row.nameSource)
            .field("$key.requiresSignature", row.requiresSignature)
            .field("$key.sourceType", row.sourceType)
            .field("$key.typeSource", row.typeSource)
        // Only a manual type is archived (DQ10 group A); an AUTO analysis is OCR output (group D).
        if (row.typeSource == DocumentTypeSource.USER) {
            fingerprint.field("$key.analysisType", row.analysisType).field("$key.category", row.category)
        }
        fingerprint.field("$key.revision", row.revisionNumber)
        revision(fingerprint, key, row)
    }

    /** The edit elements and, separately from the saved signature, the embedded signature snapshot. */
    private suspend fun revision(fingerprint: BdbakContentFingerprint.Builder, key: String, row: DocumentEntity) {
        val payloads = wiring.payloads(store)
        val embedded = row.signatureSnapshotRef?.let { ref ->
            requireNotNull(payloads.read(wiring.storageKeyOf(database, ref, ArtifactKind.DOCUMENT_THUMBNAIL), EncryptedPayloadKind.SIGNATURE_SNAPSHOT)) {
                "$key: the embedded signature is unreadable"
            }
        }
        fingerprint.field("$key.embeddedSignature.sha256", embedded?.let(::sha256))
        val elementsRef = row.editingPayloadRef
        if (elementsRef == null) {
            fingerprint.field("$key.elements", null)
            return
        }
        val bytes = requireNotNull(
            payloads.read(wiring.storageKeyOf(database, elementsRef, ArtifactKind.DOCUMENT_TEXT_ARTIFACT), EncryptedPayloadKind.EDITING_ELEMENTS)
        ) { "$key: the edit elements are unreadable" }
        val source = ArtifactRefCodec.decodeOrNull(row.fileUri, ArtifactKind.DOCUMENT_PDF) as DocumentPdfRef
        val elements = requireNotNull(EditableDocumentElementsCodec.decode(bytes, source, row.revisionNumber, row.pageCount)) {
            "$key: the edit elements do not decode against the document's source"
        }.elements
        fingerprint.field("$key.elements", elements.size)
        elements.forEachIndexed { index, element ->
            val elementKey = "$key.elements[$index]"
            when (val content = element.content) {
                is EditableElementContent.Text -> fingerprint
                    .field("$elementKey.content", "textreplace("|", "\|")
                    .field("$elementKey.text", content.text)
                    .field("$elementKey.textKind", content.kind)
                is EditableElementContent.Signature -> fingerprint
                    .field("$elementKey.content", "signaturereplace("|", "\|")
                    .field("$elementKey.signatureIsTheDocumentSnapshot", ArtifactRefCodec.encode(content.snapshot) == row.signatureSnapshotRef)
            }
            fingerprint.field("$elementKey.placement", element.placement).field("$elementKey.aspectRatio", element.aspectRatio)
        }
    }

    private suspend fun folders(fingerprint: BdbakContentFingerprint.Builder) {
        val folders = database.folderDao().getAllFoldersSnapshot().sortedBy { it.name }
        fingerprint.field("folders.count", folders.size)
        folders.forEachIndexed { index, folder ->
            fingerprint.field("folders[$index].name", folder.name).field("folders[$index].pinned", folder.isPinned)
        }
    }

    private suspend fun reminders(fingerprint: BdbakContentFingerprint.Builder, titles: Map<Long, String>) {
        val reminders = database.documentReminderDao().getCommittedSnapshot()
            .map { it to requireNotNull(titles[it.documentId]) { "a reminder names a missing document" } }
            .sortedWith(compareBy({ it.second }, { it.first.dueDate }))
        fingerprint.field("reminders.count", reminders.size)
        reminders.forEachIndexed { index, (reminder, document) ->
            val key = "reminders[$index]"
            fingerprint
                .field("$key.document", document)
                .field("$key.title", reminder.title)
                .field("$key.date", reminder.dueDate)
                .field("$key.time", reminder.reminderTime)
                .field("$key.option", reminder.reminderOption)
                .field("$key.source", reminder.source)
        }
    }

    /** Group B. A FOLDER rule's `targetKey` and every folder id are compared by the folder's name. */
    private suspend fun learning(fingerprint: BdbakContentFingerprint.Builder, folderNames: Map<Long, String>) {
        fun folderName(id: Long): String = requireNotNull(folderNames[id]) { "learning names a missing folder" }
        val learning = database.documentCorrectionPreferenceDao()
        val rules = learning.getAllRulesSnapshot().map { rule ->
            val target = if (rule.targetKind == FOLDER_TARGET) folderName(rule.targetKey.toLong()) else rule.targetKey
            listOf(
                rule.analysisType, rule.normalizedIssuerKey, rule.normalizedTitleKey, rule.targetKind, target,
                rule.positiveCount, rule.negativeCount, rule.createdAt, rule.lastUsedAt
            ).joined()
        }.sorted()
        fingerprint.field("learning.rules.count", rules.size)
        rules.forEachIndexed { index, rule -> fingerprint.field("learning.rules[$index]", rule) }

        val corrections = learning.getAllPreferencesSnapshot().map { preference ->
            listOf(
                preference.analysisType, preference.normalizedIssuerKey, preference.normalizedTitleKey,
                folderName(preference.folderId), preference.count, preference.createdAt, preference.lastUsedAt
            ).joined()
        }.sorted()
        fingerprint.field("learning.correctionPreferences.count", corrections.size)
        corrections.forEachIndexed { index, preference -> fingerprint.field("learning.correctionPreferences[$index]", preference) }

        val folderPreferences = database.folderPreferenceDao().getAllSnapshot().map { preference ->
            listOf(preference.category, folderName(preference.folderId), preference.count, preference.lastUsedAt).joined()
        }.sorted()
        fingerprint.field("learning.folderPreferences.count", folderPreferences.size)
        folderPreferences.forEachIndexed { index, preference -> fingerprint.field("learning.folderPreferences[$index]", preference) }
    }

    private companion object {
        const val FOLDER_TARGET = "FOLDER"

        /** One value per learning row; `|` and `\` are escaped, so two rows never join alike. */
        fun List<Any>.joined(): String =
            joinToString("|") { it.toString().replace("\\", "\\\\").replace("|", "\\|") }

        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256replace("|", "\|").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
