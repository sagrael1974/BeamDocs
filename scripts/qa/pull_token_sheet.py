"""Pull the verified Redesign B token sheet (12 PNG) from BeamDocs_D1 to the host.

Usage:
  python -I scripts/qa/pull_token_sheet.py --serial emulator-NNNN --sha <full HEAD SHA> \
      [--dest-root <dir>]        # default: tmp/redesign-b-token-sheet in the repository

The set is published to <dest-root>/<first 8 of the SHA>/ only when the run on the
device finished all its assertions: manifest.json is there, carries this SHA, lists
exactly the 12 expected PNGs, and every PNG matches its recorded size and SHA-256.
Nothing else may be in the directory. Any other outcome exits non-zero and leaves the
previously published set untouched. The set is pulled into a fresh staging directory
under <dest-root> and moved into place only after it passed. Never uninstalls, never
clears device data; the only adb calls are `emu avd name` (the device guard) and `pull`.
"""
import argparse
import hashlib
import json
import os
import shutil
import struct
import sys
import uuid

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import device as dv  # noqa: E402

REMOTE = "/sdcard/Android/data/com.rafaelpaula.beamdocs.core.ui.test/files/redesign-b-token-sheet"
REMOTE_NAME = "redesign-b-token-sheet"
MANIFEST = "manifest.json"
EXPECTED_AVD = "BeamDocs_D1"
EXPECTED_NAMES = sorted(
    "redesign-b-token-sheet-%s-%s-%d.png" % (mode, lang, scale)
    for mode in ("light", "dark") for lang in ("pl", "de") for scale in (100, 150, 200)
)


def png_size(path):
    with open(path, "rb") as fh:
        head = fh.read(24)
    if len(head) < 24 or head[:8] != dv.PNG_MAGIC or head[12:16] != b"IHDR":
        raise dv.QaError("%s is not a PNG" % os.path.basename(path))
    return struct.unpack(">II", head[16:24])


def sha256_of(path):
    digest = hashlib.sha256()
    with open(path, "rb") as fh:
        for block in iter(lambda: fh.read(1 << 20), b""):
            digest.update(block)
    return digest.hexdigest()


def verify(directory, sha):
    """Raise QaError unless directory holds exactly one complete, matching run for sha."""
    manifest_path = os.path.join(directory, MANIFEST)
    if not os.path.isfile(manifest_path):
        raise dv.QaError("no manifest.json: the run did not finish its assertions")
    try:
        with open(manifest_path, "r", encoding="utf-8") as fh:
            manifest = json.load(fh)
        entries = manifest["files"]
        recorded_sha, run_id = manifest["sha"], manifest["runId"]
    except (ValueError, KeyError, TypeError) as err:
        raise dv.QaError("manifest.json is unreadable: %s" % err)
    if recorded_sha != sha:
        raise dv.QaError("manifest is for %s, expected %s" % (recorded_sha, sha))
    if not run_id:
        raise dv.QaError("manifest has no run id")
    names = sorted(e.get("name", "") for e in entries)
    if names != EXPECTED_NAMES:
        raise dv.QaError("manifest lists %s, expected the 12 sheets" % names)
    on_disk = sorted(n for n in os.listdir(directory) if n != MANIFEST)
    if on_disk != EXPECTED_NAMES:
        raise dv.QaError("files on disk differ from the 12 expected: missing %s, unexpected %s" % (
            sorted(set(EXPECTED_NAMES) - set(on_disk)), sorted(set(on_disk) - set(EXPECTED_NAMES))))
    for entry in entries:
        path = os.path.join(directory, entry["name"])
        width, height = png_size(path)
        if (width, height) != (entry.get("width"), entry.get("height")):
            raise dv.QaError("%s is %dx%d, manifest says %sx%s" % (entry["name"], width, height, entry.get("width"), entry.get("height")))
        if sha256_of(path) != entry.get("sha256"):
            raise dv.QaError("%s does not match its SHA-256 in the manifest" % entry["name"])
    return run_id


def publish(stage, final):
    """Move the verified stage over final; a failure leaves the previous final in place."""
    aside = None
    if os.path.exists(final):
        aside = final + ".old-" + uuid.uuid4().hex[:8]
        os.rename(final, aside)
    try:
        os.rename(stage, final)
    except OSError:
        if aside:
            os.rename(aside, final)
        raise
    if aside:
        shutil.rmtree(aside, ignore_errors=True)


def pull_and_publish(run, serial, sha, dest_root):
    if len(sha) != 40 or any(c not in "0123456789abcdef" for c in sha):
        raise dv.QaError("--sha must be the full 40-character HEAD SHA, lower case")
    name = dv.check_guard(serial, run)
    if name != EXPECTED_AVD:
        raise dv.QaError("refused: the token sheet comes from %s only, not %s" % (EXPECTED_AVD, name))
    os.makedirs(dest_root, exist_ok=True)
    stage = os.path.join(dest_root, ".stage-" + uuid.uuid4().hex[:8])
    try:
        os.makedirs(stage)
        res = run(["-s", serial, "pull", REMOTE, stage], 300)
        pulled = os.path.join(stage, REMOTE_NAME)
        if res.rc != 0 or not os.path.isdir(pulled):
            raise dv.QaError("adb pull failed: %s" % res.err.decode("utf-8", "replace").strip()[:200])
        run_id = verify(pulled, sha)
        final = os.path.join(dest_root, sha[:8])
        publish(pulled, final)
        return final, run_id
    finally:
        shutil.rmtree(stage, ignore_errors=True)


def main(argv=None, run=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("--serial", required=True)
    parser.add_argument("--sha", required=True)
    default_root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "tmp", "redesign-b-token-sheet")
    parser.add_argument("--dest-root", default=os.path.normpath(default_root))
    args = parser.parse_args(argv)
    try:
        run = run or dv.make_runner(dv.find_adb())
        final, run_id = pull_and_publish(run, args.serial, args.sha, args.dest_root)
    except dv.QaError as err:
        print("REFUSED %s" % err)
        return 1
    print("OK %s run %s" % (final, run_id))
    return 0


if __name__ == "__main__":
    sys.exit(main())
