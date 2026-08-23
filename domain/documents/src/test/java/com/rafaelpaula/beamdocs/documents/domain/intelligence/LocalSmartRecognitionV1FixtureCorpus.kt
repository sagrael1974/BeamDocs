package com.rafaelpaula.beamdocs.documents.domain.intelligence

internal data class LocalSmartRecognitionFixture(
    val id: String,
    val language: LocalSmartRecognitionFixtureLanguage,
    val expectedType: DocumentType,
    val expectedMinimumStrength: SuggestionStrength,
    val forbiddenHighConfidenceTypes: Set<DocumentType>,
    val expectedSignals: Set<String>,
    /**
     * Sensitive classes represented structurally by this synthetic fixture.
     *
     * Values must remain synthetic and never be replaced with raw or
     * `REDACTED_*` placeholders. The flags make the required privacy review
     * explicit without carrying those values into fixture metadata or reports.
     */
    val piiFlags: Set<LocalSmartRecognitionPiiFlag>,
    val text: String
)

internal enum class LocalSmartRecognitionFixtureLanguage {
    PL,
    DE,
    EN
}

internal enum class LocalSmartRecognitionPiiFlag {
    PERSON,
    ADDRESS,
    EMAIL,
    PHONE,
    GOVERNMENT_ID,
    TAX_IDENTIFIER,
    FINANCIAL_ACCOUNT,
    PAYMENT_CARD,
    POLICY_IDENTIFIER,
    MEDICAL_IDENTIFIER,
    VEHICLE_IDENTIFIER,
    CASE_IDENTIFIER,
    AMOUNT,
    DATE
}

internal object LocalSmartRecognitionV1FixtureCorpus {
    val fixtures: List<LocalSmartRecognitionFixture> =
        invoices() +
            receipts() +
            bankDocuments() +
            insuranceDocuments() +
            officialAndTaxDocuments() +
            medicalDocuments() +
            carDocuments() +
            housingAndContractDocuments() +
            workDocuments() +
            negativeAndAdversarialDocuments()

    fun groupFor(fixture: LocalSmartRecognitionFixture): Group =
        when (fixture.id.substringBefore("_")) {
            "invoice" -> Group.INVOICE
            "receipt" -> Group.RECEIPT
            "bank" -> Group.BANK
            "insurance" -> Group.INSURANCE
            "official" -> Group.OFFICIAL_TAX
            "medical" -> Group.MEDICAL
            "car" -> Group.CAR
            "housing" -> Group.HOUSING_CONTRACT
            "work" -> Group.WORK
            "negative" -> Group.NEGATIVE_OTHER_ADVERSARIAL
            else -> error("Unknown local Smart Recognition fixture group: ${fixture.id}")
        }

    enum class Group {
        INVOICE,
        RECEIPT,
        BANK,
        INSURANCE,
        OFFICIAL_TAX,
        MEDICAL,
        CAR,
        HOUSING_CONTRACT,
        WORK,
        NEGATIVE_OTHER_ADVERSARIAL
    }

    private fun invoices(): List<LocalSmartRecognitionFixture> =
        englishInvoices() + polishInvoices() + germanInvoices()

