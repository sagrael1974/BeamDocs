package com.rafaelpaula.beamdocs.testutils.common.quality

/**
 * Invented folder libraries per language and the folder decision each must produce under the
 * plan: existing folders may be suggested for all 11 folderable categories, a new folder only for
 * invoice, receipt, contract, tax, note, medical and bank; ambiguity picks nothing and proposes no
 * duplicate; a memory conflict names no winner; a deleted memory target is never returned.
 */
object FolderQualityCorpus {

    private data class FolderNames(
        val invoices: String,
        val insurance: String,
        val home: String,
        val projects: String,
        val holidays: String,
        val foreignInvoices: String
    )

    private val names: Map<QualityLanguage, FolderNames> = mapOf(
        QualityLanguage.EN to FolderNames("Invoices", "Insurance", "Home", "Projects", "Holidays", "Faktury"),
        QualityLanguage.PL to FolderNames("Faktury", "Ubezpieczenia", "Dom", "Projekty", "Wakacje", "Invoices"),
        QualityLanguage.DE to FolderNames("Rechnungen", "Versicherungen", "Zuhause", "Projekte", "Urlaub", "Invoices"),
        QualityLanguage.ES to FolderNames("Facturas", "Seguros", "Casa", "Proyectos", "Vacaciones", "Invoices"),
        QualityLanguage.FR to FolderNames("Factures", "Assurances", "Maison", "Projets", "Vacances", "Invoices"),
        QualityLanguage.IT to FolderNames("Fatture", "Assicurazioni", "Casa", "Progetti", "Vacanze", "Invoices"),
        QualityLanguage.PT to FolderNames("Faturas", "Seguros", "Casa", "Projetos", "Férias", "Invoices"),
        QualityLanguage.NL to FolderNames("Facturen", "Verzekeringen", "Thuis", "Projecten", "Vakantie", "Invoices")
    )

    val contract: List<FolderQualityFixture> by lazy {
        QualityLanguage.entries.flatMap { language -> fixtures(language, names.getValue(language)) }
    }

    private fun fixtures(language: QualityLanguage, n: FolderNames): List<FolderQualityFixture> = listOf(
        fixture(
            language, "empty_invoice", "invoice",
            FolderLibrary(FolderLibraryKind.EMPTY, emptyList()),
            ExpectedFolder.ProposedCategory("invoice")
        ),
        fixture(
            language, "empty_insurance", "insurance",
            FolderLibrary(FolderLibraryKind.EMPTY, emptyList()),
            ExpectedFolder.None
        ),
        fixture(
            language, "one_alias_invoice", "invoice",
            FolderLibrary(
                FolderLibraryKind.ONE_ALIAS,
                listOf(QualityFolder(1, n.invoices), QualityFolder(2, n.holidays))
            ),
            ExpectedFolder.ExistingFolder(1)
        ),
        fixture(
            language, "one_alias_insurance", "insurance",
            FolderLibrary(
                FolderLibraryKind.ONE_ALIAS,
                listOf(QualityFolder(1, n.holidays), QualityFolder(2, n.insurance))
            ),
            ExpectedFolder.ExistingFolder(2)
        ),
        fixture(
            language, "several_aliases_invoice", "invoice",
            FolderLibrary(
                FolderLibraryKind.SEVERAL_ALIASES,
                listOf(QualityFolder(1, n.invoices), QualityFolder(2, n.foreignInvoices))
            ),
            ExpectedFolder.Ambiguous
        ),
        fixture(
            language, "other_language_invoice", "invoice",
            FolderLibrary(
                FolderLibraryKind.OTHER_LANGUAGE,
                listOf(QualityFolder(1, n.holidays), QualityFolder(2, n.foreignInvoices))
            ),
            ExpectedFolder.ExistingFolder(2)
        ),
        fixture(
            language, "user_preference_invoice", "invoice",
            FolderLibrary(
                FolderLibraryKind.USER_PREFERENCE,
                listOf(QualityFolder(1, n.invoices), QualityFolder(2, n.home)),
                categoryPreference = mapOf("invoice" to 2L)
            ),
            ExpectedFolder.ExistingFolder(2)
        ),
        fixture(
            language, "correction_conflict_invoice", "invoice",
            FolderLibrary(
                FolderLibraryKind.CORRECTION_CONFLICT,
                listOf(QualityFolder(1, n.home), QualityFolder(2, n.projects), QualityFolder(3, n.invoices)),
                memory = QualityMemoryState.Conflict(listOf(1L, 2L))
            ),
            ExpectedFolder.ExistingFolder(3)
        ),
        fixture(
            language, "missing_target_receipt", "receipt",
            FolderLibrary(
                FolderLibraryKind.MISSING_TARGET,
                listOf(QualityFolder(1, n.holidays)),
                memory = QualityMemoryState.MissingTarget(9L)
            ),
            ExpectedFolder.ProposedCategory("receipt")
        )
    )

    private fun fixture(
        language: QualityLanguage,
        familyId: String,
        categoryKey: String,
        library: FolderLibrary,
        expected: ExpectedFolder
    ): FolderQualityFixture = FolderQualityFixture(
        id = "folder_${language.code}_$familyId",
        familyId = "folder_$familyId",
        split = QualitySplit.CONTRACT,
        language = language,
        categoryKey = categoryKey,
        highConfidence = true,
        library = library,
        expected = expected
    )

    /** Every rotation and the reversal of [folders]; a decision must not depend on list order. */
    fun permutations(folders: List<QualityFolder>): List<List<QualityFolder>> {
        if (folders.size < 2) return emptyList()
        val rotations = (1 until folders.size).map { shift -> folders.drop(shift) + folders.take(shift) }
        return (rotations + listOf(folders.reversed())).distinct().filter { it != folders }
    }
}
