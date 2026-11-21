# Odszyfrowywanie dokumentów — envelope encryption z DEK (plan wdrożenia)

**Closed — not part of the default read path.** Closed 2026-08-02 (E0-E3). Current rules live in the owner documents (`docs/README.md`).

Status: **UKOŃCZONE — E0–E3 zrealizowane i zmierzone (2026-08-02).** E0: format v2 w cipherze (write+read, dual-format, AAD prefix-binding, testy tamper). E1: `encrypt()` pisze v2, store czyta oba. E2: worker wsadowy migruje v1→v2 (batch-on-start; leniwa ścieżka uznana za zbędną — §4.3/§6.4). **E3: zmierzone na urządzeniu — zimne otwarcie dokumentu v2 (36 str., ~10 MB) = 141 ms deszyfr / 205 ms otwarcie sesji vs 16 782 ms dla v1 (§10), ~120× szybciej. Twardy warunek §8 spełniony.** Decyzje kierunkowe zatwierdzone przez Rafaela 2026-08-02 (§9). Do zrobienia przed mergem: review bezpieczeństwa na PR (§9.4).
Pochodzenie: `docs/codex/DECRYPTION_STRONGBOX_TICKET.md` (rozpoznanie 2026-08-01), finding §11.4 z `DOCUMENT_OPEN_PERFORMANCE_PLAN.md` (seria domknięta 2026-08-02).
Branch bazowy: `codex/document-viewer-flow`
Data ustaleń: 2026-08-02
Dotyka: `core:storage` (`DocumentEnvelopeCipher`, `DocumentEncryptionKeyProvider`, `EncryptedSecureDocumentStore`), `core:security`, `app` (worker migracji). **Review bezpieczeństwa na PR — patrz §9.4.**

---

## 0. Start tutaj

### Co trzeba wiedzieć, zanim cokolwiek ruszysz

1. **To NIE jest slice z serii wydajnościowej.** `DOCUMENT_OPEN_PERFORMANCE_PLAN.md` jest zamknięty (§0 tamtego planu: zrealizowane 0/3/1a/2/6, wycofane 4, pominięte 1b/5). Ten plan jest osobny, mimo że adresuje ten sam ból użytkownika (wolne otwieranie wielostronicowych PDF-ów).
2. **Przyczyna źródłowa jest ustalona, nie do renegocjacji bez nowych danych.** Cały plik jest bulk-deszyfrowany kluczem AES-256 typu StrongBox (`DocumentEncryptionKeyProvider`, `setIsStrongBoxBacked(true)`). Bulk-crypto przez secure element ma przepustowość rzędu setek KB/s — stąd ~17 s dla ~10 MB. To nie jest problem algorytmu (AES/GCM/NoPadding, bufor 256 KB) ani dysku. Pełne dowody w tickecie.
3. **Jeden szyfr obsługuje trzy typy artefaktów.** `DocumentEnvelopeCipher` + `AndroidKeystoreDocumentEncryptionKeyProvider` (jeden klucz, alias `beamdocs_local_document_aes_v1`) szyfrują: PDF-y dokumentów, miniatury (`.bdthumb`), artefakty tekstowe OCR (`.bdtxt`). Wszystkie przez ten sam nagłówek `BDPDF1` i tę samą metodę `isEncrypted()`. **PDF-y są jedynym bolesnym przypadkiem** (bulk, obecnie do 150 stron / 50 MB dla importu/zapisu; OCR i podpisywanie mają osobne 30-stronicowe limity operacyjne) — miniatury i tekst są małe, ich koszt deszyfracji jest pomijalny nawet dziś. Ale format i klucz są dzielone, więc zmiana dotyka wszystkich trzech.
4. **Istnieje już crash-safe wzorzec migracji, którego mamy użyć — nie wymyślać nowego.** `MigrateExistingDocumentStorageUseCase` + `SecureDocumentMigrationStore` + `DocumentStorageMigrationWorker` (`app/.../documents/domain/migration/`, `data/worker/`) implementują dwufazową migrację plaintext→encrypted (prepare → commit w bazie → cleanup, z wznowieniem po awarii przez `loadPreparedMigrations()`/`PreparedDocumentStorageMigration`). Migracja v1→v2 envelope ma iść **tym samym szkieletem**, nie nowym mechanizmem.
5. **Backup (`data:backup`, `BdbakFormat.kt`) używa OSOBNEGO szyfrowania** (AES-GCM z kluczem pochodnym z hasła, nie StrongBox, nie `DocumentEnvelopeCipher`) — poza zakresem tego planu. Ale `RunEncryptedRestoreUseCase` przy przywracaniu backupu wywołuje `EncryptedSecureDocumentStore.securePdf()`/`createSecureMigrationCopy()`, czyli **automatycznie skorzysta z v2** po zmianie `cipher.encrypt()`, bez osobnej pracy.
6. **Review bezpieczeństwa na PR** (§9.4 — zdecydowane: bez osobnego rytuału design-review, ale E0 musi mieć szczególnie czytelny opis formatu i komplet testów tamper, patrz §5.1).

