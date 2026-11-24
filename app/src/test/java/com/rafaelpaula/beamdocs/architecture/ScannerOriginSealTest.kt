package com.rafaelpaula.beamdocs.architecture

import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * SEC2i-b: a [ScannerResult.PdfReady] and its `ScannerOutput` are the ML Kit origin type, and the
 * scanner-output cleaner deletes what they point at. No code outside `:core:scanner` main may type
 * an arbitrary URI as one. A compile-only seal cannot stay red, so this gate fails when the seal is
 * re-opened: a public constructor, a public `copy`, a new producer or URI factory, an
 * invisible-reference suppression, or the test fixtures reaching a production configuration.
 */
class ScannerOriginSealTest {

    @Test
    fun theOriginTypesHaveInternalConstructorsAndNoPublicCopy() {
        val result = scannerApiSource("ScannerResult.kt")
        val output = scannerApiSource("ScannerOutput.kt")

        assertTrue(
            "PdfReady must keep an internal constructor and an internal copy",
            Regex("""@ConsistentCopyVisibility\s+data class PdfReady internal constructor\(""").containsMatchIn(result),
        )
        assertTrue(
            "ScannerOutput must keep an internal constructor and stay a plain class",
            Regex("""(?m)^class ScannerOutput internal constructor\(""").containsMatchIn(output),
        )
        // Bytecode: an internal `copy` is name-mangled; a public one is a method named exactly `copy`.
        val publicCopies = ScannerResult.PdfReady::class.java.declaredMethods
            .map { it.name }
            .filter { it == "copy" || it == "copy\$default" }
        assertEquals("PdfReady.copy must not be public", emptyList<String>(), publicCopies)
    }

    @Test
    fun onlyTheMapperAndTheTypedOutputProduceTheOriginTypes() {
        val producers = productionCode().flatMap { (key, code) ->
            code.lines()
                .filter { line -> producerCall.containsMatchIn(line) }
                .map { line -> "$key: ${line.trim()}" }
        }

        assertEquals(
            listOf(
                "$SCANNER_API/ScannerResult.kt: val output: ScannerOutput get() = ScannerOutput(uri)",
                "$SCANNER_API/ScannerResult.kt: ScannerResult.PdfReady(uri = OperationalUri.from(pdfUri), pageCount = pageCount)",
            ),
            producers,
        )
        assertTrue(scannerApiSource("ScannerResult.kt").contains("internal object ScannerResultMapper {"))
    }

    @Test
    fun theMapperIsReachedOnlyFromTheScannerClientParse() {
        val calls = productionCode().flatMap { (key, code) ->
            code.lines()
                .filter { line -> "ScannerResultMapper.fromParsedResult(" in line }
                .map { key }
        }

        assertEquals(listOf("$SCANNER_API/ScannerClient.kt"), calls)
    }

    @Test
    fun noScannerModuleFunctionTurnsAUriIntoAResult() {
        val factories = productionCode()
            .filter { (key, _) -> key.startsWith("core/scanner/") }
            .flatMap { (key, code) ->
                uriFactory.findAll(code)
                    .filter { match -> match.groupValues[1] != "fromParsedResult" }
                    .map { match -> "$key: fun ${match.groupValues[1]}" }
                    .toList()
            }

        assertEquals("a URI must not become a scanner result outside the mapper", emptyList<String>(), factories)
    }

    @Test
    fun noJavaSourceReachesTheOriginTypes() {
        // An internal Kotlin constructor is a public JVM constructor, so Java could call it.
        val javaUsers = sourceFiles("java")
            .filter { file -> "/src/main/" in file.invariantSeparatorsPath || "/src/release/" in file.invariantSeparatorsPath }
            .filter { file -> originTypeName.containsMatchIn(file.readText()) }
            .map { it.relativeTo(rootDir).invariantSeparatorsPath }

        assertEquals(emptyList<String>(), javaUsers)
    }

    @Test
    fun noSourceSuppressesInvisibleReferences() {
        val suppressions = sourceFiles("kt")
            .filter { file -> file.name != "ScannerOriginSealTest.kt" }
            .filter { file -> invisibleSuppression.containsMatchIn(file.readText()) }
            .map { it.relativeTo(rootDir).invariantSeparatorsPath }

        assertEquals(emptyList<String>(), suppressions)
    }

    @Test
    fun scannerTestFixturesReachOnlyTestConfigurations() {
        val leaks = repositoryFiles()
            .filter { it.name == "build.gradle.kts" }
            .flatMap { file ->
                file.readLines()
                    .filter { line -> "testFixtures(" in line }
                    .filterNot { line -> testConfiguration.containsMatchIn(line) }
                    .map { line -> "${file.relativeTo(rootDir).invariantSeparatorsPath}: ${line.trim()}" }
            }
            .toList()

        assertEquals("scanner fixtures must stay in unit-test classpaths", emptyList<String>(), leaks)
    }

    /** Production sources with comments and string literals blanked, keyed by repository path. */
    private fun productionCode(): List<Pair<String, String>> =
        ProductionSourceCorpus.files(listOf("main", "release", "debug"))
            .sortedBy { it.invariantSeparatorsPath }
            .map { file -> file.relativeTo(rootDir).invariantSeparatorsPath to file.readText().withoutCommentsAndStrings() }

    private fun sourceFiles(extension: String): List<File> =
        repositoryFiles().filter { it.extension == extension && "/src/" in it.invariantSeparatorsPath }

    /** Every file outside build output, hidden directories and the repository's own scratch `tmp/`. */
    private fun repositoryFiles(): List<File> {
        val scratch = rootDir.resolve("tmp")
        return rootDir.walkTopDown()
            .onEnter { dir -> dir.name != "build" && !dir.name.startsWith(".") && dir != scratch }
            .filter { it.isFile }
            .toList()
    }

    private fun scannerApiSource(name: String): String {
        val file = rootDir.resolve("$SCANNER_API/$name")
        assertTrue("Missing ${file.invariantSeparatorsPath}", file.isFile)
        return file.readText()
    }

    private fun String.withoutCommentsAndStrings(): String =
        replace(blockComment, "").replace(lineComment, "").replace(stringLiteral, "\"\"")

    private companion object {
        val rootDir: File = ProductionSourceCorpus.rootDir
        const val SCANNER_API = "core/scanner/src/main/java/com/rafaelpaula/beamdocs/scanner/scannerapi"
        val producerCall = Regex("""(\b|::)(PdfReady|ScannerOutput)\s*\(|::(PdfReady|ScannerOutput)\b""")
        val uriFactory = Regex(
            """fun\s+(?:<[^>]*>\s*)?(?:[\w.]+\.)?(\w+)\s*\(([^)]*\w*Uri\b[^)]*)\)\s*:\s*(?:ScannerResult|PdfReady|ScannerResult\.PdfReady|ScannerOutput)\b""",
        )
        val originTypeName = Regex("""\b(PdfReady|ScannerOutput)\b""")
        val testConfiguration = Regex("""^\s*(test|androidTest)\w*\(testFixtures\(""")
        val invisibleSuppression = Regex("""Suppress\([^)]*"INVISIBLE_""")
        val blockComment = Regex("""/\*[\s\S]*?\*/""")
        val lineComment = Regex("""//[^\n]*""")
        val stringLiteral = Regex(""""(?:[^"\\\n]|\\.)*"""")
    }
}
