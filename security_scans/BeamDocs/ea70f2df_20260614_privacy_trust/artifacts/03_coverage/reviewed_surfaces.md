# Reviewed Surfaces

| Surface | Risk Area | Outcome | Notes |
| --- | --- | --- | --- |
| `.bdbak` create/restore | Crypto, metadata integrity, resource limits | Reported | AAD metadata gap, partial commit, and unbounded unknown-size stream survived. |
| Local encrypted document store | Plaintext handling | Reported | Stable plaintext cache copy weakens encrypted-at-rest guarantee. |
| Privacy logging | Logs/diagnostics | Reported | Legacy raw `Timber` logging remains. |
| App Lock | Lifecycle route gate | Reported | Initial loading race survived; prompt cancel/back/deeplink bypasses were rejected. |
| FLAG_SECURE | Screenshots/recents | Reported | Top-level snapshot issue remains; sensitive task routes are covered. |
| FileProvider/share roots | Path exposure | Rejected | Private provider, grants, canonical root checks and PDF extension checks are present. |
| Local document AES-GCM | Nonce/key misuse | Rejected | Encryption does not manually supply IV; Android generates nonce. |
| Password handling | Backup password lifetime | Rejected | `CharArray` is copied/wiped and `WipeablePassword` is closed. |
