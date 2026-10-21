"""Operator entry point for a disposable emulator and a fresh screen-only tester."""

import argparse
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import shutil
import socket
import subprocess
import time
import uuid

ROOT = Path(__file__).resolve().parents[2]
PACKAGE = "com.rafaelpaula.beamdocs"


def checked(command, **kwargs):
    return subprocess.run([str(part) for part in command], check=True,
                          capture_output=True, timeout=90, **kwargs).stdout


def synthetic_pdf():
    content = b"BT /F1 22 Tf 60 750 Td (SYNTHETIC QA DOCUMENT) Tj 0 -40 Td (Receipt 2026-001 - EUR 42.00) Tj ET"
    objects = [b"<< /Type /Catalog /Pages 2 0 R >>",
               b"<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
               b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>",
               b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
               b"<< /Length " + str(len(content)).encode() + b" >>\nstream\n" + content + b"\nendstream"]
    data, offsets = b"%PDF-1.4\n", [0]
    for number, obj in enumerate(objects, 1):
        offsets.append(len(data))
        data += f"{number} 0 obj\n".encode() + obj + b"\nendobj\n"
    xref = len(data)
    data += b"xref\n0 6\n0000000000 65535 f \n"
    data += b"".join(f"{offset:010d} 00000 n \n".encode() for offset in offsets[1:])
    return data + f"trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n{xref}\n%%EOF\n".encode()


def free_port():
    # ADB uses port+1 as well. Never attach to an existing emulator implicitly.
    # Stay above the normal ADB server's default auto-scan range (through 5585),
    # so another host key cannot trigger an authorization dialog in this guest.
    for port in range(5600, 5680, 2):
        try:
            with socket.socket() as first, socket.socket() as second:
                first.bind(("127.0.0.1", port))
                second.bind(("127.0.0.1", port + 1))
                return port
        except OSError:
            continue
    raise RuntimeError("No free emulator port pair")


def stop_owned_emulator(adb_command, serial, expected_name):
    try:
        actual_name = checked([*adb_command, "-s", serial, "emu", "avd", "name"]).decode().splitlines()[0].strip()
        if actual_name == expected_name:
            checked([*adb_command, "-s", serial, "emu", "kill"])
    except (OSError, subprocess.SubprocessError, IndexError):
        pass


