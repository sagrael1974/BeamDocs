#!/usr/bin/env bash
# Encrypted snapshot of the app's private data on a device, for the phase D
# rollback (docs/codex/MAINTAINABILITY_PLAN.md, D0). Same procedure on the
# emulator and on the phone.
#
#   app_data_snapshot.sh take <serial> <outside-repo/name.enc>
#   app_data_snapshot.sh restore <serial> <name.enc> --confirm-wipe <serial>
#   app_data_snapshot.sh fingerprint <serial>
#
# Run it from Git Bash: PowerShell 5.1 corrupts binary pipes.
#
# A snapshot is only valid on the install it came from. Android Keystore keys
# are not in it and die on uninstall, so never uninstall between take and
# restore. It holds the state at take time and nothing after it.
#
# The app must stay stopped between restore and the end of the comparison:
# WorkManager, OCR and maintenance legitimately change data on start.
#
# Output is limited to directory names, file counts and aggregate digests.
# File names and per-file hashes never leave the device.
#
# The password comes from a hidden prompt, or from BEAMDOCS_SNAPSHOT_PASSWORD
# for synthetic data in automated runs.

set -euo pipefail
export MSYS_NO_PATHCONV=1

PKG="com.rafaelpaula.beamdocs"
ADB="${ADB:-$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe}"
DATA_DIRS="databases files no_backup shared_prefs"
PBKDF2_ITERATIONS=600000

# Device-side scripts run inside single quotes: no single quotes in them.
FINGERPRINT_SCRIPT='for d in '"$DATA_DIRS"'; do
  [ -d "$d" ] || continue
  n=$(find "$d" -type f | wc -l)
  h=$(find "$d" -type f -print0 | sort -z | xargs -0 -r sha256sum | sha256sum | cut -d" " -f1)
  echo "$d files=$n digest=$h"
done'

# Fails closed on data this procedure would silently leave behind.
UNKNOWN_ENTRIES_SCRIPT='for e in * .[!.]*; do
  case "$e" in
    '"${DATA_DIRS// /|}"'|cache|code_cache|lib|"*"|".[!.]*") ;;
    *) [ -z "$(find "$e" -type f 2>/dev/null | head -n 1)" ] || echo "$e" ;;
  esac
done'

WIPE_SCRIPT='for e in * .[!.]*; do
  case "$e" in
    lib|"*"|".[!.]*") ;;
    *) find "$e" -mindepth 1 -delete >/dev/null 2>&1 ;;
  esac
done'

die() {
  echo "ERROR: $*" >&2
  exit 1
}

device_run() {
  "$ADB" -s "$SERIAL" exec-out "run-as $PKG sh -c '$1'" | tr -d '\r'
}

check_device() {
  [ "$("$ADB" -s "$SERIAL" get-state 2>/dev/null | tr -d '\r')" = "device" ] ||
    die "device $SERIAL is not connected and authorized"
  [ "$("$ADB" -s "$SERIAL" exec-out "run-as $PKG id -u 2>/dev/null" | tr -d '\r' | grep -c '^[0-9]*$')" = "1" ] ||
    die "run-as does not work for $PKG on $SERIAL"
}

stop_app() {
  "$ADB" -s "$SERIAL" shell am force-stop "$PKG"
  [ -z "$("$ADB" -s "$SERIAL" shell pidof "$PKG" | tr -d '\r')" ] ||
    die "app is still running after force-stop"
}

file_total() {
  sed -n 's/.* files=\([0-9]*\) .*/\1/p' "$1" | awk '{ total += $1 } END { print total + 0 }'
}

read_password() {
  if [ -n "${BEAMDOCS_SNAPSHOT_PASSWORD:-}" ]; then
    return
  fi
  read -rsp "Snapshot password: " BEAMDOCS_SNAPSHOT_PASSWORD
  echo >&2
  [ -n "$BEAMDOCS_SNAPSHOT_PASSWORD" ] || die "empty password"
  if [ "${1:-}" = "twice" ]; then
    local repeat
    read -rsp "Repeat password: " repeat
    echo >&2
    [ "$repeat" = "$BEAMDOCS_SNAPSHOT_PASSWORD" ] || die "passwords differ"
  fi
  export BEAMDOCS_SNAPSHOT_PASSWORD
}

encrypt() {
  openssl enc -aes-256-cbc -pbkdf2 -iter "$PBKDF2_ITERATIONS" -salt -pass env:BEAMDOCS_SNAPSHOT_PASSWORD
}

# Bash opens the file, not openssl: with MSYS_NO_PATHCONV=1 a native openssl
# cannot open a /c/... path, so "-in" made a correct password look wrong and
# every take refuse with "archive holds 0 files".
decrypt() {
  openssl enc -d -aes-256-cbc -pbkdf2 -iter "$PBKDF2_ITERATIONS" -pass env:BEAMDOCS_SNAPSHOT_PASSWORD <"$1"
}