### Kolejność realizacji

| # | Etap | Zakres | Zależności | Ryzyko |
|---|---|---|---|---|
| 1. | **E0** ✅ | Format v2 + cipher (write+read, dual-format, testy tamper) | — | niskie |
| 2. | **E1** ✅ | Dual-read: store czyta v1 i v2, pisze v2 dla nowych dokumentów | E0 | średnie |
| 3. | **E2** ✅ | Migracja v1→v2 przez worker wsadowy (batch-on-start; bez leniwej ścieżki — §4.3) | E1 | średnie-wysokie |
| 4. | **E3** | Pomiar na urządzeniu + zamknięcie (analogiczne do §11 planu wydajnościowego) | E2 | niskie |

**Dlaczego dual-read przed migracją, nie odwrotnie.** Migracja wsadowa dużej biblioteki dokumentów na starcie apki jest ryzykowna (crash w trakcie, low battery, storage full). Dual-read (E1) pozwala nowym dokumentom być od razu szybkimi (v2), a istniejące zostają czytelne (v1) niezależnie od tego, kiedy/czy migracja się skończy. Migracja (E2) jest wtedy przyspieszeniem w tle, nie warunkiem działania appki.

**E0 można zaczynać teraz.** Granica „format + cipher + testy, bez integracji store/migracji" jest izolowana — nie wymaga dalszych decyzji.

---

## 1. Zakres

### W zakresie
- Format envelope v2 z per-dokument DEK, wrapowanym kluczem StrongBox.
- Ścieżka odczytu/zapisu w `EncryptedSecureDocumentStore` dla PDF, miniatur, artefaktów tekstowych (dzielą cipher — zmiana obejmuje wszystkie trzy automatycznie).
- Migracja istniejących dokumentów v1→v2, oparta o istniejący wzorzec `MigrateExistingDocumentStorageUseCase`.
- Współistnienie formatów podczas okresu przejściowego (v1 nigdy nie znika przymusowo — patrz §4.4).

### Poza zakresem
- Backup/restore (`BdbakFormat.kt`) — osobny schemat szyfrowania, nie ruszamy. Restore automatycznie korzysta z v2 przez wspólny `cipher.encrypt()` (§0.5).
- Cache podglądu pierwszej strony (`PdfFirstPagePreviewCache`) — nieszyfrowany plaintext w app cache, poza tym łańcuchem, nie dotyczy tego planu.
- Reużycie zdeszyfrowanego cache między procesami (opcja B z ticketu) — jeśli w ogóle robione, to jako **osobny, mniejszy** ticket, niezależny od tego planu.
- Wiązanie tożsamości dokumentu (documentId) w AAD, ochrona przed podmianą **całego pliku** jednego dokumentu na cały plik innego — patrz §2.4 (świadomie poza zakresem, identyczne ryzyko istnieje dziś w v1).
- Usunięcie martwej trasy `PDF_VIEWER` — niezwiązane, patrz `DOCUMENT_OPEN_PERFORMANCE_PLAN.md` §10.1.

---

## 2. Format v2 — envelope encryption z DEK

### 2.1 Dzisiejszy format (v1, `DocumentEnvelopeCipher.kt`)

```
[HEADER "BDPDF1" (6B)] [nonce (12B)] [AES-256-GCM(StrongBox key, AAD=HEADER) ciphertext+tag]
```

Cały plik szyfrowany/deszyfrowany bezpośrednio kluczem StrongBox. To jest przyczyna wolności (§0.2).

### 2.2 Format v2 — struktura i jawne wiązanie AAD

```
Offset  Pole              Rozmiar   Warstwa
0       HEADER "BDPDF2"   6 B       —
6       dekNonce          12 B      wrap-DEK (GCM IV)
18      wrappedDek        48 B      wrap-DEK ciphertext (32B DEK + 16B GCM tag)
66      contentNonce      12 B      content (GCM IV)
78      contentCiphertext var.      content ciphertext + 16B GCM tag (na końcu)
```

