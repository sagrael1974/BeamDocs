package com.rafaelpaula.beamdocs.architecture

import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtStringTemplateExpression
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Signed copies are retired (Fill and Sign Lite R4g): the editor saves revisions of the same
 * document. `signatureSourceDocumentId` stays as a column only because removing it would rebuild the
 * table (D1, final entity set); since D3 group 5 removed the 32->33 migration that cleared it, the
 * entity is the only source that names it. Nothing at runtime may read it again or derive a
 * signed-copy state from it. Syntax gate, no type resolution.
 */
class SignedCopyColumnRetiredTest {
    @Test fun onlyTheEntityNamesTheRetiredColumn() {
        val failures = ProductionSourceCorpus.files().flatMap { source ->
            violations(source.relativeTo(ProductionSourceCorpus.rootDir).invariantSeparatorsPath, source.readText())
        }
        assertEquals("A runtime reader of a retired signed-copy name.", emptyList<String>(), failures)
    }

    @Test fun referencesDeclarationsAndSqlAreRejected() {
        listOf(
            "fun read(d: Any) = d.signatureSourceDocumentId",
            "val isSignedCopy = false",
            "class Model(val isSignedCopy: Boolean)",
            "fun read(db: Any) = db.query(\"SELECT signatureSourceDocumentId FROM documents\")",
            "fun read() = DocumentEntity::signatureSourceDocumentId"
        ).forEach { source -> assertTrue(source, violations("feature/Reader.kt", source).isNotEmpty()) }
        assertTrue(violations(entity, "class DocumentEntity(val signatureSourceDocumentId: Long? = null)").isEmpty())
        assertTrue(violations("feature/Other.kt", "val signatureSource = 1").isEmpty())
    }

    private fun violations(key: String, source: String): List<String> {
        if (key in owners) return emptyList()
        val file = KotlinSourceAnalyzer.parse(key, source)
        val refs = PsiTreeUtil.findChildrenOfType(file, KtNameReferenceExpression::class.java)
            .filter { it.getReferencedName() in retiredNames }
        val declarations = PsiTreeUtil.findChildrenOfType(file, KtNamedDeclaration::class.java)
            .filter { it.name in retiredNames }
        val literals = PsiTreeUtil.findChildrenOfType(file, KtStringTemplateExpression::class.java)
            .filter { literal -> retiredNames.any { Regex("\\b$it\\b").containsMatchIn(literal.text) } }
        return (refs + declarations + literals).map { element: PsiElement ->
            "$key:${file.text.take(element.textOffset).count { it == '\n' } + 1}"
        }.distinct()
    }

    private val retiredNames = setOf("signatureSourceDocumentId", "isSignedCopy")
    private val root = "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/"
    private val entity = root + "DocumentEntity.kt"
    private val owners = setOf(entity)
}
