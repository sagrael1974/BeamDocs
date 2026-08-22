import argparse
import json
import re
import sqlite3
from datetime import datetime, timezone
from pathlib import Path


IBAN_RE = re.compile(r"\b[A-Z]{2}\d{2}(?:[ \t-]?[A-Z0-9]){11,30}\b")
OCR_CONFUSED_GERMAN_IBAN_RE = re.compile(r"\bD[E3][A-Z0-9]{2}(?:[ \t-]?[A-Z0-9]){14,30}\b")
EMAIL_RE = re.compile(r"\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}\b", re.IGNORECASE)
URL_RE = re.compile(r"\b(?:https?://|www\.)[^\s<>()]+", re.IGNORECASE)
LONG_NUMBER_RE = re.compile(r"(?<![\d.,])(?:\d[ \t-]?){8,}\d(?![\d.,])")
PERSON_CONTEXT_RE = re.compile(
    r"\b(?P<label>(?:imi(?:e|\u0119)(?:\s+i)?\s+nazwisko|pasa(?:z|\u017c)er|"
    r"0d\s+kogo|od\s+kogo|pan/pani|title\s+surname\s+first\s+name))"
    r"\s*:?\s+(?P<value>[A-Z\u0104\u0106\u0118\u0141\u0143\u00d3\u015a\u0179\u017b]"
    r"[\w.\-\u0104\u0106\u0118\u0141\u0143\u00d3\u015a\u0179\u017b]{2,}\s+"
    r"[A-Z\u0104\u0106\u0118\u0141\u0143\u00d3\u015a\u0179\u017b]"
    r"[\w.\-\u0104\u0106\u0118\u0141\u0143\u00d3\u015a\u0179\u017b]{2,})",
    re.IGNORECASE,
)
KNOWN_PERSON_RE = re.compile(r"\bMARCINIAK\s+(?:JAKUB|JOANNA)\b", re.IGNORECASE)
KNOWN_STREET_RE = re.compile(
    r"\b(?:ROMUALDA\s+)?TRAUGUTTA\s+[A-Z0-9]{1,3}[-/]\d{2,3}[A-Z]?(?:/\d+)?"
    r"(?:,?\s*\d{2}-\d{3}\s+"
    r"[A-Z\u0104\u0106\u0118\u0141\u0143\u00d3\u015a\u0179\u017b][\w.\-]+|"
    r"\s+[A-Z\u0104\u0106\u0118\u0141\u0143\u00d3\u015a\u0179\u017b][\w.\-]+)?\b",
    re.IGNORECASE,
)
ADDRESS_RE = re.compile(
    r"\b(?:(?:ul\.?\s+|ulica\s+|UL\.?\s+)"
    r"(?:[A-Z\u0104\u0106\u0118\u0141\u0143\u00d3\u015a\u0179\u017b][\w.\-]+\s+){1,4}"
    r"\d{1,3}[A-Z]?(?:[-/]\d{1,3}[A-Z]?)?(?:/\d+)?"
    r"(?:,?\s*\d{2}-\d{3}\s+"
    r"[A-Z\u0104\u0106\u0118\u0141\u0143\u00d3\u015a\u0179\u017b][\w.\-]+)?|"
    r"(?:[A-Z\u0104\u0106\u0118\u0141\u0143\u00d3\u015a\u0179\u017b][\w.\-]+\s+){1,4}"
    r"\d{1,3}[A-Z]?,?\s*\d{2}-\d{3}\s+"
    r"[A-Z\u0104\u0106\u0118\u0141\u0143\u00d3\u015a\u0179\u017b][\w.\-]+)\b",
    re.IGNORECASE,
)
GERMAN_IBAN_LENGTH = 22


def compact_iban(value: str) -> str:
    return re.sub(r"[^A-Z0-9]", "", value.upper())


def normalize_german_iban_ocr_confusions(value: str) -> str:
    compact = compact_iban(value)
    if len(compact) < 2:
        return compact

    country = compact[:2].replace("3", "E")
    account = compact[2:].translate(str.maketrans({
        "O": "0",
        "Q": "0",
        "D": "0",
        "I": "1",
        "L": "1",
        "Z": "2",
        "S": "5",
        "G": "6",
        "B": "8",
    }))
    return country + account


def has_valid_iban_checksum(compact: str) -> bool:
    if not (15 <= len(compact) <= 34):
        return False
    if not (compact[:2].isalpha() and compact[2:4].isdigit()):
        return False

    rearranged = compact[4:] + compact[:4]
    digits = []
    for char in rearranged:
        if char.isdigit():
            digits.append(char)
        elif char.isalpha():
            digits.append(str(ord(char) - ord("A") + 10))
        else:
            return False

    remainder = 0
    for digit in "".join(digits):
        remainder = (remainder * 10 + int(digit)) % 97
    return remainder == 1


def is_likely_ocr_confused_german_iban(value: str) -> bool:
    normalized = normalize_german_iban_ocr_confusions(value)
    return (
        len(normalized) == GERMAN_IBAN_LENGTH
        and normalized.startswith("DE")
        and normalized[2:].isdigit()
    )


