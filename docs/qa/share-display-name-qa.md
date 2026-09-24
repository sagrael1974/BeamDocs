# Share Display Name QA (S5)

Date: 2026-09-24

## Build Under Test

- Branch: `codex/share-display-name`
- Commit: `d14b0d63` (S1 `adc4db5f`, S2 `a57ee0a6`, S3 `1de3093b`, S4 `f3108973`)
- Build variant: `debug`, installed with `:app:installDebug`
- Install time on device: `2026-09-24 21:03:30` (`dumpsys package` `lastUpdateTime`)
- Active provider: `com.rafaelpaula.beamdocs/.core.file.BeamDocsFileProvider`

## Device

- Device: `A065`, serial `7280e13d`, Android 16 (API 36)
- System locale: `de-DE`, font scale `1.0`
- Recipient app: WhatsApp (`com.whatsapp`)

## Instrumented Tests

`ShareNameRecipientInstrumentedTest` in `:core:storage`, run with
`:core:storage:connectedDebugAndroidTest`. All 21 tests of the module passed on
A065, the 6 new ones included.

The recipient is the `shell` user running `content query` / `content read` /
`content delete` through `UiAutomation`. It has its own UID and no access to the
non-exported provider, so every read crosses a UID boundary and depends on a URI
grant, as for WhatsApp or a PDF viewer.

| Test | Covers |
| --- | --- |
| `recipientReadsNameAndPdfOnlyWithTheGrant` | `ShareManager` single share: denied without a grant; with the intent's grant the recipient reads `qa-a.pdf` and byte-identical PDF |
| `everyBulkItemGetsItsOwnNameAndAReadOnlyGrant` | Bulk intent of 3 PDFs: flags are read-only (no write, persistable or prefix), `EXTRA_STREAM` equals `ClipData`, each item has its own name and bytes, `delete` is denied and the file stays |
| `recipientColdStartsTheProviderAfterItsProcessDied` | Provider process killed without force-stop; the recipient cold-starts it (new PID) and still reads the name and the PDF |
| `nameHoldsUntilExpiryThenFallsBackWhileThePdfStaysReadable` | Name at `expiresAt - 1`, `Scan.pdf` at `expiresAt` with the PDF still readable, `Scan.pdf` for a clock before `createdAt` |
| `neitherTheUriNorTheMetadataFilesCarryTheTitle` | PL/DE/emoji titles: absent from the URI (raw and decoded) and from metadata file names and bytes (UTF-8, UTF-16LE/BE); the base URI and the file name are not persisted either |
| `readingOneNameDecryptsOnlyThatEntry` | With 40+ entries on disk, one read through a fresh store fetches the key once |

Mutants, each killed by the named test:

- bulk intent also grants write -> `everyBulkItemGetsItsOwnNameAndAReadOnlyGrant`
- TTL end inclusive -> `nameHoldsUntilExpiryThenFallsBackWhileThePdfStaysReadable`
- provider store in `filesDir` -> single, bulk and cold-start tests
- read decrypts every entry -> `readingOneNameDecryptsOnlyThatEntry`

### Test-only limitations

- The instrumentation cannot outlive its own process, so the cold-start test
  runs a second registration of the provider (`ColdProcessBeamDocsFileProvider`,
  an empty subclass) in `:coldprovider`, declared only in the test manifest.
  Two entries with one class are one component to the system, which is why
  `BeamDocsFileProvider` is `open` with a `final` `query`. The app provider has
  no `android:process`. The real app process death is covered by manual step 5.
- Grants are applied with `grantUriPermission` using the intent's grant flags,
  per item, as the system does for `ClipData` on activity start. No activity is
  actually launched in another app by the test.

## Manual QA (Rafael)

| Step | Scenario | Result |
| --- | --- | --- |
| 1 | One PDF `qa-a` to WhatsApp | Pass: `qa-a.pdf` (21:09) |
| 2 | Two differently named PDFs in one share | Pass: `Nordwind Stadtwerke Versorgung · Rechnung.pdf` and `Scan 2026-09-24 16-42.pdf` (21:10) |
| 3 | Signed copy of `qa-a` | Pass: `qa-a.pdf`, 14 kB signed copy, no signed suffix (21:11) |
| 4 | Smart Naming title | Pass: identical to the list title (21:12) |
| 5 | Share sheet open, BeamDocs process killed, then sent to WhatsApp | Pass: same name as step 4 (21:14) |
| 6 | Open with... | Pass in Acrobat (correct title); see limitations |
| 7 | Print | Pass: preview renders; job name looked as before (not compared character by character) |

Step 5 detail: `am kill` did not kill the process (not cached), so it was
killed with `run-as com.rafaelpaula.beamdocs kill -9 <pid>`, no force-stop.
BeamDocs had no process afterwards; WhatsApp stayed alive. The system share
sheet (`com.android.intentresolver`) was on top, so the URI reached WhatsApp
after BeamDocs' process had died.

## Limitations Observed

- WhatsApp stores received documents on disk as `DOC-YYYYMMDD-WA000x.pdf`, so
  file managers show that name for WhatsApp's copies. The chat shows the
  name BeamDocs provided. This is WhatsApp's own naming, outside BeamDocs.
- Chrome's PDF viewer shows "Untitled". Out of scope for this fix. Hypothesis,
  not confirmed: the viewer titles the tab from the PDF `/Title` metadata rather
  than the provided display name. Setting `/Title` would change PDF bytes, which
  this fix deliberately does not do; confirm the cause first in any follow-up.

## Not Covered

- Expiry of the metadata window on the device in real time (covered only by the
  clock-controlled instrumented test).
- Cleared cache, lost Keystore key and deleted PDF are outside the guarantee.
- Recipients other than WhatsApp, Acrobat, Chrome and the print preview.
- Polish app locale and larger font scale: no UI changed in this fix.
