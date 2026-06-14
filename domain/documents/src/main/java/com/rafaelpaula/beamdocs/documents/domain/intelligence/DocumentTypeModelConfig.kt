package com.rafaelpaula.beamdocs.documents.domain.intelligence

/**
 * Contract for the future bundled document-type model.
 *
 * The asset is intentionally not present yet. When a trained model is added,
 * it should use this path and label order so shadow benchmark reports can
 * compare it with deterministic rules before any UI behavior changes.
 */
object DocumentTypeModelConfig {
    const val MODEL_VERSION = "document_type_v1"
    const val FEATURE_VERSION = "document_type_v1_features"
    const val ASSET_PATH = "models/document_type_v1.tflite"
    const val RUNTIME = "TFLite/LiteRT CPU"
    const val FEATURE_LENGTH = 60
    const val SIGNATURE_KEY = "serving_default"
    const val INPUT_TENSOR_NAME = "keras_tensor"
    const val OUTPUT_TENSOR_NAME = "output_0"

    val labels: List<DocumentType> = listOf(
        DocumentType.INVOICE,
        DocumentType.RECEIPT,
        DocumentType.CONTRACT,
        DocumentType.TAX,
        DocumentType.NOTE,
        DocumentType.INSURANCE,
        DocumentType.OFFICIAL_LETTER,
        DocumentType.MEDICAL,
        DocumentType.BANK,
        DocumentType.CAR,
        DocumentType.WORK,
        DocumentType.HOUSING_FEES,
        DocumentType.OTHER
    )
}
