#!/usr/bin/env bash
# Prints "true" when every file changed in BASE...HEAD is documentation that no
# build or test reads, and "false" otherwise. Used by .github/workflows/ci.yml
# to skip the Gradle steps for documentation-only changes.
#
# Fails closed: a missing base, a git error, an empty diff or any path it does
# not recognise prints "false", so the full verify job runs.
#
# Documentation: any *.md file and anything under docs/. Never documentation:
#   Privacy_Policy.md - PrivacyBaselineConfigTest reads it.
#   AGENTS.md, docs/codex/PROTECTED_DECISION_REGISTRY.md
#                     - ProtectedDecisionRegistryTest reads them.
#   docs/design.md, docs/design.html
#                     - the RedesignB*SyncTest classes and BeamScreenRegistryTest
#                       in :core:ui read them.
#   */src/*           - source sets, whatever the extension.
# A new test that reads a documentation file must add it to that list.
set -u

base="${1:-}"
if [ -z "$base" ] || [ "$base" = "0000000000000000000000000000000000000000" ]; then
  echo "full run: no base commit for this event" >&2
  echo false
  exit 0
fi

# --no-renames lists both sides of a rename, so renaming code to *.md is not
# mistaken for a documentation change.
if ! changed="$(git diff --no-renames --name-only "$base...HEAD")"; then
  echo "full run: git diff failed" >&2
  echo false
  exit 0
fi

if [ -z "$changed" ]; then
  echo "full run: empty diff" >&2
  echo false
  exit 0
fi

while IFS= read -r path; do
  case "$path" in
    Privacy_Policy.md | AGENTS.md | docs/codex/PROTECTED_DECISION_REGISTRY.md | \
      docs/design.md | docs/design.html | */src/*)
      echo "full run: $path is read by the build or tests" >&2
      echo false
      exit 0
      ;;
    docs/* | *.md) ;;
    *)
      echo "full run: $path is not documentation" >&2
      echo false
      exit 0
      ;;
  esac
done <<< "$changed"

echo "documentation-only change" >&2
echo true
