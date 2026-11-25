"""Run a JSON device-QA scenario on a BeamDocs emulator and keep evidence.

Usage:
  python -I scripts/qa/run_scenario.py <scenario.json> --serial emulator-5554 \
      --out tmp/<slice>-qa/<name>
"""
import argparse
import json
import os
import re
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import device as dv  # noqa: E402

BLACK_NOTE = "screenshot: black (FLAG_SECURE) — dump is the evidence"
KINDS = ("install", "launch", "tap", "keyevent", "wait_for", "assert_present",
         "assert_absent", "dump", "screenshot", "font_scale", "wm_size", "back",
         "sleep_ms")
SIZE = re.compile(r"^\d{3,5}x\d{3,5}$")
KEY = re.compile(r"^[A-Za-z0-9_]+$")


def load_scenario(path):
    with open(path, "r", encoding="utf-8") as fh:
        sc = json.load(fh)
    if not isinstance(sc, dict) or not sc.get("name") or not isinstance(sc.get("steps"), list):
        raise dv.QaError("scenario needs a name and a steps list")
    for i, st in enumerate(sc["steps"], 1):
        if not isinstance(st, dict) or st.get("kind") not in KINDS:
            raise dv.QaError("step %d: unknown kind" % i)
    return sc


class Runner:
    def __init__(self, dev, out_dir, sleep=time.sleep, clock=time.monotonic):
        self.dev, self.out_dir = dev, out_dir
        self.sleep, self.clock = sleep, clock
        self.files = []

    def _path(self, n, kind, ext):
        name = "%02d_%s.%s" % (n, kind, ext)
        if name not in self.files:
            self.files.append(name)
        return os.path.join(self.out_dir, name)

    def _dump(self, n, kind, step):
        return self.dev.dump(self._path(n, kind, "xml"), windows=bool(step.get("windows")))

    def _match(self, n, kind, step):
        sel = dv.selector_of(step)
        nodes = dv.find_nodes(dv.parse_nodes(self._dump(n, kind, step)), sel)
        return sel, nodes

    def run_step(self, n, step):
        """Return a short detail string; raise QaError on failure."""
        kind, dev = step["kind"], self.dev
        if kind == "install":
            apk = os.path.abspath(str(step.get("apk", "")))
            if not step.get("apk") or not os.path.isfile(apk):
                raise dv.QaError("apk not found")
            res = dev.adb("install", "-r", apk, timeout=300)
            if res.rc != 0 or "Success" not in res.text:
                raise dv.QaError("install failed")
            return "install -r " + os.path.basename(apk)
        if kind == "launch":
            res = dev.shell("monkey", "-p", dv.PACKAGE, "-c", "android.intent.category.LAUNCHER", "1")
            if res.rc != 0 or "No activities found" in res.text or "monkey aborted" in res.text:
                raise dv.QaError("launch failed")
            return dv.PACKAGE
        if kind == "tap":
            sel, nodes = self._match(n, kind, step)
            idx = int(step.get("index", 0))
            if idx < 0 or idx >= len(nodes):
                raise dv.QaError("not found: " + dv.describe_selector(sel))
            x, y = dv.center(nodes[idx]["bounds"])
            if dev.shell("input", "tap", x, y).rc != 0:
                raise dv.QaError("input tap failed")
            return "%s at %d,%d" % (dv.describe_selector(sel), x, y)
        if kind in ("keyevent", "back"):
            key = "KEYCODE_BACK" if kind == "back" else str(step.get("key", ""))
            if not KEY.match(key):
                raise dv.QaError("bad key")
            dev.shell("input", "keyevent", key)
            return key
        if kind == "wait_for":
            deadline = self.clock() + step.get("timeout_ms", 10000) / 1000.0
            sel = dv.selector_of(step)
            while True:
                try:
                    _, nodes = self._match(n, kind, step)
                except dv.QaError:
                    nodes = []  # a flaky dump is retried until the deadline
                if nodes:
                    return "found " + dv.describe_selector(sel)
                if self.clock() >= deadline:
                    raise dv.QaError("timeout: " + dv.describe_selector(sel))
                self.sleep(0.7)
        if kind in ("assert_present", "assert_absent"):
            sel = dv.selector_of(step)
            all_nodes = dv.parse_nodes(self._dump(n, kind, step))
            if kind == "assert_absent" and not any(x["package"] == dv.PACKAGE for x in all_nodes):
                raise dv.QaError("assert_absent: BeamDocs is not in the foreground")
            nodes = dv.find_nodes(all_nodes, sel)
            if (kind == "assert_present") != bool(nodes):
                raise dv.QaError("%s failed: %s" % (kind, dv.describe_selector(sel)))
            return dv.describe_selector(sel)
        if kind == "dump":
            xml = self._dump(n, kind, step)
            return "saved %s (%d nodes)" % (self.files[-1], len(dv.parse_nodes(xml)))
        if kind == "screenshot":
            state = dev.screenshot(self._path(n, kind, "png"))
            return BLACK_NOTE if state == "black" else "saved " + self.files[-1]
        if kind == "font_scale":
            value = float(step.get("value"))
            dev.shell("settings", "put", "system", "font_scale", repr(value))
            return "font_scale %s" % value
        if kind == "wm_size":
            size = str(step.get("size", ""))
            if size == "reset":
                dev.shell("wm", "size", "reset")
            elif SIZE.match(size):
                dev.shell("wm", "size", size)
            else:
                raise dv.QaError("bad size")
            return "wm size " + size
        if kind == "sleep_ms":
            ms = int(step.get("ms", 0))
            self.sleep(ms / 1000.0)
            return "%d ms" % ms
        raise dv.QaError("unknown kind")


