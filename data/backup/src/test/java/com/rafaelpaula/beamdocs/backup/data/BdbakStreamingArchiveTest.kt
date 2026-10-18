package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.file.Files

class BdbakStreamingArchiveTest {
    @Test
    fun write_roundTripsThroughTheStreamingStager() {
        val payloads = mapOf(
            "document_1_pdf" to "first pdf bytes".toByteArray(),
            "document_2_pdf" to "second pdf bytes".toByteArray()
        )
        val output = ByteArrayOutputStream()

        val result = write(output, payloads)

        assertEquals(BdbakStreamWriteResult.Success(written = 2), result)
        val stagingDir = Files.createTempDirectory("bdbak-stream").toFile()
        val staged = BdbakRestoreStager(stagingDir)
            .stage(ByteArrayInputStream(output.toByteArray()), password()) as BdbakRestoreStageResult.Success
        assertEquals(
            listOf("first pdf bytes", "second pdf bytes"),
            staged.entries.map { it.plainFile.readText() }
        )
        assertFalse(output.toByteArray().decodeToString().contains("first pdf bytes"))
    }

    @Test
    fun write_readsOnePayloadAtATimeAndWipesItAfterEncrypting() {
        val payloads = mapOf(
            "document_1_pdf" to "aaaa".toByteArray(),
            "document_2_pdf" to "bbbb".toByteArray()
        )
        val handedOut = mutableListOf<ByteArray>()
        val liveAtHandover = mutableListOf<Int>()

        write(ByteArrayOutputStream(), payloads) { plan ->
            // Anything handed out earlier must already be wiped: the writer never keeps a second
            // document payload alive.
            liveAtHandover += handedOut.count { bytes -> bytes.any { it != 0.toByte() } }
            payloads.getValue(plan.ref).copyOf().also { handedOut += it }
        }

        assertEquals(listOf(0, 0), liveAtHandover)
        assertTrue(handedOut.all { bytes -> bytes.all { it == 0.toByte() } })
    }

    @Test
    fun documentBudgetReservesOneSlotForTheWorkspaceEntry() {
        assertEquals(1_999, BdbakFormatLimits.MAX_DOCUMENT_ENTRY_COUNT)
        assertEquals(2_000, BdbakFormatLimits.MAX_ENTRY_COUNT)
    }

    @Test
    fun write_acceptsTheFullEntryBudgetAndRejectsOneMore() {
        val fullBudget = (1..BdbakFormatLimits.MAX_ENTRY_COUNT).associate { index ->
            "document_${index}_pdf" to byteArrayOf(1)
        }

        assertEquals(
            BdbakStreamWriteResult.Success(written = BdbakFormatLimits.MAX_ENTRY_COUNT),
            write(ByteArrayOutputStream(), fullBudget)
        )
        assertEquals(
            BdbakStreamWriteResult.Invalid(BdbakStreamWriteError.TOO_MANY_ENTRIES),
            write(ByteArrayOutputStream(), fullBudget + ("document_overflow_pdf" to byteArrayOf(1)))
        )
    }

    @Test
    fun write_failsWhenAPayloadNoLongerMatchesItsDeclaredSize() {
        val result = write(
            output = ByteArrayOutputStream(),
            payloads = mapOf("document_1_pdf" to "1234".toByteArray())
        ) { byteArrayOf(1, 2) }

        assertEquals(BdbakStreamWriteResult.Invalid(BdbakStreamWriteError.SIZE_MISMATCH), result)
    }

    @Test
    fun write_failsWhenASourceDisappearsAfterTheManifestIsWritten() {
        val result = write(
            output = ByteArrayOutputStream(),
            payloads = mapOf("document_1_pdf" to "1234".toByteArray())
        ) { null }

        assertEquals(BdbakStreamWriteResult.Invalid(BdbakStreamWriteError.SOURCE_UNAVAILABLE), result)
    }

