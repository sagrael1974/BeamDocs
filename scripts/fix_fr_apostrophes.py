"""Replace ASCII apostrophe in values-fr strings with U+2019; keep \\ escapes intact."""
import re
from pathlib import Path


def fix_apostrophes(s: str) -> str:
    parts = re.split(r"(\\.)", s)
    out: list[str] = []
    for i, part in enumerate(parts):
        if i % 2 == 1:
            out.append(part)
        else:
            out.append(part.replace("'", "\u2019"))
    return "".join(out)


def main() -> None:
    path = Path(__file__).resolve().parents[1] / "app/src/main/res/values-fr/strings.xml"
    original = path.read_text(encoding="utf-8")
    # Only transform text inside <string>...</string> and plurals <item>...</item>
    def sub_string(m: re.Match[str]) -> str:
        return m.group(1) + fix_apostrophes(m.group(2)) + m.group(3)

    text = re.sub(
        r"(<string name=\"[^\"]+\">)([\s\S]*?)(</string>)",
        sub_string,
        original,
    )

    def sub_pl_item(m: re.Match[str]) -> str:
        return m.group(1) + fix_apostrophes(m.group(2)) + m.group(3)

    text = re.sub(
        r"(<item[^>]*>)([\s\S]*?)(</item>)",
        sub_pl_item,
        text,
    )
    if not text.endswith("\n"):
        text += "\n"
    path.write_text(text, encoding="utf-8", newline="\n")
    print("Fixed apostrophes in", path)


if __name__ == "__main__":
    main()
