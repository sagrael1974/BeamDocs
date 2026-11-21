package com.rafaelpaula.beamdocs.architecture

/** A baselined non-UI file over the limit. The [ceiling] is the size the gate enforces. */
internal data class NonUiSizeEntry(
    val sourceKey: String,
    val ceiling: Int,
    val owner: String,
    val reason: String,
    val removalPlan: String,
)

/**
 * The 500-line limit for production files that are neither Compose files nor ViewModels (those have
 * their own 400-line gates). One definition of the file list, read by the gate and by the near-limit
 * report; the decision logic is pure so tests pin it with inline line counts.
 *
 * An entry carries a numeric ceiling: the file may sit at or under it, one line more fails, and a
 * file back at [LIMIT] or less makes the entry stale. `BeamDocs_Development_Rules.md` -> Compose
 * Rules (size limits) states it for humans.
 */
internal object NonUiFileSizeGate {

    const val LIMIT = 500

    /**
     * The token and adaptive layout rules file (`actionColumns`, `layoutFor`, `adaptivePolicyFor`):
     * tokens are data, so it is skipped here without a refactor. S1 may still gate it as a Compose
     * file if its content changes.
     */
    const val BEAM_UI_EXCEPTION =
        "core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/BeamUi.kt"

    fun isGated(model: KotlinSourceModel): Boolean =
        !ComposeFileGate.isGated(model) &&
            !model.sourceKey.substringAfterLast('/').endsWith("ViewModel.kt") &&
            model.sourceKey != BEAM_UI_EXCEPTION

    /** Human-readable problems; empty when files and [entries] agree. */
    fun problems(files: List<Pair<String, Int>>, entries: List<NonUiSizeEntry>): List<String> {
        val linesByKey = files.toMap()
        val entriesByKey = entries.associateBy(NonUiSizeEntry::sourceKey)
        val found = mutableListOf<String>()
        files.sortedBy { it.first }.forEach { (key, lines) ->
            val entry = entriesByKey[key]
            when {
                lines > LIMIT && entry == null ->
                    found += "- $key: $lines lines (limit $LIMIT); split it, or ask Rafael for a baseline entry"
                lines > LIMIT && entry != null && lines > entry.ceiling ->
                    found += "- $key: $lines lines is over its ceiling ${entry.ceiling}; baselined files may not grow"
            }
        }
        entries.sortedBy { it.sourceKey }.forEach { entry ->
            val lines = linesByKey[entry.sourceKey]
            when {
                lines == null ->
                    found += "- ${entry.sourceKey}: baseline entry matches no gated file; remove the entry"
                lines <= LIMIT ->
                    found += "- ${entry.sourceKey}: $lines lines is within the limit $LIMIT; remove the entry"
            }
        }
        return found
    }
}