    @Test
    fun archiveSizeIsKnownBeforeTheFirstByteIsEncrypted() {
        val payloads = mapOf(
            "document_1_pdf" to ByteArray(300) { 7 },
            "document_2_pdf" to ByteArray(120) { 9 }
        )
        val output = ByteArrayOutputStream()
        write(output, payloads)

        val head = BdbakArchiveCodec.encodeHead(
            headerOf(output.toByteArray()),
            manifestOf(output.toByteArray())
        )
        val predicted = bdbakArchiveSizeOf(
            (head as BdbakEncodeHeadResult.Success).head,
            manifestOf(output.toByteArray())
        )

        assertEquals(output.size().toLong(), predicted)
    }

    @Test
    fun stage_rejectsAnArchiveTruncatedMidEntry() {
        val output = ByteArrayOutputStream()
        write(output, mapOf("document_1_pdf" to ByteArray(200) { 3 }))
        val truncated = output.toByteArray().copyOf(output.size() - 50)

        val staged = BdbakRestoreStager(Files.createTempDirectory("bdbak-truncated").toFile())
            .stage(ByteArrayInputStream(truncated), password())

        assertEquals(
            BdbakRestoreStageResult.Invalid(
                BdbakRestoreStageError.PARSE_FAILED,
                BdbakFormatError.TRUNCATED
            ),
            staged
        )
    }

    @Test
    fun write_rejectsAnEmptyPlanInsteadOfEmittingAnUnusableArchive() {
        assertEquals(
            BdbakStreamWriteResult.Invalid(BdbakStreamWriteError.EMPTY),
            write(ByteArrayOutputStream(), emptyMap())
        )
        assertNull(BdbakArchiveCodec.encodeHead(headerFixture(), manifestFixture()).errorOrNull())
    }

    private fun write(
        output: OutputStream,
        payloads: Map<String, ByteArray>,
        readPlaintext: ((BdbakEntryPlan) -> ByteArray?)? = null
    ): BdbakStreamWriteResult = kotlinx.coroutines.runBlocking {
        BdbakStreamingArchiveWriter().write(
            output = output,
            password = password(),
            appVersion = "1.0.0",
            createdAt = 1000L,
            plan = payloads.map { (ref, bytes) ->
                BdbakEntryPlan(
                    ref = ref,
                    kind = "document_pdf",
                    byteSize = bytes.size.toLong(),
                    createdAt = 1000L
                )
            },
            kdfParams = testKdfParams(),
            readPlaintext = readPlaintext ?: { plan -> payloads[plan.ref]?.copyOf() }
        )
    }

    private fun headerOf(archive: ByteArray): BdbakHeader =
        (BdbakArchiveCodec.parse(archive) as BdbakParseResult.Success).header

    private fun manifestOf(archive: ByteArray): BdbakManifest =
        (BdbakArchiveCodec.parse(archive) as BdbakParseResult.Success).manifest

    private fun headerFixture(): BdbakHeader =
        BdbakHeader(
            kdfAlgorithm = BdbakEncryptedBackupCreator.KDF_ALGORITHM,
            kdfParams = testKdfParams(),
            saltBase64 = java.util.Base64.getEncoder().encodeToString(ByteArray(16)),
            archiveNonceBase64 = java.util.Base64.getEncoder().encodeToString(ByteArray(12))
        )

    private fun manifestFixture(): BdbakManifest =
        BdbakManifest(appVersion = "1.0.0", createdAt = 1000L, entries = emptyList())

    private fun BdbakEncodeHeadResult.errorOrNull(): BdbakFormatError? =
        (this as? BdbakEncodeHeadResult.Invalid)?.error

    private fun password(): WipeablePassword =
        WipeablePassword.from("correct-password".toCharArray())

    private fun testKdfParams(): BdbakKdfParams =
        BdbakKdfParams(
            version = 1,
            iterations = BdbakFormatLimits.MIN_KDF_ITERATIONS,
            saltBytes = BdbakFormatLimits.MIN_SALT_BYTES
        )
}
