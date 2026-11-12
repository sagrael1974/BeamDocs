package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.data.usecase.BdbakRestoreCommitResult
import com.rafaelpaula.beamdocs.backup.data.usecase.CommitBdbakRestoreUseCase
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRestoreResult
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater

/** For tests whose archive carries no saved signature: a call would mean the test is wrong. */
internal object NoSignatureExpectedDecoder : SavedSignatureImageDecoder {
    override fun decodes(png: ByteArray): Boolean = throw AssertionError("no saved signature expected")
}

/** Stands in for the device decoder: decodes exactly the images the test lists as broken as `false`. */
internal class FakeSignatureDecoder(private val broken: Set<BdbakSavedSignaturePng> = emptySet()) : SavedSignatureImageDecoder {
    var calls = 0
        private set

    override fun decodes(png: ByteArray): Boolean {
        calls += 1
        return BdbakSavedSignaturePng(png.copyOf()) !in broken
    }
}

/** The pre-BK2c call shape for tests that do not exercise group C. */
internal suspend operator fun CommitBdbakRestoreUseCase.invoke(
    staged: BdbakRestoreStageResult.Success
): BdbakRestoreCommitResult = invoke(staged, NoSignatureExpectedDecoder)

/**
 * The saved-signature side of [SavedSignatureRepository] as the backup sees it: a default (or the
 * legacy plaintext file), a read that can fail, a restore write that can fail. Everything else is
 * outside what the backup may touch.
 */
internal class FakeSavedSignatureRepository(
    var saved: ByteArray? = null,
    var legacyPlaintext: Boolean = false,
    private val readFails: Boolean = false,
    private val writeFails: Boolean = false,
    private val events: MutableList<String> = mutableListOf()
) : SavedSignatureRepository {
    val log: List<String> get() = events

    override val savedSignatureFlow: Flow<SignatureItem?> get() = flowOf(saved?.let { SignatureItem(REF, 0L) })

    override suspend fun getDefaultSignature(): SignatureItem? = saved?.let { SignatureItem(REF, 0L) }

    override suspend fun loadSignatureBytes(ref: String): ByteArray? =
        if (readFails || ref != REF) null else saved?.copyOf()

    override suspend fun restoreDefaultIfAbsent(png: ByteArray): SavedSignatureRestoreResult {
        events += "restore"
        return when {
            saved != null || legacyPlaintext -> SavedSignatureRestoreResult.KEPT_LOCAL
            writeFails -> SavedSignatureRestoreResult.FAILED
            else -> {
                saved = png.copyOf()
                SavedSignatureRestoreResult.RESTORED
            }
        }
    }

    override suspend fun saveAsDefault(source: SignatureSource): SignatureItem? = unsupported()
    override suspend fun prepareTransient(source: SignatureSource): SignatureItem? = unsupported()
    override suspend fun promoteToDefault(transient: SignatureItem): SignatureItem? = unsupported()
    override suspend fun deleteDefaultSignature(): Unit = unsupported()
    override suspend fun clearTransient(): Unit = unsupported()

    private fun unsupported(): Nothing = throw UnsupportedOperationException("not part of the backup")

    companion object {
        const val REF = "signatures/default_signature.enc"
    }
}

/** A real, minimal PNG (one IDAT, RGBA, filter 0) so the header checks see the real layout. */
internal fun testPng(width: Int = 4, height: Int = 2, damageBody: Boolean = false): ByteArray {
    val raw = ByteArrayOutputStream()
    repeat(height) {
        raw.write(0)
        repeat(width) { raw.write(byteArrayOf(20, 20, 20, 0xFF.toByte())) }
    }
    val deflater = Deflater().apply {
        setInput(raw.toByteArray())
        finish()
    }
    val compressed = ByteArrayOutputStream()
    val buffer = ByteArray(1024)
    while (!deflater.finished()) compressed.write(buffer, 0, deflater.deflate(buffer))
    val idat = compressed.toByteArray().let { if (damageBody) it.copyOf(it.size / 2) else it }
    val out = ByteArrayOutputStream()
    out.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
    out.writeChunk("IHDR", int(width) + int(height) + byteArrayOf(8, 6, 0, 0, 0))
    out.writeChunk("IDAT", idat)
    out.writeChunk("IEND", ByteArray(0))
    return out.toByteArray()
}

private fun int(value: Int) = byteArrayOf((value ushr 24).toByte(), (value ushr 16).toByte(), (value ushr 8).toByte(), value.toByte())

private fun ByteArrayOutputStream.writeChunk(type: String, data: ByteArray) {
    write(int(data.size))
    val typeBytes = type.toByteArray(Charsets.US_ASCII)
    write(typeBytes)
    write(data)
    val crc = CRC32().apply {
        update(typeBytes)
        update(data)
    }
    write(int(crc.value.toInt()))
}

/**
 * Builds a staged archive from file-backed test entries the way the stager does since BK2c: a
 * workspace entry (ref and kind) is moved into memory and leaves the staged files.
 */
internal fun stagedArchive(
    header: BdbakHeader,
    manifest: BdbakManifest,
    entries: List<BdbakStagedRestoreEntry>
): BdbakRestoreStageResult.Success {
    val workspace = entries.firstOrNull {
        it.manifestEntry.ref == BDBAK_WORKSPACE_ENTRY_REF && it.manifestEntry.kind == BDBAK_WORKSPACE_ENTRY_KIND
    }
    return BdbakRestoreStageResult.Success(
        header = header,
        manifest = manifest,
        entries = entries.filterNot { it === workspace },
        workspace = workspace?.let { BdbakStagedWorkspace(it.manifestEntry, it.plainFile.readBytes()) }
    )
}
