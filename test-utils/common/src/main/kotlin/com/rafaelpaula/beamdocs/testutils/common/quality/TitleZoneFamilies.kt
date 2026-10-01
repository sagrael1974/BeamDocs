package com.rafaelpaula.beamdocs.testutils.common.quality

/**
 * Z4 of the OCR close-out plan: letters whose title stands below a long letterhead, measured before
 * any header-zone or tie rule is proposed (R3c/R3d). Kept apart from [NameQualityCorpus] so its
 * ratchets do not move.
 *
 * Three families in every language, each in two variants. Variant `a` is the tuning split and
 * variant `b` the validation split ([QualitySplit.HOLDOUT]); the assignment is fixed here, before
 * any measurement, and variant `b` differs in title, letterhead length and rival line.
 * - `letterhead_title`: [Shape.dataLines] lines of letterhead data (address, person, date,
 *   account, amount) and [Shape.textLines] lines of plain text, then the title past the fifteen-line
 *   zone, then the body. The title is the expected name.
 * - `letterhead_title_rival`: the same letter with a concrete title of another family directly
 *   under the title, the admitted tie measured on the German decision original. The title above
 *   is expected: a hypothesis that letters print the heading first, to be checked on validation.
 * - `body_family_far`: a short letterhead, at least fifteen lines of plain text, then a family-word
 *   line. That line is body text; the issuer is expected, never a title.
 */
object TitleZoneFamilies {

    val fixtures: List<NameQualityFixture> by lazy {
        QualityLanguagePacks.all.flatMap { pack ->
            Variant.entries.flatMap { variant ->
                listOf(letterheadTitle(pack, variant, rival = false), letterheadTitle(pack, variant, rival = true), bodyFamilyFar(pack, variant))
            }
        }
    }

    private enum class Variant(val split: QualitySplit, val title: Shape, val far: Shape) {
        A(QualitySplit.TUNING, title = Shape(dataLines = 10, textLines = 7), far = Shape(dataLines = 3, textLines = 16)),
        B(QualitySplit.HOLDOUT, title = Shape(dataLines = 12, textLines = 5), far = Shape(dataLines = 4, textLines = 18))
    }

    private data class Shape(val dataLines: Int, val textLines: Int)

    private fun letterheadTitle(p: QualityLanguagePack, variant: Variant, rival: Boolean): NameQualityFixture {
        val title = if (variant == Variant.A) p.taxTitle else p.insuranceTitle
        val shortTitle = if (variant == Variant.A) p.taxShortTitle else null
        val rivalLine = if (variant == Variant.A) p.housingTitle else p.bankTitle
        val lines = listOf(p.officialIssuer) +
            letterheadData(p).take(variant.title.dataLines) +
            plainText(p).take(variant.title.textLines) +
            listOfNotNull(title, rivalLine.takeIf { rival }) +
            listOf(if (variant == Variant.A) p.taxBody else p.officialBody, p.officialBody)
        val family = if (rival) "letterhead_title_rival" else "letterhead_title"
        return fixture(p, variant, family, ExpectedName.ConcreteTitle, title, shortTitle, lines)
    }

    private fun bodyFamilyFar(p: QualityLanguagePack, variant: Variant): NameQualityFixture {
        val bodyHeading = if (variant == Variant.A) p.housingTitle else p.bankTitle
        val lines = listOf(p.officialIssuer) +
            letterheadData(p).take(variant.far.dataLines) +
            plainText(p).take(variant.far.textLines) +
            listOf(bodyHeading, p.officialBody)
        return fixture(p, variant, "body_family_far", ExpectedName.Issuer, title = null, shortTitle = null, lines)
    }

    private fun fixture(
        p: QualityLanguagePack, variant: Variant, family: String, expected: ExpectedName,
        title: String?, shortTitle: String?, lines: List<String>
    ): NameQualityFixture {
        val code = p.language.code
        return NameQualityFixture(
            id = "z4_${family}_${variant.name.lowercase()}_$code",
            familyId = "z4_$family",
            split = variant.split,
            language = p.language,
            scenario = null,
            typeKey = "OTHER",
            expectedName = expected,
            title = title,
            issuer = p.officialIssuer,
            forbidden = listOf(
                ForbiddenValue(ForbiddenClass.PERSON, p.person),
                ForbiddenValue(ForbiddenClass.ADDRESS, p.address),
                ForbiddenValue(ForbiddenClass.ACCOUNT, p.account),
                ForbiddenValue(ForbiddenClass.IDENTIFIER, p.invoiceNumber),
                ForbiddenValue(ForbiddenClass.AMOUNT, p.amount)
            ),
            text = lines.joinToString("\n"),
            shortTitle = shortTitle
        )
    }

    /** Letterhead data in the order letters print it: sender block, recipient block, reference block. */
    private fun letterheadData(p: QualityLanguagePack): List<String> = listOf(
        p.address,
        "${p.accountLabel} ${p.account}",
        p.dateLine,
        p.recipientLabel,
        p.person,
        p.address,
        "${p.policyLabel} ${p.invoiceNumber}",
        "${p.totalLabel} ${p.amount}",
        p.dateLine,
        "${p.accountLabel} ${p.account}",
        p.address,
        p.person
    )

    /** Plain lines without letterhead data or a family word, as many as a shape asks for. */
    private fun plainText(p: QualityLanguagePack): List<String> =
        generateSequence { listOf(p.officialIssuer) + p.noteLines }.flatten().take(MAX_TEXT_LINES).toList()

    private const val MAX_TEXT_LINES = 24
}
