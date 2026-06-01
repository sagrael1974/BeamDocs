package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentEntityExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentTypeModelTrainingExportTest {

    private val textCleaner = TextCleaner()
    private val entityReader = OcrTextEntityReader.default()
    private val candidateExtractor = DocumentCandidateExtractor(
        DocumentTypeClassifier(),
        DocumentEntityExtractor()
    )
    private val featureExtractor = DocumentTypeModelFeatureExtractor()

    @Test
    fun `training manifest should cover model labels with safe fixtures`() {
        val cases = readTrainingCases()
        val counts = cases.groupingBy { it.label }.eachCount()

        assertEquals(DocumentTypeModelConfig.labels.toSet(), counts.keys)
        DocumentTypeModelConfig.labels.forEach { label ->
            assertTrue("$label should have at least 3 training fixtures", counts.getValue(label) >= 3)
        }
        setOf(
            DocumentType.OFFICIAL_LETTER,
            DocumentType.BANK,
            DocumentType.TAX,
            DocumentType.HOUSING_FEES,
            DocumentType.OTHER
        ).forEach { label ->
            assertTrue("$label should have at least 5 training fixtures", counts.getValue(label) >= 5)
        }

        cases.forEach { case ->
            assertTrue(
                "${case.caseId} must use synthetic or redacted privacy level",
                case.privacyLevel == "synthetic" || case.privacyLevel == "redacted"
            )
            assertTrue(
                "${case.caseId} must use synthetic/manual or redacted source kind",
                case.sourceKind == "synthetic_ocr" || case.sourceKind == "redacted_ocr"
            )
            assertTrue("${case.fileName} must exist", Files.exists(trainingResourcePath(case.fileName)))
        }
    }

    @Test
    fun `export model contract and training features when enabled`() {
        if (System.getProperty(EXPORT_PROPERTY) != "true") return

        val cases = readTrainingCases()
        val contractPath = repoRoot().resolve("ml/document_type_v1/document_type_v1_contract.json")
        val featuresPath = repoRoot().resolve("build/document_type_model/document_type_v1_train_features.csv")

        Files.createDirectories(contractPath.parent)
        Files.createDirectories(featuresPath.parent)
        Files.write(contractPath, renderContractJson().toByteArray(StandardCharsets.UTF_8))
        Files.write(featuresPath, renderFeatureCsv(cases).toByteArray(StandardCharsets.UTF_8))

        assertTrue(Files.exists(contractPath))
        assertTrue(Files.exists(featuresPath))
    }

    private fun renderContractJson(): String {
        val labels = DocumentTypeModelConfig.labels.joinToString(",\n") { label ->
            "    \"${label.name}\""
        }
        return "{\n" +
            "  \"model_version\": \"${DocumentTypeModelConfig.MODEL_VERSION}\",\n" +
            "  \"feature_version\": \"${DocumentTypeModelConfig.FEATURE_VERSION}\",\n" +
            "  \"feature_length\": ${DocumentTypeModelConfig.FEATURE_LENGTH},\n" +
            "  \"signature_key\": \"${DocumentTypeModelConfig.SIGNATURE_KEY}\",\n" +
            "  \"input_tensor_name\": \"${DocumentTypeModelConfig.INPUT_TENSOR_NAME}\",\n" +
            "  \"output_tensor_name\": \"${DocumentTypeModelConfig.OUTPUT_TENSOR_NAME}\",\n" +
            "  \"asset_path\": \"${DocumentTypeModelConfig.ASSET_PATH}\",\n" +
            "  \"runtime\": \"${DocumentTypeModelConfig.RUNTIME}\",\n" +
            "  \"labels\": [\n" +
            "$labels\n" +
            "  ]\n" +
            "}\n"
    }

    private fun renderFeatureCsv(cases: List<TrainingCase>): String {
        val featureHeaders = (0 until DocumentTypeModelConfig.FEATURE_LENGTH).map { index ->
            "f_${index.toString().padStart(3, '0')}"
        }
        val header = listOf("case_id", "label") + featureHeaders

        return buildString {
            appendLine(header.joinToString(","))
            cases.forEach { case ->
                val rawText = readUtf8(trainingResourcePath(case.fileName))
                val text = textCleaner.cleanToDocumentText(rawText)
                val detectedEntities = entityReader.read(text).entities
                val candidateSet = candidateExtractor.extract(text, detectedEntities)
                val features = featureExtractor.extract(text, candidateSet)
                check(features.size == DocumentTypeModelConfig.FEATURE_LENGTH)

                val row = listOf(csv(case.caseId), csv(case.label.name)) +
                    features.map { value -> "%.8f".format(java.util.Locale.US, value) }
                appendLine(row.joinToString(","))
            }
        }
    }

    private fun readTrainingCases(): List<TrainingCase> {
        val manifest = Files.readAllLines(trainingResourcePath(TRAIN_MANIFEST))
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val header = parseCsvLine(manifest.first())
        return manifest.drop(1)
            .map { rowToMap(header, parseCsvLine(it)) }
            .map { row ->
                TrainingCase(
                    caseId = row.getValue("case_id"),
                    fileName = row.getValue("file_name"),
                    label = DocumentType.valueOf(row.getValue("label")),
                    language = row.getValue("language"),
                    sourceKind = row.getValue("source_kind"),
                    privacyLevel = row.getValue("privacy_level")
                )
            }
    }

    private fun trainingResourcePath(name: String): Path =
        repoRoot().resolve("app/src/test/resources/document_type_model_training").resolve(name)

    private fun readUtf8(path: Path): String =
        String(Files.readAllBytes(path), StandardCharsets.UTF_8)

    private fun repoRoot(): Path {
        val cwd = Paths.get("").toAbsolutePath().normalize()
        return if (cwd.fileName.toString() == "app") cwd.parent else cwd
    }

    private fun rowToMap(header: List<String>, values: List<String>): Map<String, String> {
        assertEquals("Training manifest row column count mismatch", header.size, values.size)
        return header.zip(values).toMap()
    }

    private fun parseCsvLine(line: String): List<String> {
        val values = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        line.forEach { char ->
            when {
                char == '"' -> inQuotes = !inQuotes
                char == ',' && !inQuotes -> {
                    values.add(current.toString())
                    current.clear()
                }
                else -> current.append(char)
            }
        }
        values.add(current.toString())
        return values
    }

    private fun csv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.any { it == ',' || it == '"' || it == '\n' }) {
            "\"$escaped\""
        } else {
            escaped
        }
    }

    private data class TrainingCase(
        val caseId: String,
        val fileName: String,
        val label: DocumentType,
        val language: String,
        val sourceKind: String,
        val privacyLevel: String
    )

    private companion object {
        private const val EXPORT_PROPERTY = "beamdocs.exportDocumentTypeModel"
        private const val TRAIN_MANIFEST = "document_type_v1_train_manifest.csv"
    }
}
