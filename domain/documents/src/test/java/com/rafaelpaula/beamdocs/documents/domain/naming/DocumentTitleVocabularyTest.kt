package com.rafaelpaula.beamdocs.documents.domain.naming

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentTitleVocabularyTest {

    @Test
    fun `a word that only contains a long stem is no family word`() {
        assertFalse(DocumentTitleVocabulary.hasFamilyWord("Doświadczenie zawodowe"))
        assertFalse(DocumentTitleVocabulary.hasFamilyWord("DOŚWIADCZENIE"))
    }

    @Test
    fun `the certificate family keeps its compounds`() {
        assertTrue(DocumentTitleVocabulary.hasFamilyWord("Zaświadczenie o zatrudnieniu"))
        assertTrue(DocumentTitleVocabulary.hasFamilyWord("Świadectwo pracy"))
    }
}
