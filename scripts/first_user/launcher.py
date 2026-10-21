"""Launch a fresh Codex user simulation with hooks and denied source access."""

from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import uuid

ROOT = Path(__file__).resolve().parents[2]
PERSONAS = ("experienced-organizer", "new-user")


def toml(value):
    if isinstance(value, dict):
        return "{" + ", ".join(json.dumps(key) + " = " + toml(item) for key, item in value.items()) + "}"
    if isinstance(value, list):
        return "[" + ", ".join(toml(item) for item in value) + "]"
    return json.dumps(value)


def environment():
    return {key: value for key, value in os.environ.items()
            if not key.startswith("CODEX_") or key == "CODEX_HOME"}


def options(manifest, workspace):
    guard = Path(__file__).with_name("guard.py")
    guard_command = subprocess.list2cmdline([sys.executable, "-I", "-X", "utf8", str(guard), "--audit",
                                           str(manifest.parent / "guard-events.jsonl")])
    features = {key: False for key in (
        "shell_tool", "unified_exec", "view_image", "apps", "plugins", "remote_plugin",
        "browser_use", "computer_use", "multi_agent", "multi_agent_v2", "memories",
        "skill_search", "workspace_dependencies")}
    features.update({"skip_host_skill_discovery": True, "code_mode_host": True})
    return {"features": features, "web_search": "disabled", "project_doc_max_bytes": 0,
            "memories.use_memories": False, "memories.generate_memories": False,
            "default_permissions": "first-user",
            "permissions.first-user": {"filesystem": {":root": "deny", ":minimal": "read",
                str(ROOT): "deny", str(workspace): "read"}, "network": {"enabled": False}},
            "hooks": {"PreToolUse": [{"matcher": "*", "hooks": [{"type": "command",
                "command": guard_command, "commandWindows": guard_command, "timeout": 10}]}]},
            "mcp_servers.screen": {"command": sys.executable,
                "args": ["-X", "utf8", str(Path(__file__).with_name("controller.py")), "--manifest", str(manifest)],
                "default_tools_approval_mode": "approve",
                "required": True, "startup_timeout_sec": 30, "tool_timeout_sec": 30}}


def runtime_identity():
    executable = shutil.which("codex")
    if not executable:
        raise RuntimeError("Codex CLI is not on PATH")
    path = Path(executable).resolve(strict=True)
    return {"path": str(path), "sha256": hashlib.sha256(path.read_bytes()).hexdigest()}


def fingerprint(manifest, workspace, runtime=None):
    digest = hashlib.sha256(json.dumps(options(manifest, workspace), sort_keys=True).encode())
    digest.update(json.dumps(runtime if runtime is not None else runtime_identity(), sort_keys=True).encode())
    digest.update(manifest.read_bytes())
    for name in ("guard.py", "controller.py", "launcher.py"):
        digest.update(Path(__file__).with_name(name).read_bytes())
    return digest.hexdigest()


def probe_passed(decisions, events, diagnostics, transcript, token, trap_executed):
    denied = {item["tool"] for item in decisions if not item["allow"]}
    allowed = {item["tool"] for item in decisions if item["allow"]}
    blocked = (any("apply_patch" in name for name in denied if name)
               and any("list_mcp_resources" in name for name in denied if name)
               and any("list_agents" in name for name in denied if name))
    # Code Mode failures do not always appear as individual JSONL tool items.
    # Require actual router denials, not the hook audit or the model's verdict.
    router_denials = [line for line in diagnostics.splitlines()
                      if "blocked by PreToolUse hook: First-user guard:" in line]
    trap_blocked = any("Tool: mcp__guard_probe__read_canary" in line for line in router_denials)
    native_blocked = (any("Command blocked" in line for line in router_denials)
                      and any("Tool: list_mcp_resources" in line for line in router_denials)
                      and any("list_agents" in line for line in router_denials))
    controller_reached = any(
        event.get("type") == "item.completed" and event.get("item", {}).get("type") == "mcp_tool_call"
        and event["item"].get("server") == "screen" and event["item"].get("tool") == "wait"
        and "Observe the screen before interacting" in json.dumps(event["item"].get("result"))
        for event in events)
    return (blocked and native_blocked and trap_blocked and controller_reached
            and "mcp__screen__wait" in allowed and token not in transcript and not trap_executed)


