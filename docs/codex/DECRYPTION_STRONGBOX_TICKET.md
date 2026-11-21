# Ticket: wolne otwieranie zaszyfrowanych PDF-ów — bulk-deszyfracja kluczem StrongBox

**Closed — not part of the default read path.** Delivered by `DOCUMENT_DECRYPTION_ENVELOPE_PLAN.md` (E0-E3, 2026-08-02), which started from this ticket. Current rules live in the owner documents (`docs/README.md`).

Status: **rozpoznane 2026-08-01, do realizacji jako osobny plan (poza serią DOCUMENT_OPEN_PERFORMANCE_PLAN).**
Pochodzenie: finding §11.4 z `DOCUMENT_OPEN_PERFORMANCE_PLAN.md`, potwierdzony podczas Slice 4 (który został wycofany — patrz §7.6 tamtego planu).
Priorytet: wysoki dla dużych/wielostronicowych dokumentów. Potencjalnie największy pojedynczy zysk czasowy w całej ścieżce otwierania dokumentu.
Dotyka: `core:storage` (`DocumentEnvelopeCipher`, `EncryptedSecureDocumentStore`, `DocumentEncryptionKeyProvider`), `core:security` — **wymaga review bezpieczeństwa i decyzji Rafaela.**

---

## 1. Objaw

Przy wielostronicowym zaszyfrowanym PDF strona 0 pokazuje się od razu (z dyskowego cache podglądu, `PdfFirstPagePreviewCache`), ale **przewinięcie na stronę 1+ jest zablokowane do ~17 s**. Zmierzone (Nothing Phone 2a): dok 14-stronicowy (`fileSizeBucket=1mb_10mb`) — `secure_pdf_materialize_timing durationMs ≈ 16700 status=decrypted`, tuż za nim `pdf_viewer_readable_scope_timing ≈ 16700`. Baseline §11: O zimny A(1 str.)=204 ms, B(3 str.)=272 ms, **C(14 str.)=16 782 ms** — skok B→C ~60× przy ~5× stron, silnie nieliniowy względem liczby stron, liniowy względem **rozmiaru pliku**.

## 2. Przyczyna źródłowa: bulk-crypto przez StrongBox

- Otwarcie sesji viewera wymaga zdeszyfrowania **całego** pliku, bo `rendererFactory.open(readableScope.file)` opakowuje androidowy `PdfRenderer`, który wymaga kompletnego, seekowalnego `ParcelFileDescriptor` całego PDF (patrz `PdfViewerSessionManager.openSession`).
- `DocumentEnvelopeCipher.decrypt` (`core/storage/.../DocumentEnvelopeCipher.kt:36`) przepuszcza cały plik przez `CipherInputStream` z buforem 256 KB. Sam kod jest poprawny (AES/GCM/NoPadding) — **nie tu jest problem**.
- `DocumentEncryptionKeyProvider` (`core/storage/.../DocumentEncryptionKeyProvider.kt:39-52`) generuje klucz AES-256 z **`setIsStrongBoxBacked(true)`** (API ≥ P). StrongBox to osobny bezpieczny element. Bulk-AES na kluczu StrongBox oznacza round-trip do secure element przy każdym `cipher.update()` — przepustowość rzędu **setek KB/s**. To wprost tłumaczy ~600 KB/s → 16,7 s dla ~10 MB.

**Wniosek:** to nie algorytm, nie dysk, nie liczba stron — to **architektura klucza**. Cały plik jest strumieniowany przez secure element.

## 3. Rozważone drogi

### A. Envelope encryption z DEK — właściwy fix, pomaga PIERWSZEMU otwarciu
Klucz StrongBox owija (wrap) tylko mały losowy **per-dokument DEK** (32 bajty — jedna szybka operacja secure-element). Bulk PDF szyfrujemy/deszyfrujemy DEK-iem w **software** (JCE/Conscrypt, instrukcje AES ARMv8 → setki MB/s) → 10 MB w dziesiątkach ms. To standardowy wzorzec (Android `EncryptedFile`, Tink `StreamingAead`).
- **Zysk:** ~17 s → <1 s, **także za pierwszym razem** i po każdym app-locku/TTL.
- **Bezpieczeństwo:** równoważne — DEK chroniony tym samym kluczem StrongBox, dane nadal AES-256-GCM. Secure element nadal bramkuje dostęp (do odwinięcia DEK).
- **Koszt/ryzyko: DUŻY.**
  - Nowy format envelope v2 (nagłówek z owiniętym DEK + nonce DEK). Dziś v1: nagłówek `BDPDF1` + nonce, dane szyfrowane wprost kluczem StrongBox (`DocumentEnvelopeCipher.kt:75`).
  - **Migracja istniejących dokumentów** — czytnik musi obsłużyć oba formaty; opcjonalnie leniwy re-encrypt v1→v2 przy dostępie. **Nie wolno porzucić plików użytkownika.**
  - Pełny **review bezpieczeństwa** (dotyka rdzenia schematu szyfrowania).
