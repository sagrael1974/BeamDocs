package com.rafaelpaula.beamdocs.architecture

import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.*
import org.junit.Assert.*
import org.junit.Test

/** Syntax gate plus private domain fields; this does not claim Kotlin type resolution. */
class DocumentPdfSelectionBoundaryTest {
    @Test fun productionReadsBelongToNamedPersistenceOrSelectionOwners() {
        val failures = ProductionSourceCorpus.files().flatMap { source ->
            violations(source.relativeTo(ProductionSourceCorpus.rootDir).invariantSeparatorsPath, source.readText())
        }
        assertEquals("Direct document PDF column access bypasses DocumentPdfAccess.", emptyList<String>(), failures)
    }

    @Test fun qualifiedUnqualifiedAliasedImportedAndCallableReadsAreRejected() {
        listOf(
            "fun bypass(d: Any) = d.fileUri",
            "fun bypass() = currentPdfRef",
            "import bad.fileUri as locator\nfun bypass() = locator",
            "import bad.getCurrentPdfRef as read\nfun bypass(d: Any) = read(d)",
            "fun bypass() = DocumentEntity::fileUri",
            "fun bypass(d: Any) = d.getCurrentPdfRef()",
            "fun bypass(db: Any) = db.query(\"SELECT currentPdfRef FROM documents\")",
            "fun bypass(d: Any) = d.let { it.editingPayloadRef }"
        ).forEach { source -> assertTrue(source, violations("data/other/Bypass.kt", source).isNotEmpty()) }
        assertTrue(violations("feature/Caller.kt", "fun caller() = access.select(7, DocumentPdfPurpose.SHARE)").isEmpty())
        assertTrue(violations("feature/Caller.kt", "fun caller() = Model(fileUri = \"\")").isEmpty())
    }

    private fun violations(key: String, source: String): List<String> {
        val file = KotlinSourceAnalyzer.parse(key, source)
        val aliases = file.importDirectives.mapNotNull { directive ->
            val imported = directive.importedFqName?.shortName()?.asString()
            if (imported in protectedNames) directive.aliasName?.let { it to imported!! } else null
        }.toMap()
        val refs = PsiTreeUtil.findChildrenOfType(file, KtNameReferenceExpression::class.java)
            .filter { ref ->
                val name = ref.getReferencedName()
                (name in protectedNames || aliases[name] in protectedNames) &&
                    generateSequence(ref.parent) { it.parent }.none { it is KtImportDirective || it is KtValueArgumentName }
            }.filterNot { allowed(key, it) }
        val literals = PsiTreeUtil.findChildrenOfType(file, KtStringTemplateExpression::class.java)
            .filter { literal -> protectedColumns.any { column -> Regex("\\b$column\\b").containsMatchIn(literal.text) } }
            .filterNot { allowed(key, it) }
        return (refs + literals).map { element ->
            "$key:${file.text.take(element.textOffset).count { it == '\n' } + 1}"
        }.distinct()
    }

    private fun allowed(key: String, element: org.jetbrains.kotlin.com.intellij.psi.PsiElement): Boolean {
        if (key in owners) return true
        if (key != repository) return false
        val function = generateSequence(element.parent) { it.parent }.filterIsInstance<KtNamedFunction>().firstOrNull()?.name
        return function in persistenceFunctions
    }

    private val root = "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/"
    private val repository = root + "repository/DocumentsRepositoryImpl.kt"
    private val owners = setOf(
        root + "local/artifact/DocumentPdfSelector.kt",
        root + "local/artifact/RoomDocumentDeletionSnapshotReader.kt",
        root + "local/artifact/RoomDocumentRevisionRows.kt",
        root + "local/artifact/DocumentArtifactFingerprint.kt",
        root + "local/artifact/ArtifactOwnerReferenceDao.kt",
        root + "local/artifact/ArtifactRegistryMigration.kt",
        // Counts the shape of each locator column for the D2 drain proof; never selects a PDF.
        root + "local/artifact/TransitionalStateCensus.kt",
        root + "local/DocumentsDao.kt",
        root + "local/AppDatabase.kt",
        root + "local/EditableRevisionMigration.kt"
    )
    private val persistenceFunctions = setOf(
        "saveDocument", "createDocumentWithinLimit",
        "updateDocumentStorage", "renameDocumentWithNameSource", "getDocumentStorageLocations", "isRegistryOwned"
    )
    private val protectedColumns = setOf("fileUri", "currentPdfRef", "editingPayloadRef", "signatureSnapshotRef", "sourceThumbnailRef")
    private val protectedNames = protectedColumns + protectedColumns.map { "get" + it.replaceFirstChar(Char::uppercaseChar) }
}