- **DEK**: 256-bitowy losowy klucz, **jeden na dokument**, generowany przy zapisie (`SecureRandom`), nigdy nie trzymany na dysku w postaci jawnej.
- **Wrap DEK**: jedna operacja AES-GCM na kluczu Keystore (StrongBox) — 32 bajty, milisekundy nawet na secure element. To **jedyna** operacja dotykająca secure element per plik.
- **Bulk content**: AES-256-GCM na DEK-u **w software** (JCE `AES/GCM/NoPadding`, sprzętowe przyspieszenie ARMv8 przez Conscrypt) — setki MB/s, ten sam kod ścieżki co dziś (`CipherInputStream`/`CipherOutputStream`, bufor 256 KB), tylko inny klucz.

**Zasada wiązania AAD — jedna, łatwa do zweryfikowania reguła: AAD każdej warstwy GCM = wszystkie bajty formatu, które ją poprzedzają.**

```
AAD_wrap    = HEADER || dekNonce                              (18 B)
AAD_content = HEADER || dekNonce || wrappedDek || contentNonce (78 B)
```

Konsekwencja: **naruszenie (podmiana, obcięcie, sklejenie z innego pliku) dowolnego bajtu poprzedzającego dany ciphertext powoduje natychmiastowy błąd autentykacji GCM na warstwie, do której ten bajt należy** — nie dopiero jedno kroku dalej. Konkretnie:
- Podmiana `dekNonce` lub całego segmentu `wrappedDek` (np. wklejonego z innego pliku) → `AAD_wrap` przy unwrap nie zgadza się z tym, co było użyte przy wrap → GCM tag failure **na warstwie wrap**, zanim jakikolwiek DEK zostanie użyty.
- Podmiana `contentNonce`, lub jakiegokolwiek z powyższych trzech pól przy nietkniętym `contentCiphertext` → `AAD_content` się nie zgadza → GCM tag failure **na warstwie content**, nawet jeśli warstwa wrap osobno by się powiodła.

To jest świadomie prostsza reguła niż wiązanie np. tylko wybranych pól — "AAD = prefiks formatu" jest łatwe do zaimplementowania, zweryfikowania w review i przetestowania (§5.1: test na każdą pozycję odcięcia prefiksu).

**`isEncrypted()`**: sprawdza 6 bajtów nagłówka; `"BDPDF1"` → v1, `"BDPDF2"` → v2, inaczej plaintext. Bez zmiany kontraktu (`Boolean`), tylko rozszerzenie wykrywania formatu wewnątrz.

### 2.3 Bezpieczeństwo — analiza równoważności i granica ochrony

- Poufność danych: **równoważna** v1. Content nadal AES-256-GCM; DEK nigdy nie opuszcza procesu w postaci jawnej dłużej niż trwa operacja szyfr/deszyfr; DEK na dysku istnieje wyłącznie wrapowany kluczem Keystore.
- **Integralność wewnątrz pliku jest silniejsza niż wynikałoby z samego AAD=HEADER** — dzięki wiązaniu z §2.2, scalanie segmentów z różnych operacji zapisu (np. atak z dostępem do zapisu na dysku próbujący sam podmienić `wrappedDek`) jest wykrywane na właściwej warstwie, nie przypadkowo o warstwę dalej.
- **Świadomie poza zakresem ochrony (i to jest identyczne z dzisiejszym v1, nie regresja):** podmiana **całego pliku** dokumentu A na cały plik dokumentu B (np. nadpisanie na poziomie systemu plików) wciąż "poprawnie" odszyfrowuje treść B pod ścieżką A — bo cipher nie zna tożsamości dokumentu, tylko bajty pliku. To jest kwestia wiązania tożsamości dokumentu w AAD (np. `documentId`), co wymagałoby zmiany sygnatury `encrypt(File, File)`/`decrypt(File, File)` na wersję przyjmującą kontekst dokumentu — świadomie odłożone poza ten plan (§1, poza zakresem), bo nie jest to regresja względem v1, tylko nieusunięty dług, taki sam jak dziś. Kandydat na przyszłe zaostrzenie, nie na ten plan.
- Punkt ataku na urządzeniu z rootem / dumpem pamięci: bez zmiany — dziś atakujący z dostępem do pamięci procesu i tak widzi zdeszyfrowany strumień; z DEK-iem widzi dodatkowo DEK w pamięci (efemeryczny, per operacja) — nie jest to nowa kategoria ryzyka, StrongBox-wrapped klucz sesyjny jest wzorcem z Android `EncryptedFile`/Tink `StreamingAead`.
- Punkt ataku na wyjęty dysk (offline, bez dostępu do Keystore): **bez zmiany** — DEK jest bezużyteczny bez odwinięcia kluczem sprzętowym, tak samo jak dziś sam content jest bezużyteczny bez klucza sprzętowego.
- **To przechodzi przez review bezpieczeństwa na PR (§9.4) niezależnie od tej analizy — powyższe to punkt wyjścia do review, nie substytut.**

