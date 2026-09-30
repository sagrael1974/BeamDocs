package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.EvidenceItem
import com.rafaelpaula.beamdocs.documents.domain.intelligence.EvidenceType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import javax.inject.Inject

class DocumentTypeClassifier @Inject constructor() {
    
    companion object {
        private const val MIN_CLASSIFICATION_SCORE = 3.0f
        private const val FISCAL_RECEIPT_CONTEXT_BONUS = 3.0f

        private val IGNORED_PHRASES = listOf(
            "dane posiadacza", "adres zamieszkania", "data urodzenia",
            "postanowienia", "oswiadczam", "dane pacjenta", "adres pacjenta"
        )
        private val GENERIC_PAYMENT_BANK_RULES = setOf("bank", "konto", "iban", "swift")
        private val PAYMENT_BANK_SECTION_HINTS = listOf(
            "bankverbindung",
            "iban",
            "swift",
            "bic",
            "blz",
            "konto",
            "kreditinstitut",
            "bundesbank",
            "zahlungsempfanger",
            "bitte zahlen",
            "rechnungsbetrag"
        )

        private val WEIGHTED_RULES = listOf(
            // Invoices
            WeightedRule(DocumentType.INVOICE, EvidenceType.PHRASE, "faktura vat", 4.0f, "Direct invoice mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.KEYWORD, "faktura", 2.0f, "Invoice mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.KEYWORD, "invoice", 2.0f, "English invoice mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.KEYWORD, "rechnung", 2.0f, "German invoice mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.KEYWORD, "rechnungsnummer", 3.0f, "German invoice number mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.KEYWORD, "rechnungsdatum", 4.0f, "German invoice date mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.KEYWORD, "rechnungsbetrag", 4.0f, "German invoice amount mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.PHRASE, "bitte zahlen", 2.0f, "German invoice payment request"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.PHRASE, "invoice no", 3.0f, "English invoice number mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.PHRASE, "rechnung nr", 3.0f, "German invoice number mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.PHRASE, "facture n", 3.0f, "French invoice number mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.PHRASE, "factura n", 3.0f, "Spanish invoice number mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.PHRASE, "fattura n", 3.0f, "Italian invoice number mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.PHRASE, "fatura n", 3.0f, "Portuguese invoice number mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.PHRASE, "factuur nr", 3.0f, "Dutch invoice number mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.KEYWORD, "facture", 3.0f, "French invoice mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.KEYWORD, "factura", 3.0f, "Spanish invoice mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.KEYWORD, "fattura", 3.0f, "Italian invoice mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.KEYWORD, "fatura", 3.0f, "Portuguese invoice mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.KEYWORD, "factuur", 3.0f, "Dutch invoice mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.PHRASE, "partita iva", 3.0f, "Italian VAT mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.PHRASE, "dowod wplaty", 4.0f, "Polish payment proof"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.PHRASE, "wplata na wezwanie", 4.0f, "Polish payment notice"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.ISSUER_MATCH, "zarzad komunikacji miejskiej", 5.0f, "Public transport payment issuer"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.KEYWORD, "nip", 3.0f, "Polish tax ID"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.KEYWORD, "tax id", 3.0f, "Tax ID mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.KEYWORD, "vat", 2.0f, "VAT mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.KEYWORD, "tva", 2.0f, "French VAT mention"),
            WeightedRule(DocumentType.INVOICE, EvidenceType.KEYWORD, "btw", 2.0f, "Dutch VAT mention"),

            // Receipts
            WeightedRule(DocumentType.RECEIPT, EvidenceType.KEYWORD, "paragon", 4.0f, "Direct receipt mention"),
            WeightedRule(DocumentType.RECEIPT, EvidenceType.KEYWORD, "receipt", 4.0f, "English receipt mention"),
            WeightedRule(DocumentType.RECEIPT, EvidenceType.KEYWORD, "quittung", 4.0f, "German receipt mention"),
            WeightedRule(DocumentType.RECEIPT, EvidenceType.KEYWORD, "kassenbon", 4.0f, "German cash receipt mention"),
            WeightedRule(DocumentType.RECEIPT, EvidenceType.KEYWORD, "ticket", 4.0f, "French receipt mention"),
            WeightedRule(DocumentType.RECEIPT, EvidenceType.KEYWORD, "recibo", 4.0f, "Spanish/Portuguese receipt mention"),
            WeightedRule(DocumentType.RECEIPT, EvidenceType.KEYWORD, "ricevuta", 4.0f, "Italian receipt mention"),
            WeightedRule(DocumentType.RECEIPT, EvidenceType.KEYWORD, "bonnetje", 4.0f, "Dutch receipt mention"),
            WeightedRule(DocumentType.RECEIPT, EvidenceType.KEYWORD, "kassabon", 4.0f, "Dutch cash receipt mention"),
            WeightedRule(DocumentType.RECEIPT, EvidenceType.KEYWORD, "rachunek", 1.0f, "Generic bill mention"),
            WeightedRule(DocumentType.RECEIPT, EvidenceType.KEYWORD, "suma", 1.0f, "Total mention"),
            WeightedRule(DocumentType.RECEIPT, EvidenceType.KEYWORD, "summe", 1.0f, "German total mention"),
            WeightedRule(DocumentType.RECEIPT, EvidenceType.KEYWORD, "gesamt", 1.0f, "German total mention"),
            WeightedRule(DocumentType.RECEIPT, EvidenceType.KEYWORD, "total", 1.0f, "Total mention"),
            WeightedRule(DocumentType.RECEIPT, EvidenceType.KEYWORD, "do zaplaty", 2.0f, "Payment due mention"),
            WeightedRule(DocumentType.RECEIPT, EvidenceType.KEYWORD, "beleg", 1.0f, "German receipt mention"),

            // Medical
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "eskierowanie", 6.0f, "Polish e-referral mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "skierowanie", 5.0f, "Polish referral mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.PHRASE, "pracownia diagnostyczna", 5.0f, "Diagnostic lab referral"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.PHRASE, "pracowni diagnostycznej", 5.0f, "Diagnostic lab referral"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.PHRASE, "pracownia tomografii komputerowej", 6.0f, "CT lab referral"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.PHRASE, "tomografii komputerowej", 5.0f, "CT scan mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "diagnostycznej", 3.0f, "Diagnostic facility mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "gabinet", 2.0f, "Medical practice mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "klinika", 3.0f, "Clinic mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "otolaryngologiczny", 5.0f, "ENT practice mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.PHRASE, "karta wizyty", 5.0f, "Visit card mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.ISSUER_MATCH, "panda med", 8.0f, "Specific medical entity"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "pacjent", 2.0f, "Patient mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "lekarz", 3.0f, "Doctor mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "przychodnia", 3.0f, "Clinic mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "szpital", 3.0f, "Hospital mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "badanie", 2.0f, "Examination mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "rozpoznanie", 2.0f, "Diagnosis mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "patient", 2.0f, "English patient mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "doctor", 3.0f, "English doctor mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "clinic", 3.0f, "English clinic mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "diagnosis", 2.0f, "English diagnosis mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "arzt", 3.0f, "German doctor mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "praxis", 3.0f, "German clinic mention"),
            WeightedRule(DocumentType.MEDICAL, EvidenceType.KEYWORD, "diagnose", 2.0f, "German diagnosis mention"),

            // Bank
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "dyspozycja wkladow", 6.0f, "Bank disposition mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "account statement", 5.0f, "English bank statement mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "kundendaten mit auslandsbezug", 5.0f, "German foreign-data bank letter"),
            WeightedRule(DocumentType.BANK, EvidenceType.REGEX, "rachunk.*bankow", 4.0f, "Bank account mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.ISSUER_MATCH, "bnp paribas", 8.0f, "Specific bank entity"),
            WeightedRule(DocumentType.BANK, EvidenceType.ISSUER_MATCH, "ing-diba", 8.0f, "Specific bank entity"),
            WeightedRule(DocumentType.BANK, EvidenceType.ISSUER_MATCH, "ing-dibo", 8.0f, "Specific bank entity OCR variant"),
            WeightedRule(DocumentType.BANK, EvidenceType.ISSUER_MATCH, "ing-di8o", 8.0f, "Specific bank entity OCR confusion variant"),
            WeightedRule(DocumentType.BANK, EvidenceType.KEYWORD, "bank", 2.0f, "Bank mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.KEYWORD, "konto", 2.0f, "Account mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.KEYWORD, "kontoauszug", 5.0f, "German bank statement mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.KEYWORD, "umsatzdetails", 5.0f, "German transaction details mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.KEYWORD, "uberweisung", 4.0f, "German transfer mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "releve de compte", 5.0f, "French bank statement mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "extracto bancario", 5.0f, "Spanish bank statement mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "estratto conto", 5.0f, "Italian bank statement mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "extrato bancario", 5.0f, "Portuguese bank statement mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "rekeningafschrift", 5.0f, "Dutch bank statement mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "wyciag z rachunku", 5.0f, "Polish bank statement mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "extracto de cuenta", 5.0f, "Spanish bank statement mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "extrato de conta", 5.0f, "Portuguese bank statement mention"),
            // Transfer confirmations: whole phrases only, since a bare transfer word is an invoice's payment method.
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "transfer confirmation", 4.0f, "English transfer confirmation"),
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "potwierdzenie przelewu", 4.0f, "Polish transfer confirmation"),
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "justificante de transferencia", 4.0f, "Spanish transfer confirmation"),
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "confirmation de virement", 4.0f, "French transfer confirmation"),
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "conferma di bonifico", 4.0f, "Italian transfer confirmation"),
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "comprovativo de transferencia", 4.0f, "Portuguese transfer confirmation"),
            WeightedRule(DocumentType.BANK, EvidenceType.PHRASE, "bevestiging overboeking", 4.0f, "Dutch transfer confirmation"),
            WeightedRule(DocumentType.BANK, EvidenceType.KEYWORD, "banque", 2.0f, "French bank mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.KEYWORD, "banco", 2.0f, "Spanish/Portuguese/Italian bank mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.KEYWORD, "statement", 2.0f, "Statement mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.KEYWORD, "account", 2.0f, "Account mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.KEYWORD, "iban", 3.0f, "IBAN mention"),
            WeightedRule(DocumentType.BANK, EvidenceType.KEYWORD, "swift", 2.0f, "SWIFT mention"),

            // Housing Fees
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.PHRASE, "miesieczny wymiar oplat", 7.0f, "Housing fees statement"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.ISSUER_MATCH, "biuro obslugi nieruchomosci", 6.0f, "Housing service mention"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.ISSUER_MATCH, "administraca domow", 7.0f, "Housing administration OCR variant"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.ISSUER_MATCH, "administracja domow", 7.0f, "Housing administration issuer"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.ISSUER_MATCH, "zarzad budynkow komunalnych", 7.0f, "Municipal building manager"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.PHRASE, "rozliczenie zuzycia mediow", 7.0f, "Housing media settlement"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.PHRASE, "oplat zaliczkowych", 6.0f, "Housing advance-fee settlement"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.PHRASE, "zawiadomienie o wysokosci oplat", 6.0f, "Fee notice mention"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.PHRASE, "wymiarze oplat", 7.0f, "Fee assessment notice"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.PHRASE, "eksploatacja i media", 6.0f, "Housing operating and media fees"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.PHRASE, "ogolem oplaty", 5.0f, "Total housing fees"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.PHRASE, "zimna woda", 4.0f, "Cold water housing fee"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.PHRASE, "odpady komunalne", 4.0f, "Municipal waste fee"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.KEYWORD, "zaliczka", 2.0f, "Housing advance fee"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.KEYWORD, "wspolnota", 5.0f, "Housing community mention"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.KEYWORD, "fundusz remontowy", 4.0f, "Renovation fund mention"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.KEYWORD, "czynsz", 3.0f, "Rent mention"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.KEYWORD, "nebenkosten", 5.0f, "German housing fees mention"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.KEYWORD, "hausgeld", 5.0f, "German housing fees mention"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.KEYWORD, "betriebskosten", 4.0f, "German operating costs mention"),
            WeightedRule(DocumentType.HOUSING_FEES, EvidenceType.KEYWORD, "miete", 2.0f, "German rent mention"),

            // Contracts
            WeightedRule(DocumentType.CONTRACT, EvidenceType.KEYWORD, "umowa", 4.0f, "Polish contract mention"),
            WeightedRule(DocumentType.CONTRACT, EvidenceType.KEYWORD, "contract", 4.0f, "English contract mention"),
            WeightedRule(DocumentType.CONTRACT, EvidenceType.KEYWORD, "agreement", 4.0f, "English agreement mention"),
            WeightedRule(DocumentType.CONTRACT, EvidenceType.KEYWORD, "vertrag", 4.0f, "German contract mention"),

            // Official letters / forms
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.PHRASE, "pelnomocnictwo pocztowe", 7.0f, "Postal authorization form"),
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.REGEX, "pelno?n?mocn\\w*\\s+poczt\\w*", 7.0f, "Noisy postal authorization form"),
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.KEYWORD, "pelnomocnictwo", 5.0f, "Polish authorization mention"),
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.KEYWORD, "upowaznienie", 4.0f, "Polish authorization mention"),
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.ISSUER_MATCH, "big infomonitor", 8.0f, "Debt registry issuer"),
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.PHRASE, "rejestru dluznikow big", 7.0f, "Debt registry notice"),
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.PHRASE, "powiadomienie o wpisaniu", 6.0f, "Debt registry notification"),
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.PHRASE, "dane wierzyciela", 2.0f, "Creditor section"),
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.KEYWORD, "wniosek", 2.0f, "Polish form/application mention"),
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.PHRASE, "verwarnung mit anhorung", 7.0f, "German warning hearing notice"),
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.KEYWORD, "verwarnung", 5.0f, "German warning notice"),
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.KEYWORD, "zahlungsaufforderung", 6.0f, "German payment notice"),
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.KEYWORD, "tatvorwurf", 4.0f, "German violation allegation"),
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.KEYWORD, "kontrollentgelt", 4.0f, "German parking control charge"),
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.KEYWORD, "vertragsstrafe", 4.0f, "German contractual penalty"),
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.KEYWORD, "bussgeldstelle", 5.0f, "German fine authority"),
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.KEYWORD, "bußgeldstelle", 5.0f, "German fine authority"),
            WeightedRule(DocumentType.OFFICIAL_LETTER, EvidenceType.KEYWORD, "ordnungswidrigkeit", 4.0f, "German administrative offence"),

            // Insurance
            WeightedRule(DocumentType.INSURANCE, EvidenceType.ISSUER_MATCH, "interrisk", 8.0f, "Specific insurance issuer"),
            WeightedRule(DocumentType.INSURANCE, EvidenceType.PHRASE, "bezpieczny dom", 5.0f, "Home insurance product"),
            WeightedRule(DocumentType.INSURANCE, EvidenceType.KEYWORD, "ubezpieczenie", 4.0f, "Insurance mention"),
            WeightedRule(DocumentType.INSURANCE, EvidenceType.KEYWORD, "polisa", 4.0f, "Policy mention"),
            WeightedRule(DocumentType.INSURANCE, EvidenceType.KEYWORD, "insurance", 4.0f, "English insurance mention"),
            WeightedRule(DocumentType.INSURANCE, EvidenceType.KEYWORD, "policy", 4.0f, "English policy mention"),
            WeightedRule(DocumentType.INSURANCE, EvidenceType.KEYWORD, "claim", 2.0f, "English claim mention"),
            WeightedRule(DocumentType.INSURANCE, EvidenceType.KEYWORD, "versicherung", 4.0f, "German insurance mention"),
            WeightedRule(DocumentType.INSURANCE, EvidenceType.KEYWORD, "versicherungsnummer", 3.0f, "German insurance number mention"),
            WeightedRule(DocumentType.INSURANCE, EvidenceType.KEYWORD, "assurance", 4.0f, "French insurance mention"),
            WeightedRule(DocumentType.INSURANCE, EvidenceType.KEYWORD, "seguro", 4.0f, "Spanish/Portuguese insurance mention"),
            WeightedRule(DocumentType.INSURANCE, EvidenceType.KEYWORD, "assicurazione", 4.0f, "Italian insurance mention"),
            WeightedRule(DocumentType.INSURANCE, EvidenceType.KEYWORD, "verzekering", 4.0f, "Dutch insurance mention"),

            // Tax
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "urzad skarbowy", 5.0f, "Tax office mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "steuer", 3.0f, "German tax mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "finanzamt", 5.0f, "German tax office mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "steuerbescheid", 5.0f, "German tax assessment mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "podatek", 3.0f, "Polish tax mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.PHRASE, "tax office", 5.0f, "English tax office mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.PHRASE, "income tax", 4.0f, "English income tax mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.PHRASE, "fatca crs", 8.0f, "FATCA CRS tax self-certification"),
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "fatca", 5.0f, "FATCA tax compliance mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "crs", 4.0f, "CRS tax compliance mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "self-certification", 5.0f, "Tax self-certification mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "tax", 3.0f, "English tax mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.PHRASE, "centre des impots", 5.0f, "French tax office mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "impots", 3.0f, "French tax mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "hacienda", 5.0f, "Spanish tax office mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "impuesto", 3.0f, "Spanish tax mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.PHRASE, "agenzia entrate", 5.0f, "Italian tax office mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "imposta", 3.0f, "Italian tax mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.PHRASE, "autoridade tributaria", 5.0f, "Portuguese tax office mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "imposto", 3.0f, "Portuguese tax mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "belastingdienst", 5.0f, "Dutch tax office mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "belasting", 3.0f, "Dutch tax mention"),
            // Property tax by name: the subject of a municipal tax decision, where one generic tax word is all the title has.
            WeightedRule(DocumentType.TAX, EvidenceType.PHRASE, "property tax", 6.0f, "English property tax mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.PHRASE, "podatku od nieruchomosci", 6.0f, "Polish property tax mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.PHRASE, "podatek od nieruchomosci", 6.0f, "Polish property tax mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.PHRASE, "wymiaru podatku", 3.0f, "Polish tax assessment mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "grundsteuer", 6.0f, "German property tax mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.PHRASE, "impuesto de bienes inmuebles", 6.0f, "Spanish property tax mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.PHRASE, "impuesto sobre bienes inmuebles", 6.0f, "Spanish property tax mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.PHRASE, "taxe fonciere", 6.0f, "French property tax mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.PHRASE, "imposta municipale", 6.0f, "Italian property tax mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.PHRASE, "imposto municipal sobre imoveis", 6.0f, "Portuguese property tax mention"),
            WeightedRule(DocumentType.TAX, EvidenceType.KEYWORD, "onroerendezaakbelasting", 6.0f, "Dutch property tax mention"),
            
            // Note
            WeightedRule(DocumentType.NOTE, EvidenceType.KEYWORD, "notatka", 4.0f, "Polish note mention"),
            WeightedRule(DocumentType.NOTE, EvidenceType.KEYWORD, "note", 2.0f, "English note mention"),
            
            // Car
            WeightedRule(DocumentType.CAR, EvidenceType.KEYWORD, "samochod", 3.0f, "Car mention"),
            WeightedRule(DocumentType.CAR, EvidenceType.KEYWORD, "auto", 2.0f, "Auto mention"),
            
            // Work
            WeightedRule(DocumentType.WORK, EvidenceType.KEYWORD, "zatrudnienie", 4.0f, "Employment mention"),
            WeightedRule(DocumentType.WORK, EvidenceType.KEYWORD, "pracodawca", 3.0f, "Employer mention"),
            WeightedRule(DocumentType.WORK, EvidenceType.KEYWORD, "vermittlungsvorschlag", 6.0f, "German job proposal mention"),
            WeightedRule(DocumentType.WORK, EvidenceType.PHRASE, "agentur fur arbeit", 6.0f, "German employment agency issuer"),
            WeightedRule(DocumentType.WORK, EvidenceType.PHRASE, "agentur fuer arbeit", 6.0f, "German employment agency issuer"),
            WeightedRule(DocumentType.WORK, EvidenceType.KEYWORD, "stellenangebot", 4.0f, "German job offer mention"),
            WeightedRule(DocumentType.WORK, EvidenceType.KEYWORD, "arbeitgeber", 3.0f, "German employer mention"),
            WeightedRule(DocumentType.WORK, EvidenceType.KEYWORD, "arbeitsplatz", 3.0f, "German workplace mention")
        )
    }

    private data class WeightedRule(
        val documentType: DocumentType,
        val evidenceType: EvidenceType,
        val pattern: String,
        val weight: Float,
        val reason: String
    )

    data class ClassificationResult(
        val type: DocumentType,
        val confidence: Float,
        val score: Float = 0f,
        val secondBestType: DocumentType? = null,
        val secondBestScore: Float = 0f,
        val evidence: List<EvidenceItem> = emptyList()
    ) {
        fun evidenceSummary(limit: Int = 8): String =
            evidence.take(limit).joinToString { item ->
                val typeName = item.documentType?.name ?: "IGNORED"
                "$typeName:${item.evidenceType}:${item.text}:${item.weight}"
            }
    }

    fun classify(text: OcrDocumentText): ClassificationResult {
        val scores = mutableMapOf<DocumentType, Float>()
        val evidence = mutableListOf<EvidenceItem>()
        
        val lines = text.normalizedLines
        val lineCount = lines.size
        
        lines.forEachIndexed { index, line ->
            val positionWeight = if (index < lineCount * 0.25) 1.5f else 1.0f
            var ignoredLine = false
            
            // Check ignored phrases first
            IGNORED_PHRASES.forEach { phrase ->
                if (line.contains(phrase)) {
                    ignoredLine = true
                    evidence.add(EvidenceItem(
                        documentType = null,
                        evidenceType = EvidenceType.IGNORED,
                        text = phrase,
                        weight = 0f,
                        reason = "Noise section"
                    ))
                }
            }
            if (ignoredLine) return@forEachIndexed

            // Check weighted rules
            WEIGHTED_RULES.forEach { rule ->
                val isMatch = when (rule.evidenceType) {
                    EvidenceType.REGEX -> Regex(rule.pattern).containsMatchIn(line)
                    else -> line.contains(rule.pattern)
                }

                if (isMatch && !isPaymentBankNoise(rule, line, text.matchingReady)) {
                    val finalWeight = rule.weight * positionWeight
                    scores[rule.documentType] = (scores[rule.documentType] ?: 0f) + finalWeight
                    evidence.add(EvidenceItem(
                        documentType = rule.documentType,
                        evidenceType = rule.evidenceType,
                        text = rule.pattern,
                        weight = finalWeight,
                        reason = rule.reason
                    ))
                }
            }
        }

        if (ReceiptQualityGuards.hasStrongReceiptContext(text)) {
            scores.remove(DocumentType.OFFICIAL_LETTER)
            if (ReceiptQualityGuards.hasFiscalReceiptPhrase(text)) {
                scores[DocumentType.RECEIPT] = (scores[DocumentType.RECEIPT] ?: 0f) + FISCAL_RECEIPT_CONTEXT_BONUS
                evidence.add(EvidenceItem(
                    documentType = DocumentType.RECEIPT,
                    evidenceType = EvidenceType.PHRASE,
                    text = ReceiptQualityGuards.FISCAL_RECEIPT_CONTEXT_EVIDENCE,
                    weight = FISCAL_RECEIPT_CONTEXT_BONUS,
                    reason = "Explicit Polish fiscal receipt context"
                ))
            }
        }
        
        val sortedEntries = scores.entries.sortedByDescending { it.value }
        val bestEntry = sortedEntries.getOrNull(0)
        val secondBestEntry = sortedEntries.getOrNull(1)
        
        val bestScore = bestEntry?.value ?: 0f
        val secondBestScore = secondBestEntry?.value ?: 0f
        
        // Threshold check
        if (bestEntry == null || bestScore < MIN_CLASSIFICATION_SCORE) {
            return ClassificationResult(
                type = DocumentType.OTHER,
                confidence = 0.1f,
                score = bestScore,
                secondBestType = secondBestEntry?.key,
                secondBestScore = secondBestScore,
                evidence = evidence
            )
        }

        // Confidence calculation
        val base = (bestScore / 12f).coerceAtMost(1f)
        val ambiguityPenalty = if (secondBestScore > bestScore - 2.0f) 0.75f else 1.0f
        val confidence = (base * ambiguityPenalty).coerceIn(0.1f, 1.0f)

        return ClassificationResult(
            type = bestEntry.key,
            confidence = confidence,
            score = bestScore,
            secondBestType = secondBestEntry?.key,
            secondBestScore = secondBestScore,
            evidence = evidence
        )
    }

    fun classify(text: TextCleaner.CleanedText): ClassificationResult {
        val documentText = OcrDocumentText(
            rawText = text.rawLines.joinToString("\n"),
            extractionReady = text.extractionReady,
            matchingReady = text.matchingReady,
            lines = text.rawLines.mapIndexed { index, rawLine ->
                com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine(
                    raw = rawLine,
                    normalized = text.lines.getOrElse(index) { rawLine },
                    lineIndex = index
                )
            }
        )
        return classify(documentText)
    }

    private fun isPaymentBankNoise(
        rule: WeightedRule,
        line: String,
        documentText: String
    ): Boolean {
        if (rule.documentType != DocumentType.BANK) return false
        if (rule.pattern !in GENERIC_PAYMENT_BANK_RULES) return false
        if (!hasInvoiceContext(documentText) && !hasWorkContext(documentText) && !hasPenaltyNoticeContext(documentText)) return false
        if (line.contains("kontoauszug") || line.contains("umsatzdetails") || line.contains("kundendaten")) return false

        return PAYMENT_BANK_SECTION_HINTS.any(line::contains)
    }

    private fun hasInvoiceContext(text: String): Boolean =
        listOf(
            "rechnung",
            "rechnungsnummer",
            "rechnungsdatum",
            "rechnungsbetrag",
            "invoice",
            "faktura"
        ).any(text::contains)

    private fun hasWorkContext(text: String): Boolean =
        listOf(
            "vermittlungsvorschlag",
            "agentur fur arbeit",
            "agentur fuer arbeit",
            "stellenangebot",
            "arbeitgeber",
            "arbeitsplatz"
        ).any(text::contains)

    private fun hasPenaltyNoticeContext(text: String): Boolean =
        listOf(
            "verwarnung",
            "anhorung",
            "zahlungsaufforderung",
            "tatvorwurf",
            "kontrollentgelt",
            "vertragsstrafe",
            "bussgeldstelle",
            "bußgeldstelle",
            "ordnungswidrigkeit",
            "aktenzeichen",
            "kennzeichen",
            "parken ohne parkscheibe"
        ).any(text::contains)

}
