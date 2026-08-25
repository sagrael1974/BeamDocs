"""Create a local-only repeated-layout PDF for Smart Naming Slice 4a timing QA.

The document is synthetic and intentionally contains no personal or production
values. Keep the generated PDF untracked; it is a device-performance input.
"""

from pathlib import Path

from reportlab.lib.pagesizes import A4
from reportlab.lib.units import mm
from reportlab.pdfgen import canvas


OUTPUT = Path(__file__).with_name("repeated_layout_60p.pdf")
PAGE_WIDTH, PAGE_HEIGHT = A4
PAGE_COUNT = 60


def main() -> None:
    document = canvas.Canvas(str(OUTPUT), pagesize=A4)
    for page_number in range(1, PAGE_COUNT + 1):
        document.setFont("Helvetica-Bold", 18)
        document.drawString(25 * mm, PAGE_HEIGHT - 28 * mm, "DEMO SERVICES LTD")
        document.setFont("Helvetica", 11)
        document.drawString(25 * mm, PAGE_HEIGHT - 40 * mm, "Invoice number: DEMO-2026-001")
        document.drawString(25 * mm, PAGE_HEIGHT - 48 * mm, "Issue date: 2026-08-23")
        document.drawString(25 * mm, PAGE_HEIGHT - 56 * mm, "Total due: 999.00 EUR")
        document.setFont("Helvetica", 10)
        for line_number in range(28):
            y = PAGE_HEIGHT - (74 + line_number * 6.2) * mm
            document.drawString(
                25 * mm,
                y,
                f"Synthetic repeated-layout line {line_number + 1:02d}; page {page_number:02d} of {PAGE_COUNT}.",
            )
        document.showPage()
    document.save()
    print(f"{OUTPUT.name}: {PAGE_COUNT} pages, {OUTPUT.stat().st_size} bytes")


if __name__ == "__main__":
    main()
