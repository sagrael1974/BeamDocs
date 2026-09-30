package com.rafaelpaula.beamdocs.testutils.common.quality

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageSmokeRevisionTemplatesTest {
    @Test
    fun `R0 remains separate and covers four layouts and three placements in five renderings`() {
        assertEquals(480, ImageSmokeCorpus.cases.size)
        assertEquals(12, ImageSmokeRevisionTemplates.templates.size)
        assertEquals(60, ImageSmokeRevisionTemplates.cases.size)
        assertEquals(60, ImageSmokeRevisionTemplates.cases.map { it.id }.toSet().size)
        assertEquals(emptyList<String>(), QualityCorpusGuards.declarationViolations(
            ImageSmokeRevisionTemplates.cases.map { it.nameFixture }
        ))
        ImageSmokeRevisionTemplates.templates.forEach { template ->
            val lines = requireNotNull(template.layout)
            assertEquals(template.fixture.text, lines.joinToString("\n") { it.text })
            if (template.id.endsWith("large_distractor")) assertTrue(lines[1].sizePt > lines[2].sizePt)
            if (template.id.endsWith("below_crop")) assertTrue(lines[2].gapBeforePt >= 260f)
        }
    }
}