### 2.4 StrongBox dla wrap DEK — ZATWIERDZONE, zostaje bez zmian

Po zmianie na envelope, wrap DEK-a to jedna operacja 32 bajty — koszt StrongBox przestaje mieć znaczenie wydajnościowe (nie jest już na krytycznej ścieżce bulk). **Decyzja Rafaela 2026-08-02: `setIsStrongBoxBacked(true)` zostaje bez zmian** — nie ma powodu obniżać poziomu bezpieczeństwa klucza root, skoro problem wydajnościowy znika przez samą zmianę architektury (DEK), niezależnie od tego, czy wrap idzie przez StrongBox czy TEE.

---

## 3. Współistnienie formatów (v1 + v2)

### 3.1 Zasada

`DocumentEnvelopeCipher` musi:
- **Zapisywać zawsze v2** (nowe dokumenty, nowe miniatury, nowe artefakty tekstowe, migrowane dokumenty).
- **Odczytywać v1 i v2** bezterminowo, dopóki w bibliotece istnieją niemigrowane dokumenty. `isEncrypted()` rozpoznaje oba nagłówki; `decrypt()` rozgałęzia się po nagłówku.

### 3.2 Miejsca dotknięte w `EncryptedSecureDocumentStore`

Wszystkie wywołania `cipher.encrypt(...)` (linie: `:60`, `:148` [`prepareReadablePdf` forceTempCopy], `:225` [`reusableReadablePdfLocked` cache seed], `:272` [`createSecureMigrationCopy`], `:292` [thumbnail migration copy], `:379` [text artifact], `:578` [thumbnail rehydration]) automatycznie piszą v2 po zmianie w `DocumentEnvelopeCipher` — **żadne z tych call site'ów nie musi wiedzieć o wersji**, to hermetyzacja w cipherze. To jest właściwość projektowa, nie przypadek: `EncryptedSecureDocumentStore` nie powinien nigdy rozróżniać v1/v2 explicite — cała logika wersji zamknięta w `DocumentEnvelopeCipher.decrypt()`/`encrypt()`/`isEncrypted()`.

### 3.3 Sygnał wersji dla telemetrii i migracji

Dodać do `DocumentEnvelopeCipher`:
```kotlin
fun formatVersion(file: File): DocumentEnvelopeFormat  // V1, V2, PLAINTEXT, UNKNOWN
```
Użyte przez: `MigrateExistingDocumentStorageUseCase` (żeby wiedzieć, co migrować — dziś `isSecurePath` widzi tylko encrypted/nie, trzeba rozróżnić v1-encrypted/v2-encrypted), oraz opcjonalnie log telemetrii `secure_pdf_materialize_timing` (dodać pole `envelopeVersion`, żeby po wdrożeniu dało się mierzyć postęp migracji bez dodatkowego narzędzia — trzyma się istniejącego poziomu logowania, patrz §6.2).

---

## 4. Migracja istniejących dokumentów (E2)

### 4.1 Reużycie istniejącego szkieletu

`MigrateExistingDocumentStorageUseCase` dziś migruje plaintext→encrypted (`pdfNeedsMigration = !migrationStore.isSecurePath(document.fileUri)`). Rozszerzyć analogicznie:

```kotlin
val pdfNeedsMigration = !migrationStore.isSecurePath(document.fileUri) ||
    migrationStore.formatVersion(document.fileUri) == DocumentEnvelopeFormat.V1
```

