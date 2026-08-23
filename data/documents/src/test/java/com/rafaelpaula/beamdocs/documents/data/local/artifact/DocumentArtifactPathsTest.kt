package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.DocumentTextArtifactRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class DocumentArtifactPathsTest {

    @Test
    fun `legacy document paths remain readable until artifact materialization finishes`() = runTest {
        val registry: ArtifactRegistry = mock()
        val locatorDao: LegacyArtifactLocatorDao = mock()
        val store: SecureDocumentStore = mock()
        val scheduler: ArtifactMaterializationScheduler = mock()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val resolver = LegacyArtifactLocatorResolver(
            registry = registry,
            locatorDao = locatorDao,
            dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
        )
        val paths = DocumentArtifactPaths(
            locators = resolver,
            readPaths = ArtifactReadPathResolver(
                locators = resolver,
                materializedPaths = ArtifactStoragePathResolver(registry, store),
                materialization = scheduler
            )
        )

        assertEquals(
            "/data/user/0/com.rafaelpaula.beamdocs/files/Pdfs/imported.pdf",
            paths.pdfPath("/data/user/0/com.rafaelpaula.beamdocs/files/Pdfs/imported.pdf")
        )
        assertEquals(
            "/data/user/0/com.rafaelpaula.beamdocs/files/Thumbnails/imported.jpg",
            paths.thumbnailPath("/data/user/0/com.rafaelpaula.beamdocs/files/Thumbnails/imported.jpg")
        )
    }

    @Test
    fun `ref-shaped inline OCR text without a registry owner remains inline`() = runTest {
        val registry: ArtifactRegistry = mock()
        val locatorDao: LegacyArtifactLocatorDao = mock()
        val store: SecureDocumentStore = mock()
        val scheduler: ArtifactMaterializationScheduler = mock()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val paths = DocumentArtifactPaths(
            locators = LegacyArtifactLocatorResolver(
                registry = registry,
                locatorDao = locatorDao,
                dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
            ),
            readPaths = ArtifactReadPathResolver(
                locators = LegacyArtifactLocatorResolver(
                    registry = registry,
                    locatorDao = locatorDao,
                    dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
                ),
                materializedPaths = ArtifactStoragePathResolver(registry, store),
                materialization = scheduler
            )
        )
        val inline = ArtifactRefCodec.encode(
            DocumentTextArtifactRef(ArtifactId("3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d"))
        )
        whenever(registry.recordOf(org.mockito.kotlin.any())).thenReturn(null)

        assertEquals(inline, paths.ocrTextValue(inline))
    }
}
