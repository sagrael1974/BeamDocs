#!/usr/bin/env bash
# Drain report for phase D (docs/codex/MAINTAINABILITY_PLAN.md, D2): counts the
# transitional state version 34 removes, on the emulator and on the phone.
#
#   drain_report.sh <serial>
#
# Exit code: 0 drained, 1 not drained, 2 incomplete or failed. Only 0 is a
# proof; a counter that could not be read never counts as zero.
#
# The database keys depend on the reported schema (D3 group 5): at 33 the
# census also counts the four bridge tables, at 34 they are gone. The answer
# must carry exactly the key set of its schema; a missing or unknown key, or a
# schema without a key set, is incomplete whatever the census verdict says.
# These lists and TransitionalStateCensus must agree; a drift fails closed.
#
# Run it from Git Bash. It needs a debug build: the database census is the
# debug-only DrainReportReceiver (guarded by DUMP, so only adb shell can call
# it), and the file counts use run-as. It only reads; it never stops, clears
# or uninstalls the app.
#
# Output is counts under fixed keys and a verdict. Paths, titles, refs and file
# names never leave the device: the file counts are made on the device.
#
# Tests: python -I scripts/test_drain_report.py

set -euo pipefail
export MSYS_NO_PATHCONV=1

PKG="com.rafaelpaula.beamdocs"
RECEIVER="$PKG/com.rafaelpaula.beamdocs.debug.DrainReportReceiver"
ADB="${ADB:-${LOCALAPPDATA:-}/Android/Sdk/platform-tools/adb.exe}"
FILE_KEYS="files.derived_ocr_cache files.legacy_deletion_payloads files.storage_migration_journal_lines"
V34_DB_KEYS="migration_pending.document_pdf migration_pending.document_thumbnail
migration_pending.pending_scan_pdf migration_pending.pending_scan_thumbnail
migration_pending.document_ocr_layout migration_pending.document_ocr_text_snapshot
migration_pending.document_ocr_quality_summary migration_pending.unknown
paths.documents.fileUri.minted paths.documents.fileUri.unminted
paths.documents.thumbnailUri paths.documents.currentPdfRef
paths.documents.editingPayloadRef paths.documents.signatureSnapshotRef
paths.documents.sourceThumbnailRef paths.pending_scan_sessions.stagedPdfRef
paths.pending_scan_sessions.thumbnailRef commit_journal.overdue"
V33_DB_KEYS="$V34_DB_KEYS rows.document_ocr_derived_caches
rows.pending_artifact_locators rows.pending_smart_summary_cleanup
rows.legacy_artifact_delete_intents"

# db_keys_for <schema>: the database keys that schema must report, one per
# line and sorted; nothing for a schema without a key set.
db_keys_for() {
  case "$1" in
    33) printf '%s\n' $V33_DB_KEYS | sort ;;
    34) printf '%s\n' $V34_DB_KEYS | sort ;;
  esac
}

# Device-side script, run by the device sh inside single quotes: no single
# quotes in it. A missing directory or file is a real zero; anything that
# exists but cannot be listed or read prints "error" instead of a count.
# stderr goes to /dev/null on the device, because a find or cat message names
# the path; no pipe follows, so the exit status still decides.
# The derived-cache name test is a superset of
# SecureTextArtifactNaming.isOcrDerivedCache, so zero here is conclusive.
FILES_SCRIPT='
count_files() {
  dir=$1; shift
  if [ ! -e "$dir" ]; then echo 0; return; fi
  if [ ! -d "$dir" ]; then echo error; return; fi
  out=$(find "$dir" "$@" 2>/dev/null) || { echo error; return; }
  printf "%s" "$out" | grep -c . || true
}
count_lines() {
  if [ ! -e "$1" ]; then echo 0; return; fi
  if [ ! -f "$1" ]; then echo error; return; fi
  out=$(cat "$1" 2>/dev/null) || { echo error; return; }
  printf "%s" "$out" | grep -c . || true
}
echo "files.derived_ocr_cache=$(count_files files/SecureTextArtifacts -maxdepth 1 -type f -name "document_*_ocr_derived_*")"
echo "files.legacy_deletion_payloads=$(count_files files/LegacyDeletionIntents -type f)"
echo "files.storage_migration_journal_lines=$(count_lines files/StorageMigrationJournal/prepared.tsv)"'

die() {
  echo "ERROR: $*" >&2
  echo "verdict=incomplete (failed)"
  exit 2
}

