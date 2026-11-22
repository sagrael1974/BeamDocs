package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every [SecureDocumentStore] must decide for itself how OCR text is saved, read and deleted.
 *
 * A default body on one of these members lets a new store, or a test double, silently keep OCR
 * text as plaintext in the database column (`save = text`, `read = ref`) or never delete it. This
 * test fails when one of them gets a body in the interface again, whichever way Kotlin compiles
 * it: a JVM default method, or a static helper in the `DefaultImpls` compatibility class.
 */
class SecureDocumentStoreTextContractTest {

    @Test
    fun `text artifact members have no default body in the interface`() {
        val members = SecureDocumentStore::class.java.declaredMethods.filter { it.name in TEXT_MEMBERS }
        assertEquals(
            "every text member is declared once on the interface",
            TEXT_MEMBERS.sorted(),
            members.map { it.name }.sorted()
        )

        val jvmDefaults = members.filter { it.isDefault }.map { it.name }
        val compatibilityBodies = defaultImplsMethodNames().filter { it in TEXT_MEMBERS }
        val withBody = (jvmDefaults + compatibilityBodies).distinct().sorted()

        assertTrue(
            "SecureDocumentStore text members must stay abstract, but these have a default body: $withBody",
            withBody.isEmpty()
        )
    }

    private fun defaultImplsMethodNames(): List<String> =
        SecureDocumentStore::class.java.declaredClasses
            .filter { it.simpleName == "DefaultImpls" }
            .flatMap { it.declaredMethods.map { method -> method.name } }

    private companion object {
        val TEXT_MEMBERS = setOf("saveTextArtifact", "readTextArtifact", "deleteTextArtifact")
    }
}
