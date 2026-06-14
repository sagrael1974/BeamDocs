package com.rafaelpaula.beamdocs.domain

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DomainModuleBoundaryTest {
    @Test
    fun domainModulesDoNotImportAndroidRoomComposeOrDagger() {
        val forbiddenPrefixes = listOf(
            "android.",
            "androidx.room.",
            "androidx.compose.",
            "dagger.",
        )
        val domainRoot = File("../..", "domain")
        val violations = domainRoot
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.invariantSeparatorsPath.contains("/src/main/") }
            .flatMap { file ->
                file.readLines()
                    .map { it.trim() }
                    .filter { it.startsWith("import ") }
                    .map { it.removePrefix("import ").substringBefore(" as ").trim() }
                    .filter { importName -> forbiddenPrefixes.any(importName::startsWith) }
                    .map { importName ->
                        "${file.relativeTo(domainRoot).invariantSeparatorsPath}|$importName"
                    }
            }
            .toList()

        assertTrue(
            buildString {
                appendLine("Domain modules must stay free of Android, Room, Compose and Dagger imports.")
                violations.forEach { appendLine(it) }
            },
            violations.isEmpty(),
        )
    }
}