def redact_text(value: str | None) -> str:
    if not value:
        return ""

    def redact_valid_iban(match: re.Match[str]) -> str:
        if has_valid_iban_checksum(compact_iban(match.group(0))):
            return "REDACTED_IBAN"
        return match.group(0)

    def redact_ocr_confused_german_iban(match: re.Match[str]) -> str:
        if is_likely_ocr_confused_german_iban(match.group(0)):
            return "REDACTED_IBAN"
        return match.group(0)

    def redact_person(match: re.Match[str]) -> str:
        return f"{match.group('label')} REDACTED_PERSON"

    redacted = PERSON_CONTEXT_RE.sub(redact_person, value)
    redacted = KNOWN_PERSON_RE.sub("REDACTED_PERSON", redacted)
    redacted = KNOWN_STREET_RE.sub("REDACTED_ADDRESS", redacted)
    redacted = ADDRESS_RE.sub("REDACTED_ADDRESS", redacted)
    redacted = IBAN_RE.sub(redact_valid_iban, redacted)
    redacted = OCR_CONFUSED_GERMAN_IBAN_RE.sub(redact_ocr_confused_german_iban, redacted)
    redacted = EMAIL_RE.sub("REDACTED_EMAIL", redacted)
    redacted = URL_RE.sub("REDACTED_URL", redacted)
    redacted = LONG_NUMBER_RE.sub("REDACTED_NUMBER", redacted)
    return redacted


def safe_filename(value: str) -> str:
    cleaned = re.sub(r"[^A-Za-z0-9._-]+", "_", value).strip("._")
    return cleaned[:80] or "document"


def load_documents(db_path: Path, limit: int) -> list[dict]:
    query = """
        SELECT
            id,
            fileName,
            createdAt,
            pageCount,
            ocrStatus,
            category,
            suggestedName,
            sourceType,
            analysisType,
            analysisIssuer,
            analysisDate,
            analysisConfidence,
            extractedText
        FROM documents
        ORDER BY id DESC
        LIMIT ?
    """
    with sqlite3.connect(db_path) as connection:
        connection.row_factory = sqlite3.Row
        rows = connection.execute(query, (limit,)).fetchall()
    return [dict(row) for row in rows]


def format_created_at(value: int | None) -> str | None:
    if value is None:
        return None
    try:
        return datetime.fromtimestamp(value / 1000, tz=timezone.utc).isoformat()
    except (OSError, OverflowError, ValueError):
        return None


def write_exports(documents: list[dict], output_dir: Path) -> None:
    output_dir.mkdir(parents=True, exist_ok=True)
    records = []

    for doc in documents:
        redacted_text = redact_text(doc.get("extractedText"))
        record = {
            "id": doc.get("id"),
            "fileName": doc.get("fileName"),
            "createdAt": format_created_at(doc.get("createdAt")),
            "pageCount": doc.get("pageCount"),
            "ocrStatus": doc.get("ocrStatus"),
            "sourceType": doc.get("sourceType"),
            "category": doc.get("category"),
            "suggestedName": doc.get("suggestedName"),
            "analysisType": doc.get("analysisType"),
            "analysisIssuer": doc.get("analysisIssuer"),
            "analysisDate": doc.get("analysisDate"),
            "analysisConfidence": doc.get("analysisConfidence"),
            "redactedExtractedText": redacted_text,
        }
        records.append(record)

        stem = safe_filename(f"{doc.get('id')}_{doc.get('fileName') or 'document'}")
        (output_dir / f"{stem}.txt").write_text(redacted_text, encoding="utf-8")

    (output_dir / "ocr_qa_export.json").write_text(
        json.dumps(records, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )

    lines = ["# BeamDocs OCR QA Export", ""]
    for record in records:
        lines.extend(
            [
                f"## {record['id']} - {record['fileName']}",
                "",
                f"- OCR: `{record['ocrStatus']}`",
                f"- Source: `{record['sourceType']}`",
                f"- Suggested name: `{record['suggestedName']}`",
                f"- Analysis: `{record['analysisType']}` / `{record['analysisIssuer']}` / `{record['analysisDate']}` / `{record['analysisConfidence']}`",
                f"- Category: `{record['category']}`",
                "",
                "```text",
                record["redactedExtractedText"],
                "```",
                "",
            ]
        )
    (output_dir / "ocr_qa_export.md").write_text("\n".join(lines), encoding="utf-8")


def main() -> None:
    parser = argparse.ArgumentParser(description="Export redacted OCR/Smart QA records from BeamDocs Room DB.")
    parser.add_argument("--db", required=True, type=Path)
    parser.add_argument("--out", required=True, type=Path)
    parser.add_argument("--limit", default=20, type=int)
    args = parser.parse_args()

    documents = load_documents(args.db, args.limit)
    write_exports(documents, args.out)
    print(f"Exported {len(documents)} documents to {args.out}")


if __name__ == "__main__":
    main()