`createSecureMigrationCopy` (dziś: `if (cipher.isEncrypted(plainFile)) return AlreadySecure`) musi też migrować v1→v2, nie tylko plaintext→v2 — czyli **odszyfrować v1, zaszyfrować v2**, przez ten sam plik tymczasowy co dziś. Cały mechanizm prepare→commit→cleanup (`PreparedDocumentStorageMigration`, `savePreparedMigration`, `markMigrationCommitted`, `resumePreparedMigrations` po awarii) **zostaje bez zmian strukturalnych** — zmienia się tylko warunek `needsMigration` i to, co robi `createSecureMigrationCopy` wewnątrz (dekoduje v1 zamiast/obok kopiowania plaintext).

### 4.2 Koszt migracji — to jest właśnie ten wolny krok, ale jednorazowo

Migracja v1→v2 dla dokumentu wymaga **jednego** pełnego przebiegu starym powolnym kluczem StrongBox (deszyfracja v1) + jednego szybkiego zapisu v2. Dla dużego dokumentu (~15 MB) to nadal ~17-25 s **per dokument, ale tylko raz, w tle, poza ścieżką otwierania**.

### 4.3 Kiedy migrować — ZREWIDOWANE 2026-08-02: batch-on-start, bez leniwej ścieżki

Pierwotnie zatwierdzono hybrydę (leniwie przy dostępie + wsadowa dogrywka). **Podczas E2 odkryto, że założenie hybrydy było zbędne:**

- `MainActivity.onCreate` woła `documentStorageMigrationScheduler.enqueue()` **na każdym starcie aplikacji** (`ExistingWorkPolicy.KEEP`). Worker wsadowy już dziś przechodzi całą bibliotekę, a po E2 migruje też v1→v2 dla wszystkich dokumentów. To ten sam, już zaakceptowany wzorzec, którym działa istniejąca migracja plaintext→encrypted (również wolny bulk-crypto StrongBox na starcie).
- Migracja jest więc **kompletna bez osobnej ścieżki leniwej** — batch pokrywa całą bibliotekę, jest crash-safe i wznawialny (`resumePreparedMigrations` + `KEEP` re-enqueue na kolejnym starcie).
- Ścieżka leniwa dałaby tylko **zmianę kolejności** (dokument otwarty migruje przed innymi w kolejce batcha) — zysk marginalny, bo batch i tak do niego dojdzie.
- **Prawdziwy koszt leniwej ścieżki jest realny:** migracja zmienia ścieżkę pliku (§6.1, nowy plik + update bazy), więc trigger musi sięgnąć z `EncryptedSecureDocumentStore` (`core:storage`) do bazy w warstwie `app` (`DocumentsRepository.updateDocumentStorage`) — store nie zna ani repozytorium, ani `documentId`. To oznacza nowy single-doc use case + trigger w gorącej ścieżce otwierania + wiring DB. Złożoność w gorącym miejscu, dla marginalnego zysku.

**Decyzja: E2 zamknięte na samym workerze wsadowym (batch-on-start), leniwa ścieżka pominięta** — ta sama dyscyplina co przy wycofaniu Slice 4 (precedens F12: nie dokładać złożoności bez wykazanej wartości). **Constraints:** worker świadomie **bez** `WorkManager Constraints` — jest współdzielony z pilną dla bezpieczeństwa migracją plaintext→encrypted, która nie może czekać na ładowanie/idle; to samo pacing dotyczy więc v1→v2.

**Warunek powrotu do leniwej ścieżki:** jeśli pomiar/dogfooding (E3) pokaże, że batch-on-start zauważalnie grzeje/rozładowuje przy dużych bibliotekach, wracamy do leniwej migracji jako świadomej optymalizacji — z danymi, nie z góry.

### 4.4 v1 nigdy nie znika przymusowo

Nawet po pełnej migracji, kod odczytu v1 **zostaje w `DocumentEnvelopeCipher` bezterminowo** (koszt: kilka linii `when` na format nagłówka). Powód: dokument przywrócony z backupu sprzed migracji, albo edge case migracji, który zostawił v1 na dysku, musi dać się odczytać. To tani dług, nie usuwać "dla porządku".

---

## 5. Testy