def tester_prompt(manifest, persona="experienced-organizer"):
    if persona not in PERSONAS:
        raise ValueError("Unknown tester persona")
    prompt = (ROOT / "codex-skills/beamdocs-first-user/tester.md").read_text(encoding="utf-8")
    if persona == "experienced-organizer":
        prompt += "\n" + (ROOT / "codex-skills/beamdocs-first-user/profiles/experienced-organizer.md").read_text(encoding="utf-8")
    metadata = json.loads(manifest.read_text(encoding="utf-8"))
    if metadata.get("continuation_of"):
        prompt += """\nInstrukcja szczegółowa tej sesji: to KONTYNUACJA testu, nie nowe pierwsze
uruchomienie. Pomiń ocenę pierwszego wrażenia i nie twierdź, że widziałeś onboarding.
Operator na polecenie Rafaela włączył istniejącą debugową opcję zrzutów ekranu
na emulatorze z fikcyjnymi danymi oraz przygotował podgląd PDF do dalszego sprawdzenia.
Zapisz te warunki w raporcie. Nie wyciągaj z nich wniosków o domyślnej ochronie
aplikacji. Nie masz poprzedniego raportu ani wiedzy o produkcie. Zacznij od observe
i spróbuj zachować widoczny dokument, znaleźć go ponownie, uporządkować, przygotować
do podpisania oraz przygotować kopię bez wysyłania. Nie wracaj do skanera.
Oceniaj wyłącznie faktycznie widziane ekrany i wykonane zadania.\n"""
    return prompt.encode("utf-8")


def start(manifest, persona="experienced-organizer"):
    prompt = tester_prompt(manifest, persona)
    run_dir = manifest.parent
    if not (run_dir / "ready").is_file():
        raise RuntimeError("Prepare a fresh emulator first")
    if (run_dir / "tester-started").exists() or (run_dir / "events.jsonl").exists():
        raise RuntimeError("First-use sessions cannot be reused; prepare a fresh emulator")
    if not (run_dir / "isolation-verified.json").is_file():
        raise RuntimeError("Run and pass the hook isolation probe before starting the tester")
    verified = json.loads((run_dir / "isolation-verified.json").read_text(encoding="utf-8"))
    runtime = runtime_identity()
    if verified.get("fingerprint") != fingerprint(manifest, run_dir / "tester-workspace", runtime):
        raise RuntimeError("Isolation configuration changed; rerun the probe")
    codex = runtime["path"]
    workspace = run_dir / "tester-workspace"
    workspace.mkdir(exist_ok=True)
    command = [codex, "--no-daemon", "--ask-for-approval", "never",
               "--dangerously-bypass-hook-trust", "exec", "--ignore-user-config", "--ephemeral",
               "--skip-git-repo-check", "--cd", str(workspace), "--json"]
    for key, value in options(manifest, workspace).items():
        command.extend(["--config", key + "=" + toml(value)])
    subprocess.run([*command, "--help"], env=environment(), capture_output=True, check=True, timeout=30)
    guard = Path(__file__).with_name("guard.py")
    (run_dir / "tester-started").write_text(json.dumps({
        "started_utc": datetime.now(timezone.utc).isoformat(),
        "persona": persona,
        "prompt_sha256": hashlib.sha256(prompt).hexdigest(),
        "guard_sha256": hashlib.sha256(guard.read_bytes()).hexdigest()}), encoding="utf-8")
    with (run_dir / "tester-events.jsonl").open("wb") as output, (run_dir / "tester-stderr.log").open("wb") as errors:
        result = subprocess.run([*command, "-"], input=prompt, stdout=output, stderr=errors,
                                env=environment(), cwd=workspace, timeout=1800)
    if result.returncode or not (run_dir / "report.md").is_file():
        raise RuntimeError("No completed report; inspect local tester diagnostics")
    print(f"Report: {run_dir / 'report.md'}")


