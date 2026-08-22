package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * `PdfRenderer` and `PdfRenderer.Page` hold file descriptors and only became [AutoCloseable] on
 * API 35, so every call site used to re-declare its own scoped `try/finally { close() }` wrapper.
 * They now live once, in `core:storage`'s `PdfRendererClosing.kt`.
 *
 * This gate fails when a module declares a new local one. It matches extension functions on
 * `PdfRenderer`/`PdfRenderer.Page` that take a `block:` lambda — the shape of a scoped-use
 * wrapper — and deliberately leaves other extensions (page inspection, geometry checks) alone.
 */
class PdfRendererClosingGuardTest {
    @Test
    fun pdfRendererScopedUseWrappersLiveOnlyInCoreStorage() {
        val sources = includedModules()
            .flatMap { module ->
                val sourceRoot = moduleDir(module).resolve("src/main")
                if (!sourceRoot.isDirectory) {
                    emptyList()
                } else {
                    sourceRoot.walkTopDown()
                        .filter { it.isFile && it.extension == "kt" }
                        .map { file ->
                            "${module.removePrefix(":").replace(':', '/')}/src/main/" +
                                file.relativeTo(sourceRoot).invariantSeparatorsPath to file.readText()
                        }
                        .toList()
                }
            }

        assertTrue(
            "PdfRenderer closing gate must scan at least one production Kotlin file.",
            sources.isNotEmpty(),
        )

        val declaringFiles = sources
            .filter { (_, text) -> SCOPED_USE_WRAPPER.containsMatchIn(text) }
            .map { (relativePath, _) -> relativePath }
            .sorted()

        assertEquals(
            "PdfRenderer/PdfRenderer.Page scoped-use wrappers must be declared only in " +
                "$CANONICAL_FILE. Call usePdfRenderer/usePage instead of adding a local wrapper.",
            listOf(CANONICAL_FILE),
            declaringFiles,
        )
    }

    private companion object {
        const val CANONICAL_FILE =
            "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/PdfRendererClosing.kt"

        val SCOPED_USE_WRAPPER =
            Regex("""fun\s+(?:<[^>]*>\s+)?PdfRenderer(?:\.Page)?\.\w+\s*\(\s*(?:crossinline\s+)?block:""")

        val rootDir: File = generateSequence(
            File(checkNotNull(System.getProperty("user.dir"))).absoluteFile
        ) { directory -> directory.parentFile }
            .filterNotNull()
            .first { directory -> directory.resolve("settings.gradle.kts").isFile }

        val includePattern = Regex("""include\("(:[^"]+)"\)""")

        fun includedModules(): List<String> =
            includePattern.findAll(rootDir.resolve("settings.gradle.kts").readText())
                .map { it.groupValues[1] }
                .toList()

        fun moduleDir(module: String): File =
            rootDir.resolve(module.removePrefix(":").replace(":", File.separator))
    }
}