### 5.1 `DocumentEnvelopeCipherTest` (`:core:storage`)
1. `encrypt` v2 → `decrypt` v2 round-trip poprawny (analogicznie do istniejącego testu v1).
2. `isEncrypted` rozpoznaje v1, v2, plaintext, plik uszkodzony/za krótki.
3. `decrypt` czyta plik v1 (zastany format) poprawnie — **regression guard, żeby nikt przypadkiem nie usunął ścieżki v1**.
4. `formatVersion` zwraca poprawną wartość dla wszystkich czterech przypadków.
5. **Testy tamper (§2.2, obowiązkowe przed review) — jeden test na każdy segment formatu v2:**
   - Flip bitu w `dekNonce` → `decrypt` rzuca (GCM tag failure na warstwie wrap).
   - Flip bitu w `wrappedDek` → `decrypt` rzuca (GCM tag failure na warstwie wrap).
   - Flip bitu w `contentNonce` → `decrypt` rzuca (GCM tag failure na warstwie content).
   - Flip bitu w `contentCiphertext` → `decrypt` rzuca (GCM tag failure na warstwie content, jak dziś w v1).
   - **Splicing:** wklejenie `dekNonce`+`wrappedDek` z pliku A w miejsce tych pól w pliku B (content B nietknięty) → `decrypt` rzuca (AAD_content się nie zgadza — dowód, że wiązanie z §2.2 działa, nie tylko warstwa wrap).
   - Nagłówek podmieniony `"BDPDF2"`→`"BDPDF1"` bez zmiany reszty bajtów → `decrypt` nie próbuje interpretować jako v1 w sposób, który by się "powiódł" z błędnym wynikiem (albo jawnie rzuca przy niezgodnej długości/formacie, albo AAD się nie zgadza przy próbie v1-decode — do zweryfikowania w implementacji, ale wynik musi być: błąd, nigdy cichy zły plaintext).
6. Wymiary segmentów: `wrappedDek` zawsze 48 B (32B DEK + 16B tag), zgodnie z `Cipher.getInstance("AES/GCM/NoPadding")` — test na stały rozmiar, nie zgadywanie.
7. **Test instrumentalny (`androidTest`, na urządzeniu/Conscrypt):** `DocumentEnvelopeCipherTamperInstrumentedTest` powtarza tamper warstwy treści (content ciphertext + contentNonce) przy 300 KB (> bufor 256 KB) na realnym runtime. Powód: warstwa treści deszyfruje przez `CipherInputStream`, którego propagacja błędu tagu GCM jest zależna od providera (OpenJDK/libcore historycznie połyka `BadPaddingException`). Testy JVM walidują tylko provider desktopowy. **Zweryfikowane 2026-08-02 na Nothing Phone 2a: Conscrypt rzuca — integralność treści egzekwowana na urządzeniu** (ustalenie główne z review bezpieczeństwa zamknięte).

### 5.2 `EncryptedSecureDocumentStoreTest`
1. Nowy dokument zapisany dziś → plik na dysku ma nagłówek v2 (nie v1).
2. Dokument istniejący w v1 na dysku (fixture) → `openReadablePdfScope`/`prepareReadablePdf` poprawnie go czyta bez migracji.
3. Reużyć istniejące testy migracji plaintext→encrypted jako wzorzec dla nowych testów v1→v2.

### 5.3 `MigrateExistingDocumentStorageUseCaseTest`
1. Dokument w v1 → po migracji plik na dysku ma nagłówek v2, nowa ścieżka w bazie (§6.1: nowy plik, nie in-place).
2. Wznowienie po awarii w trakcie migracji v1→v2 (crash między prepare a commit) — analogicznie do istniejących testów `resumePreparedMigrations`.
3. Dokument już w v2 → pomijany (`skipped`), nie re-migrowany.
4. **Ścieżka leniwa (§4.3):** pierwsze otwarcie dokumentu w v1 po tej zmianie skutkuje zapisem v2 (do zaprojektowania: gdzie dokładnie w ścieżce otwierania viewera wpina się ten zapis — patrz §6.4, do doprecyzowania przy E1).

### 5.4 Testy wydajnościowe / pomiarowe (nie jednostkowe)
Analogicznie do §11 planu wydajnościowego: zmierzyć `secure_pdf_materialize_timing` dla dokumentu C (14 str., ~10 MB) **przed i po** dla:
- Pierwszy zapis nowego dokumentu (szyfrowanie v2) — koszt zapisu, nie tylko odczytu.
- Pierwsze otwarcie dokumentu już w v2 (świeży proces, zimny cache) — to jest **główna metryka sukcesu**: powinno przejść z ~17 s na rząd dziesiątek-set ms.
- Migracja pojedynczego dokumentu v1→v2 (powinna kosztować mniej więcej tyle, ile dziś kosztuje zwykłe otwarcie v1 — bo to i tak jeden pełny przebieg deszyfracji starym kluczem).