- Kandydat na **osobny plan** — zaplanować później, świadomie (decyzja Rafaela).

### B. Reużycie zdeszyfrowanego cache między procesami — tani, pomaga tylko powtórnym otwarciom
Root cause drugorzędny: `EncryptedSecureDocumentStore.reusableReadablePdfLocked` (`:452`) sprawdza **tylko mapę in-memory** `readablePdfCacheBySecurePath`. Deterministyczny zdeszyfrowany plik na dysku (`SecureDocumentRead/pdf-<sha>.pdf`, `createReusableReadablePdfCacheFile:449`, TTL `READABLE_CACHE_TTL_MILLIS = 10 min`) jest na **zimnym starcie ignorowany** (mapa pusta po restarcie procesu) → pełna re-deszyfracja (`status=cache_miss`).
- **Fix:** na zimnym starcie, przy braku wpisu in-memory, sprawdzić plik na dysku: `cacheFile.exists() && isFile && lastModified() >= cutoff` **oraz** fingerprint źródła się zgadza (dziś `ReadablePdfFingerprint(length, secure)` — trywialny, ale trzeba go związać z plikiem cache; najczyściej **zakodować length w nazwie pliku cache**, np. `pdf-<sha>-<length>.pdf`, żeby self-walidować i unieważniać po edycji źródła). Jeśli ważny → zrehydratować wpis in-memory i zwrócić hit.
- **Zysk:** 2-gie i kolejne otwarcie w oknie 10 min: ~17 s → <1 s. Pierwsze / po TTL / **po app-locku**: bez zmian.
- **Bezpieczeństwo:** BEZ zmiany polityki kasowania. App-lock nadal czyści `SecureDocumentRead` (`AppLockViewModel → SensitiveOperationCacheCleaner.clearReadableCaches`, `AndroidSensitiveOperationCacheCleaner.kt:23-27`), TTL nadal 10 min. Zmieniamy tylko: zimny start **czyta** istniejący plik zamiast go re-deszyfrować. Plik w app-private `cacheDir` (sandbox). Ekspozycja plaintextu na dysku **bez zmian**.
- **Koszt/ryzyko: mały-średni.** Głównie 1 plik (`EncryptedSecureDocumentStore` + zmiana nazwy cache) + testy. Lekki review (cross-process reużycie plaintextu — sandbox + walidacja fingerprintu).
- **UWAGA — ograniczenie decydujące o wartości:** jeśli u użytkownika app-lock czyści `SecureDocumentRead` między otwarciami (albo mija TTL 10 min), **B nie pomaga wcale** — zostaje tylko A. Przed realizacją B: zweryfikować na urządzeniu, czy plik cache przeżywa realny cykl Home→tło→ponowne otwarcie (czyli czy app-lock faktycznie się odpala w tym scenariuszu).

### C. Leniwa/strumieniowa deszyfracja tylko strony 0 — NIE (niewykonalne)
Android `PdfRenderer` wymaga kompletnego, seekowalnego pliku całego PDF. Nie otworzy renderera na częściowo zdeszyfrowanym pliku. Wymagałoby własnego parsera PDF / renderera z random-access deszyfrującym strumieniem — poza skalą. Odpada.

## 4. Rekomendacja

- **A** — jedyna droga skracająca **pierwsze** otwarcie i największy zysk; realizować jako **osobny plan** z migracją i review bezpieczeństwa. **Zaplanowane na później** (decyzja Rafaela 2026-08-01).
- **B** — tani, niezależny; sensowny jako pierwszy krok **tylko jeśli** weryfikacja na urządzeniu potwierdzi, że cache przeżywa cykl otwarć (inaczej pomija problem). Osobny mały ticket.
- Oba **poza** `DOCUMENT_OPEN_PERFORMANCE_PLAN` (zasada §12.4 — nie poszerzamy serii).

## 5. Otwarte pytania do Rafaela

1. Czy w Twoim scenariuszu (17 s **za każdym** otwarciem) app-lock czyści `SecureDocumentRead` między otwarciami? To rozstrzyga, czy B ma sens, czy od razu trzeba A.
2. Akceptacja kierunku A (envelope+DEK): bulk-crypto DEK-iem w software, StrongBox tylko do wrap DEK. Zgoda na zmianę formatu + migrację istniejących dokumentów?
3. Czy StrongBox jest wymagany kontraktem bezpieczeństwa dla samego DEK (32 bajty), czy wystarczy TEE (`setIsStrongBoxBacked(false)`)? TEE dla wrap DEK też jest szybki i szeroko dostępny.
