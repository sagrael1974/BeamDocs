"""Small adb library for emulator-only device QA (stdlib only).

Every adb call goes through one injectable runner so unit tests use a fake.
Safety: only the synthetic AVDs BeamDocs_D0 / BeamDocs_D1 are accepted; there
is no override. The library never uninstalls anything and never clears data.
"""
import os
import re
import shutil
import struct
import subprocess
import xml.etree.ElementTree as ET
import zlib

PACKAGE = "com.rafaelpaula.beamdocs"
ALLOWED_AVDS = ("BeamDocs_D0", "BeamDocs_D1", "BeamDocs_D2")
EMULATOR_SERIAL = re.compile(r"^emulator-\d+$")
BOUNDS = re.compile(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]")
PNG_MAGIC = b"\x89PNG\r\n\x1a\n"
REMOTE_DUMP = "/sdcard/bd_qa_dump.xml"
REMOTE_SHOT = "/sdcard/bd_qa_shot.png"
SELECTOR_KEYS = ("text", "resource_id", "content_desc")


class QaError(Exception):
    """A QA step or guard failed; the message is safe to print."""


class Result:
    def __init__(self, rc=0, out=b"", err=b""):
        self.rc = rc
        self.out = out
        self.err = err

    @property
    def text(self):
        return self.out.decode("utf-8", "replace")


def find_adb(env=None, which=shutil.which, exists=os.path.exists):
    env = os.environ if env is None else env
    candidates = []
    for var in ("ANDROID_HOME", "ANDROID_SDK_ROOT"):
        if env.get(var):
            candidates.append(os.path.join(env[var], "platform-tools", "adb.exe"))
            candidates.append(os.path.join(env[var], "platform-tools", "adb"))
    if env.get("LOCALAPPDATA"):
        candidates.append(os.path.join(env["LOCALAPPDATA"], "Android", "Sdk", "platform-tools", "adb.exe"))
    for path in candidates:
        if exists(path):
            return path
    found = which("adb")
    if found:
        return found
    raise QaError("adb not found (set ANDROID_HOME or add adb to PATH)")


def needs_msys_fix(args):
    """MSYS_NO_PATHCONV is only wanted for adb calls with /sdcard paths."""
    return any(isinstance(a, str) and a.startswith("/sdcard") for a in args)


def make_runner(adb_path):
    def run(args, timeout=60):
        env = dict(os.environ)
        if needs_msys_fix(args):
            env["MSYS_NO_PATHCONV"] = "1"
        try:
            p = subprocess.run([adb_path] + list(args), capture_output=True, timeout=timeout, env=env)
        except subprocess.TimeoutExpired:
            raise QaError("adb timed out: " + " ".join(args[:4]))
        return Result(p.returncode, p.stdout, p.stderr)
    return run


def check_guard(serial, run):
    """Refuse anything but a BeamDocs_D0/D1 emulator. First adb call is `emu avd name`."""
    if not EMULATOR_SERIAL.match(serial or ""):
        raise QaError("refused: serial is not an emulator-NNNN serial")
    res = run(["-s", serial, "emu", "avd", "name"], 30)
    lines = [ln.strip() for ln in res.text.splitlines() if ln.strip()]
    name = lines[0] if lines else ""
    if res.rc != 0 or name not in ALLOWED_AVDS:
        raise QaError("refused: AVD is not one of " + ", ".join(ALLOWED_AVDS))
    return name


# ---- UI dump parsing -------------------------------------------------------

def parse_nodes(xml_text):
    """Return a list of dicts: text, resource_id, content_desc, bounds (l,t,r,b)."""
    root = ET.fromstring(xml_text)
    nodes = []
    for el in root.iter("node"):
        m = BOUNDS.fullmatch(el.get("bounds", ""))
        if not m:
            continue
        nodes.append({
            "text": el.get("text", ""),
            "resource_id": el.get("resource-id", ""),
            "content_desc": el.get("content-desc", ""),
            "package": el.get("package", ""),
            "bounds": tuple(int(g) for g in m.groups()),
        })
    return nodes


def selector_of(step):
    keys = [k for k in SELECTOR_KEYS if step.get(k) is not None]
    if len(keys) != 1:
        raise QaError("selector needs exactly one of text, resource_id, content_desc")
    key = keys[0]
    mode = step.get("match", "exact")
    if mode not in ("exact", "contains"):
        raise QaError("match must be exact or contains")
    return key, step[key], mode


def describe_selector(sel):
    key, value, mode = sel
    return "%s %s %r" % (key, "~" if mode == "contains" else "=", value)