---

## 6. Decyzje projektowe — zatwierdzone 2026-08-02

### 6.1 Migracja tworzy nowy plik + update bazy — ZATWIERDZONE

Dzisiejsza migracja plaintext→encrypted **tworzy nowy plik** (`createSecureDocumentFile`, nowa nazwa) i aktualizuje `fileUri` w bazie (`documentsRepository.updateDocumentStorage`). **Decyzja: v1→v2 idzie tym samym wzorcem** (nowy plik + update bazy), nie in-place rewrite — maksymalne reużycie istniejącego, przetestowanego, crash-safe mechanizmu (`prepareMigration`/`rollbackPreparedMigration` już to umieją), zamiast budować nowy mechanizm atomowości tylko dla tego przypadku.

### 6.2 Telemetria wersji envelope — trzyma się istniejącego poziomu logowania

`secure_pdf_materialize_timing` już leci przez `PrivacyLogger.debug` (`BuildConfig.DEBUG` only). Dodanie pola wersji formatu to naturalne rozszerzenie tego samego loga, bez nowej kategorii danych ani zmiany polityki.

### 6.3 Kategorie dokumentów — traktowane jednolicie, ZATWIERDZONE

**Decyzja Rafaela 2026-08-02:** żadne różnicowanie migracji po typie dokumentu (`DocumentClassifier.KEY_MEDICAL`, `KEY_BANK` itd.). Ostrożność ma wynikać z samego mechanizmu migracji (crash-safe prepare/commit/cleanup, §4.1), nie z klasyfikacji treści — inaczej storage dostaje coupling do warstwy klasyfikacji dokumentów, co jest niepotrzebną komplikacją.

### 6.4 Leniwa ścieżka — ROZSTRZYGNIĘTE 2026-08-02: nie robimy

Pierwotnie odłożone „do doprecyzowania przy E1". Rozstrzygnięte podczas E2: **leniwej ścieżki nie implementujemy** — batch-on-start pokrywa całą bibliotekę (§4.3), a wpięcie leniwego re-encryptu wymagałoby dostępu do bazy z warstwy storage (zmiana ścieżki pliku, §6.1), czyli sporej złożoności w gorącej ścieżce otwierania dla marginalnego zysku (jedynie kolejność migracji). Zostawione jako warunkowa przyszła optymalizacja (§4.3, warunek powrotu).

---

## 7. Ryzyka

| Ryzyko | Mitygacja |
|---|---|
| Częściowy zapis podczas migracji (crash w trakcie `encrypt` v2) niszczy dokument | Migracja pisze do **nowego** pliku (§6.1), oryginał v1 nietknięty do `markMigrationCommitted` + potwierdzonego `deleteMigratedPlaintext`. Ten sam wzorzec co dziś dla plaintext→encrypted, już przetestowany. |
| Błąd w unwrap DEK (np. rotacja klucza Keystore, czyszczenie Keystore przy factory reset) czyni v2 dokumenty nieczytelne | Poza zakresem tego planu — **identyczne ryzyko istnieje dziś dla v1** (utrata klucza StrongBox = utrata wszystkich dokumentów). Nie jest to nowa kategoria ryzyka wprowadzana przez ten plan. |
| Cross-segment splicing wewnątrz pliku v2 | Zaadresowane wiązaniem AAD = prefiks formatu (§2.2), pokryte testami tamper (§5.1.5). |
| Migracja w tle zjada baterię/dane na słabszych urządzeniach | Leniwa migracja jako główny mechanizm ogranicza koszt do faktycznie używanych dokumentów; worker wsadowy ograniczony `WorkManager Constraints` (§4.3). |
| `formatVersion`/dual-read zwiększa złożoność cyklu życia cipher-a trwale | Zaakceptowane świadomie (§4.4) — nie usuwać v1 "dla porządku"; koszt utrzymania jest mały (jeden dodatkowy `when` branch). |

---

## 8. Kryteria akceptacji

