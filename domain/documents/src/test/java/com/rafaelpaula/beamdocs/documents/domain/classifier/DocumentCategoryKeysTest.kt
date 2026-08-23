package com.rafaelpaula.beamdocs.documents.domain.classifier

import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentCategoryKeysTest {

    @Test
    fun `category keys retain their persisted values`() {
        assertEquals("invoice", DocumentCategoryKeys.INVOICE)
        assertEquals("contract", DocumentCategoryKeys.CONTRACT)
        assertEquals("receipt", DocumentCategoryKeys.RECEIPT)
        assertEquals("tax", DocumentCategoryKeys.TAX)
        assertEquals("note", DocumentCategoryKeys.NOTE)
        assertEquals("medical", DocumentCategoryKeys.MEDICAL)
        assertEquals("bank", DocumentCategoryKeys.BANK)
        assertEquals("insurance", DocumentCategoryKeys.INSURANCE)
        assertEquals("official_letter", DocumentCategoryKeys.OFFICIAL_LETTER)
        assertEquals("car", DocumentCategoryKeys.CAR)
        assertEquals("work", DocumentCategoryKeys.WORK)
        assertEquals("other", DocumentCategoryKeys.OTHER)
    }
}
