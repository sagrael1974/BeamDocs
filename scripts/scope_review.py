"""Send a slice scope table to Codex for its one review round.

The coordinator runs this instead of Rafael pasting the table into Codex
(`docs/codex/WORKER_BRIEF.md` -> Codex Scope Review).

    python -I scripts/scope_review.py --scope tmp/<slice>/scope.md --out tmp/<slice>/scope-review [--plan <plan.md>]

Codex gets `docs/codex/SCOPE_REVIEW_PROMPT.md` plus the table and runs
read-only, on MODEL at EFFORT (Rafael's choice, independent of his
`~/.codex/config.toml`) and with no MCP servers. There is no second round
(Rafael, 2026-12-25): what is still disputed goes to him.

Writes `<out>/round-1.json` (Codex's whole answer) and `<out>/round-1.md` (the
MAX_FINDINGS most severe findings; when Codex sent more, a line there and
`extra=<n>` below say so). The status comes from the findings, not from
Codex's own verdict: OPEN when there is any, otherwise CLEAN. Last stdout line:
`scope-review status=CLEAN|OPEN blocker=<b> major=<m> extra=<n> tokens_in=<i> cached=<c> tokens_out=<o> out=<path>`
(`?` when Codex reported no usage).

Exit 0: CLEAN or OPEN. Exit 1: Codex failed or its answer is not valid
(fail closed, nothing reported as clean).
"""
import argparse
import json
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PROMPT = ROOT / "docs" / "codex" / "SCOPE_REVIEW_PROMPT.md"
SEVERITIES = ("blocker", "major")
MAX_FINDINGS = 5
# Rafael 2026-11-28: gpt-6.2-astra used too many tokens; reviews run on sol, high.
MODEL = "gpt-6.2-sol"
EFFORT = "high"
TIMEOUT_S = 40 * 60

SCHEMA = {
    "type": "object", "additionalProperties": False, "required": ["verdict", "findings"],
    "properties": {
        "verdict": {"type": "string", "enum": ["APPROVE", "CHANGES"]},
        "findings": {"type": "array", "items": {
            "type": "object", "additionalProperties": False,
            "required": ["id", "severity", "target", "problem", "proposal", "evidence"],
            "properties": {
                "id": {"type": "string"},
                "severity": {"type": "string", "enum": list(SEVERITIES)},
                "target": {"type": "string"},
                "problem": {"type": "string"},
                "proposal": {"type": "string"},
                "evidence": {"type": "string"},
            }}},
    },
}


class Fail(Exception):
    """A fail-closed stop: message goes to stderr, exit code 1."""


def real_run(argv, stdin_text, cwd):
    exe = shutil.which(argv[0])
    if not exe:
        raise Fail(f"{argv[0]} not found on PATH (npm install -g @openai/codex)")
    try:
        p = subprocess.run([exe] + argv[1:], input=stdin_text, cwd=cwd, capture_output=True,
                           text=True, encoding="utf-8", errors="replace", timeout=TIMEOUT_S)
    except subprocess.TimeoutExpired:
        raise Fail(f"codex did not finish within {TIMEOUT_S // 60} min")
    return p.returncode, p.stdout, p.stderr


def prompt_body():
    text = PROMPT.read_text(encoding="utf-8")
    if "\n---\n" not in text:
        raise Fail(f"{PROMPT} has no '---' line before the prompt")
    return text.split("\n---\n", 1)[1].strip()


def usage_from(jsonl):
    """Sum the token usage of every `turn.completed` event; None when Codex reported none."""
    total, seen = {"input_tokens": 0, "cached_input_tokens": 0, "output_tokens": 0}, False
    for line in jsonl.splitlines():
        try:
            ev = json.loads(line)
        except ValueError:
            continue
        usage = ev.get("usage") if isinstance(ev, dict) and ev.get("type") == "turn.completed" else None
        if isinstance(usage, dict):
            seen = True
            for key in total:
                if isinstance(usage.get(key), int):
                    total[key] += usage[key]
    return total if seen else None