def run_scenario(scenario, dev, out_dir, echo=print, sleep=time.sleep, clock=time.monotonic):
    """Run all steps; True only when every executed step passed."""
    os.makedirs(out_dir, exist_ok=True)
    r = Runner(dev, out_dir, sleep, clock)
    results, log_lines, ok = [], [], True
    for n, step in enumerate(scenario["steps"], 1):
        kind = step["kind"]
        try:
            detail, status = r.run_step(n, step), "PASS"
        except (dv.QaError, ValueError, TypeError, OSError) as exc:
            detail, status = str(exc) or exc.__class__.__name__, "FAIL"
        except Exception as exc:  # e.g. malformed dump XML; keep the message generic
            detail, status = "error: " + exc.__class__.__name__, "FAIL"
        line = "%s %d %s %s" % (status, n, kind, detail)
        echo(line)
        log_lines.append(line)
        results.append({"n": n, "kind": kind, "status": status, "detail": detail})
        if status == "FAIL":
            ok = False
            if not step.get("continue_on_fail"):
                break
    final = "SCENARIO %s %s" % ("PASS" if ok else "FAIL", scenario["name"])
    echo(final)
    log_lines.append(final)
    with open(os.path.join(out_dir, "result.json"), "w", encoding="utf-8") as fh:
        json.dump({"name": scenario["name"], "serial": dev.serial, "avd": dev.avd,
                   "pass": ok, "steps": results, "files": r.files}, fh, indent=2)
    with open(os.path.join(out_dir, "log.txt"), "w", encoding="utf-8") as fh:
        fh.write("\n".join(log_lines) + "\n")
    return ok


def main(argv=None, run=None):
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("scenario")
    ap.add_argument("--serial", required=True)
    ap.add_argument("--out", required=True)
    args = ap.parse_args(argv)
    try:
        scenario = load_scenario(args.scenario)
        run = run or dv.make_runner(dv.find_adb())
        dev = dv.Device(args.serial, run)
    except (dv.QaError, OSError, ValueError) as exc:
        print("REFUSED/ERROR: %s" % exc)
        return 2
    return 0 if run_scenario(scenario, dev, args.out) else 1


if __name__ == "__main__":
    sys.exit(main())
