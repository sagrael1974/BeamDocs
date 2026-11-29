"""Send a slice scope table to Codex for review, one round per call.

The coordinator runs this instead of Rafael pasting the table into Codex
(`docs/codex/WORKER_BRIEF.md` -> Codex Scope Review).

    python -I scripts/scope_review.py --scope tmp/<slice>/scope.md --out tmp/<slice>/scope-review [--plan <plan.md>]
    python -I scripts/scope_review.py --scope tmp/<slice>/scope.md --out tmp/<slice>/scope-review --reply tmp/<slice>/reply.md

Round 1 starts a Codex thread with `docs/codex/SCOPE_REVIEW_PROMPT.md`.
A call with `--reply` resumes the same thread (`<out>/thread.txt`) with the
revised table and the coordinator's answer to each finding, so Codex keeps
its earlier findings in mind. Codex runs read-only, on MODEL at EFFORT
(Rafael's choice, independent of his `~/.codex/config.toml`) and with no MCP
servers.

Writes `<out>/round-<n>.json` and `<out>/round-<n>.md`. The status comes from
the findings, not from Codex's own verdict: OPEN when any blocker or major
finding is left, otherwise CLEAN. Last stdout line:
`scope-review round=<n> status=CLEAN|OPEN blocker=<b> major=<m> minor=<k> tokens_in=<i> cached=<c> tokens_out=<o> out=<path>`
(`?` when Codex reported no usage).

Exit 0: CLEAN or OPEN. Exit 1: Codex failed or its answer is not valid
(fail closed, nothing reported as clean). Exit 3: OPEN after the last
allowed round (`--max-rounds`, default 2): stop and ask Rafael. One round is
the default; round 2 runs only when WORKER_BRIEF -> Codex Scope Review says so.
"""
import argparse
import json
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PROMPT = ROOT / "docs" / "codex" / "SCOPE_REVIEW_PROMPT.md"
SEVERITIES = ("blocker", "major", "minor")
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


def thread_id_from(jsonl):
    for line in jsonl.splitlines():
        try:
            ev = json.loads(line)
        except ValueError:
            continue
        if isinstance(ev, dict) and ev.get("type") == "thread.started" and ev.get("thread_id"):
            return ev["thread_id"]
    return None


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


def render(round_no, data, counts, status):
    lines = [f"# Codex scope review, round {round_no}", "",
             f"Status: **{status}** (blocker {counts['blocker']}, major {counts['major']}, "
             f"minor {counts['minor']}); Codex verdict: {data.get('verdict', '?')}", ""]
    if not data["findings"]:
        lines.append("No findings.")
    else:
        lines += ["| id | severity | target | problem | proposal | evidence |",
                  "|---|---|---|---|---|---|"]
        for f in data["findings"]:
            cells = [str(f.get(k, "")) for k in ("id", "severity", "target", "problem", "proposal", "evidence")]
            lines.append("| " + " | ".join(c.replace("|", "\\|").replace("\n", " ") for c in cells) + " |")
    return "\n".join(lines) + "\n"


def review(args, run=real_run):
    scope = Path(args.scope)
    if not scope.is_file():
        raise Fail(f"scope table not found: {scope}")
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    round_no = len(list(out.glob("round-*.json"))) + 1
    thread_file = out / "thread.txt"

    if args.reply:
        reply = Path(args.reply)
        if not reply.is_file():
            raise Fail(f"reply not found: {reply}")
        if round_no == 1 or not thread_file.is_file():
            raise Fail("--reply needs an earlier round with thread.txt in --out")
        if round_no > args.max_rounds:
            raise Fail(f"round {round_no} is over --max-rounds {args.max_rounds}: ask Rafael")
    elif round_no != 1:
        raise Fail(f"{out} already has a round; pass --reply to continue or use a new --out")

    schema_file = out / "schema.json"
    schema_file.write_text(json.dumps(SCHEMA), encoding="utf-8")
    answer_file = out / f"round-{round_no}.answer.json"
    if answer_file.exists():
        answer_file.unlink()
    common = ["-m", MODEL, "-c", f'model_reasoning_effort="{EFFORT}"',
              "--json", "--output-schema", str(schema_file.resolve()),
              "-o", str(answer_file.resolve()), "-c", "mcp_servers={}"]

    if args.reply:
        thread = thread_file.read_text(encoding="utf-8").strip()
        stdin_text = (f"Round {round_no}. Below are the revised scope table and the coordinator's reply "
                      "to each of your findings (accepted, or rejected with the reason). Review the "
                      "revised table again under the same rules and severity scale.\n\n"
                      f"## Coordinator reply\n\n{reply.read_text(encoding='utf-8')}\n\n"
                      f"## Revised scope table\n\n{scope.read_text(encoding='utf-8')}")
        # `codex exec resume` has no --sandbox flag (codex-cli 0.172); the config key does the same.
        argv = ["codex", "exec", "resume", thread] + common + ["-c", 'sandbox_mode="read-only"', "-"]
    else:
        plan = f"\n\nPlan file for this slice: `{args.plan}`." if args.plan else ""
        stdin_text = f"{prompt_body()}{plan}\n\n## Scope table\n\n{scope.read_text(encoding='utf-8')}"
        argv = ["codex", "exec", "-C", str(ROOT)] + common + ["--sandbox", "read-only", "-"]

    code, stdout, stderr = run(argv, stdin_text, str(ROOT))
    if code != 0:
        tail = "\n".join(stderr.strip().splitlines()[-5:])
        raise Fail(f"codex exited {code}:\n{tail}")
    if round_no == 1:
        thread = thread_id_from(stdout)
        if not thread:
            raise Fail("codex printed no thread id; later rounds could not resume")
        thread_file.write_text(thread + "\n", encoding="utf-8")
    if not answer_file.is_file():
        raise Fail("codex wrote no answer file")
    data = parse_findings(answer_file.read_text(encoding="utf-8"))

    counts = {s: sum(1 for f in data["findings"] if f["severity"] == s) for s in SEVERITIES}
    status = "OPEN" if counts["blocker"] or counts["major"] else "CLEAN"
    (out / f"round-{round_no}.json").write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
    md = out / f"round-{round_no}.md"
    md.write_text(render(round_no, data, counts, status), encoding="utf-8")
    answer_file.unlink()
    usage = usage_from(stdout)
    tok = {k: (usage[k] if usage else "?") for k in ("input_tokens", "cached_input_tokens", "output_tokens")}
    print(f"scope-review round={round_no} status={status} blocker={counts['blocker']} "
          f"major={counts['major']} minor={counts['minor']} tokens_in={tok['input_tokens']} "
          f"cached={tok['cached_input_tokens']} tokens_out={tok['output_tokens']} out={md}")
    return 3 if status == "OPEN" and round_no >= args.max_rounds else 0


def main(argv=None, run=real_run):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--scope", required=True, help="scope table (markdown)")
    ap.add_argument("--out", required=True, help="review folder for this slice, under tmp/")
    ap.add_argument("--plan", help="plan file the slice comes from (round 1)")
    ap.add_argument("--reply", help="coordinator's reply to the last round's findings")
    ap.add_argument("--max-rounds", type=int, default=2)
    args = ap.parse_args(argv)
    try:
        return review(args, run)
    except Fail as e:
        print(f"scope-review FAILED: {e}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
