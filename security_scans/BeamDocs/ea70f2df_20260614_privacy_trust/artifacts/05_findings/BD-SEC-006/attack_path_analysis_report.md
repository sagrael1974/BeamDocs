# BD-SEC-006 Attack Path

Attack path:
1. App Lock is enabled in persisted settings.
2. App process is cold-started or recreated.
3. `appLockEnabled` starts as false and `isLocked` starts false.
4. `NavGraph` renders app content until settings flow emits and lock state refreshes.
5. A nearby user or screen recording can see document metadata/content during the gap.

Counterevidence: after flow emission, the gate works and NavHost is not composed. This is a timing leak, not a durable bypass.

Severity: medium / P2. Final decision: reportable.
