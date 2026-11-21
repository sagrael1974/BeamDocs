# PostScan Smart Review — plan wdrożenia

**Closed — not part of the default read path.** Closed 2026-07-31. Current rules live in the owner documents (`docs/README.md`).

Status: **WSZYSTKIE slice'y (1′–8) + F6 + §20.6 wdrożone i zweryfikowane; F12 zmierzone na urządzeniu i odrzucone (zostaje 720). Plan domknięty.** Punkt wejścia: §0.
Branch: `codex/document-viewer-flow`
Data ustaleń: 2026-07-30

---

## 0. Start tutaj — stan na 2026-07-30

Sekcja dla osoby (albo agenta), która widzi ten dokument pierwszy raz. Jeśli czytasz całość po kolei, i tak zacznij od tego akapitu, bo **część dokumentu to zapis diagnozy, która została obalona** i zostawiona celowo.

### Co jest zrobione

| Slice | Stan |
|---|---|
| Slice 0 (weryfikacje) | ✅ zamknięty, wyniki w §18 |
| Slice 1 (oryginalny) | ⛔ **obalony, nie implementować** — §4 zostaje wyłącznie jako zapis diagnozy |
| Slice 1′ (OCR przed PostScan) | ✅ **wdrożony i zmierzony na urządzeniu** — §4a |
| Slice 2 (stabilna tożsamość sugestii) | ✅ **wdrożony**, testy zielone — §5 |
| Slice 4 (model sugestii, warstwa czysta) | ✅ **model wdrożony**, testy zielone — §7. **Wpięcie w ekran = Slice 5** |
| Slice 5 (auto-apply + rebuild paska) | ✅ **wdrożony i zweryfikowany na urządzeniu** — pasek `Hidden\|Smart`, 3 zmienne stanu, auto-apply reguła A wpięta w ekran — §8, §20 |
| Slice 3 (outcomy zapisu) | ✅ **wdrożony** — ekran liczy `nameOutcome`/`folderOutcome` i odpala gałąź outcome-driven VM; na urządzeniu potwierdzone accepted fingerprinty (stabilny format bez pasma) — §6 |
| Slice 6 (trzy decyzje w sheecie) | ✅ **wdrożony** — `Übernehmen`/`Vorschlag ablehnen`/`Abbrechen`, `postScanRejectSuggestionPatch` — §9, §20.4 |
| Slice 7 (wspólna bramka widoczności) | ✅ **wdrożony** — PostScan gatuje pasek `SmartSuggestionUiPolicy.evaluate` jak Detail; `postScanPolicyAllowsStrip` (bypass dla headera bez fingerprintów, learned-title, analizy/kept-private) — §10 |
| F6 (Remind w tool-rail) | ✅ zrobione |
| Slice 8 (PDF preview) | ✅ **F11 (retry) wdrożone**; **F12 zmierzone i odrzucone** — bump 720→1200 daje w Detail tylko −21 ms p50 (< próg 100 ms), zostaje 720. Pomiar: 10× p50/wariant na urządzeniu, wynik w komentarzu `PostScanPreviewRenderPolicy.kt` — §11 |

Commity Slice 1′ na `codex/document-viewer-flow`: `7c04e161`, `973cafbc`, `65892219`, `e0282783`. Slice 2 i 4: patrz `git log`.

### Co robić dalej

1. ~~Rozstrzygnąć punkt 1d~~ ✅ **zrobione — §19.** `analysisConfidence` to suma binarnych składników, a `0,85` bramkuje kategorię dokumentu + liczbę encji, nie pewność. **Zasada 3 niewykonalna na tym sygnale.** Rekomendacja: droga (A) — jawna reguła zamiast progu. **Wymaga potwierdzenia produktowego przed Slice 5** (które dokumenty auto-nazywać).
2. ~~**Slice 5-UI + Slice 6 razem**~~ ✅ **zrobione i zweryfikowane na urządzeniu (2026-07-30).** Ekran przepisany wg §20: stan zwinięty do 3 zmiennych (+ zachowany enum sesyjny dla folder-pickera/Slice 7), pasek `Hidden\|Smart`, auto-apply reguła A (`hasDateOrNumber = analysisDate != null`, decyzja (a) z §20.2), sheet na trzy decyzje. Testy `:feature:postscan` zielone; na Nothing Phone 2: auto-apply nazwy HOUSING_FEES + auto-wybór istniejącego folderu „Belege", `Übernehmen` → zapis z accepted fingerprintami nazwy i folderu (format bez pasma pewności).
3. ~~**Slice 3**~~ ✅ **wpięty w ekran** — patrz punkt 2.
4. ~~**§20.6 — usunięcie legacy**~~ ✅ **zrobione.** `SavePostScanReview` nie ma już `smartNameApplied`/`recordTitleCorrection`; folderowy nośnik fingerprintu przemianowany `acceptedSmartFolderName` → **`folderSuggestionName`** (nie był czysto legacy — w trybie outcome niesie klucz decyzji folderu, potwierdzone rejectem na urządzeniu; szkic §20.5 zakładał `proposedFolderName`, co gubiłoby accepted-fingerprint przy confirmie do istniejącego folderu). `savePostScanReview` w VM jest teraz zawsze outcome-driven (gałąź legacy usunięta); testy VM zaktualizowane. Konsekwencja zgodna z §6: ręczna zmiana nazwy dokumentu **bez** widocznej sugestii nie trenuje już correction memory (tylko `CORRECTED` trenuje) — to intencja Slice 3, nie regresja.
5. ~~**Slice 7**~~ ✅ **wdrożony.** PostScan buduje `SmartSuggestionUiInput` z tych samych pól co Detail i gatuje pasek na `evaluate(...).shouldShow` przez `postScanPolicyAllowsStrip(...)` (nowy parametr `policyAllowsStrip` w `postScanSmartStripRole`). Bramka **tylko chowa** zdecydowaną (ignored/accepted) sugestię full-OCR; header bez fingerprintów (§10.3), learned-title (principle 5), analiza i kept-private ją omijają. Testy: klucz ignored chowa pasek, brak klucza pokazuje (parytet z Detail); bypass headera/learned. Uwaga behawioralna: po OCR słaby fallback z headera (gdy `suggestedName` puste) też jest teraz chowany — to parytet z Detail (który go nie pokazuje), nie regresja.
6. **Slice 8:** ✅ **F11 (retry) zrobione** — nieudane `openDocument`/render (plik jeszcze kopiowany po imporcie) jest ponawiane do 3 prób z krótkim, rosnącym backoffem, potem fallback do placeholdera. Polityka w `PostScanPreviewRenderPolicy.kt` (`shouldRetryPreview`, `postScanPreviewRetryDelayMillis`, `POST_SCAN_PREVIEW_MAX_ATTEMPTS`), testowalna bez Compose; ekran dodaje `previewAttempt` do kluczy efektu. **F12 zmierzone i ODRZUCONE (2026-07-31)** — protokół §11 przeprowadzony (Nothing Phone 2, 10× p50/wariant, import z zimnego startu): koszt A 106→104 ms (w budżecie), zysk B w Detail 250→229 ms = **tylko −21 ms**, poniżej progu ≥ 100 ms. Zostaje 720; pełna tabela w komentarzu `PostScanPreviewRenderPolicy.kt`. Do pomiaru dodano trwałe markery `detail.enter` / `detail.pdf_first_page_rendered` (metryka B nie była wcześniej logowana).

**Plan nie ma już otwartych punktów.**

### Zastane czerwone testy — nie panikuj, to nie Ty

Na czystym drzewie, przed jakąkolwiek zmianą, padają:

| Test | Moduł |
|---|---|
| `PrivacyLoggingStaticTest.mainCodeUsesTimberOnlyAtBootstrapAndPrivacyLoggerBoundary` | `:core:privacy` |
| `ReleaseBillingBoundaryTest`, `ColorMigrationGuardTest`, `DocumentAnalyzerTest`, `DocumentIntelligenceBenchmarkTest` | `:app` |

Pierwszy z nich pada **wyłącznie** przez zalegający katalog `.claude/worktrees/unruffled-tu-210f9b` — kopię starego monolitu, którą test łapie, bo chodzi po całym repo. Wszystkie 22 zgłoszone naruszenia są w tym katalogu, zero w prawdziwym kodzie. `git worktree list` oznacza go jako `prunable`.

> **Uwaga metodyczna, okupiona błędem.** Weryfikując „czy to moja awaria", nie wystarczy `git stash` + `./gradlew test` — Gradle uzna task za up-to-date i zwróci zielone bez wykonania. Trzeba `--rerun-tasks`. Pierwsze porównanie baseline'u w tej pracy było z tego powodu nierzetelne.

### Jak czytać odwołania do kodu

Odwołania **do symboli** (`DocumentDetailViewModel.enqueuePostScanOcrBestEffort`) są trwałe. Odwołania **z numerem linii** (`PostScanReviewScreen.kt:698-757`) pochodzą z 2026-07-30 i dryfują przy każdej zmianie pliku — traktuj je jako wskazówkę, nie adres. Numery w plikach dotkniętych przez Slice 1′ zostały już zamienione na nazwy symboli.

### Jedna rzecz, którą warto zrozumieć, zanim cokolwiek zmienisz

Cały pierwotny plan opierał się na lekturze kodu. Jedno zdanie — „OCR jest kolejkowany już przy tworzeniu dokumentu" — było fałszywe, bo pochodziło z pliku, którego nikt nie wywołuje. Wystarczyło, żeby przewrócić Slice 1, wygenerować F17 i przesunąć Slice 5 i 7. Szczegóły w §18.1, w tym uwaga o tym, dlaczego przechodzący test jednostkowy potwierdzał mechanizm, ale nie jego osiągalność.

---

## 1. Kierunek produktowy

**Model docelowy: high-confidence auto-apply + zawsze widoczna, łatwo odwracalna decyzja.**

Nie usuwamy auto-prefilla i nie zostawiamy obecnego modelu. Przebudowujemy go tak, żeby aplikacja działała szybko i prawie bez myślenia, ale nigdy po cichu nie psuła nazwy ani organizacji dokumentu.

### Zasady

