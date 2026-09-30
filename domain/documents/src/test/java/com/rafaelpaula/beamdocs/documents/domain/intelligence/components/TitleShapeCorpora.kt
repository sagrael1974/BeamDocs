package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeCorpus
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeRevisionTemplates
import com.rafaelpaula.beamdocs.testutils.common.quality.NameQualityCorpus
import java.io.File

/**
 * The document texts the title shape reports count over (plan R3): the synthetic text corpus, the
 * texts of the image smoke templates, and the redacted documents of the recognition manifest. The
 * reports print counts and closed codes only, never a line.
 */
internal object TitleShapeCorpora {

    val all: Map<String, List<String>> by lazy {
        linkedMapOf(
            "synthetic_text" to NameQualityCorpus.base.map { it.text },
            "synthetic_image" to (
                ImageSmokeCorpus.templates + ImageSmokeRevisionTemplates.templates +
                    ImageSmokeRevisionTemplates.numberedHeaderTemplates
                ).map { it.fixture.text },
            "redacted_documents" to redactedDocuments()
        )
    }

    private fun redactedDocuments(): List<String> {
        val directory = File(javaClass.classLoader!!.getResource("document_intelligence")!!.toURI())
        return directory.listFiles { file -> file.extension == "txt" }!!.sortedBy { it.name }.map { it.readText(Charsets.UTF_8) }
    }
}
