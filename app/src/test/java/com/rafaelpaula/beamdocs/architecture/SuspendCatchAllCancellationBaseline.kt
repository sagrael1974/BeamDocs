package com.rafaelpaula.beamdocs.architecture

/**
 * Suspend-context catch-alls that still swallow cancellation, measured on `2ab512a5` (C1.0).
 *
 * One entry per site: `file|declaration path|kind|#ordinal within that declaration`. No line
 * numbers, so an edit elsewhere in the file does not move an entry. The list only shrinks: slices
 * C1a-C1c fix sites and delete their entries in the same change, and
 * [SuspendCatchAllCancellationTest] fails when a fixed site is still listed. Never add an entry;
 * new code uses `suspendRunCatching`, `runCatchingNonSuspending` or one of the accepted catch shapes.
 */
internal val suspendCatchAllCancellationBaseline: List<String> = listOf()
