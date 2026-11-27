package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Page tools R3a: the private directory of the derived editing base and its wipe epoch (AC8, AC10). */
class EditingBaseStoreTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `a finished temp is published under a fresh name in the same directory`() {
        val store = EditingBaseStore { temporaryFolder.root.resolve(EditingBaseStore.DIRECTORY) }
        val temp = store.newTempFile().also { it.writeText("base") }

        val base = requireNotNull(store.publish(store.epoch(), temp))

        assertFalse(temp.exists())
        assertEquals(store.directory.canonicalFile, base.parentFile!!.canonicalFile)
        assertTrue(base.name.endsWith(".pdf"))
        assertTrue(store.isLive(base, store.epoch()))
    }

    @Test
    fun `a build that started before a wipe is deleted instead of published`() {
        val store = EditingBaseStore { temporaryFolder.root.resolve(EditingBaseStore.DIRECTORY) }
        val published = requireNotNull(store.publish(store.epoch(), store.newTempFile().also { it.writeText("base") }))
        val epoch = store.epoch()
        val temp = store.newTempFile().also { it.writeText("partial") }

        val wiped = store.wipe()
        temp.writeText("finished after the wipe")

        assertNull(store.publish(epoch, temp))
        assertFalse(temp.exists())
        assertFalse(published.exists())
        assertFalse("a base of an earlier epoch is not live", store.isLive(published, epoch))
        assertEquals(2, wiped.deletedFiles)
        assertEquals(emptyList<String>(), store.directory.list()?.toList())
    }

    @Test
    fun `a missing temp is not published`() {
        val store = EditingBaseStore { temporaryFolder.root.resolve(EditingBaseStore.DIRECTORY) }

        assertNull(store.publish(store.epoch(), store.newTempFile()))
        assertEquals(emptyList<String>(), store.directory.list()?.toList())
    }
}
