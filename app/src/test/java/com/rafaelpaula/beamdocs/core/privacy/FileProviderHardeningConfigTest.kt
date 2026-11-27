package com.rafaelpaula.beamdocs.core.privacy

import com.rafaelpaula.beamdocs.core.file.EditingBaseStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Path
import java.nio.file.Paths

class FileProviderHardeningConfigTest {
    private val projectRoot: Path = findProjectRoot()

    @Test
    fun `file provider exposes only document pdf roots`() {
        val paths = read("app/src/main/res/xml/file_paths.xml")

        assertTrue(paths.contains("""name="internal_documents""""))
        assertTrue(paths.contains("""path="Documents/""""))
        assertTrue(paths.contains("""name="secure_document_read""""))
        assertTrue(paths.contains("""path="SecureDocumentRead/""""))
        assertTrue(paths.contains("""name="pdf_documents""""))
        assertFalse(paths.contains("Thumbnails/"))
        assertFalse(paths.contains("ShareDisplayNames"))
        assertFalse(paths.contains("external-path"))
        assertFalse(paths.contains("""path=".""""))
    }

    /**
     * Page tools R3a, AC6: the plaintext derived editing base never becomes shareable. No provider root
     * may contain its directory, and `ShareManager` must not list it among its document roots
     * (`ShareManagerTest` proves the refusal at runtime).
     */
    @Test
    fun `the editing base directory is not exported and not a share root`() {
        val paths = read("app/src/main/res/xml/file_paths.xml")
        val baseDirectory = EditingBaseStore.DIRECTORY + "/"
        val cachePaths = Regex("""<cache-path[^>]*path="([^"]*)"""").findAll(paths).map { it.groupValues[1] }.toList()

        assertTrue(cachePaths.isNotEmpty())
        cachePaths.forEach { path ->
            assertTrue("cache root $path is too broad", path.isNotBlank() && path != "/" && path != ".")
            assertFalse("cache root $path exposes the editing base", baseDirectory.startsWith(path.trimStart('/')))
        }
        assertFalse(paths.contains(EditingBaseStore.DIRECTORY))
        assertFalse(read("core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/ShareManager.kt").contains("EditingBase"))
    }

    @Test
    fun `file provider is private and grants per intent`() {
        val manifest = read("app/src/main/AndroidManifest.xml")
        val providerBlock = Regex(
            pattern = """<provider[^>]*android:name="com\.rafaelpaula\.beamdocs\.core\.file\.BeamDocsFileProvider"[\s\S]*?</provider>"""
        ).find(manifest)?.value ?: error("BeamDocsFileProvider block missing")

        assertTrue(providerBlock.contains("""android:authorities="${'$'}{applicationId}.provider""""))
        assertTrue(providerBlock.contains("""android:exported="false""""))
        assertTrue(providerBlock.contains("""android:grantUriPermissions="true""""))
        assertTrue(providerBlock.contains("""android:resource="@xml/file_paths""""))
        assertFalse(providerBlock.contains("android:process"))
        assertFalse(providerBlock.contains("android:writePermission"))
    }

    @Test
    fun `share authority has one provider and the plain FileProvider is gone`() {
        val manifest = read("app/src/main/AndroidManifest.xml")

        assertEquals(1, Regex("""android:authorities="\$\{applicationId\}\.provider"""").findAll(manifest).count())
        assertFalse(manifest.contains("androidx.core.content.FileProvider"))
    }

    private fun read(relativePath: String): String =
        projectRoot.resolve(relativePath).toFile().readText()

    private fun findProjectRoot(): Path {
        var current = Paths.get("").toAbsolutePath()
        while (current.parent != null) {
            if (current.resolve("settings.gradle.kts").toFile().exists()) {
                return current
            }
            current = current.parent
        }
        error("Unable to locate BeamDocs project root")
    }
}
