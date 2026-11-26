# Preserved `.bdbak` archives (D4 / DQ2, BK1, BK2b, BK2c)

Each archive here was written **once**, on 2026-11-07 (`v4-5bc5e9ba.bdbak` and
`v4-d2a1f5e7.bdbak` on 2026-11-12, `v4-f05345d6.bdbak` on 2026-11-26), by the encrypted export code of the commit named below, and is
never rewritten. Restore of `.bdbak` format v1-v3, and of a v4 archive from a
BK2a or BK2b build, stays supported (DQ2); these files pin that against the current
build. Do not regenerate them with the current codec: a file rebuilt by today's
writer proves nothing about older archives.

- Readers: `:data:backup` JVM test `PreservedBdbakArchiveRestoreTest`
  (classpath resource) and the device test `PreservedBdbakRestoreDeviceTest`
  in `app/src/androidTest` (the same directory is the androidTest assets
  source in `app/build.gradle.kts`). One copy of the bytes; both tests pin the
  SHA-256 below. `codex_check.ps1 -Mode release` runs the JVM suite.
- Guard: `PreservedBdbakDirectoryGuardTest` fails unless the `.bdbak` files in
  this directory, the rows of the SHA-256 table below and the
  `PreservedBdbakArchive` registry name exactly the same files, and each file
  hashes to its row. That a file was written by the commit its row names
  cannot be read from the bytes: it is a **manual** review step for every new
  file.
- A format or payload change adds a new file here, written by the commit
  before the change (`BeamDocs_Development_Rules.md` -> Backup And Restore
  Rules).
- Test password of every file: `d4-synthetic-fixture-password` (synthetic;
  no real backup uses it).
- Data is fully synthetic: generated one- or two-page Helvetica text PDFs, a
  generated 4x2 PNG and synthetic titles. Nothing comes from a real device.

## How each file was written

For each commit a detached temporary worktree got one throwaway JVM test that
fed a synthetic library to that commit's own `RunEncryptedBackupUseCase` and
copied the produced archive out. Nothing of those worktrees was committed.
For `v4-5bc5e9ba.bdbak` the BK2b worktree itself was detached at `5bc5e9ba`
(after committing its own work) for the same throwaway test, then returned to
its branch. `v4-d2a1f5e7.bdbak` was written the same way: the BK2c worktree
was detached at `d2a1f5e7` after committing its own work, the throwaway test
staged `v4-5bc5e9ba.bdbak` for its two PDFs and fed them with synthetic
learning rows to that commit's writer. `v4-f05345d6.bdbak` was written by the page tools R1
worker before its first commit: its worktree, clean at `f05345d6`, got one uncommitted throwaway
test in `RunEncryptedBackupUseCaseTest` that staged `v3-bab47e8a.bdbak` for its source PDF,
current PDF and signature PNG and fed them, with an elements payload encoded by that commit's
`EditableDocumentElementsCodec` (payload v2), to that commit's writer; the test was then reverted.
It pins the last payload v2 writer before R1 made the payload v3 (page layout + elements).

| File | Written by | Writer path at that commit | Format |
|---|---|---|---|
| `v1-ea70f2df.bdbak` | `ea70f2df` | `:app` `RunEncryptedBackupUseCase` → `BdbakEncryptedBackupCreator` (mocked `ContentResolver` output) | 1 |
| `v2-early-3f0a2f85.bdbak` | `3f0a2f85` | `:app` `RunEncryptedBackupUseCase` → `BdbakEncryptedBackupCreator` (mocked `ContentResolver` output) | 2 |
| `v2-late-5254bac8.bdbak` | `5254bac8` | `:data:backup` `RunEncryptedBackupUseCase` → `BdbakStreamingArchiveWriter` (in-memory document tree) | 2 |
| `v3-bab47e8a.bdbak` | `bab47e8a` | `:data:backup` `RunEncryptedBackupUseCase` → `BdbakStreamingArchiveWriter` (in-memory document tree) | 3 |
| `v3-full-6f7bd934.bdbak` | `6f7bd934` (BK1; writer unchanged since `bab47e8a`, Room schema 35) | `:data:backup` `RunEncryptedBackupUseCase` → `BdbakStreamingArchiveWriter` (in-memory document tree) | 3 |
| `v4-5bc5e9ba.bdbak` | `5bc5e9ba` (BK2b, written 2026-11-12; the BK2a writer, workspace payload v3 without a learning section) | `:data:backup` `RunEncryptedBackupUseCase` → `BdbakStreamingArchiveWriter` (in-memory document tree; PDFs are the favourite and plain PDFs of `v3-full-6f7bd934.bdbak`) | 4 |
| `v4-d2a1f5e7.bdbak` | `d2a1f5e7` (BK2b merged, written 2026-11-12; workspace payload v3 with a learning section, no `savedSignature`) | `:data:backup` `RunEncryptedBackupUseCase` → `BdbakStreamingArchiveWriter` (in-memory document tree; the two PDFs of `v4-5bc5e9ba.bdbak`) | 4 |
| `v4-f05345d6.bdbak` | `f05345d6` (page tools R0 merged, written 2026-11-26; elements payload v2, the last writer before payload v3) | `:data:backup` `RunEncryptedBackupUseCase` → `BdbakStreamingArchiveWriter` (in-memory document tree; source PDF, current PDF and signature PNG of `v3-bab47e8a.bdbak`) | 4 |

