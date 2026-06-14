package com.rafaelpaula.beamdocs.core.platform

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PlatformPublicApiBoundaryTest {
    @Test
    fun publicPlatformContractsDoNotExposeRawAndroidRuntimeTypes() {
        val violations = File("src/main/java")
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                file.readLines()
                    .mapIndexedNotNull { index, line ->
                        val trimmed = line.trim()
                        val forbiddenType = forbiddenAndroidRuntimeTypes.firstOrNull { type ->
                            trimmed == "import $type" || Regex("""\b${Regex.escape(type.substringAfterLast('.'))}\b""")
                                .containsMatchIn(trimmed)
                        }
                        forbiddenType?.let {
                            "${file.invariantSeparatorsPath}:${index + 1}: $trimmed"
                        }
                    }
            }
            .toList()

        assertTrue(
            "Domain-facing platform contracts must not expose raw Context/Activity/Window/ContentResolver types: $violations",
            violations.isEmpty()
        )
    }

    private companion object {
        val forbiddenAndroidRuntimeTypes = listOf(
            "android.content.Context",
            "android.app.Activity",
            "android.view.Window",
            "android.content.ContentResolver"
        )
    }
}
