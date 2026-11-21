package com.rafaelpaula.beamdocs.architecture

/**
 * The near-limit warning of the size gates: every gated file or composable at 90% of its limit or
 * more, up to and including the limit itself. One line over the limit is a violation, which the
 * gate reports by failing; this list never fails anything.
 *
 * A slice that touches a listed file plans its extraction in its own scope instead of finding out at
 * the gate. Parameter counts get no warning: at a limit of 8, 90% rounds up to 8, so it would fire
 * only on the limit with no lead time.
 */
internal object SizeGateNearLimitReport {

    /** Smallest size that warns: 90% of [limit], rounded up (400 -> 360, 120 -> 108). */
    fun warnFrom(limit: Int): Int = (limit * 9 + 9) / 10

    fun render(
        files: List<Pair<String, Int>>,
        composables: List<ComposableDeclaration>,
        fileLimit: Int,
        composableLimit: Int,
        nonUiFiles: List<Pair<String, Int>> = emptyList(),
        nonUiLimit: Int = NonUiFileSizeGate.LIMIT,
    ): String {
        val nearNonUi = nonUiFiles
            .filter { (_, lines) -> lines in warnFrom(nonUiLimit)..nonUiLimit }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
        val nearFiles = files
            .filter { (_, lines) -> lines in warnFrom(fileLimit)..fileLimit }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
        val nearComposables = composables
            .filter { composable -> composable.lineCount in warnFrom(composableLimit)..composableLimit }
            .sortedWith(compareByDescending<ComposableDeclaration> { it.lineCount }.thenBy { it.sourceKey })
        return buildString {
            appendLine("Size gate near-limit warning (informational, does not fail the gate)")
            appendLine("Compose files at ${warnFrom(fileLimit)}-$fileLimit lines (limit $fileLimit): ${nearFiles.size}")
            nearFiles.forEach { (sourceKey, lines) -> appendLine("  $sourceKey: $lines lines") }
            appendLine(
                "Composables at ${warnFrom(composableLimit)}-$composableLimit lines (limit $composableLimit): " +
                    "${nearComposables.size}",
            )
            nearComposables.forEach { composable ->
                appendLine("  ${composable.sourceKey} ${composable.name}: ${composable.lineCount} lines")
            }
            appendLine("Non-UI files at ${warnFrom(nonUiLimit)}-$nonUiLimit lines (limit $nonUiLimit): ${nearNonUi.size}")
            nearNonUi.forEach { (sourceKey, lines) -> appendLine("  $sourceKey: $lines lines") }
        }
    }
}