## SHA-256 and expected restore result

Every file restores into the current Room schema (v35). In addition to the
per-file result below, every restored row of a v1-v3 file has `nameSource = USER`,
`requiresSignature = false`, `sourceType = restore` and `typeSource = AUTO`:
the restore forces these for format v1-v3 (pinned on the device by
`PreservedBdbakRestoreDeviceTest`; BK2 must keep them for these files). A v4
file restores its archived group A instead.

| File | Archive SHA-256 | Expected restore into Room v35 |
|---|---|---|
| `v1-ea70f2df.bdbak` | `32a88aab42e4178184bd4e79a2c552e0fd29dd61a9e5dba50044479fc5543edf` | 1 document. Entries decrypt with the historical header-only AAD. PDF (1 page, text "BeamDocs D4 fixture v1") SHA-256 `56e8f96061fd48f782127a45ebac3a176b1b277e5e713929568df1fa93da2b6f`, created at `1750000000000`, no folder, not a favourite, revision 0. |
| `v2-early-3f0a2f85.bdbak` | `e1bc65b696ed5ec7411780156e5925ad521494e2475f31c448a3b83ecbdfb36b` | 1 document although the archive has **no** workspace entry. PDF (2 pages) SHA-256 `6f05bcbefa33df71c4e70fc70bd1c96cda1541c144ac5ec59b562222c2c42895`, no folders, revision 0. |
| `v2-late-5254bac8.bdbak` | `158cc671dbc798b12103c05378dab0ec794692309c0ebe4048316f8b98e52182` | 2 documents and folder "Test folder". "Sample invoice.pdf": in "Test folder", favourite, PDF SHA-256 `2e429586b268c9ec565b96f2919f541c61f281cb2239453cb489105f205260c5`. "Sample receipt.pdf": no folder, not a favourite, PDF SHA-256 `ff06f02c72f2d480c03cfeb991d7d3d9b57dfc5188479d0f2b5cc7bb76cc3525`. Revision 0. |
| `v3-bab47e8a.bdbak` | `b5872571b735134a044f1d3237f824ed3ef4e7c86f61d5c5ad98cfacd191d5ed` | 1 edited document "Signed sample form.pdf" at revision 2. Source PDF SHA-256 `1f0a4a9ab133586a2b669d79e5df512458988386fcf00d52ccd7e628af631bd2`, current PDF SHA-256 `c3a59398a8e2cf68c9934acf21f2c5d030e8a17534b573ede8e998096d6a8066`, signature snapshot PNG SHA-256 `08ced2188e8d3228c1911aeb0b9a4acd72647e5376c79bb7dc73618cb382d75c`. The elements payload decodes against the restored source ref: a text element "Filled" and a signature element that names the restored signature snapshot. |
| `v3-full-6f7bd934.bdbak` | `7fb4e0fa49d1df232abe54fd24efd7dfc0ca4108efe72b0b45528f483fcaaea4` | 3 documents, folders "Sample pinned folder" (pinned) and "Sample folder" (not pinned), one reminder. "Sample favourite.pdf": in "Sample pinned folder", favourite, revision 0, PDF SHA-256 `6a40d6c900e381b0cdd08b93a51c7fc7e1cc700e89306e0ce94573e68f3f5a66`. "Sample plain.pdf": no folder, not a favourite, revision 0, PDF SHA-256 `854afa1f08b8db09c6b5f99e5a1393fac83be4a4e6c7b7825b075681a3b4152b`. "Signed sample contract.pdf": in "Sample folder", not a favourite, revision 3, source PDF SHA-256 `337e76fab33d10f4ce57b8a87233b36d84d3094f0720640c720c814de41277a6`, current PDF SHA-256 `95f9904e6fe117430613da89e6ec92ef3a4fa5940c4bbaaaf7eaedc082472ef7`, signature snapshot PNG SHA-256 `489cc523cfb7d3e4aa59e025afea871a5131b07c5aeacc99a7e114b421bf7d24`, elements: a text element "Approved" and a signature element naming the restored snapshot. Reminder on "Sample plain.pdf": title "Sample renewal", due `2027-03-15`, time `18:45`, option `THREE_DAYS`, source `OCR_SUGGESTED`, created `1760000300000`, updated `1760000400000`. |
| `v4-5bc5e9ba.bdbak` | `54740dfe3fbabed31ad6b369376d1b8ae99ddec7f23b34796c2e25d9a904d59c` | 3 documents, folders "Sample pinned folder" (pinned) and "Sample folder", one reminder, group A as archived and **no** learning rows (a BK2a archive has no learning section). "Sample manual invoice.pdf": in "Sample pinned folder", favourite, `nameSource = GENERATED`, `requiresSignature = true`, `sourceType = import`, manual type `INVOICE` (`typeSource = USER`), PDF SHA-256 `6a40d6c900e381b0cdd08b93a51c7fc7e1cc700e89306e0ce94573e68f3f5a66`. "Sample analysed scan.pdf": in "Sample folder", `nameSource = SMART_APPLIED`, `sourceType = scan`, `typeSource = AUTO` with no type (an AUTO type is not archived), PDF SHA-256 `854afa1f08b8db09c6b5f99e5a1393fac83be4a4e6c7b7825b075681a3b4152b`. "Sample user named.pdf": no folder, `nameSource = USER`, `sourceType = scan`, same PDF as the analysed scan. Reminder on "Sample user named.pdf": title "Sample renewal", due `2027-06-30`, time `08:15`, option `ONE_DAY`, source `MANUAL`, created `1761000300000`, updated `1761000400000`. |
| `v4-d2a1f5e7.bdbak` | `d988fdc2cd587c0fb72389b25c014470d30e4f0548f8c26f4f050274007d81c0` | 2 documents, folders "Sample pinned folder" (pinned) and "Sample folder", no reminders, group A as archived, learning restored with folder refs and **no** saved signature. "Sample learned invoice.pdf": in "Sample pinned folder", favourite, `nameSource = GENERATED`, `sourceType = import`, manual type `INVOICE` with category `finance` (`typeSource = USER`), PDF SHA-256 `6a40d6c900e381b0cdd08b93a51c7fc7e1cc700e89306e0ce94573e68f3f5a66`. "Sample learned scan.pdf": in "Sample folder", PDF SHA-256 `854afa1f08b8db09c6b5f99e5a1393fac83be4a4e6c7b7825b075681a3b4152b`. Learning: a FOLDER rule (`INVOICE`, issuer `SAMPLE ISSUER`, target "Sample folder", 3 positive, 1 negative), a TITLE rule (target `Sample title {date}`), a correction preference for "Sample pinned folder" (count 4) and a folder preference `finance` -> "Sample folder" (count 5). |
| `v4-f05345d6.bdbak` | `200be9146c2991f506b64da5209c2c5ff4c1d33b1c0fc39bd56f9b3f38171611` | 1 edited document "Sample edited form.pdf" at revision 2, no folder, no reminder, no learning rows, no saved signature. Source PDF SHA-256 `1f0a4a9ab133586a2b669d79e5df512458988386fcf00d52ccd7e628af631bd2`, current PDF SHA-256 `c3a59398a8e2cf68c9934acf21f2c5d030e8a17534b573ede8e998096d6a8066`, signature snapshot PNG SHA-256 `08ced2188e8d3228c1911aeb0b9a4acd72647e5376c79bb7dc73618cb382d75c` (the files of `v3-bab47e8a.bdbak`). The archived elements payload is v2; it decodes against the restored source with the source page layout (source order, no extra rotation): a text element "Sample filled" on page index 0 at (.12, .22), width .3, and a signature element on page index 0 at (.52, .62), width .3, that names the restored signature snapshot. |