archived_file_count() {
  decrypt "$1" 2>/dev/null | tar -tvf - 2>/dev/null | grep -c '^-' || true
}

take() {
  local out="$1"
  local out_dir
  out_dir="$(cd "$(dirname "$out")" && pwd -P)" || die "output directory does not exist"
  local dir="$out_dir"
  while :; do
    [ ! -e "$dir/.git" ] || die "output directory is inside a git work tree"
    [ "$dir" != "$(dirname "$dir")" ] || break
    dir="$(dirname "$dir")"
  done
  [ ! -e "$out" ] || die "output file already exists"

  check_device
  read_password twice
  stop_app

  local unknown
  unknown="$(device_run "$UNKNOWN_ENTRIES_SCRIPT")"
  [ -z "$unknown" ] || die "unexpected data directories: $unknown"

  local sidecar="$out.fingerprint"
  device_run "$FINGERPRINT_SCRIPT" >"$sidecar.tmp"

  # exec-out merges stderr into the stream, so device errors go to /dev/null
  # and the file count below is what proves the archive complete.
  # shellcheck disable=SC2086
  "$ADB" -s "$SERIAL" exec-out \
    "run-as $PKG sh -c 'dirs=; for d in $DATA_DIRS; do [ -d \$d ] && dirs=\"\$dirs \$d\"; done; tar -cf - \$dirs 2>/dev/null'" |
    encrypt >"$out.tmp"

  local expected actual
  expected="$(file_total "$sidecar.tmp")"
  actual="$(archived_file_count "$out.tmp")"
  [ "$expected" = "$actual" ] && [ "$expected" != "0" ] ||
    { rm -f "$out.tmp" "$sidecar.tmp"; die "archive holds $actual files, device has $expected"; }

  echo "archive-sha256=$(sha256sum "$out.tmp" | cut -d' ' -f1)" >>"$sidecar.tmp"
  mv "$out.tmp" "$out"
  mv "$sidecar.tmp" "$sidecar"
  echo "SNAPSHOT files=$expected"
}

restore() {
  local snapshot="$1"
  local sidecar="$snapshot.fingerprint"
  [ -f "$snapshot" ] && [ -f "$sidecar" ] || die "snapshot or its fingerprint file is missing"

  check_device
  read_password

  # Everything that can refuse runs before the first delete.
  local recorded actual expected
  recorded="$(sed -n 's/^archive-sha256=//p' "$sidecar")"
  actual="$(sha256sum "$snapshot" | cut -d' ' -f1)"
  [ "$recorded" = "$actual" ] || die "snapshot file is damaged; nothing changed on the device"
  expected="$(file_total "$sidecar")"
  [ "$(archived_file_count "$snapshot")" = "$expected" ] ||
    die "snapshot does not decrypt to $expected files (wrong password?); nothing changed on the device"

  stop_app
  device_run "$WIPE_SCRIPT"
  decrypt "$snapshot" | "$ADB" -s "$SERIAL" exec-in "run-as $PKG tar -xf -"

  compare "$sidecar"
}

compare() {
  local sidecar="$1"
  local current mismatches
  current="$(mktemp)"
  device_run "$FINGERPRINT_SCRIPT" >"$current"
  mismatches="$(grep -v '^archive-sha256=' "$sidecar" | diff - "$current" | grep -c '^>' || true)"
  rm -f "$current"
  if [ "$mismatches" = "0" ]; then
    echo "RESTORED files=$(file_total "$sidecar") MATCH"
  else
    die "restored data differs from the snapshot in $mismatches directories; run restore again before starting the app"
  fi
}

main() {
  case "${1:-}" in
    take)
      [ $# -eq 3 ] || die "usage: take <serial> <file>"
      SERIAL="$2"
      take "$3"
      ;;
    restore)
      [ $# -eq 5 ] && [ "$4" = "--confirm-wipe" ] && [ "$5" = "$2" ] ||
        die "usage: restore <serial> <file> --confirm-wipe <serial>"
      SERIAL="$2"
      restore "$3"
      ;;
    fingerprint)
      [ $# -eq 2 ] || die "usage: fingerprint <serial>"
      SERIAL="$2"
      check_device
      stop_app
      device_run "$FINGERPRINT_SCRIPT"
      ;;
    *)
      die "usage: take | restore | fingerprint"
      ;;
  esac
}

# Sourced by scripts/test_app_data_snapshot.py, which calls the functions.
if [ "${BASH_SOURCE[0]}" = "$0" ]; then
  main "$@"
fi
