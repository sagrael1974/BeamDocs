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

THREAD = "01a21f13-0000-7f70-ae84-08254ed11f3d"


def finding(sev, fid="F1"):
    return {"id": fid, "severity": sev, "target": "AC1", "problem": "p", "proposal": "x", "evidence": ""}


class FakeCodex:
    """Writes `answers` in turn to the -o file; records argv and stdin."""

    def __init__(self, answers, code=0, thread=True):
        self.answers = list(answers)
        self.code = code
        self.thread = thread
        self.calls = []

    def __call__(self, argv, stdin_text, cwd):
        self.calls.append((list(argv), stdin_text))
        if self.code:
            return self.code, "", "boom\n"
        out = argv[argv.index("-o") + 1]
        answer = self.answers.pop(0)
        Path(out).write_text(answer if isinstance(answer, str) else json.dumps(answer), encoding="utf-8")
        events = json.dumps({"type": "thread.started", "thread_id": THREAD}) if self.thread else ""
        done = {"type": "turn.completed", "usage": {"input_tokens": 1000, "cached_input_tokens": 800,
                                                    "output_tokens": 50}}
        return 0, events + "\n" + json.dumps(done) + "\n", ""


class ScopeReviewTest(unittest.TestCase):
    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp())
        self.scope = self.tmp / "scope.md"
        self.scope.write_text("| AC1 | works |\n", encoding="utf-8")
        self.reply = self.tmp / "reply.md"
        self.reply.write_text("F1 accepted\n", encoding="utf-8")
        self.out = self.tmp / "review"

    def run_main(self, fake, *extra):
        argv = ["--scope", str(self.scope), "--out", str(self.out)] + list(extra)
        so, se = io.StringIO(), io.StringIO()
        with redirect_stdout(so), redirect_stderr(se):
            code = sr.main(argv, run=fake)
        return code, so.getvalue(), se.getvalue()

    def test_round1_open_on_major_and_saves_thread(self):
        fake = FakeCodex([{"verdict": "CHANGES", "findings": [finding("major")]}])
        code, out, _ = self.run_main(fake, "--plan", "docs/codex/PAGE_TOOLS_PLAN.md")
        self.assertEqual(code, 0)
        report = self.out / "round-1.md"
        self.assertEqual(out.strip().splitlines()[-1],
                         "scope-review round=1 status=OPEN blocker=0 major=1 minor=0 "
                         f"tokens_in=1000 cached=800 tokens_out=50 out={report}")
        self.assertEqual((self.out / "thread.txt").read_text().strip(), THREAD)
        argv, stdin = fake.calls[0]
        self.assertEqual(argv[:2], ["codex", "exec"])
        self.assertIn("read-only", argv)
        self.assertIn("mcp_servers={}", argv)
        self.assertEqual(argv[argv.index("-m") + 1], "gpt-6.2-sol")
        self.assertIn('model_reasoning_effort="high"', argv)
        self.assertIn("| AC1 | works |", stdin)
        self.assertIn("PAGE_TOOLS_PLAN.md", stdin)
        self.assertIn("second reviewer", stdin)
        self.assertTrue((self.out / "round-1.md").is_file())
        self.assertFalse((self.out / "round-1.answer.json").exists())

    def test_status_comes_from_findings_not_verdict(self):
        fake = FakeCodex([{"verdict": "CHANGES", "findings": [finding("minor")]}])
        _, out, _ = self.run_main(fake)
        self.assertIn("status=CLEAN", out)
        fake = FakeCodex([{"verdict": "APPROVE", "findings": [finding("blocker")]}])
        self.out = self.tmp / "review2"
        _, out, _ = self.run_main(fake)
        self.assertIn("status=OPEN blocker=1", out)

    def test_reply_resumes_same_thread_with_reply_and_revised_table(self):
        fake = FakeCodex([{"verdict": "CHANGES", "findings": [finding("major")]},
                          {"verdict": "APPROVE", "findings": []}])
        self.run_main(fake)
        code, out, _ = self.run_main(fake, "--reply", str(self.reply))
        self.assertEqual(code, 0)
        self.assertIn("round=2 status=CLEAN", out)
        argv, stdin = fake.calls[1]
        self.assertEqual(argv[:4], ["codex", "exec", "resume", THREAD])
        self.assertEqual(argv[argv.index("-m") + 1], "gpt-6.2-sol")
        # `codex exec resume` rejects --sandbox; read-only must come from the config key.
        self.assertNotIn("--sandbox", argv)
        self.assertEqual(argv[argv.index('sandbox_mode="read-only"') - 1], "-c")
        round1_argv = fake.calls[0][0]
        self.assertEqual(round1_argv[round1_argv.index("--sandbox") + 1], "read-only")
        self.assertIn("F1 accepted", stdin)
        self.assertIn("| AC1 | works |", stdin)

    def test_usage_missing_prints_question_marks(self):
        self.assertIsNone(sr.usage_from('{"type": "turn.completed"}\nnot json\n'))
        both = "\n".join(json.dumps({"type": "turn.completed", "usage": {"input_tokens": n, "output_tokens": 1}})
                         for n in (10, 5))
        self.assertEqual(sr.usage_from(both), {"input_tokens": 15, "cached_input_tokens": 0, "output_tokens": 2})

    def test_default_allows_one_follow_up_round_only(self):
        fake = FakeCodex([{"verdict": "CHANGES", "findings": [finding("major")]}] * 2)
        self.assertEqual(self.run_main(fake)[0], 0)
        self.assertEqual(self.run_main(fake, "--reply", str(self.reply))[0], 3)
        code, _, err = self.run_main(fake, "--reply", str(self.reply))
        self.assertEqual(code, 1)
        self.assertIn("over --max-rounds 2", err)
        self.assertEqual(len(fake.calls), 2)

    def test_open_at_last_round_exits_3(self):
        fake = FakeCodex([{"verdict": "CHANGES", "findings": [finding("major")]}] * 2)
        self.run_main(fake, "--max-rounds", "2")
        code, _, _ = self.run_main(fake, "--reply", str(self.reply), "--max-rounds", "2")
        self.assertEqual(code, 3)

    def test_round_over_cap_fails_without_calling_codex(self):
        fake = FakeCodex([{"verdict": "CHANGES", "findings": [finding("major")]}])
        self.run_main(fake, "--max-rounds", "1")
        code, _, err = self.run_main(fake, "--reply", str(self.reply), "--max-rounds", "1")
        self.assertEqual(code, 1)
        self.assertIn("ask Rafael", err)
        self.assertEqual(len(fake.calls), 1)

    def test_fail_closed_cases(self):
        cases = [
            (FakeCodex([], code=2), "exited 2"),
            (FakeCodex(["not json"]), "not JSON"),
            (FakeCodex([{"verdict": "APPROVE"}]), "no findings list"),
            (FakeCodex([{"verdict": "APPROVE", "findings": [{"id": "F1", "severity": "huge", "problem": "p"}]}]),
             "severity"),
            (FakeCodex([{"verdict": "APPROVE", "findings": []}], thread=False), "no thread id"),
        ]
        for i, (fake, message) in enumerate(cases):
            self.out = self.tmp / f"fail{i}"
            code, out, err = self.run_main(fake)
            self.assertEqual(code, 1, message)
            self.assertIn(message, err)
            self.assertNotIn("status=CLEAN", out)

    def test_reply_without_round1_fails(self):
        code, _, err = self.run_main(FakeCodex([]), "--reply", str(self.reply))
        self.assertEqual(code, 1)
        self.assertIn("earlier round", err)

    def test_second_round1_on_same_out_fails(self):
        fake = FakeCodex([{"verdict": "APPROVE", "findings": []}])
        self.run_main(fake)
        code, _, err = self.run_main(fake)
        self.assertEqual(code, 1)
        self.assertIn("already has a round", err)


if __name__ == "__main__":
    unittest.main()