def find_nodes(nodes, sel):
    key, value, mode = sel
    if mode == "exact":
        return [n for n in nodes if n[key] == value]
    return [n for n in nodes if value in n[key]]


def center(bounds):
    l, t, r, b = bounds
    return (l + r) // 2, (t + b) // 2


# ---- PNG black detection ---------------------------------------------------

def png_is_black(data):
    """True when every pixel's colour channels are zero (alpha ignored).

    Supports 8-bit grayscale/RGB/RGBA/gray+alpha, non-interlaced PNGs, which is
    what screencap produces. Raises QaError for anything else.
    """
    if data[:8] != PNG_MAGIC:
        raise QaError("not a PNG")
    pos, idat, header = 8, [], None
    while pos + 8 <= len(data):
        length, kind = struct.unpack(">I4s", data[pos:pos + 8])
        body = data[pos + 8:pos + 8 + length]
        pos += 12 + length
        if kind == b"IHDR":
            header = struct.unpack(">IIBBBBB", body)
        elif kind == b"IDAT":
            idat.append(body)
        elif kind == b"IEND":
            break
    if header is None or not idat:
        raise QaError("truncated PNG")
    width, height, depth, ctype, _, _, interlace = header
    channels = {0: 1, 2: 3, 4: 2, 6: 4}.get(ctype)
    if depth != 8 or interlace != 0 or channels is None:
        raise QaError("unsupported PNG format")
    color = channels - (1 if ctype in (4, 6) else 0)
    raw = zlib.decompress(b"".join(idat))
    if not any(raw):
        return True  # fast path: every byte (filters included) is zero
    stride = width * channels
    if len(raw) < height * (stride + 1):
        raise QaError("truncated PNG data")
    prev = bytes(stride)
    prev_zero = True
    for y in range(height):
        off = y * (stride + 1)
        ftype, line = raw[off], raw[off + 1:off + 1 + stride]
        if ftype == 0 or (ftype == 2 and prev_zero):
            row = line
        else:
            row = _unfilter(ftype, line, prev, channels)
        for px in range(0, stride, channels):
            if any(row[px:px + color]):
                return False
        prev = bytes(row)
        prev_zero = not any(prev)
    return True


def _unfilter(ftype, line, prev, bpp):
    out = bytearray(len(line))
    for i, x in enumerate(line):
        a = out[i - bpp] if i >= bpp else 0
        b = prev[i]
        c = prev[i - bpp] if i >= bpp else 0
        if ftype == 1:
            p = a
        elif ftype == 2:
            p = b
        elif ftype == 3:
            p = (a + b) >> 1
        elif ftype == 4:
            pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
            p = a if pa <= pb and pa <= pc else (b if pb <= pc else c)
        else:
            raise QaError("bad PNG filter")
        out[i] = (x + p) & 255
    return out


# ---- Device ----------------------------------------------------------------

class Device:
    def __init__(self, serial, run):
        self.serial = serial
        self._run = run
        self.avd = check_guard(serial, run)

    def adb(self, *args, timeout=60):
        return self._run(["-s", self.serial] + [str(a) for a in args], timeout)

    def shell(self, *args, timeout=60):
        return self.adb("shell", *args, timeout=timeout)

    def pull(self, remote, local):
        local = os.path.abspath(local)
        if re.match(r"^/[A-Za-z]/", local):
            raise QaError("host path must be a native path, not /c/...")
        res = self.adb("pull", remote, local)
        if res.rc != 0:
            raise QaError("adb pull failed")

    def dump(self, local_path, windows=False, attempts=3):
        """uiautomator dump + pull; returns the XML text, saved at local_path."""
        cmd = ["uiautomator", "dump"] + (["--windows"] if windows else []) + [REMOTE_DUMP]
        for _ in range(attempts):
            res = self.shell(*cmd)
            if res.rc == 0 and "dumped to" in res.text.lower():
                self.pull(REMOTE_DUMP, local_path)
                with open(local_path, "r", encoding="utf-8", errors="replace") as fh:
                    return fh.read()
        raise QaError("uiautomator dump failed")

    def screenshot(self, local_path):
        """Returns 'ok' or 'black'. Uses screencap + pull, never exec-out."""
        res = self.shell("screencap", "-p", REMOTE_SHOT)
        if res.rc != 0:
            raise QaError("screencap failed")
        try:
            self.pull(REMOTE_SHOT, local_path)
        finally:
            self.shell("rm", "-f", REMOTE_SHOT)
        with open(local_path, "rb") as fh:
            data = fh.read()
        return "black" if png_is_black(data) else "ok"