# evaluate <census data, space separated> <file lines>
# Prints the counters and the verdict; returns 0 drained, 1 not drained,
# 2 incomplete. The census closes its answer with its own verdict, so a
# missing verdict means the answer was cut off.
evaluate() {
  local census="$1" files="$2" problems="" line key value nonzero=0
  local census_lines
  census_lines=$(printf '%s\n' "$census" | tr ' ' '\n' | grep -v '^$' || true)

  printf '%s\n' "$census_lines" | grep -qx 'schema=[0-9][0-9]*' || problems="$problems census_schema_missing"
  printf '%s\n' "$census_lines" | grep -qx 'verdict=\(drained\|not_drained\)' || problems="$problems census_incomplete"

  local counters="" db_keys=""
  while IFS= read -r line; do
    case "$line" in
      ''|schema=*|verdict=*) continue ;;
    esac
    if [[ "$line" =~ ^[a-z_]+(\.[A-Za-z_]+)+=[0-9]+$ ]]; then
      counters="$counters$line"$'\n'
      db_keys="$db_keys${line%%=*}"$'\n'
    else
      problems="$problems census_malformed"
    fi
  done <<< "$census_lines"

  # The database keys must be exactly the reported schema's key set: a missing
  # key is not a zero, and an unknown one means the census and the lists above
  # drifted apart.
  local schema expected reported
  schema=$(printf '%s\n' "$census_lines" | sed -n 's/^schema=\([0-9][0-9]*\)$/\1/p' | head -n 1)
  expected=$(db_keys_for "$schema")
  reported=$(printf '%s' "$db_keys" | sort)
  if [ -n "$schema" ] && [ -z "$expected" ]; then
    problems="$problems census_schema_unsupported"
  elif [ -n "$expected" ]; then
    [ -z "$(printf '%s\n' "$reported" | uniq -d)" ] || problems="$problems census_key_duplicated"
    [ -z "$(comm -23 <(printf '%s\n' "$expected") <(printf '%s\n' "$reported" | uniq))" ] ||
      problems="$problems census_key_missing"
    [ -z "$(comm -13 <(printf '%s\n' "$expected") <(printf '%s\n' "$reported" | uniq))" ] ||
      problems="$problems census_key_unknown"
  fi

  for key in $FILE_KEYS; do
    value=$(printf '%s\n' "$files" | tr -d '\r' | sed -n "s/^${key//./\\.}=//p")
    if [ -z "$value" ]; then
      problems="$problems ${key}_missing"
    elif [ "$value" = "error" ]; then
      problems="$problems ${key}_unreadable"
    elif [[ "$value" =~ ^[0-9]+$ ]]; then
      counters="$counters$key=$value"$'\n'
    else
      problems="$problems ${key}_malformed"
    fi
  done

  printf '%s\n' "$census_lines" | grep '^schema=' || true
  printf '%s' "$counters"
  if [ -n "$problems" ]; then
    echo "verdict=incomplete ($(echo $problems | tr ' ' '\n' | sort -u | tr '\n' ' ' | sed 's/ $//'))"
    return 2
  fi
  nonzero=$(printf '%s' "$counters" | grep -vc '=0$' || true)
  if [ "$nonzero" = "0" ]; then
    echo "verdict=drained"
    return 0
  fi
  echo "verdict=not_drained ($nonzero counters above zero)"
  return 1
}

main() {
  [ $# -eq 1 ] || die "usage: drain_report.sh <serial>"
  local serial="$1"
  [ -x "$ADB" ] || die "adb not found at $ADB"
  [ "$("$ADB" -s "$serial" exec-out "run-as $PKG id -u 2>/dev/null" | tr -d '\r' | grep -c '^[0-9]*$')" = "1" ] ||
    die "run-as does not work for $PKG on $serial (needs a debuggable build)"

  local broadcast data file_lines status
  broadcast=$("$ADB" -s "$serial" shell am broadcast --include-stopped-packages -n "$RECEIVER" | tr -d '\r') ||
    die "the broadcast failed"
  data=$(printf '%s\n' "$broadcast" | sed -n 's/^Broadcast completed: result=-1, data="\(.*\)"$/\1/p')
  [ -n "$data" ] ||
    die "the census did not answer: $(printf '%s\n' "$broadcast" | grep -o 'result=[-0-9]*\|census_failed=[A-Za-z]*' | tr '\n' ' ')"

  file_lines=$("$ADB" -s "$serial" exec-out "run-as $PKG sh -c '$FILES_SCRIPT'" | tr -d '\r') || file_lines=""

  status=0
  evaluate "$data" "$file_lines" || status=$?
  exit "$status"
}

if [ "${BASH_SOURCE[0]}" = "$0" ]; then
  main "$@"
fi
