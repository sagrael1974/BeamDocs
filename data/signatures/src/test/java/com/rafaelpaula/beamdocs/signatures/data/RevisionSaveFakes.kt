package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionCommit
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionOutcome
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.PlacedStamp

/** A renderer that records what a revision save asked for; [result] or [failure] overrides the output. */
internal class FakeRevisionRenderer(
    private val outputPdf: String,
    private val outputThumbnail: String,
    private val sourceThumbnail: String
) : RevisionRenderer {
    val rendered = mutableListOf<List<PlacedStamp>>()
    val layouts = mutableListOf<PageLayout>()
    val discarded = mutableListOf<String>()
    var inMemory: Map<String, ByteArray> = emptyMap()
    var sourceThumbnails = 0
    var result: RenderedRevision? = null
    var failure: Exception? = null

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
        failure?.let { throw it }
        return result ?: RenderedRevision.Rendered(outputPdf, outputThumbnail)
    }

    override suspend fun sourceThumbnail(documentId: Long): String = sourceThumbnail.also { sourceThumbnails += 1 }

    override suspend fun discard(paths: List<String>) {
        discarded += paths
    }
}

/** A publisher that records each request; [outcome] or [failure] replaces the commit. */
internal class FakeRevisionPublisher : RevisionPublisher {
    val requests = mutableListOf<DocumentRevisionCommit>()
    var outcome: DocumentRevisionOutcome? = null
    var failure: Exception? = null

    override suspend fun publish(request: DocumentRevisionCommit): DocumentRevisionOutcome {
        requests += request
        failure?.let { throw it }
        return outcome ?: DocumentRevisionOutcome.Committed(request.expectedRevision + 1)
    }
}
