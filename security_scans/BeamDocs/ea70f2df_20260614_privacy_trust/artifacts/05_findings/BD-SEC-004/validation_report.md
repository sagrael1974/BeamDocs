# BD-SEC-004 Validation

Finding: `.bdbak` AES-GCM AAD does not authenticate mutable manifest/ref metadata.

Rubric:
- [x] User/attacker-controlled input: archive bytes selected for restore.
- [x] Sink/control: manifest refs and metadata are trusted after decrypt.
- [x] Missing guard: GCM AAD is `headerAad` only.
- [x] Impact: metadata/ref tamper without password.
- [x] Counterevidence checked: ciphertext remains encrypted and size mismatches fail; this does not authenticate manifest fields of equal-size payloads.

Evidence: `BdbakFormat.kt:516` derives `headerAad`; `:526`, `:587`, `:598` use only that AAD for entry encryption/decryption. Restore names derive from `manifestEntry.ref` in `CommitBdbakRestoreUseCase.kt:112`.

Disposition: reportable. Confidence: medium.
