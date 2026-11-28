package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionCommit
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionOutcome
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionOutput
import com.rafaelpaula.beamdocs.documents.data.artifact.RevisionSignature
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.PlacedStamp

/**
 * A renderer that records what a revision save asked for; [result] or [failure] overrides the output.
 * The save wipes the signature bytes it owns once it leaves, so the bytes it handed over are kept
 * as copies taken during the call ([inMemoryAtRender]); [onRender] and [onSourceThumbnail] run
 * inside the call, after the recording and before [failure] or a thrown [sourceThumbnailFailure].
 */
internal class FakeRevisionRenderer(
    private val outputPdf: String,
    private val outputThumbnail: String,
    private val sourceThumbnail: String
) : RevisionRenderer {
    val rendered = mutableListOf<List<PlacedStamp>>()
    val layouts = mutableListOf<PageLayout>()
    val discarded = mutableListOf<String>()
    var inMemory: Map<String, ByteArray> = emptyMap()
    var inMemoryAtRender: Map<String, ByteArray> = emptyMap()
    var sourceThumbnails = 0
    var result: RenderedRevision? = null
    var failure: Exception? = null
    var sourceThumbnailFailure: Exception? = null
    var onRender: () -> Unit = {}
    var onSourceThumbnail: () -> Unit = {}

    override suspend fun render(
        documentId: Long,
        outputName: String,
        layout: PageLayout,
        stamps: List<PlacedStamp>,
        inMemorySignatures: Map<String, ByteArray>
    ): RenderedRevision {
        rendered += stamps
        layouts += layout
        inMemory = inMemorySignatures
        inMemoryAtRender = inMemorySignatures.mapValues { (_, bytes) -> bytes.copyOf() }
        onRender()
        failure?.let { throw it }
        return result ?: RenderedRevision.Rendered(outputPdf, outputThumbnail)
    }

    override suspend fun sourceThumbnail(documentId: Long): String {
        sourceThumbnails += 1
        onSourceThumbnail()
        sourceThumbnailFailure?.let { throw it }
        return sourceThumbnail
    }

    override suspend fun discard(paths: List<String>) {
        discarded += paths
    }
}

/**
 * A publisher that records each request; [outcome] or [failure] replaces the commit. A new
 * signature's bytes are copied while publishing ([newPngAtPublish]), as the commit writes them
 * then; [onPublish] runs inside the call, before [failure].
 */
internal class FakeRevisionPublisher : RevisionPublisher {
    val requests = mutableListOf<DocumentRevisionCommit>()
    var newPngAtPublish: ByteArray? = null
    var outcome: DocumentRevisionOutcome? = null
    var failure: Exception? = null
    var onPublish: () -> Unit = {}

    override suspend fun publish(request: DocumentRevisionCommit): DocumentRevisionOutcome {
        requests += request
        val signature = (request.output as? DocumentRevisionOutput.Edited)?.signature
        newPngAtPublish = (signature as? RevisionSignature.New)?.pngBytes?.copyOf()
        onPublish()
        failure?.let { throw it }
        return outcome ?: DocumentRevisionOutcome.Committed(request.expectedRevision + 1)
    }
}
