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

    @Test
    fun `R3a numbered headers stay separate from R0 and forbid their number`() {
        assertEquals(10, ImageSmokeRevisionTemplates.numberedHeaderCases.size)
        assertEquals(emptyList<String>(), QualityCorpusGuards.declarationViolations(
            ImageSmokeRevisionTemplates.numberedHeaderCases.map { it.nameFixture }
        ))
        ImageSmokeRevisionTemplates.numberedHeaderTemplates.forEach { template ->
            assertTrue(template.id.startsWith("r3_"))
            assertEquals(template.fixture.text, requireNotNull(template.layout).joinToString("\n") { it.text })
            val number = template.fixture.forbidden.single().value
            assertTrue(template.fixture.text.contains(number))
            assertTrue(!template.fixture.title!!.contains(number))
        }
    }
}
