package com.rafaelpaula.beamdocs.design

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A modal sheet is one semantic panel, so it may not differ by feature.
 *
 * Before `BeamBottomSheet` existed the app shipped three sheet backgrounds and
 * two drag handles: twelve call sites repeated the contract by hand, four
 * spelled a different colour, and two left it to Material's defaults entirely.
 * Repeating a contract at every call site is what let them drift, so the check
 * is ownership rather than a per-file colour assertion - a new sheet cannot
 * reintroduce a fourth appearance without failing here.
 */
class SharedSurfaceOwnershipTest {

    @Test
    fun `only the shared sheet component calls ModalBottomSheet`() {
        val callers = productionKotlinSources()
            .filter { file -> file.readText().contains("androidx.compose.material3.ModalBottomSheet") }
            .map { file -> file.invariantPath.substringAfter("${repositoryRoot.invariantPath}/") }
            .filterNot { path -> path == SheetOwner }

        assertTrue(
            "Bottom sheets must go through BeamBottomSheet, not ModalBottomSheet: $callers",
            callers.isEmpty()
        )
    }

    @Test
    fun `the shared sheet component is discoverable and names the full contract`() {
        val owner = repositoryRoot.resolve(SheetOwner.replace("/", File.separator))
        assertTrue("The shared sheet owner is missing: $SheetOwner", owner.isFile)

        val source = owner.readText()
        listOf(
            "dragHandle = { BeamBottomSheetDragHandle() }",
            "containerColor = palette.surfaceHigh",
            "contentColor = palette.text",
            "topStart = BeamUi.sheetTopRadius"
        ).forEach { fragment ->
            assertTrue(
                "The shared sheet must own its $fragment, or call sites will restate it.",
                source.contains(fragment)
            )
        }
    }

    private fun productionKotlinSources(): List<File> =
        ProductionRoots.flatMap { rootName ->
            repositoryRoot.resolve(rootName)
                .walkTopDown()
                .filter { file ->
                    file.isFile &&
                        file.extension == "kt" &&
                        file.invariantPath.contains("/src/main/") &&
                        !file.invariantPath.contains("/build/")
                }
                .toList()
        }

    private val File.invariantPath: String
        get() = path.replace(File.separatorChar, '/')

    companion object {
        private const val SheetOwner =
            "core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/components/BeamBottomSheet.kt"

        private val ProductionRoots = listOf("app", "core", "data", "domain", "feature", "ui")

        private val repositoryRoot: File = generateSequence(
            File(checkNotNull(System.getProperty("user.dir"))).absoluteFile
        ) { parent ->
            parent.parentFile
        }.filterNotNull()
            .first { root -> root.resolve("settings.gradle.kts").isFile }
    }
}
