package com.rafaelpaula.beamdocs.backup.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DataBackupModuleBoundaryTest {
    @Test
    fun dataBackupDoesNotImportAppShellOrFeatureImplementationPackages() {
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
            "data:backup must not import app shell or feature/UI implementation packages:\n" +
                violations.joinToString(separator = "\n"),
            violations.isEmpty()
        )
    }

    @Test
    fun dataBackupProductionSourcesDoNotDeclareBackupDomainPackages() {
        val violations = File("src/main/java")
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .mapNotNull { file ->
                val packageLine = file.readLines()
                    .firstOrNull { it.trim().startsWith("package ") }
                    ?.trim()
                    ?.removePrefix("package ")
                if (packageLine == dataBackupDomainPackage) {
                    file.relativeTo(File("src/main/java")).invariantSeparatorsPath
                } else {
                    null
                }
            }
            .toList()

        assertTrue(
            ":data:backup production implementations must not live in the shared backup domain package:\n" +
                violations.joinToString(separator = "\n"),
            violations.isEmpty()
        )
    }

    private companion object {
        const val dataBackupDomainPackage = "com.rafaelpaula.beamdocs.backup.domain"

        val forbiddenImports = listOf(
            "com.rafaelpaula.beamdocs.MainActivity",
            "com.rafaelpaula.beamdocs.ScannerApp",
            "com.rafaelpaula.beamdocs.core.di.",
            "com.rafaelpaula.beamdocs.core.navigation.",
            "com.rafaelpaula.beamdocs.documents.ui.",
            "com.rafaelpaula.beamdocs.paywall.",
            "com.rafaelpaula.beamdocs.scanner.",
            "com.rafaelpaula.beamdocs.settings.ui.",
            "com.rafaelpaula.beamdocs.signatures.ui."
        )
    }
}
