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
    fun `privacy baseline allows ML Kit but no direct Firebase or DataTransport dependencies`() {
        val appBuild = read("app/build.gradle.kts")
        val versionCatalog = read("gradle/libs.versions.toml")

        assertTrue(
            "BeamDocs scanner/OCR baseline should document ML Kit as the known privacy exception",
            versionCatalog.contains("play-services-mlkit-document-scanner") &&
                versionCatalog.contains("text-recognition")
        )
        assertFalse("BeamDocs must not directly depend on Firebase SDKs", appBuild.contains("firebase", ignoreCase = true))
        assertFalse(
            "BeamDocs must not directly depend on DataTransport; ML Kit may pull it transitively only",
            appBuild.contains("datatransport", ignoreCase = true)
        )
        assertFalse(
            "Version catalog must not declare direct Firebase libraries",
            Regex("""group\s*=\s*"com\.google\.firebase"""").containsMatchIn(versionCatalog)
        )
        assertFalse(
            "Version catalog must not declare direct DataTransport libraries",
            Regex("""group\s*=\s*"com\.google\.android\.datatransport"""").containsMatchIn(versionCatalog)
        )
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
        assertNoExternalTelemetryRefs("core/common/src/main/java/com/rafaelpaula/beamdocs/core/analytics/AnalyticsTracker.kt")
        assertNoExternalTelemetryRefs("core/privacy/src/main/java/com/rafaelpaula/beamdocs/core/errors/ErrorTracker.kt")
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
