import unittest
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from export_ocr_qa_from_db import redact_text


class ExportOcrQaRedactionTest(unittest.TestCase):
    def test_redacts_valid_iban_without_redacting_headers(self):
        text = (
            "PELNOMOCNICTWA POCZTOWEGO oraz ADRES KORESPONDENCYJNY "
            "IBAN PL61 1090 1014 0000 0712 1981 2874"
        )

        redacted = redact_text(text)

        self.assertIn("PELNOMOCNICTWA POCZTOWEGO", redacted)
        self.assertIn("ADRES KORESPONDENCYJNY", redacted)
        self.assertIn("IBAN REDACTED_IBAN", redacted)

    def test_redacts_ocr_confused_german_iban_candidate(self):
        text = "Upload DEG9 Z001 1110 51009050 37"

        redacted = redact_text(text)

        self.assertEqual("Upload REDACTED_IBAN", redacted)

    def test_redacts_common_person_and_address_contexts(self):
        text = (
            "Imie i nazwisko MARCINIAK JOANNA "
            "Pasażer: MARCINIAK JAKUB "
            "ul. ROMUALDA TRAUGUTTA 79-80C/6, 82-300 ELBLAG "
            "ROMUALDA TRAUGUTTA T9-80C/6"
        )

        redacted = redact_text(text)

        self.assertIn("Imie i nazwisko REDACTED_PERSON", redacted)
        self.assertIn("Pasażer REDACTED_PERSON", redacted)
        self.assertIn("REDACTED_ADDRESS", redacted)
        self.assertNotIn("MARCINIAK", redacted)
        self.assertNotIn("TRAUGUTTA", redacted)

    def test_rejects_invalid_iban_shaped_text(self):
        text = "POMADOMIENIE O ROZLICZENIU NALENYCH"

        redacted = redact_text(text)

        self.assertEqual(text, redacted)


if __name__ == "__main__":
    unittest.main()
