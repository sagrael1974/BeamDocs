package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Suspend code must hand its own cancellation on.
 *
 * A catch of `Exception` or `Throwable`, or a `runCatching`, inside a suspend context catches the
 * `CancellationException` that cancellation is delivered as. Returning normally from it turns
 * "the caller is gone" into "the work failed". What counts as handing it on, and what "suspend
 * context" means without type resolution, is stated on [SuspendCatchAllScanner].
 *
 * Existing sites are pinned by [suspendCatchAllCancellationBaseline], matched exactly: a new site
 * fails, and so does a fixed site that is still listed.
 */
class SuspendCatchAllCancellationTest {

    @Test
    fun productionSitesMatchTheBaseline() {
        val files = ProductionSourceCorpus.files()
        assertTrue(
            "The corpus is nearly empty (${files.size} files); the gate is measuring nothing.",
            files.size >= 300,
        )
        val sites = files.flatMap { file ->
            SuspendCatchAllScanner.sitesIn(
                sourceKey = file.relativeTo(ProductionSourceCorpus.rootDir).invariantSeparatorsPath,
                source = file.readText(),
            )
        }
        val violations = sites.filter { it.propagation == Propagation.NONE }
        val actual = violations.associateBy { it.baselineKey }
        val expected = suspendCatchAllCancellationBaseline.toSet()
        val added = actual.keys - expected
        val fixed = expected - actual.keys

        assertTrue(
            buildString {
                appendLine("Suspend catch-all baseline changed (${violations.size} sites, baseline ${expected.size}).")
                if (added.isNotEmpty()) {
                    appendLine("New sites that swallow cancellation. Use suspendRunCatching, ")
                    appendLine("runCatchingNonSuspending, or start the catch with ensureActive():")
                    added.sorted().forEach { key -> appendLine("  ${actual.getValue(key).location()}  $key") }
                }
                if (fixed.isNotEmpty()) {
                    appendLine("Fixed sites still listed; delete them from the baseline:")
                    fixed.sorted().forEach { key -> appendLine("  $key") }
                }
            },
            added.isEmpty() && fixed.isEmpty(),
        )
    }

    @Test
    fun theBaselineListsEverySiteOnce() {
        val duplicates = suspendCatchAllCancellationBaseline.groupingBy { it }.eachCount().filterValues { it > 1 }

        assertEquals(emptyMap<String, Int>(), duplicates)
    }

    @Test
    fun everyAcceptedShapeHandsCancellationOn() {
        val source = """
            suspend fun sibling() {
                try { work() } catch (cancellation: CancellationException) {
                    cleanUp()
                    throw cancellation
                } catch (error: Exception) { report(error) }
            }
            suspend fun ensureActiveFirst() {
                try { work() } catch (error: Exception) {
                    currentCoroutineContext().ensureActive()
                    report(error)
                }
            }
            suspend fun ensureActiveOnContext() {
                try { work() } catch (error: Throwable) {
                    coroutineContext.ensureActive()
                    report(error)
                }
            }
            suspend fun guard() {
                try { work() } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    report(error)
                }
            }
            suspend fun rethrows() {
                try { work() } catch (error: Exception) {
                    items.forEach { item -> if (item.done) return@forEach }
                    throw error
                }
            }
        """.trimIndent()

        assertEquals(
            listOf(
                "sibling SIBLING_CANCELLATION_CATCH",
                "ensureActiveFirst ENSURE_ACTIVE_FIRST",
                "ensureActiveOnContext ENSURE_ACTIVE_FIRST",
                "guard IS_CANCELLATION_GUARD",
                "rethrows RETHROWS_CAUGHT",
            ),
            sitesOf(source).map { "${it.function} ${it.propagation}" },
        )
    }

