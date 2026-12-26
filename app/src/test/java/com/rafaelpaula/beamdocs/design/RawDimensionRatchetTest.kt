package com.rafaelpaula.beamdocs.design

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ratchet, not a migration.
 *
 * Raw `.dp` literals at call sites are the symptom of a missing token - but not
 * every literal wants one. Icon vector geometry and one-off visual tuning inside
 * a single component are legitimate, and a blanket conversion would invent
 * single-consumer tokens nobody reads. So this test does not forbid literals: it
 * counts them, pins the count, and makes the number impossible to raise by
 * accident.
 *
 * When a slice removes literals, lower [MaxRawDimensionLiterals] to the new
 * count. Never raise it - if a change genuinely needs a new literal, remove one
 * elsewhere or reach for a token.
 */
class RawDimensionRatchetTest {

    @Test
    fun `raw dimension literals never exceed the checked-in ceiling`() {
        val sources = ratchetedSources()
        assertTrue(
            "Ratcheted sources must be discoverable; the roots or the repository " +
                "layout changed and the ratchet is measuring nothing.",
            sources.size >= 100
        )

        val perFile = sources
            .map { file -> file to RawDpLiteralRegex.findAll(file.readText()).count() }
            .filter { (_, count) -> count > 0 }
            .sortedByDescending { (_, count) -> count }
        val total = perFile.sumOf { (_, count) -> count }

        assertTrue(
            buildString {
                append("Raw .dp literals rose to $total (ceiling $MaxRawDimensionLiterals). ")
                append("Use a BeamUi token, or remove a literal elsewhere. Top files:\n")
                perFile.take(10).forEach { (file, count) ->
                    append("  $count  ${file.repositoryRelativePath}\n")
                }
            },
            total <= MaxRawDimensionLiterals
        )

        assertEquals(
            "Raw .dp literals fell to $total. Lower MaxRawDimensionLiterals to $total " +
                "so the ratchet keeps the ground it gained.",
            MaxRawDimensionLiterals,
            total
        )
    }

    @Test
    fun `the ratchet counts a newly added literal`() {
        val added = """
            Spacer(modifier = Modifier.height(13.dp))
            Box(modifier = Modifier.size(4.5.dp))
        """.trimIndent()
        assertEquals(2, RawDpLiteralRegex.findAll(added).count())

        val tokenised = """
            Spacer(modifier = Modifier.height(BeamUi.space12))
            Box(modifier = Modifier.size(BeamUi.minTouchTarget))
        """.trimIndent()
        assertEquals(0, RawDpLiteralRegex.findAll(tokenised).count())
    }

    private fun ratchetedSources(): List<File> =
        RatchetedRoots.flatMap { rootName ->
            repositoryRoot.resolve(rootName)
                .walkTopDown()
                .filter { file ->
                    file.isFile &&
                        file.extension == "kt" &&
                        file.invariantPath.contains("/src/main/") &&
                        !file.invariantPath.contains("/build/") &&
                        ExcludedPaths.none { excluded -> file.invariantPath.contains(excluded) }
                }
                .toList()
        }

    private val File.invariantPath: String
        get() = path.replace(File.separatorChar, '/')

    private val File.repositoryRelativePath: String
        get() = invariantPath.removePrefix(repositoryRoot.path.replace(File.separatorChar, '/') + "/")

    companion object {
        /**
         * Lower this whenever a slice removes literals. Never raise it.
         *
         * 80 - Slice 17b dropped the three corner dots of the signature selection
         * frame; they marked resize handles that no longer exist.
         *
         * 81 - Slice 10 replaced the drawn Smart Snap scene and its PDF Ready
         * badge with the shared empty-state motif, and the empty Start no longer
         * sizes a scene per window.
         *
         * 97 - Slice 9 unified the search fields: the inline field's fixed 40dp
         * row and 40dp clear button became `BeamUi.searchFieldMinHeight` and the
         * 48dp touch target.
         *
         * 121 - the adaptive shortcut slice dropped the two chip width caps that
         * fought FlowRow, and the folder icon tile plus the row divider inset now
         * read BeamUi.folderRowIconContainer.
         *
         * The grouped-surface slice had left the tree at 125 without moving this
         * ceiling, so the ratchet was already red before this slice; 121 is the
         * measured count, not a relaxation.
         *
         * 120 - measured at HEAD before the split-package slice; an earlier slice
         * removed a literal without lowering the ceiling, so the ratchet was red
         * again. This only records the ground already gained.
         *
         * 119 - same story once more: the tree measured 119 while the ceiling still
         * read 120, so the ratchet stayed red across the storage slices. The dark
         * palette work is not the cause - `theme/` is excluded from the count.
         *
         * 117 - the document-card status markers moved off the thumbnail into the
         * metadata row, which dropped the two literals the favorite badge carried.
         *
         * 106 - unifying the shared PDF preview deleted the second page counter,
         * the second preview error card and the per-consumer spacing overrides;
         * what is left of that appearance reads BeamUi through
         * `PdfWorkspaceMetrics`.
         */
        // The empty Foldery root dropped two local size literals with its promo card;
        // the Detail Smart tray replaced the row's icon size and stacked-height literals.
        // 75 -> 73: the OCR sheet handle (podglad-b P6) reads BeamUi.sheetDragHandle* instead of two locals.
        // 73 -> 67: Search's folder rows lost the swipe reveal, the selection bar and the selection tick (szukaj-b P3).
        // 67 -> 66: the signature buttons stack by their measured labels, not below a fixed width (opcje-b P3).
        // 66 -> 65: the filtered empty list centres in its page instead of a fixed 64 dp padding (puste-stany-b).
        private const val MaxRawDimensionLiterals = 65

        private val RatchetedRoots = listOf("app", "core", "feature", "ui")

        /**
         * `theme/` declares the tokens - literals there are the definitions the
         * call sites are supposed to use. `icons/` is vector path geometry, where
         * a number is the drawing, not a spacing decision.
         */
        private val ExcludedPaths = listOf(
            "/core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/",
            "/core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/icons/"
        )

        private val RawDpLiteralRegex = Regex("""(?<![\w.])\d+(\.\d+)?\.dp\b""")

        private val repositoryRoot: File = generateSequence(
            File(checkNotNull(System.getProperty("user.dir"))).absoluteFile
        ) { parent ->
            parent.parentFile
        }.filterNotNull()
            .first { root -> root.resolve("settings.gradle.kts").isFile }
    }
}
