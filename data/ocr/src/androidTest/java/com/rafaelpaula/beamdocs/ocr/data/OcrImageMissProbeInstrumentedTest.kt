package com.rafaelpaula.beamdocs.ocr.data

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DetectedLanguage
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalysisResult
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentCandidateSet
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentUnderstandingEngine
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.ConfidenceScorer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentEntityExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentNameGenerator
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeCase
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeCorpus
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeRevisionTemplates
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

private val ocrDispatchers = CoroutineDispatchers(main = Dispatchers.Main, io = Dispatchers.IO, default = Dispatchers.Default)

/**
 * Measurement probe, not a gate: for selected synthetic image-smoke cases, dumps what each naming
 * path actually received (OCR lines with page-relative boxes and structural segments) and what it
 * decided (type, title, short form, issuer, name basis, privacy reasons, confidence). It exists to
 * attribute raster misses to a cause instead of guessing from the smoke report's codes.
 *
 * The content dump reads generated templates only; every value is synthetic. A separate opt-in
 * private probe reports codes and geometry only and deletes its explicitly supplied input copies.
 * The synthetic dump goes to the additional test output file only, never logcat.
 * Select cases with the runner argument `probeCases` (comma-separated substrings of case ids).
 */
@RunWith(AndroidJUnit4::class)
class OcrImageMissProbeInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val arguments = InstrumentationRegistry.getArguments()
    private val manager = OcrManager(PrivacyLogger(), ocrDispatchers)
    private val textCleaner = TextCleaner()
    private val languageDetector = AndroidMlKitLanguageDetector(PrivacyLogger(), ocrDispatchers)
    private val headerRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    private val entityReader = OcrTextEntityReader.default()
    private val candidateExtractor = DocumentCandidateExtractor(DocumentTypeClassifier(), DocumentEntityExtractor())
    private val understandingEngine = DocumentUnderstandingEngine(
        ConfidenceScorer(),
        DocumentNameGenerator(PrivacySafetyEvaluator(), SmartNamingShadowStatsRecorder())
    )

    @Test
    fun measureExplicitPrivateInputsWithoutContentOutput() {
        assumeTrue(arguments.getString("privateProbe") == "true")
        val dir = File(context.filesDir, "private-probe")
        val report = StringBuilder("PRIVATE_PROBE v3 codes_and_geometry_only\n")
        // Cues come with the run (`-e cases N -e cue0 … -e issuer0 … -e lang0 …`), so nothing about a
        // private input is written into the repository.
        val count = arguments.getString("cases")!!.toInt()
        repeat(count) { index ->
            val file = File(dir, "case-$index.pdf")
            require(file.isFile) { "Missing explicit private input" }
            try {
                val full = runBlocking { manager.extract(file.absolutePath) }
                val header = runBlocking { PreSaveHeaderPageReader.read(file, headerRecognizer) }
                listOf("full" to full, "presave" to header).forEach { (path, extraction) ->
                    if (extraction == null) {
                        report.append("case=$index path=$path no_extraction\n")
                    } else {
                        val text = OcrStructuredDocumentText.of(extraction, textCleaner).documentText
                        val detected = if (path == "full") runBlocking { languageDetector.detect(text) } else null
                        val probe = PrivateProbe(
                            path = path,
                            cue = arguments.getString("cue$index").orEmpty(),
                            issuerCue = arguments.getString("issuer$index").orEmpty(),
                            language = arguments.getString("lang$index")!!,
                            detected = detected
                        )
                        report.append("case=$index path=$path source=${extraction.source} lines=${text.lines.size} ")
                        report.append(privateFacts(probe, text))
                    }
                }
            } finally {
                file.delete()
            }
        }
        // Private content and candidate strings never enter this report or logcat.
        File(dir, "private-probe-codes.txt").writeText(report.toString())
    }

    private class PrivateProbe(
        val path: String,
        val cue: String,
        val issuerCue: String,
        val language: String,
        val detected: DetectedLanguage?
    )

    /** Codes, counts and geometry of one private reading; never a line's text. */
    private fun privateFacts(probe: PrivateProbe, text: OcrDocumentText): String {
        val sb = StringBuilder()
        val page = firstPageLines(text)
        val cueLine = page.firstOrNull { probe.cue.isNotBlank() && it.raw.contains(probe.cue, ignoreCase = true) }
        val (title, outcome) = privateOutcome(probe, text)
        sb.append("page_lines=${page.size} boxed=${page.count { it.bounds != null }} $outcome\n")
        sb.append("  cue ${lineFacts(cueLine, page)}\n")
        val winner = title?.let { value ->
            page.firstOrNull { it.raw.contains(value, ignoreCase = true) || value.contains(it.raw.trim(), ignoreCase = true) }
        }
        sb.append("  winner is_cue=${winner != null && winner == cueLine} ${lineFacts(winner, page)}\n")
        page.filter { it.bounds != null }.sortedByDescending { it.bounds!!.bottom - it.bounds!!.top }.take(3)
            .forEachIndexed { rank, line -> sb.append("  tall${rank + 1} is_cue=${line == cueLine} ${lineFacts(line, page)}\n") }
        sb.append(titleCandidates(text, cueLine))
        if (cueLine != null && cueLine.raw.any(Char::isDigit)) {
            val stripped = cueLine.raw.replace(NumberTail, "").trim()
            val core = cueLine.copy(raw = stripped, normalized = stripped.lowercase(Locale.US))
            val withCore = text.copy(lines = text.lines.map { if (it === cueLine) core else it })
            sb.append("  cf_strip core_words=${words(stripped)} core_digits=${stripped.any(Char::isDigit)} ")
            sb.append("${privateOutcome(probe, withCore).second}\n")
            sb.append(titleCandidates(withCore, core))
            val position = page.indexOf(cueLine)
            listOf(position - CounterfactualPosition, position).filter { it > 0 }.distinct().forEach { surplus ->
                val dropped = page.take(surplus).toSet()
                val near = withCore.copy(lines = withCore.lines.filterNot { it in dropped })
                sb.append("  cf_strip_top dropped=$surplus ${privateOutcome(probe, near).second}\n")
                sb.append(titleCandidates(near, core))
            }
            sb.append("  tail ${tailFacts(cueLine.raw)}\n")
        }
        return sb.toString()
    }

    /**
     * The title extractor's own verdict on [text], as closed codes: every candidate's position,
     * refusal and evidence codes and score, and the kinds of the lines around the cue. The
     * extractor is internal to the domain module, so the probe reads it reflectively; candidate
     * text is never read.
     */
    private fun titleCandidates(text: OcrDocumentText, cueLine: OcrTextLine?): String {
        fun Any.read(name: String): Any? = javaClass.getMethod(name).invoke(this)
        val components = "com.rafaelpaula.beamdocs.documents.domain.intelligence.components"
        val extractor = Class.forName("$components.DocumentTitleCandidateExtractor")
        val extraction = extractor.getMethod("extract", OcrDocumentText::class.java)
            .invoke(extractor.getDeclaredConstructor().newInstance(), text)!!
        val page = firstPageLines(text)
        val sb = StringBuilder("    candidates abstention=${extraction.read("getAbstention")} ")
        sb.append("title=${extraction.read("getTitle") != null}\n")
        (extraction.read("getCandidates") as List<*>).filterNotNull().forEach { candidate ->
            val first = candidate.read("getFirstLineIndex") as Int
            val count = candidate.read("getLineCount") as Int
            val position = page.indexOfFirst { it.lineIndex == first }
            val holdsCue = cueLine != null && page.drop(position).take(count).any { it.lineIndex == cueLine.lineIndex }
            sb.append("      pos=$position lines=$count is_cue=$holdsCue admitted=${candidate.read("isAdmitted")} ")
            sb.append("score=${(candidate.read("getConfidence")?.read("getValue") as Float?)?.let(::f)} ")
            sb.append("short_form=${candidate.read("getShortForm") != null} ")
            sb.append("blocks=${candidate.read("getBlocks")} evidence=${candidate.read("getEvidence")}\n")
            if (!holdsCue) sb.append("        line ${lineFacts(page.getOrNull(position), page)}\n")
        }
        if (cueLine != null) {
            val context = Class.forName("$components.TitleLocalContext")
            val instance = context.getField("INSTANCE").get(null)
            val kind = context.getMethod("kind", String::class.java)
            val position = page.indexOfFirst { it.lineIndex == cueLine.lineIndex }
            val around = (position - 2..position + 2).map { index ->
                page.getOrNull(index)?.let { "${index - position}:${kind.invoke(instance, it.raw)}" }
            }
            val before = page.take(position).groupingBy { kind.invoke(instance, it.raw).toString() }.eachCount()
            sb.append("    cue_context $around kinds_before=${before.toSortedMap()}\n")
        }
        return sb.toString()
    }

    private fun privateOutcome(probe: PrivateProbe, text: OcrDocumentText): Pair<String?, String> {
        val candidates = candidateExtractor.extract(text, entityReader.read(text).entities, probe.detected)
        val analysis = understandingEngine.understand(
            candidateSet = candidates,
            namingMode = DocumentNamingMode.PRIVATE,
            nameLanguage = DocumentNameLanguageResolver.resolve(probe.language)
        ).analysis
        val decision = analysis.nameDecision
        val name = decision.suggestedName
        val nameKind = when {
            name == null -> "NONE"
            probe.cue.isNotBlank() && name.contains(probe.cue, ignoreCase = true) -> "TITLE_CORE"
            name.equals("Nabywca", ignoreCase = true) -> "BUYER_LABEL"
            name.contains("diese Abrechnung bereit", ignoreCase = true) -> "BODY_FRAGMENT"
            decision.basis.toString() == "ISSUER" -> "ISSUER"
            else -> "OTHER"
        }
        val entities = candidates.selected.entities
        val issuerKind = when {
            entities.issuer == null -> "NONE"
            probe.issuerCue.isNotBlank() && entities.issuer!!.contains(probe.issuerCue, ignoreCase = true) -> "CUE"
            recipientLabel(entities.issuer!!) -> "RECIPIENT_LABEL"
            else -> "OTHER"
        }
        val status = if (probe.path == "presave") PreSaveHeaderProposal.of(analysis, 0L).status else null
        return entities.documentTitle to "type=${candidates.selected.type} title_admitted=${entities.documentTitle != null} " +
            "short_form=${entities.documentTitleShortForm != null} issuer=$issuerKind " +
            "basis=${decision.basis} privacy=${decision.privacySafety.band} name_kind=$nameKind " +
            "name_chars=${name?.length} name_digits=${name?.any(Char::isDigit)} header_status=$status"
    }

    private fun recipientLabel(value: String): Boolean {
        val context = Class.forName("com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TitleLocalContext")
        val instance = context.getField("INSTANCE").get(null)
        return context.getMethod("isRecipientLabel", String::class.java).invoke(instance, value) as Boolean
    }

    private fun firstPageLines(text: OcrDocumentText): List<OcrTextLine> {
        val firstPage = text.lines.mapNotNull { it.pageIndex }.minOrNull()
        return text.lines
            .filter { it.pageIndex == firstPage || it.pageIndex == null }
            .filter { it.raw.isNotBlank() }
            .sortedBy { it.lineIndex }
    }

    private fun lineFacts(line: OcrTextLine?, page: List<OcrTextLine>): String {
        if (line == null) return "found=false"
        val position = page.indexOf(line)
        val raw = line.raw.trim()
        val letters = raw.filter(Char::isLetter)
        val heights = page.mapNotNull { it.bounds }.map { it.bottom - it.top }.sorted()
        val box = line.bounds
        val height = box?.let { it.bottom - it.top }
        val previous = page.getOrNull(position - 1)
        val next = page.getOrNull(position + 1)
        return "found=true pos=$position words=${words(raw)} chars=${raw.length} digits=${raw.any(Char::isDigit)} " +
            "colon=${raw.contains(':')} starts_lower=${raw.firstOrNull()?.isLowerCase()} ends_stop=${raw.last() in SentenceEnd} " +
            "caps=${letters.isNotEmpty() && letters.count(Char::isUpperCase) >= letters.length * 0.8f} " +
            "top=${box?.top?.let(::f)} left=${box?.left?.let(::f)} right=${box?.right?.let(::f)} h=${height?.let(::f)} " +
            "h_rank=${height?.let { h -> heights.count { it > h } + 1 }} " +
            "h_vs_median=${height?.let { h -> f(h / heights[heights.size / 2]) }} " +
            "gap_above_h=${gap(previous, line)} gap_below_h=${gap(line, next)} " +
            "prev_words=${previous?.raw?.let(::words)} prev_colon=${previous?.raw?.trim()?.endsWith(':')} " +
            "prev_ends_stop=${previous?.raw?.trim()?.lastOrNull()?.let { it in SentenceEnd }} " +
            "next_words=${next?.raw?.let(::words)} next_starts_lower=${next?.raw?.trim()?.firstOrNull()?.isLowerCase()}"
    }

    /** The shape of what follows the words of a numbered header; never the identifier itself. */
    private fun tailFacts(raw: String): String {
        val tokens = raw.trim().split(' ').filter { it.isNotBlank() }
        val first = tokens.indexOfFirst { it.any(Char::isDigit) }
        val identifier = tokens[first]
        val marker = tokens.getOrNull(first - 1)?.lowercase(Locale.ROOT)?.trimEnd('.', ':')
        val shape = when {
            DateShape.matches(identifier) -> "DATE"
            YearShape.matches(identifier) -> "YEAR"
            identifier.all(Char::isDigit) -> "DIGITS"
            identifier.any(Char::isLetter) -> "LETTERS_AND_DIGITS"
            else -> "DIGITS_AND_SEPARATORS"
        }
        val components = "com.rafaelpaula.beamdocs.documents.domain.intelligence.components"
        val grammar = Class.forName("$components.GenericDocumentHeaderGrammar")
        val core = grammar.getMethod("coreBeforeNumber", String::class.java)
            .invoke(grammar.getField("INSTANCE").get(null), raw) as String?
        val refusals = Class.forName("$components.TitleCandidateRefusals")
        val nameGuard = core?.let {
            refusals.getMethod("coreMayNameAPerson", String::class.java).invoke(refusals.getField("INSTANCE").get(null), it)
        }
        val before = tokens.take(first)
        val isNumberLabel = grammar.getDeclaredMethod("isNumberLabel", String::class.java).apply { isAccessible = true }
        val labels = before.map { isNumberLabel.invoke(grammar.getField("INSTANCE").get(null), it) }
        return "grammar_cut=${core != null} name_guard=$nameGuard number_label_words=$labels words_before=${before.size} " +
            "upper_first_before=${before.count { it.first().isUpperCase() }} " +
            "lower_first_before=${before.count { it.first().isLowerCase() }} " +
            "first_digit_token=$first tokens=${tokens.size} marker=${marker in NumberMarkers} " +
            "marker_attached=${NumberMarkers.any { identifier.lowercase(Locale.ROOT).startsWith("$it.") }} " +
            "id_chars=${identifier.length} id_digits=${identifier.count(Char::isDigit)} " +
            "id_letters=${identifier.count(Char::isLetter)} id_shape=$shape id_grammar=${IdentifierShape.matches(identifier)} " +
            "tokens_after=${tokens.size - first - 1}"
    }

    /** The white space between two lines in reading order, in heights of the lower box. */
    private fun gap(upper: OcrTextLine?, lower: OcrTextLine?): String? {
        val a = upper?.bounds ?: return null
        val b = lower?.bounds ?: return null
        val height = b.bottom - b.top
        return if (height <= 0f) null else f((b.top - a.bottom) / height)
    }

    private fun words(value: String): Int = value.split(' ').count { word -> word.any(Char::isLetterOrDigit) }

    @Test
    fun dumpSelectedCases() {
        assumeTrue(arguments.getString("privateProbe") != "true")
        assumeTrue(Build.VERSION.SDK_INT >= 35)
        val filters = (arguments.getString("probeCases") ?: DefaultCases)
            .split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val cases = (ImageSmokeCorpus.cases + ImageSmokeRevisionTemplates.cases + ImageSmokeRevisionTemplates.numberedHeaderCases)
            .filter { case -> filters.any { case.id.contains(it) } }
        require(cases.isNotEmpty()) { "No synthetic cases selected" }
        val pages = OcrImageQualityPages(OcrImageQualityFont.load())
        val out = StringBuilder("IMAGE_MISS_PROBE v1 cases=${cases.size}\n")
        cases.forEach { out.append(probe(it, pages)) }
        val dir = arguments.getString("additionalTestOutputDir") ?: error("no additionalTestOutputDir")
        File(dir, ReportFile).writeText(out.toString())
    }

    private fun probe(case: ImageSmokeCase, pages: OcrImageQualityPages): String {
        val file = File.createTempFile("ocr-miss-probe-", ".pdf", context.cacheDir)
        try {
            pages.write(case, file)
            val fixture = case.template.fixture
            val language = fixture.language.code
            val sb = StringBuilder()
            sb.append("\n=== case ${case.id} expected=${fixture.expectedName.code}")
            sb.append(" title=\"${fixture.title}\" short=\"${fixture.shortTitle}\" issuer=\"${fixture.issuer}\"\n")

            val full = runBlocking { manager.extract(file.absolutePath) }
            if (full == null) {
                sb.append("--- full: extraction null\n")
            } else {
                val structured = OcrStructuredDocumentText.of(full, textCleaner)
                val detected = runCatching { runBlocking { languageDetector.detect(structured.documentText) } }.getOrNull()
                sb.append("--- full source=${full.source} detectedLanguage=$detected\n")
                sb.append(dump(structured.documentText, detected, language, presave = false))
            }

            val header = runBlocking { PreSaveHeaderPageReader.read(file, headerRecognizer) }
            if (header == null) {
                sb.append("--- presave: no page\n")
            } else {
                val structured = OcrStructuredDocumentText.of(header, textCleaner)
                sb.append("--- presave chars=${header.text.trim().length}\n")
                sb.append(dump(structured.documentText, null, language, presave = true))
            }
            return sb.toString()
        } finally {
            file.delete()
        }
    }

    private fun dump(text: OcrDocumentText, detectedLanguage: DetectedLanguage?, language: String, presave: Boolean): String {
        val nameLanguage = DocumentNameLanguageResolver.resolve(language)
        val sb = StringBuilder()
        text.lines.forEach { line ->
            val b = line.bounds
            val box = if (b == null) "no-box" else
                "l=${f(b.left)} t=${f(b.top)} r=${f(b.right)} b=${f(b.bottom)} h=${f(b.bottom - b.top)}"
            sb.append("  L${line.lineIndex} blk=${line.blockIndex} $box | ${line.raw}\n")
        }
        text.lines.zipWithNext().forEach { (upper, lower) ->
            val a = upper.bounds
            val b = lower.bounds
            if (a != null && b != null) {
                val ha = a.bottom - a.top
                val hb = b.bottom - b.top
                val minH = minOf(ha, hb)
                sb.append("  P L${upper.lineIndex}>L${lower.lineIndex} heightRatio=${f(minH / maxOf(ha, hb))} ")
                sb.append("gapPerMinHeight=${f((b.top - a.bottom) / minH)} ")
                sb.append("centreDiff=${f(kotlin.math.abs((a.left + a.right) - (b.left + b.right)) / 2f)} ")
                sb.append("leftDiff=${f(kotlin.math.abs(a.left - b.left))}\n")
            }
        }
        text.structuralSegments.forEach { sb.append("  SEG $it\n") }
        sb.append(titleCandidates(text, null))
        val candidateSet: DocumentCandidateSet = candidateExtractor.extract(
            text = text,
            detectedEntities = entityReader.read(text).entities,
            detectedLanguage = detectedLanguage
        )
        val analysis: DocumentAnalysisResult = understandingEngine.understand(
            candidateSet = candidateSet,
            namingMode = DocumentNamingMode.PRIVATE,
            nameLanguage = nameLanguage
        ).analysis
        val e = candidateSet.selected.entities
        sb.append("  TYPE selected=${candidateSet.selected.type} score=${f(candidateSet.selected.score)} ")
        sb.append("conf=${f(candidateSet.selected.confidence)} others=")
        sb.append(candidateSet.candidates.filterNot { it.isSelected }.take(3).joinToString { "${it.type}:${f(it.score)}" })
        sb.append("\n  ENT title=\"${e.documentTitle}\" titleConf=${e.documentTitleConfidence?.value?.let(::f)} ")
        sb.append("short=\"${e.documentTitleShortForm}\" issuer=\"${e.issuer}\" issuerConf=${e.issuerConfidence?.value?.let(::f)} ")
        sb.append("standaloneIssuer=\"${e.standaloneIssuer}\"\n")
        val d = analysis.nameDecision
        sb.append("  NAME \"${d.suggestedName}\" basis=${d.basis} privacy=${d.privacySafety.band} ")
        sb.append("reasons=${d.privacySafety.reasonCodes.sorted()} overall=${f(analysis.confidence.overall)} ")
        sb.append("status=${analysis.recognitionStatus} strength=${analysis.recognitionStrength}\n")
        if (presave) {
            val proposal = PreSaveHeaderProposal.of(analysis, 0L)
            sb.append("  PRESAVE status=${proposal.status} name=\"${proposal.safeSuggestedName}\"\n")
        }
        return sb.toString()
    }

    private fun f(value: Float): String = String.format(Locale.US, "%.3f", value)

    private companion object {
        const val ReportFile = "ocr-image-miss-probe.txt"
        const val CounterfactualPosition = 10
        val SentenceEnd = setOf('.', '!', '?', ',', ';')
        val NumberMarkers = setOf("nr", "no", "numer", "nummer", "number", "#")
        val DateShape = Regex("""\d{1,4}[./-]\d{1,2}[./-]\d{2,4}""")
        val YearShape = Regex("""(?:19|20)\d{2}""")
        val IdentifierShape = Regex("""[\p{L}\p{N}/._-]{1,24}""")

        /** A number marker, if any, and everything from the first token with a digit on. */
        val NumberTail = Regex("""\s*(?:\b(?:nr|no|numer|nummer|number)\b\.?:?\s*)?\S*\d.*$""", RegexOption.IGNORE_CASE)
        const val DefaultCases = "spaced_caps_decision,two_column_title,manual_cover," +
            "nl_title_inside_recipient,de_title_above_iban"
    }
}
