package com.rafaelpaula.beamdocs.backup.data

import android.net.Uri
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import java.io.ByteArrayOutputStream
import java.io.OutputStream

class BdbakDestinationWriterTest {
    @Test
    fun open_writesUnderPartNameAndPromotesOnlyWhenFinished() {
        val tree = FakeTree()
        val writer = BdbakDestinationWriter(tree)

        val destination = (writer.open(tree.operationalTreeUri, DAY_MILLIS) as BdbakDestinationResult.Ready)
            .destination

        assertEquals("BeamDocs-2026-08-12.bdbak.part", tree.displayName(destination.partUri))
        assertTrue(writer.finish(destination))
        assertEquals("BeamDocs-2026-08-12.bdbak", tree.displayName(destination.partUri))
    }

    @Test
    fun open_addsNumericSuffixForASecondBackupOnTheSameDay() {
        val tree = FakeTree()
        tree.addChild("BeamDocs-2026-08-12.bdbak")
        val writer = BdbakDestinationWriter(tree)

        val destination = (writer.open(tree.operationalTreeUri, DAY_MILLIS) as BdbakDestinationResult.Ready)
            .destination

        assertEquals("BeamDocs-2026-08-12 (2).bdbak.part", tree.displayName(destination.partUri))
    }

    @Test
    fun open_removesLeftoverPartFilesFromAnInterruptedRun() {
        val tree = FakeTree()
        val stale = tree.addChild("BeamDocs-2026-08-11.bdbak.part")
        val keptBackup = tree.addChild("BeamDocs-2026-08-11.bdbak")
        val keptUnrelated = tree.addChild("taxes.part")
        val writer = BdbakDestinationWriter(tree)

        writer.open(tree.operationalTreeUri, DAY_MILLIS)

        assertNull(tree.displayName(stale))
        assertEquals("BeamDocs-2026-08-11.bdbak", tree.displayName(keptBackup))
        assertEquals("taxes.part", tree.displayName(keptUnrelated))
    }

    @Test
    fun open_failsWithoutLeavingAFileWhenThePartRenameIsRejected() {
        val tree = FakeTree(allowRename = false)
        val writer = BdbakDestinationWriter(tree)

        val result = writer.open(tree.operationalTreeUri, DAY_MILLIS)

        // Writing under the final name would leave a truncated archive the user trusts.
        assertEquals(BdbakDestinationResult.CreateFailed, result)
        assertTrue(tree.listChildren(tree.rootUri).isEmpty())
    }

    @Test
    fun open_reportsAccessLostWhenThePersistedPermissionIsGone() {
        val tree = FakeTree(hasWritePermission = false)

        val result = BdbakDestinationWriter(tree).open(tree.operationalTreeUri, DAY_MILLIS)

        assertEquals(BdbakDestinationResult.AccessLost, result)
    }

    @Test
    fun discard_deletesThePartFile() {
        val tree = FakeTree()
        val writer = BdbakDestinationWriter(tree)
        val destination = (writer.open(tree.operationalTreeUri, DAY_MILLIS) as BdbakDestinationResult.Ready)
            .destination

        writer.discard(destination)

        assertNull(tree.displayName(destination.partUri))
        assertFalse(tree.listChildren(tree.rootUri).any { it.displayName.startsWith("BeamDocs-") })
    }

    private class FakeTree(
        private val hasWritePermission: Boolean = true,
        private val allowRename: Boolean = true
    ) : BackupDocumentTree {
        private val treeUri: Uri = mock()
        val rootUri: Uri = mock()
        val operationalTreeUri: OperationalUri = OperationalUri.from(treeUri)
        private val nodes = mutableMapOf<Uri, String>()

        fun addChild(displayName: String): Uri {
            val uri: Uri = mock()
            nodes[uri] = displayName
            return uri
        }

        fun displayName(uri: Uri): String? = nodes[uri]

        override fun hasPersistedWritePermission(treeUri: Uri): Boolean = hasWritePermission

        override fun rootDocumentUri(treeUri: Uri): Uri = rootUri

        override fun findChild(parentUri: Uri, displayName: String, mimeType: String): Uri? =
            nodes.entries.firstOrNull { it.value == displayName }?.key

        override fun listChildren(parentUri: Uri): List<BackupDocumentChild> =
            nodes.map { (uri, name) -> BackupDocumentChild(uri, name, "application/octet-stream") }

        override fun createDocument(parentUri: Uri, mimeType: String, displayName: String): Uri =
            addChild(displayName)

        override fun renameDocument(uri: Uri, displayName: String): Uri? {
            if (!allowRename || uri !in nodes) return null
            nodes[uri] = displayName
            return uri
        }

        override fun openOutputStream(uri: Uri, mode: String): OutputStream = ByteArrayOutputStream()

        override fun queryDisplayName(uri: Uri): String? = nodes[uri]

        override fun querySize(uri: Uri): Long? = null

        override fun deleteDocument(uri: Uri) {
            nodes.remove(uri)
        }
    }

    private companion object {
        /** 2026-08-12 in the JVM's default zone, so the name assertion matches the device format. */
        val DAY_MILLIS: Long = java.util.GregorianCalendar(2026, java.util.Calendar.AUGUST, 12, 10, 0).timeInMillis
    }
}
