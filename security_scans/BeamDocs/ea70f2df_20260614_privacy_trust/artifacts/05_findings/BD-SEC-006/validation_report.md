# BD-SEC-006 Validation

Finding: app content can render before persisted App Lock state loads.

Rubric:
- [x] Sensitive source: Home/list/folder/detail state restored by NavHost.
- [x] Broken control: lock enabled value initially false while DataStore loads.
- [x] Sink: `NavHost` branch renders when `isLocked=false`.
- [x] Impact: brief content flash/bypass on cold start or process recreation.
- [x] Counterevidence checked: once locked, Back/prompt cancel paths are safe; issue is initial loading state.

Evidence: `AppLockViewModel.kt:19-24` uses `stateIn(... initialValue=false)`; `AppLockUiState` starts unlocked; `NavGraph.kt:247-259` renders `NavHost` whenever `appLockState.isLocked` is false.

Disposition: reportable. Confidence: medium-high.
