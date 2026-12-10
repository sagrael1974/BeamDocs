package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pins the one owner of "this list is scoped to one folder" (S3-B3c): card badge, hero, heading, bar. */
class FolderScopedListTest {

    @Test
    fun aFolderDrillDownIsScopedToOneFolder() {
        assertTrue(isScopedToOneFolder(FolderFilter.Folder(id = 4L, name = "Dom"), documentListFilter = null))
    }

    @Test
    fun theNestedUnfiledRouteIsScopedToOneFolder() {
        assertTrue(isScopedToOneFolder(FolderFilter.Unfiled, DocumentListFilter.UNASSIGNED))
    }

    /** The nested route decides by itself, whatever folder filter it is opened over. */
    @Test
    fun theNestedUnfiledRouteIsScopedEvenBeforeItsFilterIsApplied() {
        assertTrue(isScopedToOneFolder(FolderFilter.All, DocumentListFilter.UNASSIGNED))
    }

    /** The Move snackbar's `Pokaż` opens the unfiled list outside the nested route. */
    @Test
    fun theUnfiledListOpenedByPokazIsScopedToOneFolder() {
        assertTrue(isScopedToOneFolder(FolderFilter.Unfiled, documentListFilter = null))
    }

    @Test
    fun wszystkieAndOstatnieAreNotScoped() {
        listOf(null, DocumentListFilter.ALL, DocumentListFilter.RECENT).forEach { listFilter ->
            assertFalse("list $listFilter", isScopedToOneFolder(FolderFilter.All, listFilter))
        }
    }

    /**
     * The `Bez folderu` chip of `Wszystkie` is [QuickFilter.Unfiled] over the whole library: the
     * folder filter stays [FolderFilter.All], so the list is not scoped (the function does not read
     * the quick filter at all).
     */
    @Test
    fun theUnfiledChipOfWszystkieIsNotScoped() {
        assertFalse(isScopedToOneFolder(FolderFilter.All, DocumentListFilter.ALL))
        assertFalse(isScopedToOneFolder(FolderFilter.All, documentListFilter = null))
    }
}