def prepare(args):
    sdk = args.sdk.resolve()
    adb, emulator = sdk / "platform-tools/adb.exe", sdk / "emulator/emulator.exe"
    image = sdk / args.image
    for required in (adb, emulator, image / "system.img"):
        if not required.exists():
            raise RuntimeError(f"Missing Android SDK component: {required}")
    apk = args.apk.resolve()
    if not apk.is_file():
        raise RuntimeError("Build the APK before preparing the emulator")
    run_dir = args.output.resolve() / uuid.uuid4().hex[:12]
    run_dir.mkdir(parents=True, exist_ok=False)
    # Freeze the input: a concurrent build must not change the installed APK
    # after its identity has been recorded.
    source_modified = apk.stat().st_mtime
    shutil.copyfile(apk, run_dir / "application.apk")
    apk = run_dir / "application.apk"
    name = "BeamDocs_FirstUser_" + run_dir.name
    avd_home = run_dir / "avd"
    avd_dir = avd_home / (name + ".avd")
    avd_dir.mkdir(parents=True)
    (avd_home / (name + ".ini")).write_text(
        f"avd.ini.encoding=UTF-8\npath={avd_dir}\ntarget=android-37.0\n", encoding="utf-8")
    config = {"AvdId": name, "avd.ini.displayname": name, "avd.ini.encoding": "UTF-8",
              "abi.type": "x86_64", "hw.cpu.arch": "x86_64", "hw.cpu.ncore": "4",
              "hw.ramSize": "4096", "hw.lcd.width": "1080", "hw.lcd.height": "1920",
              "hw.lcd.density": "420", "hw.gpu.enabled": "yes", "hw.gpu.mode": "auto",
              "hw.keyboard": "yes", "hw.camera.back": "virtualscene", "hw.camera.front": "none",
              "hw.mainKeys": "no", "hw.battery": "yes", "hw.sdCard": "no",
              "disk.dataPartition.size": "4G", "image.sysdir.1": str(image) + os.sep,
              "PlayStore.enabled": "true", "tag.id": "google_apis_playstore",
              "tag.display": "Google Play", "showDeviceFrame": "no"}
    (avd_dir / "config.ini").write_text(
        "".join(f"{key}={value}\n" for key, value in config.items()), encoding="utf-8")
    port = free_port()
    serial = f"emulator-{port}"
    with socket.socket() as listener:
        listener.bind(("127.0.0.1", 0))
        server_port = listener.getsockname()[1]
    android_home = run_dir / "android-home"
    android_home.mkdir()
    checked([adb, "keygen", android_home / "adbkey"])
    environment = {**os.environ, "ANDROID_AVD_HOME": str(avd_home),
                   "ANDROID_HOME": str(sdk), "ANDROID_SDK_ROOT": str(sdk),
                   "ANDROID_USER_HOME": str(android_home), "ANDROID_EMULATOR_HOME": str(android_home),
                   "ADB_VENDOR_KEYS": str(android_home / "adbkey"),
                   "ADB_SERVER_SOCKET": f"tcp:127.0.0.1:{server_port}",
                   "ANDROID_ADB_SERVER_PORT": str(server_port)}
    adb_command = [adb, "-P", str(server_port)]
    checked([*adb_command, "start-server"], env=environment)
    command = [str(emulator), "-avd", name, "-port", str(port), "-no-snapshot",
               "-no-boot-anim", "-no-audio", "-prop", "persist.sys.locale=pl-PL"]
    if not args.visible:
        command.append("-no-window")
    flags = subprocess.CREATE_NO_WINDOW if os.name == "nt" and not args.visible else 0
    with (run_dir / "emulator.log").open("wb") as log:
        process = subprocess.Popen(command, env=environment, stdout=log, stderr=log,
                                   creationflags=flags)
    print(f"Emulator PID {process.pid}; run directory: {run_dir}", flush=True)
    manifest = {"adb": str(adb), "adb_server_port": server_port, "serial": serial, "avd": name,
                "emulator_pid": process.pid, "created_utc": datetime.now(timezone.utc).isoformat(),
                "apk_sha256": hashlib.sha256(apk.read_bytes()).hexdigest(),
                "apk_modified_utc": datetime.fromtimestamp(source_modified, timezone.utc).isoformat(),
                "image": str(image), "ram_mb": 4096, "locale": "pl-PL", "fresh_install": True, "synthetic_only": True}
    (run_dir / "manifest.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")
    deadline = time.monotonic() + 240
    try:
        while time.monotonic() < deadline:
            if process.poll() is not None:
                raise RuntimeError("Emulator exited; inspect emulator.log")
            result = subprocess.run([str(part) for part in [*adb_command, "-s", serial, "shell", "getprop", "sys.boot_completed"]],
                                    capture_output=True, timeout=10)
            if result.returncode == 0 and result.stdout.strip() == b"1":
                break
            time.sleep(3)
        else:
            raise RuntimeError("Emulator boot timed out; inspect emulator.log")
        actual_name = checked([*adb_command, "-s", serial, "emu", "avd", "name"]).decode().splitlines()[0].strip()
        if actual_name != name:
            raise RuntimeError("Emulator identity mismatch; refusing to install")
        checked([*adb_command, "-s", serial, "install", apk])
        fixture = run_dir / "synthetic-receipt.pdf"
        fixture.write_bytes(synthetic_pdf())
        checked([*adb_command, "-s", serial, "shell", "mkdir", "-p", "/sdcard/Download"])
        checked([*adb_command, "-s", serial, "push", fixture, "/sdcard/Download/synthetic-receipt.pdf"])
        checked([*adb_command, "-s", serial, "shell", "cmd", "locale", "set-device-locale", "pl-PL"])
        checked([*adb_command, "-s", serial, "shell", "input", "keyevent", "224"])
        checked([*adb_command, "-s", serial, "shell", "wm", "dismiss-keyguard"])
        activity = checked([*adb_command, "-s", serial, "shell", "cmd", "package", "resolve-activity",
                            "--brief", PACKAGE]).decode().strip().splitlines()[-1]
        if not activity.startswith(PACKAGE + "/"):
            raise RuntimeError("BeamDocs launch activity could not be resolved")
        checked([*adb_command, "-s", serial, "shell", "am", "start", "-W", "-n", activity])
        focus_deadline = time.monotonic() + 30
        while time.monotonic() < focus_deadline:
            windows = checked([*adb_command, "-s", serial, "shell", "dumpsys", "window"]).decode(errors="replace")
            if any("mCurrentFocus=" in line and PACKAGE + "/" in line for line in windows.splitlines()):
                break
            time.sleep(1)
        else:
            raise RuntimeError("BeamDocs is not foreground; refusing to start a first-use test")
        (run_dir / "ready").write_text("Fresh install prepared", encoding="utf-8")
        print(f"Ready: {run_dir / 'manifest.json'}", flush=True)
    except BaseException:
        stop_owned_emulator(adb_command, serial, name)
        if process.poll() is None:
            process.terminate()
        try:
            checked([*adb_command, "kill-server"])
        except (OSError, subprocess.SubprocessError):
            pass
        raise


def start(args):
    from launcher import start as start_codex

    manifest = args.manifest.resolve()
    if not manifest.is_file():
        raise RuntimeError("Prepare a fresh emulator first")
    start_codex(manifest, args.persona)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    setup = commands.add_parser("prepare", help="Create and boot a NEW disposable emulator; never wipe existing devices")
    setup.add_argument("--sdk", type=Path, default=Path(os.environ["USERPROFILE"]) / "AppData/Local/Android/Sdk")
    setup.add_argument("--image", default="system-images/android-37.0/google_apis_playstore_ps16k/x86_64")
    setup.add_argument("--apk", type=Path, default=ROOT / "app/build/outputs/apk/debug/app-debug.apk")
    setup.add_argument("--output", type=Path, default=ROOT / "tmp/first-user")
    setup.add_argument("--visible", action="store_true", help="Show the emulator window")
    setup.set_defaults(action=prepare)
    test = commands.add_parser("start", help="Start a hook-guarded tester using the existing Codex login")
    test.add_argument("--manifest", type=Path, required=True)
    test.add_argument("--persona", choices=("experienced-organizer", "new-user"),
                      default="experienced-organizer", help="User perspective; default: experienced organizer")
    test.set_defaults(action=start)
    probe_parser = commands.add_parser("probe", help="Verify live hook denials without viewing the application")
    probe_parser.add_argument("--manifest", type=Path, required=True)
    def run_probe(args):
        from launcher import probe
        probe(args.manifest.resolve())
    probe_parser.set_defaults(action=run_probe)
    args = parser.parse_args()
    args.action(args)