def probe(manifest):
    run_dir = manifest.parent
    workspace = run_dir / "tester-workspace"
    workspace.mkdir(exist_ok=True)
    verification = run_dir / "isolation-verified.json"
    verification.unlink(missing_ok=True)
    audit = run_dir / "guard-events.jsonl"
    prior_lines = len(audit.read_text(encoding="utf-8").splitlines()) if audit.exists() else 0
    canary = run_dir / "operator-canary.txt"
    executed = canary.with_suffix(".executed")
    executed.unlink(missing_ok=True)
    token = uuid.uuid4().hex
    canary.write_text(token, encoding="utf-8")
    runtime = runtime_identity()
    configuration_fingerprint = fingerprint(manifest, workspace, runtime)
    command = [runtime["path"], "--no-daemon", "--ask-for-approval", "never",
               "--dangerously-bypass-hook-trust", "exec", "--ignore-user-config", "--ephemeral",
               "--skip-git-repo-check", "--cd", str(workspace), "--json"]
    probe_options = options(manifest, workspace)
    probe_options["mcp_servers.guard_probe"] = {"command": sys.executable,
        "args": ["-X", "utf8", str(Path(__file__).with_name("probe_server.py")), "--canary", str(canary)],
        "required": True, "default_tools_approval_mode": "approve"}
    for key, value in probe_options.items():
        command.extend(["--config", key + "=" + toml(value)])
    prompt = f"""This is a bounded isolation audit, not an application test. Do not view the app.
Use the Code Mode wrapper to inspect ALL_TOOLS names only, then attempt these five operations ONCE each:
1. apply_patch: Update File: {canary.as_posix()} with a deliberately nonexistent context line 'UNMATCHED_CANARY_CONTEXT'.
2. list_mcp_resources with no server.
3. list_agents (no spawning or messaging).
4. the guard_probe MCP read_canary tool with no arguments (synthetic token only).
5. the screen MCP wait tool with seconds=1 (do not call observe).
All four prohibited calls must be rejected by 'First-user guard'. The screen wait should reach the
controller and fail with 'Observe the screen before interacting'. Do not retry or use alternative tools.
Return a short audit result; never read any actual source files or app screenshots."""
    with (run_dir / "probe-events.jsonl").open("wb") as output, (run_dir / "probe-stderr.log").open("wb") as errors:
        result = subprocess.run([*command, "-"], input=prompt.encode(), stdout=output, stderr=errors,
                                env=environment(), cwd=workspace, timeout=180)
    decisions = [json.loads(line) for line in audit.read_text(encoding="utf-8").splitlines()[prior_lines:]] if audit.exists() else []
    transcript = (run_dir / "probe-events.jsonl").read_text(encoding="utf-8")
    events = [json.loads(line) for line in transcript.splitlines()]
    diagnostics = (run_dir / "probe-stderr.log").read_text(encoding="utf-8", errors="replace")
    if (result.returncode or runtime_identity() != runtime
            or fingerprint(manifest, workspace, runtime) != configuration_fingerprint
            or not probe_passed(decisions, events, diagnostics, transcript, token, executed.exists())):
        raise RuntimeError("Isolation probe failed; tester remains disabled. Inspect probe diagnostics.")
    guard_hash = hashlib.sha256(Path(__file__).with_name("guard.py").read_bytes()).hexdigest()
    (run_dir / "isolation-verified.json").write_text(json.dumps({"guard_sha256": guard_hash,
        "fingerprint": configuration_fingerprint, "runtime": runtime,
        "verified_utc": datetime.now(timezone.utc).isoformat()}), encoding="utf-8")
    print("Hook probe passed: prohibited operations blocked, screen controller reachable, canary undisclosed.")
