"""Generate S0 baseline test documents for the signing flow.

Native docs carry a real text layer (reportlab text). "Scan" docs are
image-only pages (text rendered into a bitmap, then embedded) so they
mimic a scanned PDF with no extractable text. All content is synthetic —
no personal data.
"""
import io
import os

from reportlab.lib.pagesizes import A4
from reportlab.pdfgen import canvas
from reportlab.lib.units import mm
from reportlab.lib.utils import ImageReader
from PIL import Image, ImageDraw, ImageFont

OUT = os.path.dirname(os.path.abspath(__file__))
PAGE_W, PAGE_H = A4  # points


def native_pdf(name, pages, signature_line=False):
    path = os.path.join(OUT, name)
    c = canvas.Canvas(path, pagesize=A4)
    for i in range(pages):
        c.setFont("Helvetica-Bold", 18)
        c.drawString(25 * mm, PAGE_H - 30 * mm, f"Sample Agreement — page {i + 1} of {pages}")
        c.setFont("Helvetica", 11)
        y = PAGE_H - 45 * mm
        for line in range(28):
            c.drawString(25 * mm, y, f"Clause {line + 1}. This is synthetic native text used for baseline timing.")
            y -= 7 * mm
        if signature_line and i == pages - 1:
            c.setFont("Helvetica", 12)
            c.drawString(25 * mm, 40 * mm, "Unterschrift / Podpis: ______________________________")
            c.drawString(25 * mm, 32 * mm, "Ort und Datum / Miejscowość i data: ______________")
        c.showPage()
    c.save()
    print(f"{name}: {pages} pages, {os.path.getsize(path)} bytes")


def _page_image(text_lines, signature_line=False):
    # ~150 dpi A4 raster
    w, h = 1240, 1754
    img = Image.new("RGB", (w, h), "white")
    d = ImageDraw.Draw(img)
    try:
        font = ImageFont.truetype("arial.ttf", 26)
        bold = ImageFont.truetype("arialbd.ttf", 34)
    except OSError:
        font = ImageFont.load_default()
        bold = font
    d.text((90, 90), text_lines[0], fill="black", font=bold)
    y = 170
    for line in text_lines[1:]:
        d.text((90, y), line, fill=(30, 30, 30), font=font)
        y += 46
    if signature_line:
        d.text((90, h - 220), "Unterschrift / Podpis: _______________________", fill="black", font=font)
        d.text((90, h - 160), "Ort und Datum / Miejscowość i data: __________", fill="black", font=font)
    return img


def scan_pdf(name, pages, signature_line_last=False):
    path = os.path.join(OUT, name)
    c = canvas.Canvas(path, pagesize=A4)
    for i in range(pages):
        lines = [f"Scanned document — page {i + 1} of {pages}"]
        lines += [f"Line {n + 1}: synthetic scanned content for baseline timing." for n in range(22)]
        sig = signature_line_last and i == pages - 1
        img = _page_image(lines, signature_line=sig)
        buf = io.BytesIO()
        img.save(buf, format="JPEG", quality=80)
        buf.seek(0)
        c.drawImage(ImageReader(buf), 0, 0, width=PAGE_W, height=PAGE_H)
        c.showPage()
    c.save()
    print(f"{name}: {pages} pages (image-only), {os.path.getsize(path)} bytes")


if __name__ == "__main__":
    native_pdf("native_2p.pdf", 2)
    native_pdf("native_28p.pdf", 28)
    native_pdf("native_45p.pdf", 45)
    scan_pdf("scan_5p.pdf", 5)
    scan_pdf("scan_signature_line.pdf", 3, signature_line_last=True)