- Wszystkie testy z §5 zielone, w tym komplet testów tamper (§5.1.5).
- Pomiar §5.4: pierwsze otwarcie świeżo zapisanego (v2) dokumentu C-podobnego (~10-15 MB) w rzędzie **dziesiątek-set ms**, nie sekund. To jest **twardy warunek sukcesu tego planu** — jeśli nie osiągnięty, wracamy do analizy przed dalszą pracą.
- Migracja v1→v2 pojedynczego dokumentu: brak utraty danych przy symulowanym crashu w każdym z punktów (prepare / po encrypt przed commit / po commit przed cleanup) — testy §5.3.2.
- Review bezpieczeństwa na PR (§9.4) — E0 ma czytelny opis formatu (§2.2) i komplet testów tamper przed wysłaniem do review.
- `./gradlew :core:storage:test :app:test --console=plain` zielone (moduły dotknięte — dopisać dokładną listę przy E1, gdy będzie jasne, które moduły `app` dotyka migracja).

---

## 9. Decyzje zatwierdzone przez Rafaela (2026-08-02)

1. **Kiedy migrować:** hybryda — leniwie przy dostępie jako główny efekt użytkowy, worker wsadowy jako dogrywka (§4.3).
2. **StrongBox vs TEE dla wrap DEK:** zostaje StrongBox (§2.4) — po envelope koszt to tylko wrap/unwrap 32B, nie ma powodu schodzić niżej.
3. **Migracja pliku:** nowy plik + update bazy (§6.1) — reużycie istniejącego crash-safe prepare/commit/cleanup zamiast nowego mechanizmu atomowości dla in-place rewrite.
4. **Review bezpieczeństwa:** review na PR wystarczy, bez osobnego rytuału design-review. Warunek: E0 ma szczególnie czytelny opis formatu (§2.2) i komplet testów tamper (§5.1.5) — to jest **bramka przed review**, nie opcja.
5. **Kategorie dokumentów:** traktowane jednolicie (§6.3) — ostrożność wynika z mechanizmu migracji, nie z typu treści.

**Dodatkowe doprecyzowanie od Rafaela, wbudowane w ten plan:** AAD w v2 wiąże więcej niż sam nagłówek — pełny prefiks formatu poprzedzający każdy ciphertext (§2.2), nie tylko `HEADER`. Zapobiega to cichemu scaleniu segmentów z różnych plików/operacji.

---

## 10. Tabela wyników (E3, zmierzone 2026-08-02 na Nothing Phone 2a)

Metryka: `secure_pdf_materialize_timing status=decrypted durationMs` (świeży deszyfr, zimne otwarcie po `force-stop`, cache_miss). Pomiar zgodny z §11.4 planu wydajnościowego (bucket `1mb_10mb`).

| Etap | Dok | Otwarcie zimne PRZED (v1) | Otwarcie zimne PO (v2) | Werdykt |
|---|---|---|---|---|
| Baseline (odniesienie) | C (14 str., ~10 MB, `1mb_10mb`) | **16 782 ms** (§11.4) | — | — |
| Po E1 (nowy dok, v2 natywnie) | 36 str., `1mb_10mb` | — | **141 ms** (`status=decrypted`) | **✅ ~120× szybciej** |

Pełny obraz zimnego otwarcia v2 (36 str.): `pdf_viewer_readable_scope_timing` 142 ms, `pdf_page_open_timing` (deszyfr + `PdfRenderer.open`) **205 ms**, render strony 0 29 ms. Dalsze strony dostępne natychmiast (zniknął objaw ~17 s blokady przewijania z §11.4). Migracja istniejących v1→v2 (E2) nie mierzona osobno — jednorazowy koszt migracji ≈ dzisiejsze otwarcie v1 (~17 s w tle, raz), potem dokument otwiera się jak nowy v2.

**Twardy warunek sukcesu §8 spełniony:** pierwsze otwarcie dokumentu v2 w rzędzie dziesiątek-set ms zamiast sekund.

---

## 11. Zasady prowadzenia tego planu

1. **Nie zaczynamy E1 (integracja) bez zamknięcia §6.4** (dokładny punkt wpięcia leniwego zapisu v2) — E0 nie jest tym blokowane.
2. **Jeden etap = jeden commit / jedna seria commitów z jasną granicą.** Odwracalne osobno, tak jak w serii wydajnościowej.
3. **Nie mieszać z serią wydajnościową.** Osobny plan, osobne commity, osobne review — dotyka bezpieczeństwa, nie powinno być zmieszane z performance tuningiem w jednym diffie (ta sama zasada co §10.1 w tamtym planie dla trasy `PDF_VIEWER`).
4. Commituje się tylko gdy użytkownik poprosi. Stopka `Co-Authored-By: Claude ...` w commitach dopisywana tylko wtedy, gdy tak jest uzgodnione dla danego commita — nie jest to stała reguła tego planu.
