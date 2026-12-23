package com.rafaelpaula.beamdocs.design

import com.rafaelpaula.beamdocs.architecture.ProductionSourceCorpus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The device-credential reads have one owner, `DeviceCredential` (`applock-no-device-lock`, AC6).
 * Before it the App Lock gate and the Settings host each asked the `KeyguardManager` themselves, so
 * the two could disagree about whether the device has a lock. Structural check: it counts names in
 * production sources, comments included, and proves nothing about behavior.
 */
class DeviceCredentialOwnershipTest {

    @Test
    fun `each keyguard read occurs once in production, in the owner`() {
        val sources = ProductionSourceCorpus.files(sourceSets = listOf("main", "release", "debug"))
        assertTrue("No production source found; a guard over no file proves nothing.", sources.isNotEmpty())
        KeyguardReads.forEach { name ->
            val word = Regex("""\b$name\b""")
            val places = sources.flatMap { file ->
                word.findAll(file.readText()).map { file.relativeTo(root).invariantSeparatorsPath }
            }
            assertEquals("$name outside its owner, or more than once", listOf(Owner), places)
        }
    }

    @Test
    fun `both consumers take the owner as a parameter`() {
        Consumers.forEach { path ->
            val file = root.resolve(path)
            assertTrue("Consumer missing: $path", file.isFile)
            assertTrue("$path does not take a DeviceCredential", OwnerParameter.containsMatchIn(file.readText()))
        }
    }

    private companion object {
        const val AppMain = "app/src/main/java/com/rafaelpaula/beamdocs"
        const val Owner = "$AppMain/applock/DeviceCredential.kt"
        val Consumers = listOf(
            "$AppMain/navigation/AppLockOverlay.kt",
            "$AppMain/navigation/SettingsPlatformHostFactory.kt"
        )
        val KeyguardReads = listOf("isDeviceSecure", "createConfirmDeviceCredentialIntent")
        val OwnerParameter = Regex("""\w+: DeviceCredential\b""")
        val root = ProductionSourceCorpus.rootDir
    }
}