1. **PostScan i Detail to dwa różne momenty produktu.** Po skanie dokument nie ma jeszcze prawdziwej nazwy — system może pomagać agresywnie. W Detail dokument jest już zapisany i zaakceptowany — system musi być ostrożniejszy. Parytet dotyczy **komponentów** (ten sam sheet, ten sam pasek, te same fingerprinty), nie zachowania.
2. **Auto-apply tylko dla nazwy i tylko przy wysokim truście.** Nazwa jest tania do cofnięcia i bardzo poprawia flow masowego skanowania.
3. **Próg zapisu ≠ próg wyświetlania.** „Na tyle pewne, żeby pokazać" i „na tyle pewne, żeby wpisać do dokumentu bez pytania" to dwa różne progi. Auto-apply dostaje własną, wyższą stałą — szczegóły w Slice 5 §1.
4. **Folder ostrożniej: auto-wybór wyłącznie istniejącego folderu, nigdy ciche tworzenie nowego.** Struktura folderów jest trwalszą decyzją niż nazwa pliku.
5. **`learnedTitleProposal` to najwyższy trust, wyższy niż jakikolwiek confidence OCR** — to własna wcześniejsza decyzja użytkownika, której aplikacja się nauczyła. Auto-aplikuje z pominięciem progu.
6. **Jeden Smart strip, dwa stany, jedno miejsce docelowe.** Stan „Smart nazwał X" i stan „Smart proponuje X" to uczciwie różne komunikaty, ale dotknięcie **zawsze** otwiera Smart sheet. Nigdy Dokumentinfo.
7. **Ignore i reset żyją wyłącznie w Smart sheecie**, nigdy na pasku ani obok `Dokument speichern`.
8. **Trzy sygnały uczenia zamiast jednego.** Auto-zastosowane bez recenzji ≠ świadomie zaakceptowane. Ciche uczenie na czymś, czego użytkownik nie zaakceptował, jest niedopuszczalne.
9. **Prywatność to nie niska pewność.** `SmartNamePrivacyUiState.KeptPrivate` („nie pokażę nazwy, bo zawiera dane wrażliwe") nie może trafić w tę samą gałąź co „nie jestem pewien".
10. **Zmiana zachowania auto-apply musi mieć ścieżkę wycofania.** Zły próg to złe nazwy u wszystkich naraz — patrz Slice 5 §2.

### Docelowy flow użytkownika

```
Skan / import PDF
   └─ OCR trwa            → pasek: „Analysiere…", bez akcji
   └─ wysoki trust        → nazwa wpisana automatycznie
                            pasek: „Smart nazwał: X"        [Ändern]
   └─ średni trust        → nazwa NIE wpisana
                            pasek: „Smart proponuje: X"     [Prüfen]

Dotknięcie paska (dowolny stan) → Smart sheet
   ├─ Übernehmen         → zostaw albo popraw     → CONFIRMED / CORRECTED
   ├─ Vorschlag ablehnen → cofa draft + wycisza   → REJECTED
   └─ Abbrechen          → zamknięcie bez skutku  → brak wpływu na wynik

Dolny pasek: [Dokument speichern]  [Verwerfen]   — i nic więcej
```

Bilans tapnięć: **1** na ścieżce szczęśliwej, **2** żeby zajrzeć.

### `Vorschlag ablehnen` — jedna intencja, dwa skutki

Akcja cofa draft do baseline **i jednocześnie zapisuje ignored fingerprint**. Bez tego cofnięcie w PostScan oznacza powrót tej samej sugestii w Detail dwie sekundy później. „Odrzuciłem" znaczy „nie chcę tego", a nie „nie chcę tego przez pięć sekund".

Dlatego etykieta nie może brzmieć jak neutralne „cofnij zmiany" — skutek jest trwały i musi być zakomunikowany wprost, wyraźnie odróżniony od `Abbrechen`.

**Zakres odrzucenia: per dokument.** `recordSmartSuggestionIgnored(doc.id, key)` zapisuje klucz przy konkretnym dokumencie, nie globalnie. Copy nie może sugerować wyłączenia Smart w całej aplikacji.

---

## 2. Mapa findingów

| # | Finding | Slice |
|---|---|---|
| F16 | Próg auto-apply przejęty z progu wyświetlania (`isDetected` 0.7), nigdy nie walidowany pod false positives | 0, 5 |
| **F17** | **Smart w PostScan działa na `preSaveHeader` (boolean), nie na analizie OCR — `analysisConfidence`/`suggestedName`/`ocrStatus` są tam zawsze puste. Podważa Slice 5, 7 i F10** | **1′** |
| ~~F7~~ | ~~Zapis w PostScan kasuje całą analizę~~ — **obalone na urządzeniu (§18.1)**; w PostScan pola analizy są w chwili zapisu i tak puste. Stanie się realne dopiero po Slice 1′ | ~~1~~ → 1′ |
| F8 | Fingerprint zawiera `confidenceBand` → niestabilny po re-analizie | 2 |
| F10 | PostScan zapisuje klucz dla `learnedTitleProposal`, Detail filtruje po `suggestedName` | 2 |
| F9 | `updateSmartMetadata` tylko przy akceptacji → ręczna edycja nic nie zapisuje | 3 |
| F13 | Jeden sygnał `SMART_APPLIED` dla auto-apply i dla świadomej akceptacji | 3 |
| F3 | Sugestia paruje przez `takeIf { it != name }` → pusty sheet | 4 |
| F1 | Auto-prefill wyprzedza `Prüfen` — pasek review nigdy się nie pokazuje | 5 |
| F2 | Pasek AutoPrefillUndo otwiera Dokumentinfo zamiast Smart sheetu | 5 |
| F14 | `smart_create_folder` tworzy folder jednym tapnięciem z paska, bez sheetu | 5 |
| F15 | Decyzja o auto-apply rozproszona po trzech miejscach zamiast w jednej polityce | 5 |
| F6b | Apply z pustym draftem → auto-prefill wraca | 5 |
| F6 | Akcja `Remind` w tool rail otwiera Dokumentinfo | 5 |
| F4 | `Ignorieren` nie cofa draftu | 6 |
| F5 | PostScan pomija `SmartSuggestionUiPolicy` i fingerprinty | 7 |
| F11 | Brak retry ładowania preview w PostScan | 8 |
| F12 | Bucket cache 720 vs 1200 — rozgrzewka nie trafia w Detail | 8 |

---

## 3. Slice 0 — Weryfikacje przed startem

> **Wykonane 2026-07-30. Wyniki wszystkich czterech punktów: §18.** Poniższy opis zostaje jako zapis intencji.

**Cały plan opiera się na analizie statycznej. Nic nie było uruchomione na urządzeniu.** Trzy poniższe punkty mogą zmienić szczegóły Slice 1, 2 i 12; sprawdzenie ich teraz jest tańsze niż korekta w trakcie. Łączny koszt: ok. pół godziny, zero produkcyjnego kodu.

### 0.1 Potwierdzić F7 na urządzeniu

F7 jest nośne dla Slice 1–3. Wywnioskowane z lektury `updateOcrStatus`, ale nie zaobserwowane.

**Procedura:** import PDF → odczekać aż OCR zakończy się w PostScan (widoczne podsumowanie analizy, sugestia nazwy) → `Dokument speichern` → natychmiast otworzyć Detail.

**Oczekiwane, jeśli F7 jest prawdziwe:** `ocrStatus` wraca do `PENDING`, panel OCR pusty, chip kategorii znika, podsumowanie analizy znika, po chwili wraca po ponownym przebiegu workera.

**Jeśli tego nie widać** — Slice 1 wymaga rediagnozy, a nie implementacji.

### 0.2 Sprawdzić kształt storage'u fingerprintów

Slice 2 zmienia format klucza w danych trwałych. Schemat legacy-read zakłada zbiór stringów per dokument.

**Do ustalenia:** jak `SettingsRepository.recordSmartSuggestionIgnored` / `recordSmartSuggestionAccepted` faktycznie przechowują klucze, czy istnieje ograniczenie liczby wpisów lub czyszczenie, i czy `ignoredSmartFingerprintKeys` na modelu to pełny zbiór, czy przycięty.

**Wpływ:** jeśli storage przycina zbiór, dopisywanie dwóch kluczy naraz (Slice 2 §3) może wypychać starsze wpisy — wtedy potrzebna inna strategia.

### 0.3 Zebrać pełną listę pękających testów

§13 wypisuje wyłącznie `PostScanSmartPrefillTest`. `DocumentDetailViewModelTest` ma ponad 900 linii i nie był przejrzany pod kątem zmiany sygnatury `SavePostScanReview` oraz nowej semantyki fingerprintów.

**Rezultat:** uzupełniony §13, żeby żaden slice nie kończył się niespodzianką na czerwonym CI.

### 0.4 Ustalić dostępność mechanizmu flag

Zasada 10 wymaga ścieżki wycofania dla auto-apply. Nie zweryfikowano, czy projekt ma mechanizm feature flag / remote config.

**Rezultat:** rozstrzygnięcie, czy Slice 5 §2 realizuje wycofanie flagą, czy stałą kompilacyjną.

### DoD

Cztery odpowiedzi zapisane w tym dokumencie (§16 albo aktualizacja odpowiednich slice'ów). Dopiero potem Slice 1.

---

## 4. Slice 1 — Zapis nie kasuje analizy

> ## ⛔ ZASTĄPIONY PRZEZ §4a SLICE 1′ — NIE IMPLEMENTOWAĆ TEJ WERSJI
>
> **Weryfikacja na urządzeniu (2026-07-30, §18.1) obaliła założenie tego slice'a.** Sekcja zostaje jako zapis diagnozy; obowiązujący zakres jest w **§4a**.
>
> OCR **nie jest** kolejkowany przy tworzeniu dokumentu — `CommitScannedDocumentUseCase` jest martwym kodem, którego nikt nie wywołuje. Jedynym żywym triggerem OCR dla skanu i importu jest `enqueuePostScanOcrBestEffort`, czyli dokładnie ten kod, który poniższy opis nazywa „zbędnym w normalnym przepływie".
>
> Dodatkowo tabela poniżej pomija `OcrStatus.NONE` i `NO_TEXT`, a realny dokument w PostScan ma `NONE`. Implementacja wg tego opisu **wyłączyłaby OCR dla wszystkich skanów i importów**.
>
> F7 nie jest odtwarzalne w PostScan: w chwili zapisu wszystkie dziewięć pól analizy jest już `NULL`, więc `updateOcrStatus(PENDING)` nie ma czego skasować.
>
> Warianty dalszego postępowania: §18.1, sekcja „Rekomendacja". Slice 1 nie ma następników w grafie z §12 — reszta planu rusza bez niego.

### Problem

[`DocumentDetailViewModel.enqueuePostScanOcrBestEffort`](../../feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailViewModel.kt) woła `updateOcrStatus(id, null, PENDING)`, a ta metoda przy statusie ≠ `DONE` zeruje `extractedText`, `category`, `suggestedName`, `analysisType`, `analysisIssuer`, `analysisDate`, `analysisConfidence`, `analysisSignalFingerprint`, `namingFinalPrivacyBand`, `namingSuppressedFieldCount` ([`DocumentsRepositoryImpl.kt:389-407`](../../data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/DocumentsRepositoryImpl.kt)).

### Ustalenie, które upraszcza slice

`StagedPreSaveHeaderRecognitionUseCase` **nie dotyka bazy** — wynik żyje wyłącznie w `_preSaveHeaderRecognition` w VM. Czyli `ocrStatus == DONE` w DB pochodzi wyłącznie z prawdziwego workera OCR, a ten jest kolejkowany **już przy tworzeniu dokumentu**, przed PostScan ([`CommitScannedDocumentUseCase.kt:387-390`](../../feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/usecase/CommitScannedDocumentUseCase.kt)) — zarówno dla skanu, jak i importu.

Wniosek: ponowne kolejkowanie przy zapisie jest w normalnym przepływie **całkowicie zbędne**. To tylko siatka bezpieczeństwa. Nie potrzebujemy nowej metody repozytorium ani zmiany interfejsu (a więc i przepisywania kilkunastu fake'ów w testach).

### Zmiany

Zawęzić warunek w `enqueuePostScanOcrBestEffort`:

| `ocrStatus` | Akcja |
|---|---|
| `PENDING` / `PROCESSING` | **nie ruszać** — praca już zaplanowana; dzisiejsze ponowne `updateOcrStatus` + `enqueue` tylko ją duplikuje |
| `DONE` + niepusty `extractedText` | **nie robić nic** |
| `FAILED` lub `DONE` z pustym tekstem | stary kod bez zmian — nie ma czego chronić, pola analizy są już puste |

Logikę wyciągnąć do czystej funkcji, żeby dała się przetestować bez VM:

```kotlin
internal fun shouldEnqueuePostScanOcr(
    ocrStatus: OcrStatus,
    hasExtractedText: Boolean
): Boolean
```

### Testy

- `shouldEnqueuePostScanOcr` — cztery przypadki z tabeli.
- `DocumentDetailViewModelTest`: po `savePostScanReview` na dokumencie `DONE` analiza nienaruszona i `ocrScheduler` nie dostaje `enqueue`.
- `DocumentDetailViewModelTest`: dokument `FAILED` nadal jest kolejkowany.

### DoD

Zapis z PostScan nie zmienia żadnego pola analizy. Detail otwiera się z tym samym tekstem, kategorią i podsumowaniem, które były widoczne w PostScan. Znika mignięcie pustego panelu OCR po zapisie.

---

## 4a. Slice 1′ — OCR przed PostScan *(zastępuje Slice 1)*

**Decyzja z 2026-07-30 (§18.1): wariant B.** Slice 1′ wchłania oryginalny Slice 1 — zawężenie warunku kolejkowania zostaje, ale dopiero jako *konsekwencja* przeniesienia OCR, nie jako samodzielny cel.

### Po co

Nie po to, żeby naprawić F7 (obalone). Po to, żeby **PostScan w ogóle miał dane, na których opiera się reszta planu.** Dziś Smart w PostScan działa na booleanie z `preSaveHeader`, a pełna analiza — z pewnością liczbową, wystawcą, typem i datą — dociera sekundę **po** zapisie. Slice 5 (próg auto-apply) i Slice 7 (parytet z Detail) nie mają bez tego wejścia. Patrz tabela F17 w §18.1.

### Zmiany

1. **Kolejkowanie OCR przy tworzeniu wiersza dokumentu.** ✅ *zrobione*

   > **Korekta względem pierwszej wersji tego punktu.** Wskazywała `CreatePendingScanSessionUseCase` — błędnie. Ten use case tworzy **sesję**, nie wiersz dokumentu, i nie zna żadnego `documentId`. Wiersz powstaje dopiero w `FinalizePendingScanSessionUseCase` (`savePendingDocumentForSession`), uruchamianym przez `PendingScanSessionFinalizeWorker`.

   Enqueue wpięty w [`FinalizePendingScanSessionUseCase`](../../app/src/main/java/com/rafaelpaula/beamdocs/worker/FinalizePendingScanSessionUseCase.kt) tuż po `attachFinalizedArtifacts`, czyli gdy wiersz istnieje i obie kontrole `isStillFinalizable` przeszły. Best-effort w `runCatching` — awaria schedulera nie może wywrócić finalizacji, bo enqueue z punktu 2 (`NONE → kolejkuj`) i tak ją pokryje. Świadomie **nie** wołamy tu `updateOcrStatus`: to zerowałoby dziewięć kolumn analizy.

   **Przy okazji usunięty duplikat:** istniały dwie kopie `FinalizePendingScanSessionUseCase`, identyczne co do bajtu poza linią `package` — w `:app` i w `:feature:postscan`. Worker rozwiązywał tę z `:app` (ten sam pakiet), a **jedyny test testował martwą kopię z `:feature:postscan`**. Martwa kopia i jej test usunięte, test przeniesiony do `:app` i rozszerzony.

   **Odwrócona wcześniejsza decyzja:** usunięty test nazywał się `finalizes ready session into hidden pending document without starting OCR` — ktoś celowo nie startował tu OCR. Nowa nazwa mówi wprost, co i dlaczego się zmieniło.

2. **Zawężenie warunku przy zapisie** — oryginalny Slice 1, teraz z pełną tabelą. `OcrStatus` ma **sześć** wartości; poprzednia wersja pomijała `NONE` i `NO_TEXT`, co przy `NONE` (realny stan dokumentu w PostScan) wyłączyłoby OCR całkowicie:

   | `ocrStatus` | Akcja przy zapisie |
   |---|---|
   ✅ *zrobione* — [`PostScanOcrEnqueuePolicy.kt`](../../feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/PostScanOcrEnqueuePolicy.kt), wpięte w `enqueuePostScanOcrBestEffort`. Decyzja liczona ze **świeżego** snapshotu (`getDocumentSnapshot`), bo OCR z punktu 1 mógł się zakończyć albo wciąż trwać, gdy użytkownik przeglądał. Gdy sam odczyt snapshotu zawiedzie — kolejkujemy; nigdy nie pomijamy OCR po cichu. Fallback `updateOcrStatus(FAILED)` obejmuje wyłącznie próbę kolejkowania, żeby błąd odczytu nie skasował zdrowej analizy.

   | `NONE` | **kolejkuj** — siatka bezpieczeństwa, gdy enqueue z punktu 1 przepadł |
   | `PENDING` / `PROCESSING` | **nie ruszać** — praca w toku; dziś `REPLACE` by ją ubił i uruchomił od zera |
   | `DONE` + niepusty `extractedText` | **nie robić nic** — jest co chronić |
   | `DONE` z pustym tekstem / `NO_TEXT` / `FAILED` | kolejkuj — nie ma czego chronić |

   ```kotlin
   internal fun shouldEnqueuePostScanOcr(
       ocrStatus: OcrStatus,
       hasExtractedText: Boolean
   ): Boolean
   ```

3. **`ExistingWorkPolicy.REPLACE` → do przemyślenia.** [`WorkManagerOcrScheduler.kt:24`](../../data/ocr/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/WorkManagerOcrScheduler.kt) używa `REPLACE`, więc drugie kolejkowanie **przerywa trwający OCR i startuje go od zera**. Dziś niewidoczne, bo kolejkowanie jest jedno. Po punkcie 1 stają się dwa. Punkt 2 to neutralizuje, ale `KEEP` dla stanów `PENDING`/`PROCESSING` byłby drugą warstwą obrony.

4. **Anulowanie przy `Verwerfen`.** ✅ *zweryfikowane, zmiana niepotrzebna.* Obie ścieżki odrzucenia już anulują OCR: [`DiscardPendingScanSessionUseCase`](../../feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/DiscardPendingScanSessionUseCase.kt) (obie gałęzie — z `session.documentId` i bez) oraz [`DocumentDetailViewModel.discardPostScanReview`](../../feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailViewModel.kt) w `discardPostScanReview`. Największy zarzut kosztowy wobec wariantu B odpada.

5. **Usunąć martwy `CommitScannedDocumentUseCase`.** ✅ *zrobione* (`65892219`). Klasa i jej 11 czerwonych testów usunięte; żywe typy `CommitScannedDocumentRequest` i `ScanProcessingMode` przeniesione do `ScanSessionRequest.kt`. Strażnik logowania prywatnego przepięty na `CreatePendingScanSessionUseCase`. Poprawione trzy dokumenty, które opisywały usuniętą klasę jako tworzącą wiersz dokumentu — w tym `BeamDocs_Project_Memory.md`, źródło błędnego założenia w tym planie.

6. **Stan „Analysiere…" przestaje być teoretyczny.** Docelowy flow z §1 przewiduje go, ale dziś nie ma jak wystąpić. Po zmianie analiza czasem dotrze, gdy użytkownik już patrzy na ekran — pasek musi to obsłużyć, a model sugestii ze Slice 4 musi porównywać do `baselineName`, nigdy do żywego draftu (to już jest w Slice 4, ale przestaje być detalem i staje się wymaganiem).

### Wyniki pomiaru na urządzeniu (2026-07-30, skan aparatem, 3 strony)

Nothing Phone (2), build debug z tą zmianą. Dokument `id=11`, 3 strony ze skanera aparatu:

| Metryka | Wartość |
|---|---|
| OCR zakolejkowany po utworzeniu wiersza | **+5 ms** (było: dopiero przy zapisie, dziesiątki sekund później) |
| `PROCESSING → DONE` | **~1,8 s** |
| Analiza gotowa przed zapisem użytkownika | **~4 s zapasu** |
| Rozpoznanie | `HOUSING_FEES`, „Biuro Obslugi Nieruchomosci", 2024-09-25, **confidence 0,895** |
| Zadania `ocr_work_11` w WorkManagerze | **1**, `attempts=1`, `SUCCEEDED` |

**Dwa dowody, że bramka z punktu 2 działa:**

1. W logu zmian bazy **nie ma przejścia `DONE → PENDING`** ani wyzerowania dziewięciu kolumn analizy. Przed tą zmianą zapis na dokumencie `DONE` zrobiłby dokładnie to — czyli F7 stałoby się realne w tym samym momencie, w którym punkt 1 je umożliwił, i zostało wyprzedzone.
2. Dokładnie jeden work spec na `ocr_work_11`, jedna próba. Kolejkowanie przy zapisie zostało pominięte, więc `ExistingWorkPolicy.REPLACE` nie miało czego restartować.

**Efekt produktowy:** PostScan po raz pierwszy dysponuje realnym `analysisConfidence` i podsumowaniem analizy. Slice 5 i 7 mają wejście.

> **Zastrzeżenie: n = 1.** Jedno urządzenie, jeden skan, dobre warunki. To dowód, że mechanizm działa, nie benchmark wydajności.

### Obserwacja do Slice 5: confidence może być mało różnicujące

Wszystkie rozpoznane dotąd dokumenty na tym urządzeniu: **0,865 / 0,865 / 0,865 / 0,865 / 0,895**. Nierozpoznane mają `NULL`. Pięć próbek to za mało na wniosek, ale wzór jest podejrzany: jeśli scorer emituje wąskie pasmo ~0,86–0,90 dla rozpoznanych i `null` dla reszty, to `MIN_AUTO_APPLY_CONFIDENCE = 0.85` jest **de facto booleanem „rozpoznane czy nie"** i nie wnosi nic ponad wymóg istnienia podsumowania analizy — a cała zasada 3 („próg zapisu ≠ próg wyświetlania") traci treść.

Do sprawdzenia przed Slice 5: rozkład `analysisConfidence` w kodzie scorera. Jeśli potwierdzi się kwantyzacja, próg trzeba albo oprzeć na innym sygnale, albo uczciwie przyznać, że auto-apply jest bramkowane obecnością rozpoznania, nie pewnością.

### Ryzyka

| Ryzyko | Obsługa |
|---|---|
| OCR na dokumentach, które użytkownik odrzuci | punkt 4 |
| Trwający OCR ubijany przez zapis | punkty 2 i 3 |
| Bateria/CPU przy masowym skanowaniu — OCR odpala się od razu dla każdego dokumentu | zmierzyć; w razie potrzeby ograniczyć równoległość |
| Wyścig: analiza dociera w trakcie edycji nazwy | punkt 6 |
| Skany obrazowe wolniejsze niż PDF z warstwą tekstową | zmierzone 0,6 s dotyczy PDF-a z tekstem; dla ML Kit spodziewać się wielokrotnie więcej — stan „Analysiere…" musi realnie działać |

### Testy

- `shouldEnqueuePostScanOcr` — wszystkie sześć wartości `OcrStatus` × pusty/niepusty tekst.
- `CreatePendingScanSessionUseCase` kolejkuje OCR dla skanu i dla importu.
- Zapis na dokumencie `PROCESSING` **nie** woła `enqueue`.
- Zapis na dokumencie `NONE` **woła** `enqueue` (regresja na cichą utratę OCR).
- `Verwerfen` anuluje zakolejkowany OCR.

### DoD

Dokument wchodzi do PostScan z `ocrStatus` zmierzającym do `DONE`, a nie `NONE`. `document.analysisConfidence` i podsumowanie analizy są w PostScan realnie dostępne — Slice 5 i 7 mają wejście. Zapis nie przerywa trwającego OCR ani nie kasuje gotowej analizy.

---

## 5. Slice 2 — Stabilna tożsamość sugestii

> ✅ **Wdrożone 2026-07-30.** Zmiany 1–3 zrobione; testy zielone
> (`:ui:document-contract`, `:feature:document`). Szczegóły realizacji na końcu sekcji.

### Problem

`storageKey()` = `field:confidenceBand:source:sha256(value)` ([`SmartSuggestionUiPolicy.kt:79`](../../ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/SmartSuggestionUiPolicy.kt)). Zmiana pewności między pre-save a pełnym OCR unieważnia decyzję użytkownika. Dodatkowo PostScan zapisuje klucz dla `learnedTitleProposal`, a Detail filtruje po `doc.suggestedName` — dwa różne stringi, dwa różne hashe.

### Zmiany

1. Usunąć `confidenceBand` z `storageKey()`. Nowy klucz: `field:source:sha256(normalizedValue)`.
2. **Kompatybilność wsteczna — obowiązkowa, nie opcjonalna.** Dodać `legacyStorageKeys(): List<String>` zwracające warianty z wszystkimi bandami. `SmartSuggestionUiPolicy.evaluate` przy sprawdzaniu `ignoredFingerprintKeys` / `acceptedFingerprintKeys` dopasowuje nowy klucz **lub** dowolny legacy. Zapis zawsze nowym kluczem. Bez tego wszystkie dotychczas ukryte sugestie wrócą użytkownikom po aktualizacji.
3. `ignoreSmartSuggestion` w VM rejestruje fingerprint dla **każdej** widocznej wartości nazwy — i `doc.suggestedName`, i przekazanej z UI (`learnedTitleProposal`) — gdy się różnią. To samo dla accepted.

> Warunek wejścia: ustalenia ze Slice 0.2. Jeśli storage przycina zbiór kluczy, punkt 3 wymaga innej strategii niż dopisanie dwóch wpisów.

### Testy

- `SmartSuggestionUiPolicyTest`: klucz zapisany przy `HIGH` ukrywa sugestię odczytaną przy `MEDIUM`.
- `SmartSuggestionUiPolicyTest`: klucz legacy nadal ukrywa sugestię.
- `DocumentDetailViewModelTest`: ignore przy rozjeżdżonych `suggestedName` i `learnedTitleProposal` zapisuje oba klucze.

### Ryzyko

Zmiana formatu klucza dotyka danych trwałych. Punkt 2 jest warunkiem wejścia, nie usprawnieniem.

### Jak zrobione (2026-07-30)

- **Klucz:** `SmartSuggestionFingerprint.storageKey()` = `field:source:sha256(value)`, bez pasma. Dodane `legacyStorageKeys()` iterujące po wszystkich `SmartConfidenceBand`. `evaluate` dopasowuje przez prywatny `isRecordedIn(keys)` = nowy klucz **lub** dowolny legacy, dla ignored i accepted, nazwy i folderu.
- **Sygnatury `forName`/`forFolder` nietknięte** — pole `confidenceBand` zostaje (czytane już tylko przez equals/hashCode), z komentarzem wyjaśniającym, dlaczego nie jest w kluczu. Matching zawsze po stringu klucza, nigdy po równości obiektów.
- **VM (punkt 3):** nowy prywatny `smartNameFingerprintKeys(doc, vararg fallbackNames)` — buduje klucze dla każdej **odrębnej** (po normalizacji) widocznej wartości nazwy. Używany w `ignoreSmartSuggestion` (`suggestedName` z UI + `doc.suggestedName`) i w `recordAcceptedNameFingerprint` (`doc.suggestedName` + `fallbackName`). Zweryfikowane, że we wszystkich trzech ścieżkach akceptacji `fallbackName` przy niepustej wartości jest reprezentacją zaakceptowanej sugestii, nie edycją — więc nie wyprzedza to Slice 3.

> **Korekta §18.3.** Sekcja twierdziła „Slice 2: zero pęknięć". To było prawdą dla `DocumentDetailViewModelTest`, ale **nie** dla `SmartSuggestionUiPolicyTest` — dwa testy (`ignored medium fingerprint does not hide a later high confidence suggestion`, `fingerprint key changes with band field and source`) asercjonowały pasmo jako część klucza, czyli dokładnie zachowanie, które Slice 2 odwraca. Oba odwrócone; dodane trzy nowe (HIGH→MEDIUM, klucz legacy, oraz VM na dwa klucze).

---

## 6. Slice 3 — Każde wyjście zapisuje decyzję, w trzech odcieniach

> 🟡 **Rdzeń wdrożony 2026-07-30** (bez UI). `SmartOutcome` (kontrakt), `postScanFieldOutcome` (8 wierszy tabeli, testy), shadow-eventy `AUTO_APPLIED`/`AUTO_IGNORED`, `recordSmartOutcome` w VM oraz **outcome-driven gałąź w `savePostScanReview`** (odpala się gdy caller poda outcome ≠ NONE). Ekran wciąż na ścieżce legacy — przełączy go Slice 5. 28 testów VM zielonych. Szczegóły na końcu sekcji.

### Problem

Fingerprinty i `updateSmartMetadata` lecą tylko gdy `smartNameApplied || acceptedSmartFolderName != null` ([`DocumentDetailViewModel.kt:792`](../../feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailViewModel.kt)). Ręczna edycja nazwy nie zostawia śladu. Do tego `smartNameApplied` = `hasAutoPrefilledName && !titleCorrectionIsExplicit`, więc ktoś, kto nigdy nie spojrzał na sugestię i nacisnął Zapisz, zostaje zapisany jako „zaakceptował".

### Zmiany

1. `DocumentDetailAction.SavePostScanReview` — dodać `visibleSuggestedName: String?` (co Smart faktycznie pokazywał) oraz **dwa osobne** pola wyniku: `nameOutcome: SmartOutcome` i `folderOutcome: SmartOutcome`.

   Jeden wspólny outcome jest niewystarczający: w tym samym review nazwa i folder mogą skończyć różnie — np. użytkownik potwierdza nazwę, ale wybiera inny folder niż proponowany (`CONFIRMED` + `CORRECTED`).

2. Nowy typ w kontrakcie:
   ```kotlin
   enum class SmartOutcome {
       NONE,                    // nie było widocznej sugestii dla tego pola
       AUTO_APPLIED_UNREVIEWED, // auto-apply, użytkownik nie podjął decyzji
       IGNORED_IMPLICIT,        // sugestia widoczna, nieużyta, brak decyzji
       CONFIRMED,               // Übernehmen bez edycji
       CORRECTED,               // użytkownik zmienił wartość
       REJECTED                 // Vorschlag ablehnen
   }
   ```

3. **Mapowanie wyniku na skutki:**

   | Wynik | Fingerprint | `SmartNamingShadowEvent` | Correction memory |
   |---|---|---|---|
   | `NONE` | — | — | — |
   | `AUTO_APPLIED_UNREVIEWED` | accepted | `AUTO_APPLIED` *(nowy)* | nie |
   | `IGNORED_IMPLICIT` | ignored | `AUTO_IGNORED` *(nowy)* | nie |
   | `CONFIRMED` | accepted | `APPLIED` | nie |
   | `CORRECTED` | ignored | `EDITED` | tak |
   | `REJECTED` | ignored | `IGNORED` | nie |

   `IGNORED_IMPLICIT` istnieje, bo sugestia pokazana przy średnim truście i niewykorzystana **musi** zostać wyciszona (inaczej wraca w Detail dwie sekundy później), ale zapisanie tego jako pełnego `REJECTED` byłoby karaniem modelu za to, że użytkownik nie tapnął — lustrzane odbicie problemu z zasady 8. Fingerprint tak, mocny sygnał negatywny nie.

4. **Wynik jest wyliczany, nie przechowywany.** Czysta funkcja w `PostScanSmartPrefill.kt`, jedna dla obu pól:

   ```kotlin
   internal fun postScanFieldOutcome(
       hadVisibleSuggestion: Boolean,
       autoApplied: Boolean,
       sheetDecision: PostScanSheetDecision,   // None | Confirmed | Corrected | Rejected
       draftMatchesSuggestion: Boolean
   ): SmartOutcome
   ```

   Tabela przejść — obowiązująca zarówno dla nazwy, jak i dla folderu:

   | `hadVisibleSuggestion` | `autoApplied` | `sheetDecision` | `draftMatchesSuggestion` | wynik |
   |---|---|---|---|---|
   | `false` | – | – | – | `NONE` |
   | `true` | `true` | `None` | `true` | `AUTO_APPLIED_UNREVIEWED` |
   | `true` | `true` | `None` | `false` | `CORRECTED` |
   | `true` | `false` | `None` | `true` | `AUTO_APPLIED_UNREVIEWED` |
   | `true` | `false` | `None` | `false` | `IGNORED_IMPLICIT` |
   | `true` | – | `Confirmed` | – | `CONFIRMED` |
   | `true` | – | `Corrected` | – | `CORRECTED` |
   | `true` | – | `Rejected` | – | `REJECTED` |

   Wiersz 3 (`autoApplied=true`, edycja poza sheetem) obsługuje zmianę nazwy w Dokumentinfo. Wiersz 5 (`autoApplied=false`, draft ≠ sugestia) to średni trust, którego użytkownik nie wykorzystał.

5. **`Abbrechen` nie wpływa na wynik.** Otwarcie sheetu, obejrzenie i zamknięcie bez akcji zostawia `sheetDecision = None`. Zobaczenie sugestii to nie zgoda na nią — traktowanie tego jako `CONFIRMED` byłoby przypisaniem użytkownikowi decyzji, której nie podjął.

   Konsekwencja: **`smartSheetOpened` nie jest zmienną stanu, tylko telemetrią.** Nie wchodzi do żadnego warunku. To eliminuje jedną z czterech flag planowanych pierwotnie w Slice 5.

6. `updateSmartMetadata(id, category, null)` woła się przy **każdym** terminalnym rozstrzygnięciu ≠ `NONE`, nie tylko przy akceptacji.

7. Wydzielić jedną prywatną `recordSmartOutcome(field, outcome, value)` używaną i przez `savePostScanReview`, i przez `ignoreSmartSuggestion` — jedna reguła, jedno miejsce.

### Testy

- `postScanFieldOutcome` — wszystkie osiem wierszy tabeli przejść.
- `DocumentDetailViewModelTest` — sześć wyników × nazwa i folder, weryfikacja `ignoredSmartKeys`, `acceptedSmartKeys` i zarejestrowanych eventów.
- `DocumentDetailViewModelTest` — nazwa `CONFIRMED` przy jednoczesnym folderze `CORRECTED` daje poprawne, rozłączne zapisy.
- `DocumentDetailViewModelTest` — `IGNORED_IMPLICIT` zapisuje fingerprint, ale **nie** dotyka correction memory.

### DoD

Po dowolnym wyjściu z PostScan Detail nie pokazuje sugestii, którą użytkownik już rozstrzygnął. Statystyki uczenia rozróżniają zgodę milczącą od świadomej.

### Jak zrobione (2026-07-30) — rdzeń bez UI

- **Kontrakt:** `SmartOutcome { NONE, AUTO_APPLIED_UNREVIEWED, IGNORED_IMPLICIT, CONFIRMED, CORRECTED, REJECTED }`; `SavePostScanReview` dostał `visibleSuggestedName`, `nameOutcome`, `folderOutcome` (domyślnie NONE → legacy callers kompilują się i działają bez zmian).
- **Pure:** `postScanFieldOutcome(hadVisibleSuggestion, autoApplied, sheetDecision, draftMatchesSuggestion)` — pełna tabela 8 wierszy, testy.
- **Shadow-eventy:** dodane `AUTO_APPLIED`, `AUTO_IGNORED`.
- **VM:** `recordSmartOutcome(doc, field, outcome, values)` — mapowanie z §3 (accepted/ignored fingerprint + shadow-event, dla każdej odrębnej wartości; dla nazwy dwa klucze ze Slice 2). `savePostScanReview` ma **gałąź outcome-driven** obok legacy: odpala się gdy `nameOutcome/folderOutcome ≠ NONE`, woła `recordSmartOutcome` dla nazwy i folderu, `updateSmartMetadata` raz, a correction memory dla `CORRECTED` idzie istniejącym `recordPostScanSaveLearning` (rozszerzony warunek `shouldRecordTitleCorrection`).
- **Testy VM:** pięć outcome'ów nazwy (accepted/ignored + właściwy event, w tym rozróżnienie `AUTO_APPLIED` vs `APPLIED` — sedno zasady 8), oraz `CONFIRMED` nazwa + `CORRECTED` folder → rozłączne fingerprinty. Recorder shadow-statów wstrzyknięty do `createViewModel`, żeby dało się to zweryfikować.

> **Świadomie odłożone do Slice 5:** ekran nie liczy jeszcze outcome'ów (nie ma stanu ze Slice 5). Do czasu przełączenia zostaje ścieżka legacy; gałąź outcome-driven jest pokryta testami, ale w produkcji uruchomi ją dopiero Slice 5. `Abbrechen` nie liczy się jako review (`PostScanSheetDecision.None`) i `smartSheetOpened` = telemetria — obie zasady wejdą przy wpinaniu ekranu.

---

## 7. Slice 4 — Jeden model sugestii, niezależny od draftu

> ✅ **Model wdrożony 2026-07-30** — `PostScanSmartSuggestion` + `postScanSmartSuggestion(...)` w `PostScanSmartPrefill.kt`, 11 testów zielonych. **Wpięcie w ekran należy do Slice 5** (rebuild paska konsumuje model); pure function istnieje i jest przetestowana, ekran wciąż używa starej logiki do czasu Slice 5. Szczegóły na końcu sekcji.

### Problem

`suggestedName` i `learnedTitleProposal` są liczone jako `takeIf { it != name }` ([`PostScanReviewScreen.kt:587-602`](../../feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt)), gdzie `name` to żywy draft. Gdy draft zrówna się z sugestią, sugestia znika i sheet jest pusty.

### Zmiany

W `PostScanSmartPrefill.kt` (warstwa czystych funkcji, testowalna bez Compose):

```kotlin
internal data class PostScanSmartSuggestion(
    val name: String?,
    val folderName: String?,
    val trust: PostScanSmartTrust,      // HIGH | MEDIUM | NONE
    val isAnalyzing: Boolean,
    val namePrivacyKeptPrivate: Boolean
) {
    val hasAnything: Boolean get() = name != null || folderName != null
}

internal fun postScanSmartSuggestion(
    baselineName: String,               // document.displayName — stabilna baza
    suggestedName: String?,
    learnedTitleProposal: String?,
    canAutoPrefillLearnedTitle: Boolean,
    preSaveHeaderName: String?,
    preSaveHeaderIsHighConfidence: Boolean,
    proposedFolderName: String?,
    maxFolderNameLength: Int,
    ocrStatus: OcrStatus,
    preSaveHeaderRunning: Boolean,
    namePrivacyState: SmartNamePrivacyUiState?
): PostScanSmartSuggestion
```

Porównanie **wyłącznie** do `baselineName`, nigdy do draftu.

`namePrivacyKeptPrivate` jest osobnym polem, nie wariantem `trust` — prywatność to nie niska pewność (zasada 9).

Sheet: `draftName` startuje z `suggestion.name ?: currentName`. Pole nigdy nie jest puste, gdy dokument ma nazwę. To usuwa F6b przy okazji, bo pusty draft przestaje być osiągalny.

### Testy

`PostScanSmartPrefillTest`:
- sugestia przeżywa zrównanie draftu ze swoją wartością,
- sugestia znika, gdy równa się `displayName`,
- folder odpada powyżej `MAX_FOLDER_NAME_LENGTH`,
- `KeptPrivate` nie degraduje trustu do `NONE`.

### Jak zrobione (2026-07-30)

- `PostScanSmartTrust { HIGH, MEDIUM, NONE }` + `PostScanSmartSuggestion(name, folderName, trust, isAnalyzing, namePrivacyKeptPrivate)` z `hasAnything`. `postScanSmartSuggestion(...)` porównuje **wyłącznie** do `baselineName` (funkcja nie ma parametru draftu — F3 znika strukturalnie, nie przez `takeIf`).
- **Priorytet nazwy:** learnedTitleProposal (gdy `canAutoPrefillLearnedTitle`, zasada 5) → full-OCR `suggestedName` → `preSaveHeaderName`.
- **Odstępstwo od planu:** dodałem parametr `analysisConfidence`, którego szkic sygnatury nie miał. Bez niego pasmo HIGH/MEDIUM dla ścieżki full-OCR nie dałoby się policzyć spójnie z `RecognitionThresholds`, a Slice 7 (parytet z Detail) zakłada tę samą bramkę. Próg **auto-apply** pozostaje osobny (Slice 5). Uwaga: przy kwantyzacji confidence z punktu 1d ten split też będzie prawie boolean — do rewizji razem z 1d.
- `namePrivacyKeptPrivate` osobne pole; kept-private daje trust HIGH (pewna decyzja o ukryciu), nigdy NONE (zasada 9).
- `isAnalyzing` = header running **lub** `ocrStatus ∈ {PENDING, PROCESSING}`.
- 11 testów: cztery z listy planu + priorytet learned, learned nieauto-fillowalny ignorowany, pasma full-OCR/header, folder-only=MEDIUM, isAnalyzing.

> **Świadomie odłożone do Slice 5:** inicjalizacja `draftName = suggestion.name ?: currentName` (zdanie „Sheet: draftName startuje…") — wymaga wpięcia modelu w ekran, co robi Slice 5. Robienie tego teraz dałoby półwpięty ekran.

---

## 8. Slice 5 — Jeden pasek, jedno miejsce docelowe, jedna polityka trustu

> 🟡 **Częściowo wdrożone 2026-07-30.** Gotowy **czysty rdzeń**: `PostScanAutoApplyPolicy.kt` (reguła A z §19 + kill-switch `AUTO_APPLY_ENABLED`), enum `PostScanSheetDecision`, 12 testów zielonych. **Pozostaje przepisanie UI** (punkty 4–8: role paska, usunięcie `SmartAutoPrefillStrip`, trzy zmienne stanu, F6, wpięcie modelu ze Slice 4 + tej polityki) — duże, sprzężone ze Slice 6, wymaga weryfikacji na urządzeniu. **Decyzja produktowa A potwierdzona przez użytkownika 2026-07-30.**

### Problemy

Auto-prefill `LaunchedEffect` ([`PostScanReviewScreen.kt:698-757`](../../feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt)) powoduje, że `postScanSmartStripRole` zawsze zwraca `AutoPrefillUndo`, a ten pasek otwiera Dokumentinfo. Pasek pozwala też jednym tapnięciem utworzyć folder, decyzja o auto-apply jest rozproszona, a próg wzięty z wyświetlania.

### Zmiany

1. **Bramka auto-apply (F16).**

   > ⚠️ **Zmienione przez §19 (punkt 1d).** Poniższy pierwotny pomysł na `MIN_AUTO_APPLY_CONFIDENCE = 0.85f` **nie działa** — `analysisConfidence` to suma binarnych składników, nie gładka pewność, a 0,85 bramkuje faktycznie kategorię dokumentu + liczbę encji (§19). **Realizować drogą (A) z §19, nie tą poniżej.** Tekst zostaje jako zapis pierwotnej intencji.

   Bramka (droga A z §19, **potwierdzona przez użytkownika 2026-07-30**): auto-apply nazwy, gdy `analysisType != OTHER` **i** jest wygenerowana nazwa ≠ baseline **i** jest issuer **i** (date **lub** number). `learnedTitleProposal` z `canAutoPrefillLearnedTitle` omija bramkę całkowicie (zasada 5). Bias `structureBoost` (typy płatnicze) trzymać z dala od tej decyzji. ✅ **Zaimplementowane w** `PostScanAutoApplyPolicy.postScanShouldAutoApplyName`.

   > **Wpięcie w ekran (do zrobienia):** polityka bierze jawne sygnały encji (`isRecognizedType`, `hasIssuer`, `hasDateOrNumber`, `nameIsLearnedTitle`), których model `PostScanSmartSuggestion` nie niesie — ekran musi je policzyć z `document.analysisType/analysisIssuer/analysisDate/…` i z `learnedTitleProposal`+`canAutoPrefillLearnedTitle`.

   ~~Dziś istnieje jeden centralny kontrakt — `RecognitionThresholds`… Dodać `MIN_AUTO_APPLY_CONFIDENCE = 0.85f`…~~ — patrz ostrzeżenie wyżej.

2. **Ścieżka wycofania (zasada 10).** Auto-apply za przełącznikiem — flagą, jeśli Slice 0.4 potwierdzi mechanizm, w przeciwnym razie stałą kompilacyjną w `PostScanAutoApplyPolicy`. Wyłączenie degraduje ekran do zachowania „zawsze pokaż sugestię, nigdy nie wpisuj", czyli w pełni użytecznego stanu, a nie awarii.

3. **Polityka w jednym miejscu (F15).** Nowy plik `PostScanAutoApplyPolicy.kt`:
   ```kotlin
   internal fun postScanShouldAutoApplyName(
       suggestion: PostScanSmartSuggestion,
       hasAnalysisSummary: Boolean,
       autoApplyEnabled: Boolean
   ): Boolean

   internal fun postScanAutoSelectableFolderId(
       suggestion: PostScanSmartSuggestion,
       folders: List<FolderItem>
   ): Long?          // tylko istniejący, dopasowany po nazwie; null = nic nie rób
   ```
   Folder **nigdy** nie tworzy — zwraca `null` przy braku dopasowania (zasada 4).

4. **Jedna rola paska.** `PostScanSmartStripRole` → `Hidden | Smart`. Pasek ma dwa **stany prezentacji** (zastosowane / proponowane) i **jedno** miejsce docelowe: Smart sheet. `onClick` na całym pasku oraz jedyna akcja tekstowa (`Ändern` / `Prüfen`) prowadzą w to samo miejsce.

5. **Usunąć z paska** akcję `smart_create_folder` (F14) — tworzenie folderu wyłącznie w sheecie, za świadomym potwierdzeniem.

6. **Usunąć `SmartAutoPrefillStrip`.** Jego treść staje się stanem „zastosowane" jedynego paska. `postScanUndoPatch` **nie ginie** — przenosi się do sheetu jako `Vorschlag ablehnen` (Slice 6).

7. **Trzy zmienne stanu, nie cztery — i żadnego wnioskowania z intencji.**

   ```kotlin
   var smartNameAutoApplied   by remember(document.id) { mutableStateOf(false) }
   var smartFolderAutoApplied by remember(document.id) { mutableStateOf(false) }
   var smartSheetDecision     by remember(document.id) {
       mutableStateOf(PostScanSheetDecision.None)
   }
   ```

   Jedna z nich jest enumem zamiast rozsypanych booleanów, a wynik nie jest przechowywany — liczy go `postScanFieldOutcome` przy zapisie (Slice 3 §4). Draft i te trzy zmienne to całe wejście, więc nie ma stanu, który mógłby się rozjechać z rzeczywistością.

   `smartSheetOpened` **nie jest zmienną stanu** — zgodnie z ustaleniem w Slice 3 §5 służy wyłącznie telemetrii i nie wchodzi do żadnego warunku.

   Zastępuje to dzisiejsze `hasAutoPrefilledName && !titleCorrectionIsExplicit` oraz cały zestaw `hasAutoPrefilled*` / `autoPrefilled*` / `canUndoAutoPrefill`.

   **Regresja do pilnowania:** każda nowa flaga w tym ekranie musi mieć wiersz w tabeli przejść ze Slice 3 §4 albo być czystą telemetrią. Jeśli nie da się jej tam wpisać, znaczy że logika należy do warstwy czystych funkcji, a nie do stanu Compose.

8. **F6:** `PostScanToolRail(onAdd = ...)` → `onOpenReminderSheet(null, DocumentReminderSource.MANUAL)` zamiast `onOpenDetailsSheet` ([`PostScanReviewScreen.kt:928`](../../feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt)). Akcja z ikoną dzwonka i etykietą „Remind" musi otwierać przypomnienie.

### Testy

- `isAutoApplicable` — granica przy `MIN_AUTO_APPLY_CONFIDENCE`, wartość `null` nie aplikuje.
- `postScanShouldAutoApplyName` — wysoki confidence **bez** podsumowania analizy nie aplikuje; `learnedTitleProposal` aplikuje niezależnie od confidence; wyłączona flaga nie aplikuje nigdy.
- `postScanAutoSelectableFolderId` — dopasowanie istniejącego (case-insensitive), `null` przy braku dopasowania, **nigdy** nie sygnalizuje tworzenia.
- `postScanSmartStripRole` — dwa stany, `Hidden` gdy brak sugestii i brak analizy.

---

## 9. Slice 6 — Trzy decyzje w Smart sheecie

### Problem

`onIgnore` ([`PostScanReviewScreen.kt:1087`](../../feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt)) zapisuje fingerprint i chowa pasek, ale nie dotyka `name` ani `selectedFolderId` — dokument zapisuje się z nazwą od Smart mimo odrzucenia.

### Zmiany

1. Sheet wystawia dokładnie trzy decyzje:

   | UI (DE) | Znaczenie | `PostScanSheetDecision` | Skutek |
   |---|---|---|---|
   | `Übernehmen` (primary) | zostaw albo popraw | `Confirmed` / `Corrected` | draft ← wartości z sheetu |
   | `Vorschlag ablehnen` (secondary, wyróżniony) | nie chcę tej sugestii | `Rejected` | draft ← baseline **oraz** ignored fingerprint |
   | `Abbrechen` (secondary, neutralny) | zamknięcie bez decyzji | `None` | nic; **nie** liczy się jako review |

2. **Copy i hierarchia wizualna.** `Vorschlag ablehnen` ma trwały skutek (zapis fingerprintu), więc nie może wyglądać ani brzmieć jak neutralne cofnięcie. Musi być wyraźnie odróżniony od `Abbrechen` — inna waga wizualna, jednoznaczne słowo „ablehnen". Nie stosujemy stylu destrukcyjnego (czerwień), bo nic nie jest usuwane; wystarczy wyróżnienie i jednoznaczne copy.

   Etykieta mówi o **tej sugestii**, nie o Smart w ogóle — zakres jest per dokument (§1).

3. Nowy typ w warstwie czystych funkcji:
   ```kotlin
   internal enum class PostScanSheetDecision { None, Confirmed, Corrected, Rejected }

   internal fun postScanRejectSuggestionPatch(
       baselineName: String,
       baselineFolderId: Long?
   ): PostScanSmartSuggestionApplyPatch
   ```
   Patch zwraca draft cofnięty do baseline i `smartState = Dismissed`.

4. `Vorschlag ablehnen` woła `onIgnoreSmartSuggestion` z obiema wartościami nazwy (kontrakt ze Slice 2) i stosuje patch.

5. Tworzenie nowego folderu dostępne w sheecie jako jawna pozycja listy z potwierdzeniem — jedyna droga do utworzenia folderu z poziomu Smart (zasada 4).

6. Trzy przyciski, trzy różne znaczenia, żaden nie miesza się z `Verwerfen` na dolnym pasku.

### Dostępność i zachowanie mobilne

Wymagania wprost, bo to typowe źródło regresji w Compose bottom sheetach:

- **IME action na polu nazwy: `Done`, które wyłącznie zamyka klawiaturę.** Nie wykonuje `Übernehmen`. Submit z klawiatury przy trzech przyciskach o różnym skutku to prosta droga do przypadkowej akceptacji.
- **Powrót fokusu po zamknięciu sheetu** na Smart strip, niezależnie od drogi zamknięcia (przycisk, drag-to-dismiss, back). TalkBack musi wylądować na elemencie, z którego sheet został otwarty, a nie na początku ekranu.
- **Duży font scale:** treść sheetu scrolluje, trzy akcje układają się pionowo na pełną szerokość, `Übernehmen` nigdy nie wypada poza ekran. `SmartStrip` ma już `BeamUi.adaptivePolicyFor` / `useStackedActionCta` — sheet musi dostać równoważną obsługę, bo dziś ma stały `Row` z akcjami.
- **Lista folderów** zachowuje `BeamUi.minTouchTarget` na wiersz przy każdym font scale; `heightIn(max = folderSheetListMaxHeight)` nie może zjeść przycisków akcji.
- **Semantyka wyboru** — wiersze folderów mają już `semantics { selected }`; utrzymać przy przepisywaniu i dodać `contentDescription` rozróżniający „proponowany" od „istniejący".

### Testy

- patch cofa nazwę i folder do baseline,
- po `Vorschlag ablehnen` payload nie zawiera `acceptedSmartFolderName` ani accepted name, a niesie `REJECTED`,
- po `Übernehmen` bez edycji payload niesie `CONFIRMED`,
- po `Übernehmen` z edycją payload niesie `CORRECTED`,
- po `Abbrechen` `smartSheetDecision` pozostaje `None`, a wynik jest identyczny jak bez otwierania sheetu,
- test UI przy font scale 2.0: `Übernehmen` widoczny i klikalny.

---

## 10. Slice 7 — Wspólna bramka widoczności z Detail

### Problem

PostScan liczy widoczność sugestii własną logiką i nie patrzy na `ignoredSmartFingerprintKeys` / `acceptedSmartFingerprintKeys`. Detail robi to przez `SmartSuggestionUiPolicy.evaluate` ([`DocumentDetailScreen.kt:2105`](../../feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailScreen.kt)).

### Zmiany

1. PostScan buduje `SmartSuggestionUiInput` z tych samych pól co Detail i gatuje pasek na `evaluate(...).shouldShow`.
2. `postScanSmartStateForSuggestionAvailability` zostaje wyłącznie dla stanu sesji (Dismissed w obrębie jednego review); bramka trwała idzie z policy.
3. `preSaveHeader` nie ma fingerprintów w DB — dla niego bramką pozostaje stan sesji. **Udokumentować komentarzem w kodzie**, żeby następny czytelnik tego nie „naprawił" z powrotem.
4. Detail **nie wymaga zmiany zachowania** — jest już konserwatywny. Dostaje tylko wspólne fingerprinty (Slice 2) i ten sam sheet.

### Testy

Sugestia z kluczem w `ignoredSmartFingerprintKeys` nie pokazuje paska w PostScan; ta sama bez klucza pokazuje.

### DoD

Ten sam dokument pokazuje tę samą decyzję Smart w PostScan i w Detail, w obie strony.

---

## 11. Slice 8 — PDF preview

Niezależny od 1–7, można prowadzić równolegle.

### F11 — brak retry

[`PostScanReviewScreen.kt:621`](../../feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt) — jeśli `openDocument` zawiedzie (plik jeszcze kopiowany po imporcie), zostaje ikona zastępcza do końca sesji, bo klucze efektu to tylko `document.id / fileUri / isSaving`.

- Dodać `previewAttempt: Int` do kluczy efektu, inkrementowany po nieudanej próbie z krótkim backoffem, cap 3 próby.
- Politykę wynieść do `PostScanPreviewRenderPolicy.kt` jako `shouldRetryPreview(attempt, lastResult)`, żeby dała się przetestować bez Compose.

### F12 — bucket cache

PostScan renderuje przy `POST_SCAN_PREVIEW_RENDER_WIDTH = 720` → bucket `w700`; Detail przy `DEFAULT_TARGET_WIDTH_PX = 1200` → `w1200` ([`PdfFirstPagePreviewCache.kt:514`](../../core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/PdfFirstPagePreviewCache.kt)). Rozgrzewka z PostScan nigdy nie trafia w Detail.

- Podnieść `POST_SCAN_PREVIEW_RENDER_WIDTH` do 1200 dla wspólnego bucketa.
- Zweryfikować kompromis istniejącymi markerami `DebugTimelineLogger`.

**Protokół pomiaru i próg decyzyjny** — bez tego decyzja o 1200 px byłaby uznaniowa:

| Element | Ustalenie |
|---|---|
| Urządzenie | jedno urządzenie ze średniej półki, nie flagowiec |
| Materiał | ten sam PDF wielostronicowy, import z zimnego startu |
| Powtórzenia | 10 przebiegów na wariant, porównanie median (p50) |
| Metryka A | `postscan.preview_ready` — koszt |
| Metryka B | czas do pierwszej strony w Detail (`PdfRenderer.Page0.Renderer` / `onPdfFirstPageStateReady`) — zysk |

**Budżet regresji:** cofamy zmianę, jeśli p50 metryki A wzrośnie o **więcej niż 15% lub więcej niż 150 ms** (którykolwiek próg zostanie przekroczony pierwszy).

**Warunek akceptacji:** p50 metryki B spada o **co najmniej 100 ms**, przy metryce A w budżecie.

Jeśli żaden z warunków nie jest spełniony jednoznacznie — zostawiamy 720 px i dopisujemy komentarz w kodzie z wynikiem pomiaru, żeby następna osoba nie zaczynała od zera.

### Zweryfikowane, bez zmian

Rename pliku przy potwierdzonej sugestii **nie psuje** ani otwartej sesji renderera, ani cache'u pierwszej strony: klucz to `documentId` + bucket rozmiaru + `length()`/`lastModified()`, a rename nie zmienia żadnego z nich. Otwarty deskryptor przeżywa rename na tym samym filesystemie, a jedyne ponowne otwarcie (`restoreAfterBackgroundIfNeeded` → `loadDocument`) czyta ścieżkę z DB od nowa.

---

## 12. Kolejność i zależności

```
Slice 0  (wykonany — §18)
   │
   ├─ Slice 1′ ────────────────────────────┬─► Slice 5   (próg auto-apply potrzebuje realnego confidence)
   │  (OCR przed PostScan; §4a)            └─► Slice 7   (parytet bramki potrzebuje realnego ocrDone)
   │
   ├─ Slice 2 ─────► Slice 3 ─────────────┐
   │                                       ├─► Slice 7
   └─ Slice 4 ─────► Slice 5 ─► Slice 6 ──┘

Slice 8  (niezależny, równolegle)

Slice 1  ⛔ zastąpiony przez 1′
```

- Slice 2 i 4 startują od razu, równolegle do 1′ — nie zależą od danych OCR.
- **Slice 5 i 7 czekają na Slice 1′.** Bez niego `analysisConfidence` w PostScan jest `null`, a `ocrDone` fałszywe (§18.1, F17): próg auto-apply i wspólna bramka nie mają wejścia.
- Slice 3 i 6 pozostają bez zmian względem pierwotnego grafu.
- Slice 3 potrzebuje stabilnego klucza ze Slice 2.
- Slice 5 zakłada model sugestii ze Slice 4.
- Slice 7 potrzebuje kompletnych fingerprintów ze Slice 3 i uproszczonego stanu ze Slice 6.

Po każdym slice repo zostaje kompilowalne i sensowne produktowo.

**Punkt kontrolny: koniec Slice 3.** Od tego momentu decyzja użytkownika przestaje wracać w Detail, jeszcze zanim UI zacznie wyglądać poprawnie.

### Kompromis kolejności — świadomy, nie darmowy

Ta kolejność optymalizuje poprawność: trzy slice'y warstwy danych, w trakcie których **nic nie wygląda inaczej**. Jest broniona — budowanie UI na niestabilnym modelu sugestii oznacza przeróbkę — ale ma koszt w postaci długiej niewidocznej fazy.

**Wariant alternatywny**, jeśli priorytetem jest szybko zobaczyć efekt: `0 → 1′ → 4 → 5 → 2 → 3 → 6 → 7`. Naprawia najbardziej widoczny ból (pasek nie pokazuje `Prüfen`, otwiera zły sheet) wcześnie. Cena: sugestia przez kilka slice'ów nadal wraca w Detail, a wynik ze Slice 5 przez jeden slice nie ma dokąd trafić.

> Uwaga po Slice 0: `1′` musi iść **przed** `5` w każdym wariancie kolejności. To nie preferencja, tylko zależność danych — bez niego `analysisConfidence` w PostScan jest `null` (§18.1, F17).

Wariant domyślny to ten z diagramu.

---

## 13. Dług testowy do spłacenia po drodze

> **Uzupełnione w Slice 0.3 (2026-07-30).** `DocumentDetailViewModelTest` przejrzany; wynik w §18.3. Blast radius okazał się dużo mniejszy, niż zakładano.

### `DocumentDetailViewModelTest` (1600+ linii) — realny wpływ

| Slice | Test | Co się dzieje |
|---|---|---|
| ~~1~~ | `duplicate post scan save is ignored while first save is in flight` (l. 85) | **Nieaktualne — Slice 1 wstrzymany (§18.1).** Gdyby wrócił: asercje l. 127–128 wymagają `ocrStatuses == [PENDING]` i `enqueuedDocumentIds == [7L]`, więc pękłyby przy zawężeniu warunku. Odnotować, że ten test jest dziś **jedynym** strażnikiem kolejkowania OCR dla skanu i importu — bez niego usunięcie `enqueuePostScanOcrBestEffort` przeszłoby na zielonym CI. |
| 2 | — | **Zero pęknięć.** Wszystkie testy budują klucze przez `SmartSuggestionFingerprint.forName(...).storageKey()` (l. 684, 734, 781, 862, 939–940, 1006, 1051), nigdy literałem. Zmiana formatu klucza jest dla nich niewidoczna. |
| 3 | `post scan smart applied name and folder save handled fingerprints` (l. 637) | Jedyne miejsce przekazujące `smartNameApplied = true` + `acceptedSmartFolderName` (l. 671–672). Do przepisania na `nameOutcome` / `folderOutcome`. |
| 3 | pozostałe wywołania `SavePostScanReview` (l. 108, 162, 492, 537, 585, 621, 666) | Kompilują się bez zmian, jeśli nowe pola dostaną domyślne wartości. Semantycznie stają się `NONE` — zgodne z intencją tych testów. |

Poza tym `PostScanSmartPrefillTest` l. 388 i 410 przekazuje `acceptedSmartFolderName` — do przepisania razem ze Slice 3.

**Wniosek:** Slice 1 i 3 mają po jednym prawdziwym punkcie zapłonu w `DocumentDetailViewModelTest`, Slice 2 nie ma żadnego. Główny dług testowy leży tam, gdzie zakładano — w `PostScanSmartPrefillTest`.

### `PostScanSmartPrefillTest`

`PostScanSmartPrefillTest` w kilku miejscach asercjonuje **tekst źródłowy** ekranu, np. linia 452 sprawdza dosłowne `onIgnoreSmartSuggestion(rawSuggestedFolderName, learnedTitleProposal ?: smartCardSuggestedName)`. Te asercje popsują się przy każdej z powyższych zmian i nie chronią przed regresją zachowania.

Do przepisania na testy czystych funkcji przy Slice 5 i 6:

- `post scan smart review strip does not expose ignore on the main screen`
- `post scan review separates document info from smart suggestion sheet`
- `post scan smart sheet exposes name folder apply cancel and ignore controls`
- `post scan smart sheet apply does not call final save action`
- `post scan smart sheet ignore is separate from cancel`
- `post scan smart ignore persists through detail smart suggestion action`

Do usunięcia lub przepisania (opierają się o znikającą dwurolowość paska):

- `auto prefill undo role wins over review suggestion`
- `undo clears proposed folder before post scan save`
- `manual folder selection blocks later smart folder auto apply`
- `undo of name and folder restores both baselines`
- `name-only auto-prefill keeps selected folder but clears proposed folder`
- `folder-only auto-prefill keeps a manually edited name`
- `nothing auto-filled leaves the whole form untouched`

Logika i tak przenosi się do `PostScanSmartPrefill.kt` i `PostScanAutoApplyPolicy.kt`, więc testy mają gdzie zamieszkać.

---

## 14. Poza zakresem

- Import PDF i staging plików.
- Pipeline OCR — poza jednym warunkiem kolejkowania w Slice 1.
- Finalizacja sesji skanowania.
- Nawigacja między ekranami.
- Zmiana zachowania Smart w Detail (pozostaje konserwatywne; dostaje tylko wspólne fingerprinty i sheet).
- Typ i kategoria dokumentu jako główny wybór w Smart sheecie — kategoria zostaje wewnętrznym sygnałem.
- Kalibracja `MIN_AUTO_APPLY_CONFIDENCE` na danych — Slice 5 ustawia wartość konserwatywną; strojenie to osobna praca po zebraniu telemetrii.

---

## 15. Kluczowe pliki

| Plik | Slice |
|---|---|
| `feature/document/.../detail/DocumentDetailViewModel.kt` | 1′, 2, 3 |
| `data/documents/.../repository/DocumentsRepositoryImpl.kt` | 0, 1′ (odczyt/weryfikacja) |
| `feature/scan/.../usecase/CreatePendingScanSessionUseCase.kt` | **1′** (kolejkowanie OCR przy tworzeniu) |
| `feature/scan/.../usecase/CommitScannedDocumentUseCase.kt` | **1′** (martwy kod — do usunięcia) |
| `data/ocr/.../worker/WorkManagerOcrScheduler.kt` | 1′ (`ExistingWorkPolicy`) |
| `feature/postscan/.../DiscardPendingScanSessionUseCase.kt` | 1′ (anulowanie OCR przy `Verwerfen`) |
| `domain/documents/.../intelligence/RecognitionThresholds.kt` | 5 |
| `ui/document-contract/.../detail/SmartSuggestionUiPolicy.kt` | 2, 7 |
| `ui/document-contract/.../DocumentDetailAction.kt` | 3 |
| `feature/postscan/.../components/PostScanSmartPrefill.kt` | 4, 6 |
| `feature/postscan/.../components/PostScanAutoApplyPolicy.kt` *(nowy)* | 5 |
| `feature/postscan/.../components/SmartReviewStrip.kt` | 5 |
| `feature/postscan/.../PostScanReviewScreen.kt` | 4, 5, 6, 7, 8 |
| `feature/postscan/.../PostScanPreviewRenderPolicy.kt` | 8 |
| `core/storage/.../PdfFirstPagePreviewCache.kt` | 8 (tylko weryfikacja) |
| `SettingsRepository` (fingerprinty) | 0.2 (weryfikacja) |

---

## 16. Otwarte punkty

1. ~~**Slice 0** — cztery weryfikacje warunkujące start.~~ **Zamknięte 2026-07-30 w całości, łącznie z przebiegiem na urządzeniu. Wyniki w §18.**
1a. ~~**Slice 1 — wariant A czy B?**~~ **Rozstrzygnięte 2026-07-30: wariant B, zakres w §4a (Slice 1′).**
1b. ~~**Slice 1′ §3** — `REPLACE` czy `KEEP`?~~ **Rozstrzygnięte pomiarem: zostaje `REPLACE`, bez zmian.** Bramka z punktu 2 zwraca `false` dla `PENDING`/`PROCESSING`, więc zapis nie restartuje trwającej pracy — zmierzone: jeden work spec, jedna próba. `KEEP` byłby drugą warstwą obrony przed problemem, którego nie ma.
1c. ~~**Slice 1′ §1** — ograniczyć OCR przy tworzeniu?~~ **Rozstrzygnięte: bez ograniczeń.** Skan aparatem 3 strony → 1,8 s od `PROCESSING` do `DONE`, kolejkowanie +5 ms po utworzeniu wiersza. Koszt nie uzasadnia limitu. Do rewizji, gdyby telemetria pokazała problem przy długich sesjach masowego skanowania (n = 1, nie benchmark).
1d. ~~**Slice 5 (nowy)** — sprawdzić rozkład `analysisConfidence` w scorerze.~~ **ROZSTRZYGNIĘTE 2026-07-30 analizą `ConfidenceScorer` — wynik gorszy, niż zakładała hipoteza. Pełna analiza w §19.** Skrót: `analysisConfidence` **nie jest gładką pewnością**, tylko sumą binarnych składników (issuer 0,20 / date 0,135 / number 0,035 / amount 0,03 / structureBoost 0,03), gdy `typeScore` saturuje przy 1,0 (częste). Próg `0,85` pada dokładnie w szczelinie 0,835 → 0,865. **Decydujący problem:** w pełni rozpoznany dokument (typeScore=1,0) z issuer+date, ale **spoza typów płatniczych** (INVOICE/RECEIPT/HOUSING_FEES — tylko one dostają `structureBoost`), maksuje na **0,835 → nigdy nie auto-aplikuje**. Ten sam materiał w fakturze → 0,865 → auto. Czyli `MIN_AUTO_APPLY_CONFIDENCE` bramkuje **kategorię dokumentu + liczbę encji**, nie pewność. Zweryfikowane na danych: WORK 0,865 = issuer+date+amount bez boostu; HOUSING_FEES 0,895 = to samo + boost. **Konsekwencja dla Slice 5: zasada 3 jest niewykonalna na tym sygnale — patrz §19 po rekomendację.**
2. **Slice 5 / F16** — ~~wartość startowa `MIN_AUTO_APPLY_CONFIDENCE`~~. **Nieaktualne w tej formie: §19 pokazał, że `analysisConfidence` nie jest kalibrowaną pewnością, więc strojenie liczby nie ma sensu.** Otwarte pytanie brzmi teraz: którą drogą (A/B/C z §19) bramkować auto-apply. Rekomendacja: A. Decyzja produktowa — patrz §19.
3. **Slice 3** — czy `AUTO_APPLIED_UNREVIEWED` i `IGNORED_IMPLICIT` mają kiedykolwiek zasilać correction memory słabszą wagą. Domyślnie **nie** — tylko fingerprint i telemetria.
4. **Slice 3** — czy `AUTO_APPLIED_UNREVIEWED` powinien zapisywać accepted fingerprint z pełną mocą, czy potrzebny jest osobny, słabszy rodzaj wpisu. Dziś `SettingsRepository` zna tylko accepted/ignored, więc w danych trwałych zgoda milcząca i świadoma wyglądają identycznie — rozróżnienie żyje wyłącznie w telemetrii. Domyślnie: accepted, bo skutek produktowy („nie pokazuj tego znowu") jest ten sam.
5. **Slice 6** — finalne brzmienie `Vorschlag ablehnen` do potwierdzenia z copy. Wymóg twardy: musi jednoznacznie komunikować trwały skutek i odróżniać się od `Abbrechen`; nie może sugerować globalnego wyłączenia Smart.
6. ~~**Slice 8 / F12**~~ **ROZSTRZYGNIĘTE 2026-07-31 pomiarem: zostaje 720.** Protokół §11 wykonany na urządzeniu (10× p50/wariant): zysk w Detail tylko −21 ms, poniżej progu 100 ms; bump 720→1200 nieuzasadniony. Wynik w komentarzu `PostScanPreviewRenderPolicy.kt`.

---

## 17. Historia decyzji

| Data | Decyzja | Uzasadnienie |
|---|---|---|
| 2026-07-30 | Nie usuwamy auto-prefilla; przebudowa do high-confidence auto-apply | Pełne usunięcie zamieniało ścieżkę szczęśliwą z 1 na 3 tapnięcia i zabijało wartość Smart przy masowym imporcie; findingi F1–F4 dowodziły złej prezentacji, nie złego modelu |
| 2026-07-30 | Auto-apply tylko nazwa; folder tylko istniejący, nigdy tworzenie | Nazwa tania do cofnięcia, struktura folderów trwalsza |
| 2026-07-30 | Jeden pasek, dwa stany, jedno miejsce docelowe | Nieprzewidywalność brała się z dwóch celów nawigacji, nie z dwóch stanów |
| 2026-07-30 | Slice 1 bez nowej metody repozytorium | OCR jest kolejkowany już przy tworzeniu dokumentu — ponowne kolejkowanie przy zapisie jest zbędne, wystarczy zawęzić warunek |
| 2026-07-30 | Outcome per-field, nie per-sesja | Nazwa i folder mogą skończyć różnie w tym samym review |
| 2026-07-30 | `Abbrechen` nie liczy się jako review | Zobaczenie sugestii to nie zgoda; przy okazji redukuje `smartSheetOpened` do telemetrii |
| 2026-07-30 | Dodany `IGNORED_IMPLICIT` | Sugestia niewykorzystana musi być wyciszona, ale nie może być karą dla modelu |
| 2026-07-30 | Osobny `MIN_AUTO_APPLY_CONFIDENCE` zamiast reużycia `isDetected` | Próg wyświetlania ≠ próg zapisu; 0.7 nigdy nie było walidowane pod false positives, a cała obietnica „auto tylko przy wysokim truście" stała na tej stałej |
| 2026-07-30 | Auto-apply za przełącznikiem | Zły próg to złe nazwy u wszystkich naraz; wyłączenie degraduje do w pełni użytecznego stanu „pokaż, nie wpisuj" |
| 2026-07-30 | Dodany Slice 0 | Cały plan stoi na analizie statycznej; F7 jest nośne dla trzech slice'ów i nie było potwierdzone na urządzeniu |
| 2026-07-30 | ~~Slice 0 zamknięty bez przebiegu na urządzeniu~~ **wycofane tego samego dnia** | Obserwacja na urządzeniu okazała się jednak decydująca — patrz wiersz niżej. Argument „test jednostkowy potwierdza mechanizm" był poprawny, ale mechanizm ≠ osiągalność |
| 2026-07-30 | **Slice 1 wstrzymany; F7 obalone** | Na urządzeniu: OCR startuje dopiero po `Dokument speichern`, w PostScan pola analizy są `NULL`, więc nie ma czego skasować. `CommitScannedDocumentUseCase` (podstawa uzasadnienia Slice 1) jest martwym kodem — jedyny trigger OCR to `enqueuePostScanOcrBestEffort`, który slice miał osłabić |
| 2026-07-30 | Dodany F17 | PostScan czyta `analysisConfidence`/`suggestedName`/`ocrStatus` z dokumentu, gdzie są zawsze puste, i spada na boolean z `preSaveHeader`; l. 788 podstawia fałszywe `DONE`. To nie detal — bez tego Slice 5 i 7 nie mają wejścia |
| 2026-07-30 | **Wybrany wariant B → Slice 1′ (§4a)** | Nie z powodu F7 (obalone), lecz dlatego, że przeniesienie OCR przed PostScan jest warunkiem sensowności Slice 5 i 7. Wariant A byłby dopracowywaniem prezentacji sugestii gorszej od tej, którą aplikacja ma sekundę później |
| 2026-07-30 | Slice 1′ punkty 1–4 wdrożone i zmierzone na urządzeniu | Skan 3 stron: OCR kolejkowany +5 ms po utworzeniu wiersza, gotowy w 1,8 s, ~4 s przed zapisem. Brak przejścia `DONE→PENDING` dowodzi, że bramka chroni analizę; jeden work spec dowodzi, że `REPLACE` nie restartuje pracy |
| 2026-07-30 | Usunięty duplikat `FinalizePendingScanSessionUseCase` | Dwie identyczne kopie; worker używał tej z `:app`, a jedyny test testował martwą z `:feature:postscan` |
| 2026-07-30 | Slice 5 i 7 przesunięte za Slice 1′ | Próg auto-apply i wspólna bramka widoczności wymagają realnego `analysisConfidence` i `ocrDone`, których PostScan dziś nie ma |
| 2026-07-30 | Slice 5 §2 realizowany stałą kompilacyjną, nie flagą | Projekt nie ma remote configu ani warstwy flag; jedyny precedens to `buildConfigField`, a `feature:postscan` nie ma nawet włączonego `buildConfig` |
| 2026-07-30 | Slice 2 §3 (dwa klucze naraz) bez zmian | Storage fingerprintów jest nieprzycinanym `stringSet` w DataStore — dopisanie drugiego wpisu niczego nie wypycha |
| 2026-07-30 | Slice 4 przed Slice 3 (odwrócenie wstępnej rekomendacji) | Slice 3 dostarcza pełną wartość dopiero ze stanem ekranu ze Slice 5 (odróżnienie auto-applied-unreviewed od confirmed); Slice 4 jest w pełni samodzielny i jest prerekwizytem Slice 5. Decyzję zmieniono po przeczytaniu wywołania `SavePostScanReview` w ekranie, przed napisaniem kodu |
| 2026-07-30 | `postScanSmartSuggestion` dostaje `analysisConfidence` (poza szkicem sygnatury) | Bez tego split HIGH/MEDIUM ścieżki full-OCR nie byłby spójny z `RecognitionThresholds`, a Slice 7 zakłada parytet z Detail. Próg auto-apply pozostaje osobny |
| 2026-07-30 | Auto-apply drogą (A): jawna reguła, nie `MIN_AUTO_APPLY_CONFIDENCE` | §19 udowodnił, że `analysisConfidence` bramkuje kategorię+encje, nie pewność. Użytkownik potwierdził A: dokumenty niepłatnicze auto-nazywają się tak samo, o ile mają issuer + date/number |
| 2026-07-30 | **Slice 5-UI + 6 + wpięcie Slice 3 wdrożone i zweryfikowane na urządzeniu** | Atomowe przepisanie `PostScanReviewScreen.kt` wg §20. `hasDateOrNumber = analysisDate != null` (opcja (a), §20.2); enum sesyjny `smartSuggestionState` zachowany (folder-picker + Slice 7); legacy pola `SavePostScanReview` + gałąź VM zostawione jako osobny follow-up dla atomowości. Nothing Phone 2: auto-apply nazwy + auto-wybór istniejącego folderu, `Übernehmen`→zapis z accepted fingerprintami; `Abbrechen` bez efektu; `Vorschlag ablehnen`→draft do baseline, pasek znika, ignored fingerprinty (oba klucze) |
| 2026-07-30 | **§20.6 — legacy w `SavePostScanReview`/VM usunięte** | Zdjęte `smartNameApplied`/`recordTitleCorrection` + gałąź legacy w `savePostScanReview` (zawsze outcome-driven). **Odstępstwo od szkicu §20.5:** `acceptedSmartFolderName` nie usunięty tylko przemianowany na `folderSuggestionName` — w trybie outcome jest kluczem fingerprintu decyzji folderu (accept i reject), a oparcie go na `proposedFolderName` (jak w szkicu) gubiłoby accepted-fingerprint przy confirmie do istniejącego folderu i mogłoby lazy-tworzyć odrzucony folder. Testy VM zaktualizowane; oba moduły zielone (`--rerun-tasks`) |
| 2026-07-30 | **Slice 7 wdrożony** | PostScan gatuje pasek tą samą `SmartSuggestionUiPolicy` co Detail. Kompozycja bramki wydzielona do czystej `postScanPolicyAllowsStrip` (testowalna bez Compose): policy może **tylko chować** zdecydowaną sugestię full-OCR; header (ocrDone=false / brak `suggestedName`), learned-title i kept-private/analiza omijają ją. Świadoma konsekwencja: po OCR słaby fallback z pre-save headera jest chowany = parytet z Detail |
| 2026-07-30 | **Slice 8 F11 zrobione; F12 wstrzymane (measurement-gated)** | Retry podglądu wydzielony do `PostScanPreviewRenderPolicy` (pure, cap 3, backoff 150/400 ms), `previewAttempt` w kluczach efektu — placeholder przestaje być trwały przy imporcie kopiowanym w tle. F12 (720→1200 px) NIE zmienione, bo §16.6 gatuje tę decyzję pomiarem wg protokołu §11, którego nie przeprowadzono; bump byłby uznaniowy. Komentarz w kodzie odsyła do protokołu |
| 2026-07-31 | **F12 zmierzone i ODRZUCONE — zostaje 720** | Protokół §11 wykonany na Nothing Phone 2 (10× p50/wariant, import z zimnego startu, log strumieniowany do pliku bo domyślny ring logcata przepełniał się na 10 rundach). Wynik: koszt PostScan 106→104 ms (w budżecie), zysk pierwszej strony w Detail 250→229 ms = −21 ms, poniżej progu ≥ 100 ms. Cache-hit działa, ale render 1. strony w Detail jest tani, a bitmapa 1200 px to ~2,8× pamięci vs 800 px. Dodano trwałe markery `detail.enter`/`detail.pdf_first_page_rendered` (metryka B wcześniej nielogowana). Cały plan domknięty |

---

## 18. Slice 0 — wyniki weryfikacji

18.2–18.4 wykonane 2026-07-30 na analizie kodu. **18.1 wykonane na urządzeniu** (Nothing Phone (2), Android 15, build debug `8b5b75ac` — dokładnie HEAD gałęzi) przez import PDF, obserwację Room DB co ~0,6 s i inspekcję bazy WorkManagera. Zero zmian w kodzie produkcyjnym.

### 18.1 F7 — mechanizm istnieje, ale jest **nieosiągalny w PostScan**. Slice 1 do przeprojektowania

**Status: F7 obalone jako bug produktowy. Slice 1 w obecnym kształcie zepsułby OCR.**

To jest dokładnie ten wynik, dla którego Slice 0 powstał — i dobrze, że nie poszliśmy na skróty z „potwierdzone testem jednostkowym, wystarczy".

#### Co pokazało urządzenie

Import `20251210_145242_Bewilligungsbescheid.pdf` (5 stron) → PostScan → `Dokument speichern`. Log zmian w bazie:

```
[  0.46s] baseline: id=10 nie istnieje
[ 67.47s] NEW    id=10  ocr=NONE  pending=1  hasText=False      ← dokument utworzony
           ... 240 s w PostScan, ZERO zmian ...
[ 22.63s] CHANGE id=10  ocrStatus: NONE -> PROCESSING           ← dopiero po „Dokument speichern"
                        isPending: 1 -> 0
[ 23.26s] CHANGE id=10  ocrStatus: PROCESSING -> DONE
                        category:        NULL -> work
                        suggestedName:   NULL -> Agentur fur Arbeit Arbeit 2025-12-10
                        analysisConfidence: NULL -> 0.865
                        ... wszystkie 9 pól NULL -> wartość
```

**Przez cały czas w PostScan dokument miał `ocrStatus = NONE` i wszystkie pola analizy `NULL`.** Sugestia widoczna na ekranie („Automatisch vorgeschlagen: Arbeit - Work 2025-12-10") pochodziła wyłącznie ze `StagedPreSaveHeaderRecognitionUseCase`, który żyje w pamięci VM — zgodnie z ustaleniem w §4.

Wniosek: w momencie zapisu `updateOcrStatus(PENDING)` **kasuje dziewięć pól, które i tak są `NULL`**. Nie ma czego zgubić. Mechanizm z §18.1 poprzedniej wersji jest prawdziwy co do kodu, ale jego warunek wstępny — „analiza jest już w bazie, gdy użytkownik zapisuje" — w przepływie PostScan nie zachodzi nigdy.

#### Dlaczego nie zachodzi: OCR nie jest kolejkowany przy tworzeniu dokumentu

Plan zakładał (§4, §17): *„OCR jest kolejkowany już przy tworzeniu dokumentu ([`CommitScannedDocumentUseCase.kt:387-390`](../../feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/usecase/CommitScannedDocumentUseCase.kt)) — zarówno dla skanu, jak i importu"*. **To założenie jest nieprawdziwe.**

`CommitScannedDocumentUseCase` **nie jest przez nikogo wywoływany.** [`ScanViewModel.kt:152`](../../feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/ui/ScanViewModel.kt) używa wyłącznie jego typów `CommitScannedDocumentRequest` / `Result`, a woła `createPendingScanSessionUseCase(...)`. W `CreatePendingScanSessionUseCase` **nie ma ani jednego odwołania do OCR** (zweryfikowane grepem), tak samo w `PendingScanSessionFinalizeWorker`. Sam use case jest martwym kodem — stąd mylące wrażenie przy lekturze.

Potwierdzenie w bazie WorkManagera (`no_backup/androidx.work.workdb`) — sześć dokumentów, sześć zadań OCR, wszystkie `SUCCEEDED`, i **żadnego `ocr_work_10`** w chwili, gdy dokument 10 wisiał w PostScan od sześciu minut. Co więcej, dla każdego dokumentu `OcrWorker` jest kolejkowany w tej samej milisekundzie co `AutoBackupWorker` — a ten idzie z `commitPendingDocument` ([`DocumentsRepositoryImpl.commitPendingDocument`](../../data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/DocumentsRepositoryImpl.kt)), czyli z zapisu. Kilkanaście–kilkadziesiąt sekund po utworzeniu wiersza, nie razem z nim.

**Jedyne żywe wywołanie `ocrScheduler.enqueue` na ścieżce skan/import to [`DocumentDetailViewModel.enqueuePostScanOcrBestEffort`](../../feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailViewModel.kt) — czyli `enqueuePostScanOcrBestEffort`, dokładnie ten kod, który Slice 1 miał uznać za zbędną siatkę bezpieczeństwa.** Pozostałe (`CommitBdbakRestoreUseCase`, `RunAutoRestoreUseCase`, `CreateA4CopyUseCase`, `retryOcr`) to inne przepływy.

#### Konsekwencje dla Slice 1 — dwie, obie poważne

1. **Tabela w §4 nie pokrywa stanu, w którym dokument faktycznie się znajduje.** `OcrStatus` ma sześć wartości (`NONE`, `PENDING`, `PROCESSING`, `DONE`, `NO_TEXT`, `FAILED`); tabela wymienia cztery i **pomija `NONE` oraz `NO_TEXT`**. Realny dokument w PostScan ma `NONE`. Gdyby `NONE` wpadło do gałęzi „nie ruszać — praca już zaplanowana" (najbliższej intuicyjnie, bo to stan „jeszcze nic się nie działo"), **OCR nie uruchomiłby się nigdy dla żadnego skanu ani importu.** Cicha, całkowita utrata funkcji.

2. **Uzasadnienie slice'a znika.** „Ponowne kolejkowanie przy zapisie jest w normalnym przepływie całkowicie zbędne" to zdanie fałszywe — to jest *jedyne* kolejkowanie. Zostaje ewentualnie ochrona przed zerowaniem analizy w przepływach, gdzie analiza w bazie realnie istnieje przed zapisem z PostScan; nie znalazłem takiego przepływu.

#### F17 *(nowy)* — Smart w PostScan i Smart w Detail to dwa różne silniki, nie dwie prezentacje

Przy okazji 18.1 wyszło coś większego niż sam F7. [`PostScanReviewScreen.kt:587-607`](../../feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt) czyta `document.suggestedName`, `document.analysisConfidence` i `document.ocrStatus` — czyli w praktyce **zawsze `NULL`, `NULL`, `NONE`**. Cała warstwa Smart w PostScan spada na fallback `preSaveHeaderName` / `preSaveHeaderCanAutoFill`, gdzie „trust" to **boolean, a nie liczba**. Linia 788 wprost podstawia `OcrStatus.DONE`, gdy `preSaveHeaderResult != null`, bo prawdziwy status to `NONE`.

To nie jest detal implementacyjny — to podważa cztery założenia planu:

| Założenie planu | Stan faktyczny |
|---|---|
| Zasada 3 i Slice 5 §1: auto-apply gatowane liczbowym `MIN_AUTO_APPLY_CONFIDENCE` **oraz** podsumowaniem analizy | W PostScan `analysisConfidence` jest zawsze `null`, a issuer/typ puste. Koniunkcja nigdy nie przejdzie. Próg byłby dekoracją |
| Slice 7: wspólna bramka `SmartSuggestionUiPolicy.evaluate` daje parytet z Detail | `evaluate` bramkuje na `ocrDone` i pasmach pewności. PostScan spełnia to tylko dlatego, że kłamie o statusie w l. 788 |
| Slice 2 §3 / F10: `suggestedName` i `learnedTitleProposal` to ta sama sugestia pod dwiema etykietami | To **dwa różne silniki w dwóch różnych momentach**. Zapis dwóch fingerprintów jest obejściem przepływu danych, nie naprawą |
| „Sugestia wraca w Detail dwie sekundy później" da się wyciszyć fingerprintem | Jest strukturalna: pełna analiza (`conf=0.865`, issuer, typ, data) ląduje **sekundę po zapisie**. Detail jest pierwszą powierzchnią, która może ją w ogóle pokazać |

#### Rekomendacja (przyjęta 2026-07-30): **wariant B — Slice 1′**

Rozważono dwa warianty:

- **Wariant A (minimalny):** nie ruszać `enqueuePostScanOcrBestEffort`, dopisać komentarz, usunąć martwy use case.
- **Wariant B (przeniesienie OCR przed PostScan).**

**Wybrano B** — nie z powodu F7, które obaliliśmy, lecz dlatego, że **B jest warunkiem sensowności Slice 5 i 7**. Bez niego przebudowa polega na dopracowywaniu prezentacji sugestii, która jest systematycznie gorsza od tej, którą aplikacja ma sekundę później. Szczegóły i zakres: **§4a Slice 1′**.

Konsekwencja pozytywna: po B oryginalny Slice 1 staje się potrzebny i poprawny — analiza realnie będzie w bazie przed zapisem, więc `updateOcrStatus(PENDING)` będzie miało co skasować. B nie zastępuje Slice 1, tylko nadaje mu sens; oba zostają scalone w Slice 1′.

**Odrzucone, ale odnotowane:** wariant A jest obronny, pod warunkiem świadomego obniżenia obietnicy — wykreślenia `MIN_AUTO_APPLY_CONFIDENCE`, oparcia auto-apply wyłącznie na booleanie preSaveHeadera i `learnedTitleProposal`, oraz usunięcia ze Slice 7 deklaracji parytetu. To spójny, mniejszy produkt. Czego zrobić **nie wolno**, to zostawić A i utrzymać w planie zapisy o progach i parytecie — nie mają w PostScan danych wejściowych.

Sprzątanie martwego `CommitScannedDocumentUseCase` wchodzi do zakresu niezależnie od wariantu — to on wygenerował błąd w tym planie.

#### Efekt uboczny obserwacji, wart odnotowania

Na urządzeniu potwierdziły się też **F1 i F2**, bez dodatkowego wysiłku. Dump hierarchii UI ekranu PostScan:

```
[179,1281][539,1315]  Automatisch vorgeschlagen
[179,1315][589,1358]  Arbeit - Work 2025-12-10
[751,1298][953,1341]  Rückgängig
```

Pasek jest w roli `AutoPrefillUndo` z akcją `Rückgängig`; `Prüfen` na pasku nie występuje (widoczne `Prüfen` to tytuł ekranu, `[148,175][304,244]`). Dokładnie to opisuje F1. Slice 4–6 mają potwierdzony punkt wyjścia.

#### Uwaga metodyczna

Poprzednia wersja tego paragrafu uznawała F7 za „potwierdzone", bo istnieje przechodzący test `DocumentsRepositoryImplTest:768`. Test był prawdziwy — dowodził, że `updateOcrStatus` kasuje pola. Nie dowodził, że ta funkcja jest w tym przepływie wołana na niepustych danych. **Test jednostkowy warstwy danych potwierdza mechanizm, nigdy osiągalność.** Warto to pamiętać przy kolejnych findingach wyprowadzonych z lektury.

### 18.2 Storage fingerprintów — brak przycinania, plan bez zmian

**Kształt** ([`DataStoreSettingsRepository.kt:59-126`](../../data/settings/src/main/java/com/rafaelpaula/beamdocs/settings/data/DataStoreSettingsRepository.kt)):

| Aspekt | Ustalenie |
|---|---|
| Nośnik | DataStore Preferences, dwa `stringSetPreferencesKey`: `smart_ignored_suggestions`, `smart_accepted_suggestions` |
| Scoping | **Jeden globalny zbiór na cały storage**, nie per dokument. Wpis to `"$documentId\|$fingerprintKey"`; odczyt filtruje po prefiksie i go obcina |
| Limit liczby wpisów | **Brak** |
| Czyszczenie / eviction | **Brak** |
| Czyszczenie przy usunięciu dokumentu | **Brak** — nic nie odwołuje się do tych kluczy poza czterema metodami w tym pliku (zweryfikowane grepem) |
| Puste klucze | `addSmartSuggestionEntry` odrzuca `isBlank()` |
| `ignoredSmartFingerprintKeys` na modelu | Pełny, nieprzycięty zbiór dla danego dokumentu |

**Wpływ na Slice 2 §3: żaden.** Warunek wejścia spełniony — dopisanie dwóch kluczy naraz niczego nie wypycha, bo nie ma czego wypychać. Punkt 3 zostaje w zaplanowanej formie.

**Zaobserwowane przy okazji, poza zakresem tego planu:** zbiór rośnie w nieskończoność i przeżywa usunięcie dokumentu. Przy recyklingu `documentId` przez Room (autoincrement raczej temu zapobiega, ale zbiór i tak jest śmieciem) to wyciek danych w preferencjach. Nie dotyka żadnego slice'u; do osobnego zgłoszenia.

### 18.3 Lista pękających testów — uzupełniona, mniejsza niż zakładano

Pełna tabela w §13. Skrót:

- **Slice 1:** nieaktualne — slice wstrzymany (§18.1).
- **Slice 2:** zero. Wszystkie testy budują klucze przez publiczne API `SmartSuggestionFingerprint`, nie literałem — zmiana formatu jest dla nich niewidoczna. To najlepsza wiadomość ze Slice 0: najbardziej ryzykowna zmiana ma najmniejszy dług testowy.
- **Slice 3:** jeden test w `DocumentDetailViewModelTest` + dwa miejsca w `PostScanSmartPrefillTest`, o ile nowe pola `SavePostScanReview` dostaną wartości domyślne.
- **Slice 5 i 6:** bez zmian względem pierwotnej listy — 13 testów `PostScanSmartPrefillTest` do przepisania lub usunięcia.

Istnieje już `SmartSuggestionUiPolicyTest` ([`ui/document-contract/src/test/.../SmartSuggestionUiPolicyTest.kt`](../../ui/document-contract/src/test/java/com/rafaelpaula/beamdocs/documents/ui/detail/SmartSuggestionUiPolicyTest.kt)) — testy legacy-keys ze Slice 2 mają gdzie zamieszkać.

### 18.4 Feature flagi — nie ma ich; Slice 5 §2 idzie stałą kompilacyjną

**Ustalenie: projekt nie ma żadnego mechanizmu feature flag ani remote config.**

- Brak Firebase Remote Config i jakiejkolwiek innej warstwy zdalnej konfiguracji.
- Jedyny precedens flagi produktowej to `buildConfigField` w [`app/build.gradle.kts:28,37`](../../app/build.gradle.kts) — `SCAN_PDF_OPTIMIZATION_ENABLED`, wpięte w [`OcrScanModule.kt`](../../app/src/main/java/com/rafaelpaula/beamdocs/core/di/OcrScanModule.kt) (`provideScanPdfOptimizationPolicy`) jako `BuildConfig.DEBUG && BuildConfig.SCAN_PDF_OPTIMIZATION_ENABLED`, czyli flaga *debugowa*, nie produkcyjna.
- `buildConfig = true` mają tylko `:app`, `:core:ui` i `:data:backup`. **`:feature:postscan` nie ma go włączonego** — użycie `BuildConfig` tam wymagałoby zmiany w `build.gradle.kts`.

**Rozstrzygnięcie:** Slice 5 §2 realizuje przełącznik jako `const val` w `PostScanAutoApplyPolicy.kt`. To najprostsza opcja i nie wymaga dotykania Gradle'a.

**Konsekwencja, którą trzeba nazwać wprost:** zasada 10 mówi o „ścieżce wycofania", a stała kompilacyjna nią nie jest w sensie operacyjnym — wycofanie złego progu wymaga release'u w sklepie i czeka na aktualizację u użytkownika. To nie jest kill switch, to jest łatwy revert w kodzie.

Dwie odpowiedzi na to, do rozstrzygnięcia przed Slice 5:

1. **Zaakceptować i skompensować progiem.** Skoro wycofanie jest wolne, `MIN_AUTO_APPLY_CONFIDENCE = 0.85f` powinno być traktowane jako wartość celowo zbyt ostrożna, a nie jako punkt startowy do szybkiego strojenia. Za mało auto-apply to gorszy flow; za dużo to złe nazwy, których nie da się szybko zatrzymać. Asymetria kosztów jest wyraźna.
2. **Dołożyć przełącznik użytkownika w Ustawieniach**, oparty o istniejący `SettingsRepository` (DataStore). Nie jest zdalny, ale daje użytkownikowi, którego auto-apply irytuje, wyjście bez czekania na update — i degraduje dokładnie do stanu „pokaż, nie wpisuj" opisanego w Slice 5 §2.

**Rekomendacja: 1 teraz, 2 jako osobna praca po pierwszej telemetrii.** Opcja 2 to nowa pozycja w Ustawieniach i decyzja produktowa o widoczności Smart, czyli zakres większy niż jeden punkt Slice 5. Opcja 1 nie kosztuje nic i adresuje realne ryzyko — pod warunkiem, że próg zostaje konserwatywny, a nie „chwilowo konserwatywny do pierwszego strojenia".

### DoD Slice 0 — spełnione

Cztery odpowiedzi zapisane. 18.2, 18.3 i 18.4 rozstrzygnięte w pełni. 18.1 rozstrzygnięte co do diagnozy, z zamiennikiem obserwacji w postaci testu charakteryzującego. **Slice 1 może startować.**

---

## 19. Punkt 1d — rozkład `analysisConfidence` (analiza scorera, 2026-07-30)

Warunek wejścia do Slice 5. Analiza kodu, zero urządzenia.

### Skąd bierze się liczba

[`ConfidenceScorer.score`](../../domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/intelligence/components/ConfidenceScorer.kt):

```
rawOverall = typeScore*0.5 + issuer*0.25 + date*0.15 + number*0.05 + amount*0.05
overall    = max(rawOverall + structureBoost, confidenceFloor).coerceAtMost(maxOverallFromType)
```

- **`typeScore`** = `(bestScore/12).coerceAtMost(1) * ambiguityPenalty` ([`DocumentTypeClassifier`](../../domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/intelligence/components/DocumentTypeClassifier.kt)). Dla wyraźnych typów `bestScore ≥ 12` → **`typeScore = 1,0`** (saturacja); ambiguity daje ×0,75.
- **issuer / date / number / amount** — ściśle **binarne** (0,8 / 0,9 / 0,7 / 0,6 przed wagą). Wkład po wagach: **0,20 / 0,135 / 0,035 / 0,03**.
- **`structureBoost` = 0,03**, ale **tylko** dla `INVOICE / RECEIPT / HOUSING_FEES` z segmentem PAYMENT/TABLE i `typeScore ≥ 0,7`.
- **`maxOverallFromType`**: OTHER → 0,25; `typeScore<0,4` → 0,55; `<0,7` → 0,69; inaczej 1,0.

### Co to znaczy dla progu 0,85

Gdy `typeScore` saturuje (częste), `overall` przestaje być gładkie — staje się **kratą dyskretnych wartości** z binarnych składników. Pełny zbiór przy issuer obecnym: `0,835 · 0,865 · 0,87 · 0,895 · 0,90 · 0,93` (górny klaster) i niżej dla słabszych typów.

Klaster wokół progu (typeScore=1,0):

| overall | auto ≥0,85? | encje | structureBoost |
|---|---|---|---|
| **0,835** | **nie** | issuer+date | – |
| 0,865 | tak | issuer+date | ✔ |
| 0,865 | tak | issuer+date+amount | – |
| 0,87 | tak | issuer+date+number | – |
| 0,895 | tak | issuer+date+amount | ✔ |
| 0,93 | tak | wszystkie | ✔ |

Zgodność z danymi z urządzenia jest dokładna: **WORK 0,865** = issuer+date+amount, bez boostu (WORK nie jest typem płatniczym); **HOUSING_FEES 0,895** = to samo + boost.

### Wniosek — hipoteza 1d potwierdzona i zaostrzona

`MIN_AUTO_APPLY_CONFIDENCE = 0,85` **nie jest bramką pewności.** Pada w szczelinie 0,03 między dwoma punktami kraty, a o tym, po której stronie wyląduje dokument, decydują:

1. **Kategoria dokumentu** — `structureBoost` dostają wyłącznie typy płatnicze. **W pełni rozpoznana umowa/list/pismo (typeScore=1,0) z issuer+date maksuje na 0,835 i nie auto-aplikuje NIGDY**, choćby nazwa była idealna. Identyczna faktura → 0,865 → auto.
2. **Liczba encji** — dorzucenie `amount` (0,03) albo `number` (0,035) przepycha przez próg.

Czyli 0,85 bramkuje „czy to dokument płatniczy z ≥3 mocnymi encjami", a nie „czy jestem pewien nazwy". **Zasada 3 (próg zapisu ≠ próg wyświetlania) jest na tym sygnale niewykonalna** — nie ma gładkiego górnego ogona, w który można podnieść poprzeczkę; przesuwanie progu tylko przełącza dyskretne punkty kraty kodujące kategorię i liczbę encji.

### Rekomendacja dla Slice 5 (do decyzji przed implementacją)

Nie udawać, że `MIN_AUTO_APPLY_CONFIDENCE` to kalibrowana pewność. Trzy drogi:

- **(A) — rekomendowana — jawna, czytelna reguła zamiast progu.** Auto-apply nazwy, gdy: `analysisType != OTHER` **i** wygenerowano nazwę różną od baseline **i** jest issuer **i** (date **lub** number). To oddaje to, co 0,85 i tak aproksymuje, ale bez ukrytego biasu na typy płatnicze i bez fikcji „confidence 0,85". `learnedTitleProposal` nadal omija regułę (zasada 5). Stała zostaje jako *nazwa reguły*, nie liczba.
- **(B) — minimalna.** Zostawić próg liczbowy, ale ustawić go na `isDetected` (0,70) i **nazwać wprost w kodzie/planie, że to bramka rozpoznania, nie pewności.** Wtedy realną robotę robi koniunkcja z „hasAnalysisSummary" + `learnedTitleProposal`. Uczciwe, ale słabsze — nadal przepuszcza umowę z issuer+date (0,835 ≥ 0,70), więc trzeba sprawdzić, czy to pożądane.
- **(C) — większa praca.** Wprowadzić sygnał, który realnie się zmienia w sposób ciągły (np. margines top-2 typów, albo `semanticConfidence` z `DocumentNameGenerator`) i na nim oprzeć próg. Osobny slice.

**Rekomendacja: (A).** Adresuje bias kategorii, jest zrozumiała dla następnego czytelnika i nie obiecuje kalibracji, której scorer nie daje. Bias `structureBoost` (płatnicze +0,03) i tak trzeba trzymać z dala od decyzji auto-apply niezależnie od wybranej drogi.

> To jest decyzja produktowa (które dokumenty auto-nazywać), nie tylko inżynierska — dlatego Slice 5 nie startuje, dopóki nie zostanie potwierdzona.

---

## 20. Aneks: jak wpiąć rdzenie w ekran (mapa dla Slice 5-UI + 6)

Wszystkie funkcje, które ekran ma wywołać, już istnieją i są przetestowane (stan na 2026-07-30). Ta sekcja to mapa wiringu, nie nowy projekt. Robić z podpiętym telefonem — plik `PostScanReviewScreen.kt` (~2300 linii) jest najbardziej regresyjnym miejscem funkcji.

### 20.1 Zmienne stanu: ~9 → 3

Usunąć: `hasAutoPrefilledName`, `hasAutoPrefilledFolder`, `autoPrefilledNameValue`, `autoPrefilledFromPreSaveHeader`, `acceptedSmartFolderName`, `titleCorrectionIsExplicit`, `folderSelectionIsExplicit`, `canUndoAutoPrefill` oraz enum `PostScanSmartSuggestionState`/`smartSuggestionState` (o ile Slice 7 go nie potrzebuje — patrz §10, `preSaveHeader` zostaje na stanie sesji).

Wprowadzić (Slice 5 §7):
```kotlin
var smartNameAutoApplied   by remember(document.id) { mutableStateOf(false) }
var smartFolderAutoApplied by remember(document.id) { mutableStateOf(false) }
var smartSheetDecision     by remember(document.id) { mutableStateOf(PostScanSheetDecision.None) }
```
`smartSheetOpened` — jeśli w ogóle, to tylko telemetria, poza warunkami.

### 20.2 LaunchedEffect auto-prefill → model + polityka

Dzisiejszy efekt (liczy `fullOcrName`/`headerName` i pisze do `name`) zastąpić:
1. Zbuduj model: `postScanSmartSuggestion(baselineName = document.displayName, analysisConfidence = document.analysisConfidence, …)` (Slice 4).
2. Nazwa: `if (postScanShouldAutoApplyName(suggestion, AUTO_APPLY_ENABLED, nameIsLearnedTitle, isRecognizedType, hasIssuer, hasDateOrNumber)) { name = suggestion.name; smartNameAutoApplied = true }`.
3. Folder: `postScanAutoSelectableFolderId(suggestion, folders)?.let { selectedFolderId = it; smartFolderAutoApplied = true }` — nigdy nie tworzy.

Skąd wejścia polityki:
- `isRecognizedType` = `document.analysisType != null` (typ OTHER nie ustawia `analysisType` w praktyce — zweryfikować, ale `analysisType` jest null dla nierozpoznanych).
- `hasIssuer` = `document.analysisIssuer != null`.
- `nameIsLearnedTitle` = `suggestion.name != null && suggestion.name == document.learnedTitleProposal?.trim() && document.canAutoPrefillLearnedTitle`.
- **`hasDateOrNumber` — UWAGA (rozjazd modelu):** `DocumentDetailUiModel` ma `analysisDate`, ale **nie ma numeru dokumentu**. Scorer używa `entities.documentNumber`, lecz nie jest on wystawiony na modelu UI. Dwie opcje: (a) zasilić `hasDateOrNumber = document.analysisDate != null` i przyjąć, że numer nie uczestniczy w bramce na tej powierzchni; (b) doprowadzić `documentNumber` na `DocumentDetailUiModel` (osobna, mała robota w mapperze). Rekomendacja: (a) na start, (b) jeśli telemetria pokaże, że dokumenty z numerem bez daty za często nie auto-aplikują.

### 20.3 Rola paska: Hidden | Smart

`postScanSmartStripRole` (Slice 5 §4) zwrócić do dwóch stanów. Pasek: `onClick` całego paska **oraz** akcja tekstowa (`Ändern` gdy `smartNameAutoApplied`, inaczej `Prüfen`) → **zawsze** `showSmartSuggestionSheet = true`. Nigdy `onOpenDetailsSheet`. Usunąć `SmartAutoPrefillStrip` (jego treść = stan „zastosowane" jedynego paska) i akcję `smart_create_folder` z paska (F14).

### 20.4 Sheet: trzy decyzje (Slice 6)

`PostScanSmartSuggestionSheet` przepisać na `Übernehmen` / `Vorschlag ablehnen` / `Abbrechen`:
- `Übernehmen` → `smartSheetDecision = Confirmed` (albo `Corrected` gdy pole edytowane w sheecie); draft ← wartości z sheetu.
- `Vorschlag ablehnen` → `smartSheetDecision = Rejected`; zastosuj `postScanRejectSuggestionPatch(baselineName, baselineFolderId)` (do dodania, Slice 6 §3) **oraz** `onIgnoreSmartSuggestion(rawSuggestedFolderName, learnedTitleProposal ?: smartCardSuggestedName)` (kontrakt ze Slice 2, oba klucze).
- `Abbrechen` → `smartSheetDecision` pozostaje `None`; nic więcej.
Dostępność: IME `Done` tylko chowa klawiaturę (nie robi `Übernehmen`); powrót fokusu na pasek po zamknięciu; font scale 2.0 układa trzy akcje pionowo (jest `BeamUi.adaptivePolicyFor`). Szczegóły §9.

### 20.5 Zapis: policz outcomy i przekaż je

W `saveReview` zamiast `smartNameApplied`/`acceptedSmartFolderName` policzyć:
```kotlin
val nameOutcome = postScanFieldOutcome(
    hadVisibleSuggestion = suggestion.name != null,
    autoApplied = smartNameAutoApplied,
    sheetDecision = smartSheetDecision,
    draftMatchesSuggestion = name.trim() == suggestion.name?.trim()
)
// analogicznie folderOutcome (draftMatches = selectedFolderId odpowiada auto-wybranemu)
onSave(name.trim(), selectedFolderId, requiresSignature, signNow,
       recordTitleCorrection = false,          // legacy, zostawić do usunięcia
       smartNameApplied = false, acceptedSmartFolderName = null, proposedFolderName = …,
       visibleSuggestedName = suggestion.name,
       nameOutcome = nameOutcome, folderOutcome = folderOutcome)
```
VM już ma gałąź outcome-driven (Slice 3) — przekazanie outcome'ów ≠ NONE ją uruchamia i wyłącza legacy.

### 20.6 Sprzątanie po przełączeniu

Gdy ekran przekazuje outcomy, usunąć z `SavePostScanReview` pola `smartNameApplied`/`acceptedSmartFolderName`/`recordTitleCorrection` i legacy gałąź w `savePostScanReview` (VM), oraz martwe helpery (`postScanSmartNameApplied`, `postScanSmartFolderNameToPersist`, `postScanUndoPatch` jeśli sheet przejął reject). Zaktualizować testy z §13.

> **Regresja do pilnowania (Slice 5 §7):** każda nowa flaga w ekranie musi mieć wiersz w tabeli `postScanFieldOutcome` albo być czystą telemetrią. Jeśli nie — logika należy do warstwy czystych funkcji, nie do stanu Compose.
