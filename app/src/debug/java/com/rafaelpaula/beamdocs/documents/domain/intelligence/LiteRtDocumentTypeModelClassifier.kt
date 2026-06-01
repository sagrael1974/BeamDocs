package com.rafaelpaula.beamdocs.documents.domain.intelligence

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import javax.inject.Inject
import org.tensorflow.lite.InterpreterApi
import timber.log.Timber

/**
 * Shadow-only document type model binding.
 *
 * The model signal is intentionally observational. Final Smart Recognition
 * decisions still come from deterministic rules in [DocumentUnderstandingEngine].
 */
class LiteRtDocumentTypeModelClassifier internal constructor(
    private val featureExtractor: DocumentTypeModelFeatureExtractor,
    private val runtime: DocumentTypeModelRuntime
) : DocumentTypeModelClassifier {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        featureExtractor: DocumentTypeModelFeatureExtractor
    ) : this(
        featureExtractor = featureExtractor,
        runtime = LiteRtInterpreterModelRuntime(context.applicationContext)
    )

    override val runtimeAvailable: Boolean
        get() = runtime.runtimeAvailable

    override fun classify(
        text: OcrDocumentText,
        candidateSet: DocumentCandidateSet
    ): ModelUnderstandingSignal? {
        val features = featureExtractor.extract(text, candidateSet)
        if (features.size != DocumentTypeModelConfig.FEATURE_LENGTH) return null

        val startedAtNanos = System.nanoTime()
        val output = runtime.run(features) ?: return null
        val latencyMillis = (System.nanoTime() - startedAtNanos) / NANOS_PER_MILLI

        val topIndex = topIndex(output) ?: return null
        return ModelUnderstandingSignal(
            suggestedType = DocumentTypeModelConfig.labels[topIndex],
            confidence = output[topIndex].coerceIn(0f, 1f),
            modelVersion = DocumentTypeModelConfig.MODEL_VERSION,
            inferenceLatencyMillis = latencyMillis,
            mode = ModelUnderstandingMode.SHADOW
        )
    }

    private fun topIndex(output: FloatArray): Int? {
        if (output.size != DocumentTypeModelConfig.labels.size) return null
        var topIndex = -1
        var topValue = Float.NEGATIVE_INFINITY
        output.forEachIndexed { index, value ->
            if (!value.isFinite()) return null
            if (value > topValue) {
                topValue = value
                topIndex = index
            }
        }
        return topIndex.takeIf { it >= 0 }
    }

    private companion object {
        private const val NANOS_PER_MILLI = 1_000_000.0
    }
}

internal interface DocumentTypeModelRuntime {
    val runtimeAvailable: Boolean
    fun run(features: FloatArray): FloatArray?
}

private class LiteRtInterpreterModelRuntime(
    private val context: Context
) : DocumentTypeModelRuntime {

    @Volatile
    private var state: RuntimeState = RuntimeState.Uninitialized

    override val runtimeAvailable: Boolean
        get() = state !is RuntimeState.Disabled

    override fun run(features: FloatArray): FloatArray? {
        val interpreter = interpreterOrNull() ?: return null
        return try {
            val input = arrayOf(features)
            val output = Array(1) { FloatArray(DocumentTypeModelConfig.labels.size) }
            interpreter.run(input, output)
            output.first()
        } catch (error: Throwable) {
            disable("inference", error)
        }
    }

    @Synchronized
    private fun interpreterOrNull(): InterpreterApi? =
        when (val current = state) {
            is RuntimeState.Ready -> current.interpreter
            RuntimeState.Uninitialized -> try {
                InterpreterApi.create(
                    loadModel(),
                    InterpreterApi.Options()
                        .setRuntime(InterpreterApi.Options.TfLiteRuntime.FROM_APPLICATION_ONLY)
                        .setNumThreads(INFERENCE_THREADS)
                ).also { interpreter ->
                    state = RuntimeState.Ready(interpreter)
                }
            } catch (error: Throwable) {
                disable("init", error)
                null
            }
            is RuntimeState.Disabled -> null
        }

    @Synchronized
    private fun disable(phase: String, error: Throwable?): Nothing? {
        if (state !is RuntimeState.Disabled) {
            state = RuntimeState.Disabled
            if (error == null) {
                Timber.w("Document type model runtime disabled after %s failure", phase)
            } else {
                Timber.w(error, "Document type model runtime disabled after %s failure", phase)
            }
        }
        return null
    }

    private fun loadModel(): MappedByteBuffer {
        val assetFileDescriptor = context.assets.openFd(DocumentTypeModelConfig.ASSET_PATH)
        FileInputStream(assetFileDescriptor.fileDescriptor).use { input ->
            return input.channel.map(
                FileChannel.MapMode.READ_ONLY,
                assetFileDescriptor.startOffset,
                assetFileDescriptor.declaredLength
            )
        }
    }

    private sealed interface RuntimeState {
        data object Uninitialized : RuntimeState
        data class Ready(val interpreter: InterpreterApi) : RuntimeState
        data object Disabled : RuntimeState
    }

    private companion object {
        private const val INFERENCE_THREADS = 1
    }
}
