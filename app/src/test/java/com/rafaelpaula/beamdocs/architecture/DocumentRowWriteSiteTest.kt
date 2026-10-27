package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps the full-row write of a document out of the codebase.
 *
 * `DocumentsDao.update(DocumentEntity)` wrote every column of a row the caller had read earlier.
 * Four callers read, worked for a while (OCR, a file rename, a thumbnail render) and then wrote the
 * whole stale row back, so a Save, rename, folder move or revision change that landed in between
 * was silently undone (slice C0.1). Every document write now names the columns it owns.
 *
 * Three shapes would bring the old write back: a Room `@Update` or `@Upsert` that takes a
 * `DocumentEntity`, a new `@Insert` of one (its `REPLACE` overwrites an existing row whole), and raw
 * `REPLACE` SQL into `documents`. All three are pinned here. If a whole-row write is ever genuinely
 * needed, it belongs inside one `@Transaction` with its own read, and this test is where that is
 * decided, not relaxed.
 */
class DocumentRowWriteSiteTest {

    @Test
    fun noDaoFunctionUpdatesAWholeDocumentRow() {
        val offenders = documentRoomFunctions()
            .filter { function -> function.annotations.any { it in WHOLE_ROW_UPDATE_ANNOTATIONS } }
            .map { "${it.sourceKey}:${it.name}" }

        assertEquals(
            "Write a document with a targeted @Query UPDATE that names its columns.",
            emptyList<String>(),
            offenders,
        )
    }

    @Test
    fun documentRowsAreInsertedOnlyByTheKnownCreationFunctions() {
        val inserts = documentRoomFunctions()
            .filter { function -> "Insert" in function.annotations && DOCUMENT_ENTITY in function.referencedTypes }
            .map { "${it.sourceKey}:${it.name}" }
            .sorted()

        assertEquals(
            "A new @Insert of DocumentEntity can overwrite a whole row; decide it here.",
            listOf(
                "$DOCUMENTS_DAO:insert",
                "$DOCUMENTS_DAO:insertAll",
                "$DOCUMENTS_DAO:insertPendingSessionDocument",
            ),
            inserts,
        )
    }

    @Test
    fun noSqlReplacesADocumentRow() {
        val replaces = ProductionSourceCorpus.models
            .flatMap { model -> model.sqlStatements }
            .filter { statement -> statement.verb == SqlVerb.REPLACE && DOCUMENTS_TABLE in statement.writeTargets }
            .map { "${it.sourceKey}:${it.declarationPath}" }

        assertEquals(emptyList<String>(), replaces)
    }

    @Test
    fun theGateSeesTheDocumentsDao() {
        val functions = documentRoomFunctions().map { it.name }.toSet()

        assertTrue(
            "the corpus must still find DocumentsDao, or the gates above pass on nothing",
            functions.containsAll(setOf("insert", "updateOcrStatus", "replaceThumbnail", "publishRevision")),
        )
    }

    private fun documentRoomFunctions(): List<RoomFunctionDeclaration> =
        ProductionSourceCorpus.models
            .flatMap { model -> model.roomFunctions }
            .filter { function -> DOCUMENT_ENTITY in function.referencedTypes || function.sourceKey == DOCUMENTS_DAO }

    private companion object {
        const val DOCUMENTS_DAO =
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/DocumentsDao.kt"
        const val DOCUMENT_ENTITY = "DocumentEntity"
        const val DOCUMENTS_TABLE = "documents"
        val WHOLE_ROW_UPDATE_ANNOTATIONS = setOf("Update", "Upsert")
    }
}
