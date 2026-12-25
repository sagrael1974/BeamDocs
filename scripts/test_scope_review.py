"""Tests for scripts/scope_review.py with a fake Codex runner (no codex, no network).

Run: python -I scripts/test_scope_review.py
"""
import io
import json
import sys
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import scope_review as sr  # noqa: E402


def finding(sev, fid="F1"):
    return {"id": fid, "severity": sev, "target": "AC1", "problem": "p", "proposal": "x", "evidence": ""}


class FakeCodex:
    """Writes `answer` to the -o file; records argv and stdin."""

    def __init__(self, answer=None, code=0):
        self.answer = answer
        self.code = code
        self.calls = []

    def __call__(self, argv, stdin_text, cwd):
        self.calls.append((list(argv), stdin_text))
        if self.code:
            return self.code, "", "boom\n"
        if self.answer is not None:
            text = self.answer if isinstance(self.answer, str) else json.dumps(self.answer)
            Path(argv[argv.index("-o") + 1]).write_text(text, encoding="utf-8")
        done = {"type": "turn.completed", "usage": {"input_tokens": 1000, "cached_input_tokens": 800,
                                                    "output_tokens": 50}}
        return 0, json.dumps(done) + "\n", ""


class ScopeReviewTest(unittest.TestCase):
    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp())
        self.scope = self.tmp / "scope.md"
        self.scope.write_text("| AC1 | works |\n", encoding="utf-8")
        self.out = self.tmp / "review"

    def run_main(self, fake, *extra):
        argv = ["--scope", str(self.scope), "--out", str(self.out)] + list(extra)
        so, se = io.StringIO(), io.StringIO()
        with redirect_stdout(so), redirect_stderr(se):
            code = sr.main(argv, run=fake)
        return code, so.getvalue(), se.getvalue()

    def test_open_on_major_and_codex_runs_read_only(self):
        fake = FakeCodex({"verdict": "CHANGES", "findings": [finding("major")]})
        code, out, _ = self.run_main(fake, "--plan", "docs/codex/PAGE_TOOLS_PLAN.md")
        self.assertEqual(code, 0)
        self.assertEqual(out.strip().splitlines()[-1],
                         "scope-review status=OPEN blocker=0 major=1 extra=0 "
                         f"tokens_in=1000 cached=800 tokens_out=50 out={self.out / 'round-1.md'}")
        argv, stdin = fake.calls[0]
        self.assertEqual(argv[:2], ["codex", "exec"])
        self.assertEqual(argv[argv.index("--sandbox") + 1], "read-only")
        self.assertIn("mcp_servers={}", argv)
        self.assertEqual(argv[argv.index("-m") + 1], "gpt-6.2-sol")
        self.assertIn('model_reasoning_effort="high"', argv)
        self.assertIn("| AC1 | works |", stdin)
        self.assertIn("PAGE_TOOLS_PLAN.md", stdin)
        self.assertIn("second reviewer", stdin)
        self.assertTrue((self.out / "round-1.md").is_file())
        self.assertFalse((self.out / "answer.json").exists())

    def test_no_findings_is_clean(self):
        code, out, _ = self.run_main(FakeCodex({"verdict": "APPROVE", "findings": []}))
        self.assertEqual(code, 0)
        self.assertIn("status=CLEAN", out)
        self.assertIn("No findings.", (self.out / "round-1.md").read_text(encoding="utf-8"))

    def test_status_comes_from_findings_not_verdict(self):
        _, out, _ = self.run_main(FakeCodex({"verdict": "APPROVE", "findings": [finding("blocker")]}))
        self.assertIn("status=OPEN blocker=1", out)

    def test_over_the_limit_shows_blockers_first_and_names_the_rest(self):
        findings = [finding("major", f"M{i}") for i in range(1, 7)] + [finding("blocker", "B1")]
        _, out, _ = self.run_main(FakeCodex({"verdict": "CHANGES", "findings": findings}))
        self.assertIn("blocker=1 major=6 extra=2", out)
        report = (self.out / "round-1.md").read_text(encoding="utf-8")
        rows = [line.split("|")[1].strip() for line in report.splitlines() if line.startswith("| ")][1:]
        self.assertEqual(rows, ["B1", "M1", "M2", "M3", "M4"])
        self.assertIn("2 more finding(s)", report)
        saved = json.loads((self.out / "round-1.json").read_text(encoding="utf-8"))
        self.assertEqual(len(saved["findings"]), 7)

    def test_prompt_states_the_same_limit_and_severities(self):
        body = sr.prompt_body()
        self.assertIn(f"at most {sr.MAX_FINDINGS} findings", body)
        for severity in sr.SEVERITIES:
            self.assertIn(f"`{severity}`", body)

    def test_usage_missing_prints_question_marks(self):
        self.assertIsNone(sr.usage_from('{"type": "turn.completed"}\nnot json\n'))
        both = "\n".join(json.dumps({"type": "turn.completed", "usage": {"input_tokens": n, "output_tokens": 1}})
                         for n in (10, 5))
        self.assertEqual(sr.usage_from(both), {"input_tokens": 15, "cached_input_tokens": 0, "output_tokens": 2})

    def test_fail_closed_cases(self):
        cases = [
            (FakeCodex(code=2), "exited 2"),
            (FakeCodex(), "no answer file"),
            (FakeCodex("not json"), "not JSON"),
            (FakeCodex({"verdict": "APPROVE"}), "no findings list"),
            (FakeCodex({"verdict": "APPROVE", "findings": [finding("minor")]}), "severity"),
        ]
        for i, (fake, message) in enumerate(cases):
            self.out = self.tmp / f"fail{i}"
            code, out, err = self.run_main(fake)
            self.assertEqual(code, 1, message)
            self.assertIn(message, err)
            self.assertNotIn("status=", out)

    def test_second_review_of_the_same_table_fails_without_calling_codex(self):
        self.run_main(FakeCodex({"verdict": "APPROVE", "findings": []}))
        fake = FakeCodex({"verdict": "APPROVE", "findings": []})
        code, _, err = self.run_main(fake)
        self.assertEqual(code, 1)
        self.assertIn("already has a review", err)
        self.assertEqual(fake.calls, [])


if __name__ == "__main__":
    unittest.main()
