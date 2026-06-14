package com.rafaelpaula.beamdocs.core.privacy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Path
import java.nio.file.Paths

class PrivacyBaselineConfigTest {
    private val projectRoot: Path = findProjectRoot()

    @Test
    fun `build configuration does not include Firebase or Crashlytics`() {
        val files = listOf(
            "build.gradle.kts",
            "app/build.gradle.kts",
            "gradle/libs.versions.toml",
            "app/proguard-rules.pro"
        )

        files.forEach { relativePath ->
            val text = read(relativePath)
            assertFalse("$relativePath must not reference Firebase", text.contains("firebase", ignoreCase = true))
            assertFalse("$relativePath must not reference Crashlytics", text.contains("crashlytics", ignoreCase = true))
            assertFalse("$relativePath must not reference google-services", text.contains("google-services", ignoreCase = true))
        }
    }

    @Test
    fun `manifest keeps backup disabled and has no real network permissions`() {
        val manifest = read("app/src/main/AndroidManifest.xml")

        assertTrue(manifest.contains("android:allowBackup=\"false\""))
        assertNoRealPermission(manifest, "android.permission.INTERNET")
        assertNoRealPermission(manifest, "android.permission.ACCESS_NETWORK_STATE")
    }

    @Test
    fun `analytics and error tracking remain local only`() {
        assertNoExternalTelemetryRefs("app/src/main/java/com/rafaelpaula/beamdocs/core/analytics/AnalyticsTracker.kt")
        assertNoExternalTelemetryRefs("app/src/main/java/com/rafaelpaula/beamdocs/core/errors/ErrorTracker.kt")
    }

    @Test
    fun `published privacy policy does not claim external telemetry`() {
        val text = read("Privacy_Policy.md")

        assertFalse("Privacy policy must not claim Firebase Analytics usage", text.contains("Firebase Analytics"))
        assertFalse("Privacy policy must not claim Firebase Crashlytics usage", text.contains("Firebase Crashlytics"))
        assertFalse("Privacy policy must not claim crash log uploads", text.contains("crash logs", ignoreCase = true))
    }

    private fun assertNoExternalTelemetryRefs(relativePath: String) {
        val text = read(relativePath)

        assertFalse("$relativePath must not reference Firebase", text.contains("firebase", ignoreCase = true))
        assertFalse("$relativePath must not reference Crashlytics", text.contains("crashlytics", ignoreCase = true))
        assertFalse("$relativePath must not record remote exceptions", text.contains("recordException"))
        assertFalse("$relativePath must not set remote crash keys", text.contains("setCustomKey"))
    }

    private fun assertNoRealPermission(manifest: String, permission: String) {
        val permissionRegex = Regex(
            pattern = """<uses-permission[^>]*android:name="$permission"[^>]*>""",
            options = setOf(RegexOption.DOT_MATCHES_ALL)
        )
        val declarations = permissionRegex.findAll(manifest).map { it.value }.toList()

        declarations.forEach { declaration ->
            assertTrue(
                "$permission must be removed from the merged manifest when declared",
                declaration.contains("tools:node=\"remove\"")
            )
        }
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