    @Test
    fun everyRejectedShapeIsASite() {
        val source = """
            suspend fun plain() { try { work() } catch (error: Exception) { report(error) } }
            suspend fun qualified() { try { work() } catch (error: kotlin.Throwable) { report(error) } }
            suspend fun caught() = runCatching { work() }
            suspend fun emptyCancellationCatch() {
                try { work() } catch (cancellation: CancellationException) {
                } catch (error: Exception) { report(error) }
            }
            suspend fun conditionalRethrow() {
                try { work() } catch (cancellation: CancellationException) {
                    if (strict) throw cancellation
                } catch (error: Exception) { report(error) }
            }
            suspend fun cancellationCatchAfterCatchAll() {
                try { work() } catch (error: Exception) { report(error)
                } catch (cancellation: CancellationException) { throw cancellation }
            }
            suspend fun ensureActiveLate() {
                try { work() } catch (error: Exception) {
                    report(error)
                    currentCoroutineContext().ensureActive()
                }
            }
            suspend fun negatedGuard() {
                try { work() } catch (error: Exception) {
                    if (error !is CancellationException) throw error
                    report(error)
                }
            }
            suspend fun guardWithElse() {
                try { work() } catch (error: Exception) {
                    if (error is CancellationException) throw error else report(error)
                }
            }
            suspend fun wrapped() {
                try { work() } catch (error: Exception) { throw IOException(error) }
            }
            suspend fun earlyReturn() {
                try { work() } catch (error: Exception) {
                    if (quiet) return
                    throw error
                }
            }
        """.trimIndent()

        assertEquals(
            listOf(
                "plain", "qualified", "caught", "emptyCancellationCatch", "conditionalRethrow",
                "cancellationCatchAfterCatchAll", "ensureActiveLate", "negatedGuard", "guardWithElse",
                "wrapped", "earlyReturn",
            ),
            sitesOf(source).filter { it.propagation == Propagation.NONE }.map { it.function },
        )
    }

    @Test
    fun coroutineBuildersAndSuspendTypedLambdasAreSuspendContexts() {
        val source = """
            class Screen {
                fun start() {
                    scope.launch { runCatching { work() } }
                    val values = flow { try { emit(work()) } catch (error: Exception) { report(error) } }
                }
                val action: suspend () -> Unit = { runCatching { work() } }
            }
        """.trimIndent()

        assertEquals(
            listOf(
                "Screen.start|runCatching|#1",
                "Screen.start.values|catch Exception|#1",
                "Screen.action|runCatching|#1",
            ),
            sitesOf(source).map { it.baselineKey.substringAfter('|') },
        )
    }

    @Test
    fun codeThatCannotReceiveCancellationIsNotASite() {
        val source = """
            class Store {
                val cached = runCatching { load() }
                init { try { load() } catch (error: Exception) { report(error) } }
                fun read() = runCatching { load() }
                fun listen() { items.map { item -> runCatching { item.load() } } }
                suspend fun await() = suspendCancellableCoroutine { continuation ->
                    try { register(continuation) } catch (error: Exception) { continuation.resumeWithException(error) }
                }
                suspend fun helpers() {
                    suspendRunCatching { work() }
                    runCatchingNonSuspending { delete() }
                }
                suspend fun narrow() { try { work() } catch (error: IOException) { report(error) } }
            }
        """.trimIndent()

        assertEquals(emptyList<SuspendCatchAllSite>(), sitesOf(source))
    }

    @Test
    fun theKeyCarriesNoLineNumberAndCountsSitesPerDeclaration() {
        val source = """
            class Sync {
                suspend fun run() {
                    runCatching { first() }
                    runCatching { second() }
                }
            }
        """.trimIndent()

        val sites = sitesOf(source)

        assertEquals(
            listOf("Subject.kt|Sync.run|runCatching|#1", "Subject.kt|Sync.run|runCatching|#2"),
            sites.map { it.baselineKey },
        )
        assertEquals(listOf(3, 4), sites.map { it.line })
        assertEquals(sites.map { it.baselineKey }, sitesOf("\n\n$source").map { it.baselineKey })
    }

    private fun sitesOf(source: String): List<SuspendCatchAllSite> =
        SuspendCatchAllScanner.sitesIn("Subject.kt", source)

    private fun SuspendCatchAllSite.location(): String = "$sourceKey:$line"
}
