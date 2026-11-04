#!/usr/bin/env bash
# Drain report for phase D (docs/codex/MAINTAINABILITY_PLAN.md, D2): counts the
# transitional state version 34 removes, on the emulator and on the phone.
#
#   drain_report.sh <serial>
#
# Run it from Git Bash. It needs a debug build: the database census is the
# debug-only DrainReportReceiver (guarded by DUMP, so only adb shell can call
# it), and the file counts use run-as. It only reads; it never stops, clears
# or uninstalls the app.
#
# Output is counts under fixed keys and a verdict. Paths, titles, refs and file
# names never leave the device: the file counts are `wc -l` on the device.

set -euo pipefail
export MSYS_NO_PATHCONV=1

PKG="com.rafaelpaula.beamdocs"
RECEIVER="$PKG/com.rafaelpaula.beamdocs.debug.DrainReportReceiver"
ADB="${ADB:-$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe}"

# Device-side script runs inside single quotes: no single quotes in it.
# The derived-cache name test is a superset of SecureTextArtifactNaming.isOcrDerivedCache,
# so zero here is conclusive.
FILES_SCRIPT='
d=$(find files/SecureTextArtifacts -maxdepth 1 -type f -name "document_*_ocr_derived_*" 2>/dev/null | wc -l)
p=$(find files/LegacyDeletionIntents -type f 2>/dev/null | wc -l)
j=$(cat files/StorageMigrationJournal/prepared.tsv 2>/dev/null | grep -c .)
echo "files.derived_ocr_cache=$d"
echo "files.legacy_deletion_payloads=$p"
echo "files.storage_migration_journal_lines=$j"'

die() {
  echo "ERROR: $*" >&2
  exit 1
}

[ $# -eq 1 ] || die "usage: drain_report.sh <serial>"
SERIAL="$1"
[ -x "$ADB" ] || die "adb not found at $ADB"
[ "$("$ADB" -s "$SERIAL" exec-out "run-as $PKG id -u 2>/dev/null" | tr -d '\r' | grep -c '^[0-9]*$')" = "1" ] ||
  die "run-as does not work for $PKG on $SERIAL (needs a debuggable build)"

broadcast=$("$ADB" -s "$SERIAL" shell am broadcast --include-stopped-packages -n "$RECEIVER" | tr -d '\r')
data=$(printf '%s\n' "$broadcast" | sed -n 's/^Broadcast completed: result=-1, data="\(.*\)"$/\1/p')
[ -n "$data" ] || die "the census did not answer: $(printf '%s\n' "$broadcast" | grep -o 'result=[-0-9]*\|census_failed=[A-Za-z]*' | tr '\n' ' ')"

database_lines=$(printf '%s\n' "$data" | tr ' ' '\n' | grep -v '^verdict=')
file_lines=$("$ADB" -s "$SERIAL" exec-out "run-as $PKG sh -c '$FILES_SCRIPT'" | tr -d '\r')

all_lines=$(printf '%s\n%s\n' "$database_lines" "$file_lines")
printf '%s\n' "$all_lines"
nonzero=$(printf '%s\n' "$all_lines" | grep -v '^schema=' | grep -vc '=0$' || true)
if [ "$nonzero" = "0" ]; then
  echo "verdict=drained"
else
  echo "verdict=not_drained ($nonzero counters above zero)"
fi
