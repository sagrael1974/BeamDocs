package com.rafaelpaula.beamdocs.design

import com.rafaelpaula.beamdocs.architecture.KotlinSourceAnalyzer
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every Settings switch is the one shared `BeamSwitch` of `:core:ui` (Options in B, P2). Before it
 * the root used Material's default switch colours while the backup screen and the create dialog
 * each copied their own `SwitchDefaults.colors(...)` recipe, so the same control looked three ways.
 *
 * Calls are read from the parsed source, not only from imports: a wildcard
 * `androidx.compose.material3.*` import names no component at all.
 */
class SettingsSwitchOwnershipTest {

    @Test
    fun `no Settings production file draws Material's switch itself`() {
        val strays = settingsMainSources().flatMap { file ->
            val path = file.invariantPath.substringAfter("${repositoryRoot.invariantPath}/")
            val text = file.readText()
            val calls = KotlinSourceAnalyzer.analyze(path, text).memberUsages
                .filter { usage -> !usage.isCallableReference && usage.receiver == null && usage.name == "Switch" }
                .map { usage -> "Switch in $path:${usage.line}" }
            val defaults = text.lineSequence().withIndex()
                .filter { (_, line) -> SwitchDefaultsPattern.containsMatchIn(line) }
                .map { (index, _) -> "SwitchDefaults in $path:${index + 1}" }
            calls + defaults
        }
        assertTrue("Settings switches must go through BeamSwitch ($Owner): $strays", strays.isEmpty())
    }

    @Test
    fun `the shared switch owns the colours and every Settings switch calls it`() {
        val owner = repositoryRoot.resolve(Owner)
        assertTrue("The shared switch is missing: $Owner", owner.isFile)
        val source = owner.readText()
        listOf("fun BeamSwitch(", "Switch(", "SwitchDefaults.colors(").forEach { fragment ->
            assertTrue("$Owner must own $fragment.", source.contains(fragment))
        }
        val callSites = settingsMainSources().sumOf { file -> BeamSwitchCall.findAll(file.readText()).count() }
        assertTrue(
            "Expected at least $MinimumCallSites BeamSwitch call sites in feature/settings, found $callSites; " +
                "a guard over no switch proves nothing.",
            callSites >= MinimumCallSites
        )
    }

    private fun settingsMainSources(): List<File> =
        repositoryRoot.resolve(SettingsRoot)
            .walkTopDown()
            .filter { file ->
                file.isFile &&
                    file.extension == "kt" &&
                    file.invariantPath.contains("/src/main/") &&
                    !file.invariantPath.contains("/build/")
            }
            .toList()

    private val File.invariantPath: String
        get() = path.replace(File.separatorChar, '/')

    companion object {
        private const val SettingsRoot = "feature/settings"
        private const val Owner = "core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/components/BeamSwitch.kt"

        /** App Lock, screenshots, the debug Pro override, automatic PDF copies, include signature. */
        private const val MinimumCallSites = 5
        private val SwitchDefaultsPattern = Regex("""\bSwitchDefaults\b""")
        private val BeamSwitchCall = Regex("""\bBeamSwitch\(""")

        private val repositoryRoot: File = generateSequence(
            File(checkNotNull(System.getProperty("user.dir"))).absoluteFile
        ) { parent ->
            parent.parentFile
        }.filterNotNull()
            .first { root -> root.resolve("settings.gradle.kts").isFile }
    }
}
