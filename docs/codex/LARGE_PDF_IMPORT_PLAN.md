# Large PDF import recovery

**Closed — not part of the default read path.** Done 2026-09-13. Current rules live in the owner documents (`docs/README.md`).

Status: implemented, full Kotlin gate and Rafael's device QA passed, 2026-09-13.
Rafael authorized the heavy-import fix and will
perform user-facing device QA if needed.

Problem: final audit found a 38 MB / 13-page synthetic import stuck for more than
seven minutes, with GC allocation churn and no usable Back action.

1. Measure the storage cipher independently on A065 using synthetic data and
   inspect the staging/finalization/preview path. Do not access private documents.
2. Fix the measured allocation source without changing the envelope format,
   authentication, limits, or persistent data model. Test tampering and round trips.
3. Make the existing session discard confirmation reachable if preparation takes
   too long. Reuse the session discard owner; never discard on a timer.
4. Run the full Kotlin gate, scoped instrumentation and independent review.
   Record remaining end-to-end import QA for Rafael.

Protected boundaries: encrypted artifact reads and pending scan/import recovery.
No cloud, raw document diagnostics, migration, billing or OCR-policy changes.
Rollback: revert this branch's scoped commit; stored envelopes remain compatible.

## Evidence and implementation

Isolated `:core:storage` instrumentation on A065 / Android 16, debug, software
test key and synthetic bytes; no app documents, database, or real keys opened.
One run per measurement (not an end-to-end import benchmark):

| Payload | Reader | Decrypt time | ART allocated bytes during decrypt |
| --- | --- | ---: | ---: |
| 4 MiB | Before | 369 ms | 17,228,763,136 |
| 38 MiB | Before | 92,246 ms | 1,552,060,391,520 |
| 38 MiB | After | 305 ms | 268,972,032 |
| 50 MiB | After | 325 ms | 268,677,120 |

Allocation counters are cumulative allocation traffic, not peak live heap. The
Android GCM provider still buffers a whole authenticated message. This fix does
not claim constant-memory decryption or change the 50 MB import limit.

Root cause: CipherInputStream reads small internal chunks and repeatedly sizes
its output to `getOutputSize`. Android GCM buffers until final authentication,
so the requested output grows throughout the input. The reader now supplies
reusable geometrically grown output buffers to `update` and explicit `doFinal`.
Input/output buffers are wiped, authentication exceptions propagate, and a failed
file decrypt deletes its unpublished output. V1 and V2 remain readable.
Primary implementation references:
[Android CipherInputStream buffer policy](https://android.googlesource.com/platform/libcore/+/e115d420adb1319cc157c57695ee0d643adc6f96)
and [Android Conscrypt AEAD buffering](https://android.googlesource.com/platform/prebuilts/fullsdk/sources/+/bcfbe3a5fc572ea731c08053d83160e677c877da/android-34/com/android/org/conscrypt/OpenSSLAeadCipher.java).
The allocation regression test requires less than 20 times payload allocation;
the measured original exceeds that bound by several orders of magnitude.

After nine seconds on an active import review route with a known session, only
the shell curtain and Back interception are released. The acquisition guard stays
active so queued reminder navigation cannot replace the unfinished review.
Existing session controls and discard confirmation
become reachable without changing the discard owner, automatically deleting data,
or cancelling finalization. Fast ready transitions retain the normal fade. An old
timer cannot uncover a replacement session, and acquisition without a session is
still guarded. This targets the reported post-staging finalization hang; slow SAF
providers before session creation are outside this change.

Recovery review also found two existing hazards made relevant by reachable
discard during finalization: a cancelled thumbnail render could skip promoted-PDF
cleanup, and the no-thumbnail commit ran its session claim outside a transaction.
The render now participates in the registrar's cleanup, which runs non-cancellably;
the no-thumbnail write uses the existing transaction owner without reserving any
artifact. Tests cover cancellation propagation plus removal, and rollback of a
declined claim with no thumbnail, including real Room insertion rollback.

## Verification

- Final `powershell -ExecutionPolicy Bypass -File scripts/codex_check.ps1 -Mode kotlin`
  passed, including all module unit tests and all instrumentation source compilation.
- Focused JVM suites: envelope 15, slow-review recovery 4, registrar 8, committer 11;
  zero failures. Existing V1/V2 and tamper contracts remain green.
- A065 synthetic storage tests: four tests for 38 MiB and tampering; separate 50 MiB
  round trip and allocation bound passed.
- A065 `RoomArtifactCommitStoreTest`: 6/6 passed, including insertion rollback
  without any newly reserved artifact. `:app:installDebug` passed on A065.
- Scoped diff has no whitespace errors. No new module dependency, migration,
  localization key, file-size-limit change or engineering-limit exception.
- Rafael confirmed device QA passed on 2026-09-13. No release bundle/R8 or GitHub
  CI run; the task prepares a debug QA build and retains the temporary CI pause.
- Local diagnostic logs are under ignored `tmp/large-pdf-import/`.

Device checks passed: synthetic 38 MiB round trip and allocation bound, content
tamper rejection, nonce tamper rejection, small round trip (4 tests).

Independent read-only review caught two presentation regressions before delivery:
releasing the notification-navigation guard and leaving the revealed review at
zero opacity. Both are corrected; the timeout test checks visible scaffold and
continued notification guard together. The reviewer also identified the existing
render-cancellation cleanup gap addressed above. The final review follow-up was
interrupted by the review agent's usage limit; final test results remain required.

## Rafael's device QA — passed 2026-09-13

Rafael confirmed the requested QA passed and authorized PR creation, merge and
cleanup. The checklist below records the requested coverage; no additional
timings or per-case observations were supplied.

- Import a large image PDF under 50 MB, wait for review, save and reopen it.
- If preparation exceeds nine seconds, confirm review controls appear; Back must
  ask before discard. Cancel the dialog to continue, or confirm to return to Start.
- Confirm the original PDF remains intact and no discarded document appears in
  the list. Also smoke one small import to check the normal preview transition.