    private fun englishInvoices(): List<LocalSmartRecognitionFixture> =
        (1..30).map { index ->
            fixture(
                group = "invoice",
                index = index,
                expectedType = DocumentType.INVOICE,
                strength = if (index <= 22) SuggestionStrength.HIGH else SuggestionStrength.MEDIUM,
                signals = setOf("keyword:invoice", "entity:amount", "entity:date", "structure:payment"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.TAX_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Synthetic supplier invoice
                    Invoice no INV-${number(index)}
                    Invoice date 2026-02-${day(index)}
                    VAT test identifier DEMO-TAX-${number(index)}
                    Service bundle for local paperwork processing
                    Total amount EUR ${amount(index)}
                    Payment due within 14 days
                """.trimIndent()
            )
        }

    private fun polishInvoices(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "invoice_pl",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.PL,
                expectedType = DocumentType.INVOICE,
                strength = SuggestionStrength.HIGH,
                signals = setOf("keyword:invoice", "entity:amount", "entity:date", "structure:payment"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.TAX_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Faktura VAT
                    Faktura nr PL-DEMO-${number(index)}
                    Data wystawienia 2026-10-${day(index)}
                    NIP testowy DEMO-NIP-${number(index)}
                    Usługa porządkowania dokumentów lokalnych
                    Kwota do zapłaty PLN ${amount(index)}
                    Termin płatności 14 dni
                """.trimIndent()
            )
        }

    private fun germanInvoices(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "invoice_de",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.DE,
                expectedType = DocumentType.INVOICE,
                strength = SuggestionStrength.HIGH,
                signals = setOf("keyword:invoice", "entity:amount", "entity:date", "structure:payment"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.TAX_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Rechnung
                    Rechnungsnummer DE-DEMO-${number(index)}
                    Rechnungsdatum 2026-11-${day(index)}
                    Umsatzsteuer-ID DEMO-USt-${number(index)}
                    Leistung für lokale Dokumentenorganisation
                    Rechnungsbetrag EUR ${amount(index)}
                    Bitte zahlen Sie innerhalb von 14 Tagen
                """.trimIndent()
            )
        }

    private fun receipts(): List<LocalSmartRecognitionFixture> =
        englishReceipts() + polishReceipts() + germanReceipts()

    private fun englishReceipts(): List<LocalSmartRecognitionFixture> =
        (1..20).map { index ->
            fixture(
                group = "receipt",
                index = index,
                expectedType = DocumentType.RECEIPT,
                strength = if (index <= 14) SuggestionStrength.HIGH else SuggestionStrength.MEDIUM,
                forbidden = setOf(DocumentType.INVOICE),
                signals = setOf("keyword:receipt", "entity:amount", "structure:line_items"),
                piiFlags = setOf(LocalSmartRecognitionPiiFlag.AMOUNT),
                text = """
                    Synthetic market receipt
                    Receipt ${number(index)}
                    Item paper clips ${index + 1}
                    Item folder labels ${index + 2}
                    Total EUR ${smallAmount(index)}
                    Card payment approved
                """.trimIndent()
            )
        }

    private fun polishReceipts(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "receipt_pl",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.PL,
                expectedType = DocumentType.RECEIPT,
                strength = SuggestionStrength.HIGH,
                forbidden = setOf(DocumentType.INVOICE),
                signals = setOf("keyword:receipt", "entity:amount", "structure:line_items"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.TAX_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    PARAGON FISKALNY
                    SKLEP TESTOWY ${number(index)}
                    SprzedaĹĽ opodatkowana
                    NIP DEMO-NIP-${number(index)}
                    P.T.U. A 23%
                    Towar ${index + 1} szt. PLN ${smallAmount(index)}
                    SUMA PLN ${smallAmount(index + 2)}
                    KARTA ${smallAmount(index + 2)}
                    2026-12-${day(index)}
                """.trimIndent()
            )
        }

    private fun germanReceipts(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "receipt_de",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.DE,
                expectedType = DocumentType.RECEIPT,
                strength = SuggestionStrength.HIGH,
                forbidden = setOf(DocumentType.INVOICE),
                signals = setOf("keyword:receipt", "entity:amount", "structure:line_items"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.TAX_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    KASSENBON
                    TESTMARKT ${number(index)}
                    Beleg-Nr. DE-DEMO-${number(index)}
                    USt-IdNr. DEMO-USt-${number(index)}
                    Artikel ${index + 1} x EUR ${smallAmount(index)}
                    SUMME EUR ${smallAmount(index + 2)}
                    Kartenzahlung genehmigt
                    2026-12-${day(index)}
                    ${if (index <= 2) "Rechnung? nein - Kassenbon" else "OCR Zeile: KASSENB0N"}
                """.trimIndent()
            )
        }

    private fun bankDocuments(): List<LocalSmartRecognitionFixture> =
        englishBankDocuments() + polishBankDocuments() + germanBankDocuments()

    private fun englishBankDocuments(): List<LocalSmartRecognitionFixture> =
        (1..20).map { index ->
            fixture(
                group = "bank",
                index = index,
                expectedType = DocumentType.BANK,
                strength = if (index <= 14) SuggestionStrength.HIGH else SuggestionStrength.MEDIUM,
                signals = setOf("keyword:account_statement", "entity:bank_account", "structure:transactions"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.FINANCIAL_ACCOUNT,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Synthetic account statement
                    Statement period 2026-03-01 to 2026-03-31
                    Account ref TEST-BANK-${number(index)}
                    Opening balance EUR ${amount(index + 3)}
                    Transfer summary and card operations
                    Closing balance EUR ${amount(index + 8)}
                """.trimIndent()
            )
        }

    private fun polishBankDocuments(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "bank_pl",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.PL,
                expectedType = DocumentType.BANK,
                strength = SuggestionStrength.HIGH,
                signals = setOf("keyword:bank", "entity:bank_account", "structure:transactions"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.FINANCIAL_ACCOUNT,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    BANK TESTOWY ${number(index)}
                    Wyciąg z konta za okres 2026-09-01 do 2026-09-30
                    Konto testowe DEMO-PL-BANK-${number(index)}
                    IBAN PL${number(index)} TESTOWY
                    Saldo początkowe PLN ${amount(index + 4)}
                    Operacja karta i przelew lokalny
                    Saldo końcowe PLN ${amount(index + 9)}
                """.trimIndent()
            )
        }

    private fun germanBankDocuments(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "bank_de",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.DE,
                expectedType = DocumentType.BANK,
                strength = SuggestionStrength.HIGH,
                signals = setOf("keyword:bank", "entity:bank_account", "structure:transactions"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.FINANCIAL_ACCOUNT,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    TESTBANK ${number(index)}
                    KONTOAUSZUG 2026-09-01 bis 2026-09-30
                    IBAN DE-DEMO-BANK-${number(index)}
                    Umsatzdetails Karte und Überweisung
                    Anfangssaldo EUR ${amount(index + 4)}
                    Endsaldo EUR ${amount(index + 9)}
                """.trimIndent()
            )
        }

    private fun insuranceDocuments(): List<LocalSmartRecognitionFixture> =
        englishInsuranceDocuments() + polishInsuranceDocuments() + germanInsuranceDocuments()

    private fun englishInsuranceDocuments(): List<LocalSmartRecognitionFixture> =
        (1..15).map { index ->
            fixture(
                group = "insurance",
                index = index,
                expectedType = DocumentType.INSURANCE,
                strength = if (index <= 10) SuggestionStrength.HIGH else SuggestionStrength.MEDIUM,
                signals = setOf("keyword:insurance", "keyword:policy", "entity:date"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.POLICY_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Synthetic insurance policy
                    Policy number DEMO-POL-${number(index)}
                    Insurance period from 2026-04-${day(index)} to 2027-04-${day(index)}
                    Covered object household belongings
                    Annual premium EUR ${amount(index + 5)}
                """.trimIndent()
            )
        }

    private fun polishInsuranceDocuments(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "insurance_pl",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.PL,
                expectedType = DocumentType.INSURANCE,
                strength = SuggestionStrength.HIGH,
                signals = setOf("keyword:insurance", "keyword:policy", "entity:date"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.POLICY_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Polisa ubezpieczeniowa
                    Numer polisy DEMO-PL-POL-${number(index)}
                    Okres ubezpieczenia 2026-10-${day(index)} do 2027-10-${day(index)}
                    Przedmiot ochrony: wyposażenie mieszkania testowego
                    Składka roczna PLN ${amount(index + 5)}
                """.trimIndent()
            )
        }

    private fun germanInsuranceDocuments(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "insurance_de",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.DE,
                expectedType = DocumentType.INSURANCE,
                strength = SuggestionStrength.HIGH,
                signals = setOf("keyword:insurance", "keyword:policy", "entity:date"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.POLICY_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Versicherungsschein
                    Versicherungsnummer DEMO-DE-POL-${number(index)}
                    Versicherungszeitraum 2026-10-${day(index)} bis 2027-10-${day(index)}
                    Versicherter Gegenstand: Test-Hausrat
                    Jahresbeitrag EUR ${amount(index + 5)}
                """.trimIndent()
            )
        }

    private fun officialAndTaxDocuments(): List<LocalSmartRecognitionFixture> =
        englishOfficialAndTaxDocuments() + polishOfficialLetters() + germanOfficialLetters()

    private fun englishOfficialAndTaxDocuments(): List<LocalSmartRecognitionFixture> =
        (1..15).map { index ->
            val isTax = index <= 8
            fixture(
                group = "official",
                index = index,
                expectedType = if (isTax) DocumentType.TAX else DocumentType.OFFICIAL_LETTER,
                strength = if (index <= 10) SuggestionStrength.HIGH else SuggestionStrength.MEDIUM,
                signals = if (isTax) {
                    setOf("keyword:tax", "keyword:tax_office", "entity:date")
                } else {
                    setOf("keyword:official_notice", "entity:date", "structure:case_reference")
                },
                piiFlags = if (isTax) {
                    setOf(
                        LocalSmartRecognitionPiiFlag.TAX_IDENTIFIER,
                        LocalSmartRecognitionPiiFlag.AMOUNT,
                        LocalSmartRecognitionPiiFlag.DATE
                    )
                } else {
                    setOf(
                        LocalSmartRecognitionPiiFlag.CASE_IDENTIFIER,
                        LocalSmartRecognitionPiiFlag.DATE
                    )
                },
                text = if (isTax) {
                    """
                        Synthetic tax office notice
                        Tax reference DEMO-TAX-CASE-${number(index)}
                        Assessment year 2025
                        Decision date 2026-05-${day(index)}
                        Amount to settle EUR ${amount(index + 11)}
                    """.trimIndent()
                } else {
                    """
                        Synthetic official letter
                        Case reference DEMO-OFF-${number(index)}
                        Notice date 2026-05-${day(index)}
                        Please respond with the attached form
                        Administrative information only
                    """.trimIndent()
                }
            )
        }

    private fun polishOfficialLetters(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "official_pl",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.PL,
                expectedType = DocumentType.OFFICIAL_LETTER,
                strength = SuggestionStrength.HIGH,
                signals = setOf("keyword:official_notice", "entity:date", "structure:case_reference"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.PERSON,
                    LocalSmartRecognitionPiiFlag.ADDRESS,
                    LocalSmartRecognitionPiiFlag.CASE_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Pełnomocnictwo pocztowe
                    Osoba testowa DEMO-PL-PERSON-${number(index)}
                    Adres korespondencyjny DEMO-PL-ADDRESS-${number(index)}
                    Numer sprawy DEMO-PL-OFF-${number(index)}
                    Data pisma 2026-12-${day(index)}
                    Prosimy o złożenie podpisu na formularzu
                """.trimIndent()
            )
        }

    private fun germanOfficialLetters(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "official_de",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.DE,
                expectedType = DocumentType.OFFICIAL_LETTER,
                strength = SuggestionStrength.HIGH,
                signals = setOf("keyword:official_notice", "entity:date", "structure:case_reference"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.PERSON,
                    LocalSmartRecognitionPiiFlag.ADDRESS,
                    LocalSmartRecognitionPiiFlag.CASE_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Verwarnung mit Anhörung
                    Testperson DEMO-DE-PERSON-${number(index)}
                    Zustelladresse DEMO-DE-ADDRESS-${number(index)}
                    Aktenzeichen DEMO-DE-OFF-${number(index)}
                    Schreiben vom 2026-12-${day(index)}
                    Bitte beantworten Sie den beigefügten Fragebogen
                """.trimIndent()
            )
        }

    private fun medicalDocuments(): List<LocalSmartRecognitionFixture> =
        englishMedicalDocuments() + polishMedicalDocuments() + germanMedicalDocuments()

    private fun englishMedicalDocuments(): List<LocalSmartRecognitionFixture> =
        (1..15).map { index ->
            fixture(
                group = "medical",
                index = index,
                expectedType = DocumentType.MEDICAL,
                strength = if (index <= 10) SuggestionStrength.HIGH else SuggestionStrength.MEDIUM,
                signals = setOf("keyword:medical", "keyword:patient", "entity:date"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.PERSON,
                    LocalSmartRecognitionPiiFlag.MEDICAL_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Synthetic clinic visit summary
                    Patient test record ${number(index)}
                    Visit date 2026-06-${day(index)}
                    Doctor note: routine consultation
                    Follow up recommended if symptoms change
                """.trimIndent()
            )
        }

    private fun polishMedicalDocuments(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "medical_pl",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.PL,
                expectedType = DocumentType.MEDICAL,
                strength = SuggestionStrength.HIGH,
                signals = setOf("keyword:medical", "keyword:patient", "entity:date"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.PERSON,
                    LocalSmartRecognitionPiiFlag.GOVERNMENT_ID,
                    LocalSmartRecognitionPiiFlag.MEDICAL_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.PHONE,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Klinika testowa — karta wizyty
                    Pacjent testowy DEMO-PL-PERSON-${number(index)}
                    PESEL testowy DEMO-PL-GOV-${number(index)}
                    Numer historii choroby DEMO-PL-MED-${number(index)}
                    Data wizyty 2026-11-${day(index)}
                    Lekarz: konsultacja kontrolna
                    Opłata za wizytę PLN ${smallAmount(index)}
                    Telefon do rejestracji DEMO-PL-PHONE-${number(index)}
                """.trimIndent()
            )
        }

    private fun germanMedicalDocuments(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "medical_de",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.DE,
                expectedType = DocumentType.MEDICAL,
                strength = SuggestionStrength.HIGH,
                signals = setOf("keyword:medical", "keyword:patient", "entity:date"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.PERSON,
                    LocalSmartRecognitionPiiFlag.GOVERNMENT_ID,
                    LocalSmartRecognitionPiiFlag.MEDICAL_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.PHONE,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Testpraxis — Besuchsbericht
                    Patient Testperson DEMO-DE-PERSON-${number(index)}
                    Ausweiskennung DEMO-DE-GOV-${number(index)}
                    Patientenakte DEMO-DE-MED-${number(index)}
                    Besuchsdatum 2026-11-${day(index)}
                    Arzt: Routineuntersuchung und Diagnosehinweis
                    Zuzahlung EUR ${smallAmount(index)}
                    Telefon der Praxis DEMO-DE-PHONE-${number(index)}
                """.trimIndent()
            )
        }

    private fun carDocuments(): List<LocalSmartRecognitionFixture> =
        englishCarDocuments() + polishCarDocuments() + germanCarDocuments()

    private fun englishCarDocuments(): List<LocalSmartRecognitionFixture> =
        (1..15).map { index ->
            fixture(
                group = "car",
                index = index,
                expectedType = DocumentType.CAR,
                strength = if (index <= 9) SuggestionStrength.HIGH else SuggestionStrength.MEDIUM,
                signals = setOf("keyword:car", "keyword:service", "entity:amount"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.VEHICLE_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Synthetic car service document
                    Vehicle test registration DEMO-${number(index)}
                    Service date 2026-07-${day(index)}
                    Oil filter and safety inspection
                    Service amount EUR ${amount(index + 2)}
                """.trimIndent()
            )
        }

    private fun polishCarDocuments(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "car_pl",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.PL,
                expectedType = DocumentType.CAR,
                strength = SuggestionStrength.HIGH,
                signals = setOf("keyword:car", "keyword:service", "entity:amount"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.VEHICLE_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Samochodowy dokument serwisowy
                    Numer rejestracyjny pojazdu DEMO-PL-CAR-${number(index)}
                    Data serwisu 2026-07-${day(index)}
                    Wymiana oleju oraz przeglad bezpieczenstwa
                    Kwota uslugi PLN ${amount(index + 2)}
                """.trimIndent()
            )
        }

    private fun germanCarDocuments(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "car_de",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.DE,
                expectedType = DocumentType.CAR,
                strength = SuggestionStrength.HIGH,
                signals = setOf("keyword:car", "keyword:service", "entity:amount"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.VEHICLE_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Auto Servicebericht
                    Fahrzeugkennzeichen DEMO-DE-CAR-${number(index)}
                    Servicetermin 2026-07-${day(index)}
                    Olfilterwechsel und Sicherheitsprufung
                    Servicebetrag EUR ${amount(index + 2)}
                """.trimIndent()
            )
        }

    private fun housingAndContractDocuments(): List<LocalSmartRecognitionFixture> =
        englishHousingAndContractDocuments() + polishHousingFeeDocuments() + germanHousingFeeDocuments()

    private fun englishHousingAndContractDocuments(): List<LocalSmartRecognitionFixture> =
        (1..15).map { index ->
            val isHousing = index <= 8
            fixture(
                group = "housing",
                index = index,
                expectedType = if (isHousing) DocumentType.HOUSING_FEES else DocumentType.CONTRACT,
                strength = if (index <= 10) SuggestionStrength.HIGH else SuggestionStrength.MEDIUM,
                signals = if (isHousing) {
                    setOf("keyword:housing_fees", "entity:amount", "structure:monthly_charges")
                } else {
                    setOf("keyword:contract", "entity:date", "structure:parties")
                },
                piiFlags = setOf(LocalSmartRecognitionPiiFlag.AMOUNT, LocalSmartRecognitionPiiFlag.DATE),
                text = if (isHousing) {
                    """
                        Synthetic housing fee notice
                        Monthly service charges for unit TEST-${number(index)}
                        Cold water advance, maintenance fund, common electricity
                        Billing month 2026-08
                        Total charges EUR ${amount(index + 4)}
                    """.trimIndent()
                } else {
                    """
                        Synthetic service contract
                        Agreement reference DEMO-CON-${number(index)}
                        Contract date 2026-08-${day(index)}
                        Parties confirm local document handling services
                        Monthly fee EUR ${smallAmount(index + 10)}
                    """.trimIndent()
                }
            )
        }

    private fun polishHousingFeeDocuments(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "housing_pl",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.PL,
                expectedType = DocumentType.HOUSING_FEES,
                strength = SuggestionStrength.HIGH,
                signals = setOf("keyword:housing_fees", "entity:amount", "structure:monthly_charges"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.PERSON,
                    LocalSmartRecognitionPiiFlag.ADDRESS,
                    LocalSmartRecognitionPiiFlag.FINANCIAL_ACCOUNT,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Miesięczny wymiar opłat
                    Lokator testowy DEMO-PL-PERSON-${number(index)}
                    Adres lokalu DEMO-PL-ADDRESS-${number(index)}
                    Administracja nalicza opłaty za eksploatację i media
                    Fundusz remontowy oraz zaliczka na wodę
                    Numer rachunku DEMO-PL-ACCOUNT-${number(index)}
                    Termin płatności 2026-12-${day(index)}
                    Ogółem opłaty PLN ${amount(index + 6)}
                """.trimIndent()
            )
        }

    private fun germanHousingFeeDocuments(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "housing_de",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.DE,
                expectedType = DocumentType.HOUSING_FEES,
                strength = SuggestionStrength.HIGH,
                signals = setOf("keyword:housing_fees", "entity:amount", "structure:monthly_charges"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.PERSON,
                    LocalSmartRecognitionPiiFlag.ADDRESS,
                    LocalSmartRecognitionPiiFlag.FINANCIAL_ACCOUNT,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Nebenkostenabrechnung
                    Mietpartei DEMO-DE-PERSON-${number(index)}
                    Wohnadresse DEMO-DE-ADDRESS-${number(index)}
                    Hausgeld und Betriebskosten für die Wohnung
                    Instandhaltungsrücklage sowie Wasservorauszahlung
                    Zahlungskonto DEMO-DE-ACCOUNT-${number(index)}
                    Fällig am 2026-12-${day(index)}
                    Gesamtbetrag EUR ${amount(index + 6)}
                """.trimIndent()
            )
        }

    private fun workDocuments(): List<LocalSmartRecognitionFixture> =
        englishWorkDocuments() + polishWorkDocuments() + germanWorkDocuments()

    private fun englishWorkDocuments(): List<LocalSmartRecognitionFixture> =
        (1..15).map { index ->
            fixture(
                group = "work",
                index = index,
                expectedType = DocumentType.WORK,
                strength = if (index <= 10) SuggestionStrength.HIGH else SuggestionStrength.MEDIUM,
                signals = setOf("keyword:employment", "keyword:employer", "entity:date"),
                piiFlags = setOf(LocalSmartRecognitionPiiFlag.DATE),
                text = """
                    Synthetic employment document
                    Employer test reference DEMO-WORK-${number(index)}
                    Employment confirmation date 2026-09-${day(index)}
                    Workplace and weekly hours summary
                    HR contact through internal portal
                """.trimIndent()
            )
        }

    private fun polishWorkDocuments(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "work_pl",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.PL,
                expectedType = DocumentType.WORK,
                strength = SuggestionStrength.HIGH,
                signals = setOf("keyword:employment", "keyword:employer", "entity:date"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.PERSON,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Potwierdzenie zatrudnienia
                    Pracodawca DEMO-PL-EMPLOYER-${number(index)}
                    Pracownik testowy DEMO-PL-PERSON-${number(index)}
                    Data wystawienia 2026-09-${day(index)}
                    Miejsce pracy oraz tygodniowy wymiar godzin
                    Kontakt z dzialem kadr przez portal wewnetrzny
                """.trimIndent()
            )
        }

    private fun germanWorkDocuments(): List<LocalSmartRecognitionFixture> =
        (1..10).map { index ->
            fixture(
                group = "work_de",
                index = index,
                language = LocalSmartRecognitionFixtureLanguage.DE,
                expectedType = DocumentType.WORK,
                strength = SuggestionStrength.HIGH,
                signals = setOf("keyword:employment", "keyword:employer", "entity:date"),
                piiFlags = setOf(
                    LocalSmartRecognitionPiiFlag.PERSON,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                text = """
                    Beschaftigungsbestatigung
                    Arbeitgeber DEMO-DE-EMPLOYER-${number(index)}
                    Testmitarbeiter DEMO-DE-PERSON-${number(index)}
                    Ausstellungsdatum 2026-09-${day(index)}
                    Arbeitsplatz und wochentliche Arbeitszeit
                    Kontakt mit der Personalabteilung uber das interne Portal
                """.trimIndent()
            )
        }

    private fun negativeAndAdversarialDocuments(): List<LocalSmartRecognitionFixture> =
        listOf(
            adversarial(
                "email_with_iban",
                setOf(DocumentType.BANK),
                setOf(LocalSmartRecognitionPiiFlag.EMAIL, LocalSmartRecognitionPiiFlag.FINANCIAL_ACCOUNT),
                "Email reminder with fake IBAN-like test token DE00TEST00000000000000 but no bank statement."
            ),
            adversarial(
                "contract_with_amount",
                setOf(DocumentType.INVOICE),
                setOf(LocalSmartRecognitionPiiFlag.AMOUNT, LocalSmartRecognitionPiiFlag.DATE),
                "Draft contract mentions fee EUR 120.00 and signature date but it is not an invoice."
            ),
            adversarial(
                "receipt_with_tax_id",
                setOf(DocumentType.INVOICE),
                setOf(LocalSmartRecognitionPiiFlag.TAX_IDENTIFIER),
                "Receipt includes demo tax id DEMO-NIP-000 but remains a point-of-sale receipt."
            ),
            adversarial(
                "transfer_confirmation",
                setOf(DocumentType.BANK),
                setOf(LocalSmartRecognitionPiiFlag.PERSON),
                "Single transfer confirmation with sender and recipient labels but no account statement."
            ),
            adversarial(
                "medical_with_amount",
                setOf(DocumentType.INVOICE),
                setOf(LocalSmartRecognitionPiiFlag.MEDICAL_IDENTIFIER, LocalSmartRecognitionPiiFlag.AMOUNT),
                "Clinic visit note includes copay EUR 20.00 but remains medical documentation."
            ),
            adversarial(
                "pro_forma",
                setOf(DocumentType.INVOICE),
                setOf(LocalSmartRecognitionPiiFlag.AMOUNT),
                "Pro forma offer with amount and invoice-like number but explicitly not a final invoice."
            ),
            adversarial(
                "payment_request_without_invoice",
                setOf(DocumentType.INVOICE),
                setOf(
                    LocalSmartRecognitionPiiFlag.EMAIL,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                "Friendly payment request email with due date and amount but no invoice anchor."
            ),
            adversarial(
                "bank_word_in_letter",
                setOf(DocumentType.BANK),
                emptySet(),
                "Official letter says payment can be made by bank transfer but is not a bank document."
            ),
            adversarial(
                "insurance_word_in_ad",
                setOf(DocumentType.INSURANCE),
                emptySet(),
                "Marketing leaflet mentions insurance savings but has no policy or claim."
            ),
            adversarial(
                "tax_word_in_note",
                setOf(DocumentType.TAX),
                emptySet(),
                "Personal checklist says ask accountant about tax documents next month."
            ),
            adversarial(
                "person_address_date",
                setOf(DocumentType.OFFICIAL_LETTER, DocumentType.MEDICAL),
                setOf(
                    LocalSmartRecognitionPiiFlag.PERSON,
                    LocalSmartRecognitionPiiFlag.ADDRESS,
                    LocalSmartRecognitionPiiFlag.DATE
                ),
                "Privacy drill record DEMO-PERSON-021; location DEMO-ADDRESS-021; reference day 2026-06-21."
            ),
            adversarial(
                "government_identifier",
                setOf(DocumentType.MEDICAL, DocumentType.OFFICIAL_LETTER),
                setOf(LocalSmartRecognitionPiiFlag.GOVERNMENT_ID),
                "Privacy drill record contains synthetic government token DEMO-GOV-022 without a document header."
            ),
            adversarial(
                "payment_card",
                setOf(DocumentType.BANK, DocumentType.RECEIPT),
                setOf(LocalSmartRecognitionPiiFlag.PAYMENT_CARD),
                "Privacy drill record contains synthetic card token DEMO-CARD-023 without a payment confirmation."
            ),
            adversarial(
                "vehicle_identifier",
                setOf(DocumentType.CAR),
                setOf(LocalSmartRecognitionPiiFlag.VEHICLE_IDENTIFIER),
                "Privacy drill record contains synthetic vehicle token DEMO-VEHICLE-024 without a service header."
            ),
            adversarial(
                "policy_identifier",
                setOf(DocumentType.INSURANCE),
                setOf(LocalSmartRecognitionPiiFlag.POLICY_IDENTIFIER),
                "Privacy drill record contains synthetic coverage token DEMO-POLICY-025 without a policy header."
            ),
            adversarial(
                "medical_identifier",
                setOf(DocumentType.MEDICAL),
                setOf(LocalSmartRecognitionPiiFlag.MEDICAL_IDENTIFIER),
                "Privacy drill record contains synthetic care token DEMO-MEDICAL-026 without a clinic context."
            ),
            adversarial(
                "case_identifier",
                setOf(DocumentType.OFFICIAL_LETTER, DocumentType.TAX),
                setOf(LocalSmartRecognitionPiiFlag.CASE_IDENTIFIER),
                "Privacy drill record contains synthetic case token DEMO-CASE-027 without an authority header."
            ),
            adversarial(
                "phone_number",
                setOf(DocumentType.MEDICAL, DocumentType.WORK),
                setOf(LocalSmartRecognitionPiiFlag.PHONE),
                "Privacy drill record contains synthetic phone token DEMO-PHONE-028 without a document context."
            ),
            adversarial(
                "financial_account",
                setOf(DocumentType.BANK),
                setOf(LocalSmartRecognitionPiiFlag.FINANCIAL_ACCOUNT),
                "Privacy drill record contains synthetic account token DEMO-ACCOUNT-029 without a statement context."
            ),
            adversarial(
                "tax_identifier",
                setOf(DocumentType.INVOICE, DocumentType.TAX),
                setOf(LocalSmartRecognitionPiiFlag.TAX_IDENTIFIER),
                "Privacy drill record contains synthetic fiscal token DEMO-FISCAL-030 without billing context."
            )
        ) + (11..25).map { index ->
            fixture(
                group = "negative",
                index = index,
                expectedType = DocumentType.OTHER,
                strength = SuggestionStrength.LOW,
                forbidden = setOf(DocumentType.INVOICE, DocumentType.BANK, DocumentType.TAX),
                signals = setOf("negative:generic_note"),
                piiFlags = emptySet(),
                text = """
                    Synthetic general note
                    Reminder ${number(index)} about organizing local papers
                    No document header, no issuer, no formal amount table
                    This fixture should abstain from a strong type
                """.trimIndent()
            )
        }

    private fun adversarial(
        name: String,
        forbidden: Set<DocumentType>,
        piiFlags: Set<LocalSmartRecognitionPiiFlag>,
        text: String
    ): LocalSmartRecognitionFixture =
        LocalSmartRecognitionFixture(
            id = "negative_$name",
            language = LocalSmartRecognitionFixtureLanguage.EN,
            expectedType = DocumentType.OTHER,
            expectedMinimumStrength = SuggestionStrength.LOW,
            forbiddenHighConfidenceTypes = forbidden,
            expectedSignals = setOf("negative:adversarial"),
            piiFlags = piiFlags,
            text = text
        )

    private fun fixture(
        group: String,
        index: Int,
        language: LocalSmartRecognitionFixtureLanguage = LocalSmartRecognitionFixtureLanguage.EN,
        expectedType: DocumentType,
        strength: SuggestionStrength,
        signals: Set<String>,
        piiFlags: Set<LocalSmartRecognitionPiiFlag>,
        text: String,
        forbidden: Set<DocumentType> = emptySet()
    ): LocalSmartRecognitionFixture =
        LocalSmartRecognitionFixture(
            id = "${group}_${number(index)}",
            language = language,
            expectedType = expectedType,
            expectedMinimumStrength = strength,
            forbiddenHighConfidenceTypes = forbidden,
            expectedSignals = signals,
            piiFlags = piiFlags,
            text = text
        )

    private fun number(index: Int): String = index.toString().padStart(3, '0')

    private fun day(index: Int): String =
        ((index - 1) % 28 + 1).toString().padStart(2, '0')

    private fun amount(index: Int): String = "${100 + index * 7}.00"

    private fun smallAmount(index: Int): String = "${10 + index}.50"
}
