package com.rafaelpaula.beamdocs.documents.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DataDocumentsModuleBoundaryTest {
    @Test
    fun dataDocumentsDoesNotImportAppShellOrFeatureImplementationPackages() {
        val violations = File("src/main/java")
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                file.readLines()
                    .map { it.trim() }
                    .filter { it.startsWith("import ") }
                    .map { importLine ->
                        file.relativeTo(File("src/main/java")).invariantSeparatorsPath to
                            importLine.removePrefix("import ").substringBefore(" as ").trim()
                    }
                    .filter { (_, importName) ->
                        forbiddenImports.any { importName.startsWith(it) }
                    }
            }
            .map { (path, importName) -> "$path imports $importName" }
            .toList()

        assertTrue(
            "data:documents must not import app shell, feature UI, or app-local worker adapters:\n" +
                violations.joinToString(separator = "\n"),
            violations.isEmpty()
        )
    }

    private companion object {
        val forbiddenImports = listOf(
            "com.rafaelpaula.beamdocs.MainActivity",
            "com.rafaelpaula.beamdocs.ScannerApp",
            "com.rafaelpaula.beamdocs.core.di.",
            "com.rafaelpaula.beamdocs.core.navigation.",
            "com.rafaelpaula.beamdocs.documents.ui.",
            "com.rafaelpaula.beamdocs.documents.data.worker.",
            "com.rafaelpaula.beamdocs.paywall.",
            "com.rafaelpaula.beamdocs.scanner.",
            "com.rafaelpaula.beamdocs.settings.",
            "com.rafaelpaula.beamdocs.signatures.ui."
        )
    }
}
