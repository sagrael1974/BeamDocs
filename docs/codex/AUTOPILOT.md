# Autopilot

A scheduled coordinator run that picks up the next queued slice on its own,
so Rafael is called only when a decision is his. It follows
`WORKER_BRIEF.md` in full; this file adds only how a run starts, when it
stops and how it calls Rafael.

**Paused since 2026-12-25** (Rafael): the queue had been empty since
2026-11-29, and about 50 runs in December did no work. The scheduled task is
disabled; turn it back on when Rafael adds a slice to the queue.

Decided by Rafael on 2026-11-27: three runs a day, work only from the queue,
calls by push notification to phone and desktop. Changed by Rafael on
2026-11-29: no push notifications for now. Sessions started by the scheduled
task do not connect to Remote Control, so the R3c push never reached his
phone. The run calls him with its final message, and the app's desktop
notification when the turn ends is the signal.

## Trigger

- Scheduled task `beamdocs-autopilot` in the Claude desktop app, at 8:00,
  13:00 and 18:00 local time. It runs only while the app is open on Rafael's
  computer; a missed run happens at the next app start.
- Each run is a new session. The scheduled prompt is short: it points to this
  file on `origin/main`, so changes here need no change to the task.

## Local Files

Both live in the main checkout under `.claude/autopilot/` (git-ignored, never
committed):

- `queue.md` - ordered list of slices Rafael approved for the autopilot, one
  per line: `- <slice id> | <plan file> | <note>`. Only Rafael adds or
  reorders items, in his own words in any session ("dodaj R3c do kolejki
  autopilota"). The autopilot only removes an item after it is merged.
- `state.md` - one block the autopilot keeps current:

  ```
  status: idle | working | waiting
  session: <session id or ->
  slice: <slice id or ->
  since: <yyyy-mm-dd hh:mm>
  question: <one line or ->
  reminded: <yyyy-mm-dd or ->
  ```

## Start Of A Run

Cheap exit first. Until step 4 the run reads only these files and the
session list, and changes nothing else.

1. `cd` to the main checkout and `git fetch origin`. Read this file with
   `git show origin/main:docs/codex/AUTOPILOT.md`, then `state.md` and
   `queue.md`.
2. If `state.md` says `working` or `waiting` and that session still exists
   unarchived (`get_session`), the work is in hand:
   - `waiting` since more than 24 hours and `reminded` is not today: end
     this run with one reminder (Calling Rafael, step 3, naming the waiting
     session), set `reminded` to today.
   - Otherwise change nothing.

   Then stop. If that session is gone or archived, treat the state as `idle`
   and write that down.
3. If another session in this project is working right now (any coordinator
   or worker Rafael runs by hand), stop without changes. Two coordinators
   never run at once.
4. If the queue is empty, stop without a notification.
5. Otherwise set `state.md` to `working` with this session's id
   (`get_session` `self`) and the first queue item. Title the session
   `Autopilot: <slice>`. From here the run is a coordinator.

## Coordinator Work

- Read the routed context as any coordinator does (`AGENTS.md` Read Order),
  the plan file of the slice and the newest handoff in
  `.claude/compaction/` for it.
- Run the slice by `WORKER_BRIEF.md`, with the steps its kind gets (Steps By
  Slice Kind). The full chain is: scope table with testable criteria,
  Codex Scope Review, Rafael's approval, QA scenarios, worker subagent,
  review, QA check, `finish_slice.py` after his "scal".
- Coordinator Cap applies: at most two slices per run session, and above
  about 200k context a handoff instead of a new slice.

## Stop Points

The autopilot stops and calls Rafael at each of these. It never decides
them itself:

- approval of the scope (for a scope table, after the Codex review);
- a worker `QUESTION`;
- a second `QA FAIL`, or a gate failure it cannot explain;
- a step that needs a real phone, or Rafael's eyes on a screen;
- a product, protected-area or plan decision, or work outside the queue
  item;
- "scal": the merge runs only on Rafael's own "scal" for that PR, typed in
  this session.

## Calling Rafael

1. Set `state.md` to `waiting` with the question in one line.
2. Send no `PushNotification` (off since 2026-11-29 until Rafael turns it
   back on). The app's desktop notification when the turn ends is the call.
3. End the turn with the question in full, in Polish, and nothing after it.

When he answers, set `state.md` back to `working` and continue in the same
session.

## End Of A Run

- After a merge: remove the item from `queue.md` and take the next queue item
  if the Coordinator Cap allows it. The plan row is already in the merged PR
  (`WORKER_BRIEF.md` -> Roles).
- Otherwise, or when the queue is empty: write the handoff if work is left,
  set `state.md` to `idle`, and say it in the final message only if Rafael
  needs to know something (for example "kolejka pusta, R3c scalone").

## Never

- Merge without Rafael's "scal" in this session, or enable auto-merge.
- Run anything on Rafael's phone or the spare phone; agents use the
  emulators named in `WORKER_BRIEF.md` only.
- Change Claude or Codex settings, hooks, permissions or scheduled tasks.
- Add, reorder or start queue items Rafael did not approve.
- Send a `PushNotification` while pushes are off (since 2026-11-29); when
  Rafael turns them back on, at most one per stop point and none for routine
  progress.
