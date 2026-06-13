package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File
import java.nio.file.Files

class ShareManagerTest {
    private lateinit var context: Context
    private lateinit var filesDir: File
    private lateinit var externalFilesDir: File
    private lateinit var shareManager: ShareManager

    @Before
    fun setUp() {
        val root = Files.createTempDirectory("beamdocs-share-test").toFile()
        filesDir = File(root, "files").also { it.mkdirs() }
        externalFilesDir = File(root, "external").also { it.mkdirs() }
        context = mock {
            on { packageName }.thenReturn("com.rafaelpaula.beamdocs")
            on { filesDir }.thenReturn(this@ShareManagerTest.filesDir)
        }
        whenever(context.getExternalFilesDir(null)).thenReturn(externalFilesDir)
        shareManager = ShareManager(context)
    }

    @Test
    fun `share rejects thumbnail files even when they are readable`() {
        val thumbnail = File(filesDir, "Thumbnails/page.jpg").also {
            it.parentFile?.mkdirs()
            it.writeText("thumbnail")
        }

        assertNull(shareManager.buildShareIntent(document(thumbnail)))
    }

    @Test
    fun `share rejects pdf outside configured document roots`() {
        val outsidePdf = File(filesDir.parentFile, "outside.pdf").also {
            it.writeText("%PDF")
        }

        assertNull(shareManager.buildShareIntent(document(outsidePdf)))
    }

    @Test
    fun `share rejects non pdf inside documents root`() {
        val textFile = File(filesDir, "Documents/not-a-pdf.txt").also {
            it.parentFile?.mkdirs()
            it.writeText("not pdf")
        }

        assertNull(shareManager.buildShareIntent(document(textFile)))
    }

    private fun document(file: File): DocumentItem =
        DocumentItem(
            id = 42L,
            fileName = file.name,
            fileUri = file.absolutePath,
            thumbnailUri = null,
            createdAt = 0L,
            pageCount = 1
        )
}