def parse_findings(raw):
    try:
        data = json.loads(raw)
    except ValueError as e:
        raise Fail(f"codex answer is not JSON: {e}")
    findings = data.get("findings") if isinstance(data, dict) else None
    if not isinstance(findings, list):
        raise Fail("codex answer has no findings list")
    for f in findings:
        if not isinstance(f, dict) or f.get("severity") not in SEVERITIES:
            raise Fail(f"codex finding has no valid severity: {f!r}")
        for key in ("id", "problem"):
            if not isinstance(f.get(key), str) or not f[key].strip():
                raise Fail(f"codex finding has no {key}: {f!r}")
    return data


def render(data, shown, extra, status):
    lines = ["# Codex scope review", "",
             f"Status: **{status}**; Codex verdict: {data.get('verdict', '?')}", ""]
    if not shown:
        lines.append("No findings.")
    else:
        lines += ["| id | severity | target | problem | proposal | evidence |",
                  "|---|---|---|---|---|---|"]
        for f in shown:
            cells = [str(f.get(k, "")) for k in ("id", "severity", "target", "problem", "proposal", "evidence")]
            lines.append("| " + " | ".join(c.replace("|", "\\|").replace("\n", " ") for c in cells) + " |")
    if extra:
        lines += ["", f"{extra} more finding(s) over the limit of {MAX_FINDINGS}: see round-1.json."]
    return "\n".join(lines) + "\n"


def review(args, run=real_run):
    scope = Path(args.scope)
    if not scope.is_file():
        raise Fail(f"scope table not found: {scope}")
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    if list(out.glob("round-*.json")):
        raise Fail(f"{out} already has a review: one round per scope table, disputes go to Rafael")

    schema_file = out / "schema.json"
    schema_file.write_text(json.dumps(SCHEMA), encoding="utf-8")
    answer_file = out / "answer.json"
    if answer_file.exists():
        answer_file.unlink()
    plan = f"\n\nPlan file for this slice: `{args.plan}`." if args.plan else ""
    stdin_text = f"{prompt_body()}{plan}\n\n## Scope table\n\n{scope.read_text(encoding='utf-8')}"
    argv = ["codex", "exec", "-C", str(ROOT), "-m", MODEL, "-c", f'model_reasoning_effort="{EFFORT}"',
            "--json", "--output-schema", str(schema_file.resolve()),
            "-o", str(answer_file.resolve()), "-c", "mcp_servers={}", "--sandbox", "read-only", "-"]

    code, stdout, stderr = run(argv, stdin_text, str(ROOT))
    if code != 0:
        tail = "\n".join(stderr.strip().splitlines()[-5:])
        raise Fail(f"codex exited {code}:\n{tail}")
    if not answer_file.is_file():
        raise Fail("codex wrote no answer file")
    data = parse_findings(answer_file.read_text(encoding="utf-8"))

    counts = {s: sum(1 for f in data["findings"] if f["severity"] == s) for s in SEVERITIES}
    # sorted() is stable: blockers first, Codex's own order inside a severity.
    ranked = sorted(data["findings"], key=lambda f: SEVERITIES.index(f["severity"]))
    shown, extra = ranked[:MAX_FINDINGS], max(0, len(ranked) - MAX_FINDINGS)
    status = "OPEN" if ranked else "CLEAN"
    (out / "round-1.json").write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
    md = out / "round-1.md"
    md.write_text(render(data, shown, extra, status), encoding="utf-8")
    answer_file.unlink()
    usage = usage_from(stdout)
    tok = {k: (usage[k] if usage else "?") for k in ("input_tokens", "cached_input_tokens", "output_tokens")}
    print(f"scope-review status={status} blocker={counts['blocker']} major={counts['major']} extra={extra} "
          f"tokens_in={tok['input_tokens']} cached={tok['cached_input_tokens']} "
          f"tokens_out={tok['output_tokens']} out={md}")
    return 0


def main(argv=None, run=real_run):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--scope", required=True, help="scope table (markdown)")
    ap.add_argument("--out", required=True, help="review folder for this slice, under tmp/")
    ap.add_argument("--plan", help="plan file the slice comes from")
    args = ap.parse_args(argv)
    try:
        return review(args, run)
    except Fail as e:
        print(f"scope-review FAILED: {e}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
