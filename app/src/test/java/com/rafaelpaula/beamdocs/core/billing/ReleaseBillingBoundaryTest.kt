package com.rafaelpaula.beamdocs.core.billing

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ReleaseBillingBoundaryTest {
    @Test
    fun productionSourcesDoNotContainFakeEntitlementBypass() {
        val violations = productionSourceFiles()
            .flatMap { file ->
                forbiddenPatterns.mapNotNull { pattern ->
                    if (pattern.regex.containsMatchIn(file.readText())) {
                        "${file.relativeTo(rootDir).invariantSeparatorsPath}: ${pattern.reason}"
                    } else {
                        null
                    }
                }
            }
            .sorted()

        assertTrue(
            buildString {
                appendLine("Release builds must not contain fake Pro entitlement bypasses.")
                appendLine("Debug QA toggles must stay out of production source sets.")
                violations.forEach { appendLine(it) }
            },
            violations.isEmpty(),
        )
    }

    private fun productionSourceFiles(): List<File> =
        rootDir.walkTopDown()
            .onEnter { file -> file.name != "build" }
            .filter { file ->
                file.isFile &&
                    file.extension == "kt" &&
                    file.invariantSeparatorsPath.contains("/src/main/")
            }
            .toList()

    private data class ForbiddenPattern(
        val regex: Regex,
        val reason: String,
    )

    private companion object {
        val rootDir: File = File("..").canonicalFile
        val forbiddenPatterns = listOf(
            ForbiddenPattern(Regex("""\bFakePurchaseManager\b"""), "fake purchase manager in production"),
            ForbiddenPattern(Regex("""\bsetProStatus\s*\("""), "manual Pro status mutation in production"),
            ForbiddenPattern(Regex("""\bisProUnlockedFlow\s*=\s*flowOf\s*\(\s*true\s*\)"""), "hardcoded Pro entitlement"),
            ForbiddenPattern(Regex("""\breturn\s+true\s*//\s*pro""", RegexOption.IGNORE_CASE), "commented Pro bypass"),
        )
    }
}
