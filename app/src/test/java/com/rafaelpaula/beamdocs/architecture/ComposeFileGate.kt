package com.rafaelpaula.beamdocs.architecture

/**
 * Which production files the Compose file-size gate covers. One definition, read by the gate and by
 * its tests; `BeamDocs_Development_Rules.md` -> Compose Rules states it for humans.
 *
 * A file is gated when either holds:
 *  - its name ends in `Screen.kt` or `Route.kt` and its text contains `@Composable`; or
 *  - more than half of its top-level declarations are `@Composable` functions, whatever the file is
 *    called. `@Preview` functions count on neither side.
 *
 * The second rule is what keeps a composable-heavy file from escaping the 400-line limit by not
 * being named like a screen. A token table or a model file has no `@Composable` function, so it
 * stays out.
 */
internal object ComposeFileGate {

    fun isGated(model: KotlinSourceModel): Boolean =
        isNamedScreenFile(model) || isMostlyComposable(model.topLevel)

    private fun isNamedScreenFile(model: KotlinSourceModel): Boolean {
        val name = model.sourceKey.substringAfterLast('/')
        return (name.endsWith("Screen.kt") || name.endsWith("Route.kt")) && model.mentionsComposable
    }

    /** Strictly more than half: exactly 50% is not gated. */
    private fun isMostlyComposable(topLevel: TopLevelCounts): Boolean =
        topLevel.composableFunctions * 2 > topLevel.total
}
