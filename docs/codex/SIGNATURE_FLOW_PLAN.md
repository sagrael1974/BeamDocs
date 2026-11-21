# Flow podpisywania dokumentów — plan wdrożenia poprawek

**Closed — not part of the default read path.** Slices S0-S10 done (table in section 0). Current rules live in the owner documents (`docs/README.md`).

Status: **slice'y S0-S10 wdrożone** (stan w tabeli §0). Punkt wejścia: §0.
Branch bazowy: `codex/document-viewer-flow`
Data ustaleń: 2026-08-02
Podstawa: audyt kodu ścieżki `Settings › Meine Unterschrift` → `Dokument signieren` → `Signierte Kopie speichern`

---

## 0. Start tutaj

Ten dokument opisuje naprawę jednego przepływu, w którym **feature nie robi tego, co deklaruje jego tytuł**: „Dokument signieren" pozwala podpisać wyłącznie stronę 1, a produkowana kopia jest rasteryzowana (traci warstwę tekstową).

Kolejność jest **istotna** — slice'y 1–4 są zależne i muszą iść w tej kolejności. Slice 5 jest największy i wymaga decyzji produktowej (§D1) **przed** startem. Slice'y 7–10 są niezależne i można je wpleść równolegle.

| Slice | Zakres | Rozmiar | Zależy od | Stan |
|---|---|---|---|---|
| S0 | Pomiary bazowe + testy charakteryzujące | S | — | ✅ pomiary w §M (n=3, przyjęte jako wystarczające); testy charakteryzujące pominięte świadomie |
| S1 | Bramka limitu stron na wejściu | S | S0 | ✅ |
| S2 | Wybór strony (`pageIndex`) | **L** | S1 | ✅ (Approach B — bez PdfPageRepository, patrz nota w §Slice 2) |
| S3 | OCR pola podpisu: asynchronicznie + właściwy zakres stron | M | S2 | ✅ |
| S4 | Rozdzielenie podpisu jednorazowego od zapisanego | M | — | ✅ (segmented control i usunięcie martwych stringów przełożone do S10 — patrz nota w §Slice 4) |
| **S4a** | **Podpis rysowany odręcznie (nowy feature)** | **L** | S4 | ✅ (dialog zamiast trasy nav; wejście z ekranu podpisu; wejście z Ustawień odłożone — nota w §Slice 4a) |
| S5 | Nakładka bez rasteryzacji całego PDF | **XL** | S2, D1 | ✅ overlay (pdfbox) domyślny + raster fallback; rotacja 0/90/180/270 + CropBox; warstwa tekstowa zachowana (test instrumentalny); release/ProGuard/downscale zrobione. Opcjonalny trim cmap CJK odłożony (nota w §Slice 5) |
| S6 | Podpis w szyfrowanym magazynie | M | S4 | ✅ szyfrowanie at-rest (koperta v2), secure-delete, migracja legacy, konsumenci przez repo; 4 testy instrumentalne. Divergencja: cipher wstrzyknięty do repo zamiast API na SecureDocumentStore (nota w §Slice 6) |
| S7 | Pełnoekranowy podgląd, gesty transformacji | **L** | S2 | ✅ Increment A+B+C zrobione i zatwierdzone dotykowo (A: dokument w karcie na `weight(1f)` jak viewer, licznik-pill prawy-górny, kontrolki w `BottomSheetScaffold` zwijanym po wybraniu podpisu; commit `44e2d09c`. B: pinch/pan na podpisie przez `detectTransformGestures`, narożniki jako realne uchwyty skalowania, usunięty suwak rozmiaru, `SignatureScalePolicy` z testem JVM. C: dokument statyczny, interaktywny tylko podpis — drag przesuwa, pinch/narożniki skalują; **zoom dokumentu + nudge wycofane na życzenie użytkownika** po QA dotykowym, patrz nota niżej) |
| S8 | Dostępność pozycjonowania + naprawa strefy dotyku | M | S7 | ✅ A (fix clampu #9, semantyka + 6 custom actions #10) + B (kompaktowy pasek precyzyjny nad panelem, potwierdzony dotykowo) + C (helper text pod nieaktywnym CTA; audyt kontrastu). Nota niżej |
| S9 | Wydajność `cleanSignature` + progres/anulowanie zapisu | M | — | ✅ A (perf pikseli) + B1 (ekran podpisu: spinner importu + anulowanie zapisu, potwierdzone wideo) + B2 (spinner importu w Ustawieniach). Procenty `onProgress` świadomie pominięte (nota). Test regresyjny bit-w-bit odłożony (brak Robolectrica) |
| S10 | Porządki: spójność UI, martwy kod, stringi | S | S4, S7 | ✅ Bezpieczne usunięcia zrobione (Sparkle→Signature, martwy `signature_size` ×8, nieużyty `val palette`, 4 importy `MySignatureSection`). Unifikacja komponentu źródła + ujednolicenie słownictwa świadomie pominięte (decyzja Rafaela 2026-08-03: różne zadania/subiektywne, niski zysk). Nota niżej |

**Decyzje do potwierdzenia przed startem:** §D1 (biblioteka PDF), §D2 (liczba slotów podpisu), §D3 (limit 30 stron).

---

## 1. Diagnoza — skrót z odsyłaczami

Pełne uzasadnienie w rozmowie audytowej; tu tylko kotwice w kodzie.

| # | Ustalenie | Kotwica |
|---|---|---|
| 1 | Renderowana i podpisywana jest tylko strona 0; `SignaturePlacement.pageIndex` to **martwe pole** — walidowane przy zapisie, nigdy nie ustawiane | `PdfSigningRepository.kt:55`, `SignaturePlacement.kt:4`, `PdfSigningRepository.kt:140` |
| 2 | OCR pola podpisu skanuje wyłącznie stronę 1 i blokuje `isLoading` | `LoadSigningSessionUseCase.kt:22-23` |
| 3 | Podgląd bramkuje `isWithinPageLimit` (150), zapis `isWithinSigningPageLimit` (30) → ślepy zaułek po całej pracy | `PdfSigningRepository.kt:54` vs `:137`, `PdfProcessingPolicy.kt:6,8` |
| 4 | `createSignedCopy` rasteryzuje **każdą** stronę do bitmapy i przerysowuje do nowego `PdfDocument` — ginie tekst, linki, zakładki, formularze; jakość ścięta do 1600 px / 4 MP | `PdfSigningRepository.kt:149-171` |
| 5 | Wybór podpisu w ekranie podpisywania nadpisuje `default_signature.png` — jeden globalny slot, brak ostrzeżenia i undo | `SelectSigningSignatureUseCase.kt:15-16`, `SignatureRepository.kt:47-48,97` |
| 6 | Podpis leży jako **niezaszyfrowany** PNG w `filesDir/signatures/`, kasowany zwykłym `File.delete()`, podczas gdy dokumenty idą przez `SecureDocumentStore` | `SignatureRepository.kt:44-48,88-93` |
| 7 | `SignatureEditCorners` rysuje uchwyty skalowania, ale `pointerInput` obsługuje tylko `detectDragGestures` — afordancja bez funkcji | `SignDocumentScreen.kt:680-683,713` |
| 8 | Podgląd ma stałe `postScanHeight = 252.dp`; A4 → ~178 dp szerokości → 1 dp ≈ 1,2 mm papieru. Brak zoomu i nudge | `SignDocumentScreen.kt:294`, `BeamUi.kt:748` |
| 9 | Strefa dotyku `sizeIn(min 48.dp)` rozjeżdża się z clampem liczonym na `signatureWidth/Height` | `SignDocumentScreen.kt:679,691-694` |
| 10 | Draggable Box: `contentDescription = null`, brak semantyki, brak alternatywy dla gestu ciągnięcia (WCAG 2.2 SC 2.5.7) | `SignDocumentScreen.kt:676-719` |
| 11 | `cleanSignature` + `trimLightMargins` — dwa pełne przebiegi `getPixel`/`setPixel` (do ~6,5 mln wywołań JNI), bez wskaźnika ładowania w UI | `SignatureRepository.kt:167,211` |
| 12 | Zapis nie ma progresu ani anulowania, choć `ensureActive()` w pętli już jest | `PdfSigningRepository.kt:150`, `SignDocumentScreen.kt:424` |

**Luka funkcjonalna (nie defekt, ale największa bariera wejścia):** jedyne źródła podpisu to skan i zdjęcie — oba zakładają, że użytkownik **już ma podpis na papierze** i może go sfotografować. Brak rysowania odręcznego. Adresuje to S4a.

**Obalone w trakcie audytu (nie naprawiać):** podejrzenie, że podpis wkleja się z białym prostokątem. `cleanSignature()` produkuje kanał alfa (`SignatureRepository.kt:161-186`); biały kafel w ustawieniach to celowy `SurfaceLight`.

---

## 2. Zasady prowadzenia prac

1. **Jeden slice = jeden commit** (lub seria, ale zamknięta i zielona). Slice bez testów nie jest zamknięty.
2. **Granice modułów.** `:data:signatures` ma test strażniczy `DataSignaturesModuleBoundaryTest` — zakaz importów z `documents.ui.`, `scanner.`, `settings.`, `signatures.ui.`, `core.di.`, `core.navigation.`. Każdy nowy import w tym module sprawdź przed commitem.
3. **Warstwy.** Logika decyzyjna (limity, zakres OCR, polityka rozmiaru podpisu) trafia do obiektów policy testowalnych bez Compose i bez Androida — wzorem `PdfProcessingPolicy` i `PostScanPreviewRenderPolicy`. Nie zaszywać progów w composable'ach.
4. **Zastane czerwone testy.** Przed startem uruchom pełny build na czystym drzewie i zapisz listę czerwonych testów — wg `POSTSCAN_SMART_REVIEW_PLAN.md` istnieją zastane failure'y (`PrivacyLoggingStaticTest`, `ReleaseBillingBoundaryTest`, `ColorMigrationGuardTest`, `DocumentAnalyzerTest`, `DocumentIntelligenceBenchmarkTest`). Nie ścigaj cudzych.
5. **Weryfikacja na urządzeniu** jest wymagana dla S2, S5, S7, S9. Emulator nie oddaje kosztu rasteryzacji ani precyzji dotyku.
6. **Prywatność.** Żaden nowy log nie może nieść nazwy pliku, ścieżki ani treści. Wyłącznie `PrivacyLogger` + `SafeErrorCode`.

---

## Slice 0 — pomiary bazowe i testy charakteryzujące

**Po co:** bez liczb przed zmianą nie da się obronić S5 ani S9, a bez testów charakteryzujących refaktor S2 jest ślepy.

**Zakres**

1. Zestaw dokumentów testowych (do `qa/signatures/`, nie do repo jeśli zawierają dane — użyj wygenerowanych):
   - `native_2p.pdf` — natywny PDF z warstwą tekstową, 2 strony
   - `native_28p.pdf` — natywny, 28 stron (tuż pod limitem)
   - `native_45p.pdf` — natywny, 45 stron (między limitem podglądu a podpisu)
   - `scan_5p.pdf` — skan (same obrazy), 5 stron
   - `scan_signature_line.pdf` — skan z widoczną linią „Podpis / Unterschrift" na ostatniej stronie
2. Pomiar na urządzeniu (10× p50 na wariant, zimny start):
   - `sign.enter` → `sign.preview_ready` (czas do pierwszego pikseli podglądu)
   - `sign.ocr_done` (osobno, żeby zobaczyć ile z tego to OCR)
   - `sign.save_start` → `sign.save_done` dla 2 / 5 / 28 stron
   - rozmiar pliku wejściowego vs wyjściowego, dla natywnego i skanu
   - czas `saveSignatureFromImage` dla zdjęcia 12 Mpx
3. Testy charakteryzujące (utrwalają **obecne** zachowanie, żeby refaktor je złamał świadomie):
   - `SaveSignedCopyUseCaseTest` — rozszerzyć o przypadek `TooManyPages` i `InvalidPlacement`
   - nowy `SignaturePlacementMappingTest` — procentowe `x/y/width` mapują się identycznie na podgląd i na wyjście przy różnych rozmiarach renderu

**Kryteria akceptacji:** tabela pomiarów wklejona do §M tego dokumentu; testy zielone.

**Wynik:** liczba wejściowa dla decyzji D1 (czy degradacja jakości i rozmiaru jest na tyle duża, że uzasadnia nową zależność).

---

## Slice 1 — bramka limitu stron na wejściu

**Stan: ✅ zrobione (2026-08-02).** Commit na `codex/document-viewer-flow`. Testy zielone
(`SigningEntryPolicyTest`, `LoadSigningSessionUseCaseTest`), żaden wcześniej zielony test nie spadł.

**Co faktycznie zrobiono — i czym różni się od planu:**

- **Bramka liczona z metadanych dokumentu, przed renderem.** Zamiast polegać wyłącznie
  na progu w `renderFirstPage`, decyzja idzie do nowego, czystego obiektu
  `SigningEntryPolicy.evaluate(pageCount, fileSizeBytes)` (feature/signatures, bez Compose
  i bez Androida, wzorem `PdfProcessingPolicy`). `LoadSigningSessionUseCase` czyta
  `DocumentItem.pageCount` / `fileSizeBytes` i przy przekroczeniu limitu zwraca powód
  **bez wywoływania renderu** — dokument ponad limit nigdy nie dociera do rasteryzacji.
  `renderFirstPage` dodatkowo przełączony z `isWithinPageLimit` na `isWithinSigningPageLimit`
  (defense-in-depth dla ścieżek, które ominą policy).
- **`SigningUnavailableReason`** (`TooManyPages(actual, limit)`, `TooLarge`, `Unreadable`)
  w `domain/signatures` (czysty Kotlin). Policy w `feature/signatures`, bo `domain/signatures`
  nie widzi progów z `core/storage`. `LoadSigningSessionResult.previewUnavailable: Boolean`
  → `unavailableReason: SigningUnavailableReason?`; analogicznie `SignDocumentUiState`.
- **UI: osobna gałąź ekranu, nie karta w podglądzie.** `SigningUnavailableContent`
  renderuje się zamiast `SignContent` (równolegle do `isLoading` / `errorMessage`), więc
  panel źródła podpisu i dolne CTA „Zapisz" **w ogóle się nie komponują** — realizuje
  „bez wyszarzonego CTA na dole". Komunikat `TooManyPages` podaje realną liczbę stron
  i limit; jedyna akcja to „Wróć" (reużyty `R.string.back`).
- **Stringi:** 4 nowe (`signature_unavailable_too_many_pages_title/body`,
  `signature_unavailable_too_large_title/body`) w 8 plikach (default + 7 języków).
  Przy okazji uzupełniono brakujące `signature_preview_unavailable_title/body`
  w es/fr/it/nl/pt (były tylko w en/de/pl, a używa ich gałąź `Unreadable`).
- **Testy:** oprócz wymaganego `LoadSigningSessionUseCaseTest` dodano `SigningEntryPolicyTest`.
  W `feature/signatures/build.gradle.kts` włączono `unitTests.isReturnDefaultValues = true`
  (w repo nie ma Robolectric) — ścieżka sukcesu dekoduje bitmapę, stub Androida zwraca
  `null` zamiast rzucać. Zmiana wyłącznie testowa.

**Otwarte (nie ruszane, zgodnie z §2):** limit 30 stron pozostaje (§D3 do S5).

**Problem:** #3. Użytkownik ustawia podpis na dokumencie 45-stronicowym i dowiaduje się o odrzuceniu po 20 sekundach rasteryzacji.

**Zmiany**

- `PdfSigningRepository.renderFirstPage` (i jego następca z S2): bramkować `isWithinSigningPageLimit`, nie `isWithinPageLimit`. Ten sam próg co zapis.
- `LoadSigningSessionResult` — rozszerzyć `previewUnavailable: Boolean` do sealed `SigningUnavailableReason { TooManyPages(actual, limit), TooLarge, Unreadable }`. Boolean nie unosi komunikatu, który ma sens.
- `SignDocumentUiState.previewUnavailable` → `unavailableReason: SigningUnavailableReason?`.
- `SignDocumentScreen` — karta w `DocumentPreview` dostaje komunikat per powód; przy `TooManyPages` pokazuje realną liczbę stron i limit, oraz jedyną sensowną akcję wyjścia (wróć). Bez wyszarzonego CTA na dole, który nic nie tłumaczy.
- Nowe stringi w `core/ui` + 7 tłumaczeń (`de, pl, es, fr, it, nl, pt`).

**Testy:** `LoadSigningSessionUseCaseTest` (nowy) — 45 stron → `TooManyPages(45, 30)`; 28 stron → sukces; plik > 50 MB → `TooLarge`.

**Kryteria akceptacji:** dokument ponad limit nigdy nie dociera do ekranu z aktywnym podglądem; komunikat podaje liczbę stron i limit.

**Uwaga:** to jest też miejsce na decyzję §D3 — czy 30 stron to właściwy limit, skoro po S5 rasteryzacja znika i koszt przestaje rosnąć z liczbą stron.

---

## Slice 2 — wybór strony

**Stan: ✅ zrobione (2026-08-02), Approach B.** Zweryfikowane na urządzeniu (A065).
Testy zielone, żaden wcześniej zielony test nie spadł.

**Rozbieżność z planem (świadoma, uzgodniona):** plan mówił „przejdź na `PdfPageRepository`",
ale po S1 przesłanka odpadła i wybrano lżejszą drogę:

- **Nie wpięto `PdfPageRepository`.** Sparametryzowano istniejący renderer:
  `renderFirstPage` → `renderPage(pdfPath, pageIndex, targetWidth)` (bounds-check strony).
  Powód: `PdfPageRepository` trzyma jedną sesję współdzieloną z viewerem i recyklinguje
  bitmapy — pager podpisu mógłby trzymać zrecyklowaną; do tego domenowy interfejs jest
  Android-free (`SignaturePagePreview` = PNG bytes), więc integracja wymuszała round-trip
  PNG. Żaden z tych kosztów nie jest potrzebny do kryteriów S2.
- **Brak `openSigningSession`.** S1 przeniósł walidację do `SigningEntryPolicy` na metadanych,
  a `pageCount` jest w `DocumentItem` — osobna sesja tylko po liczbę stron była redundantna.
- **Bitmapa strony usunięta ze stanu** (`SignDocumentUiState.pagePreview` znika). Strona jest
  renderowana per-index w composable przez `produceState` (nowy `RenderSigningPageUseCase`) —
  realizuje postulat pamięciowy planu inaczej: memory-safe z natury (jedna strona naraz,
  brak cache trzymającego 5 bitmap).
- **`placementByPage: Map<Int, SignaturePlacement>` + `currentPageIndex`** w stanie i w
  `SavedStateHandle` (`SignaturePlacement : Serializable`). `SignaturePlacement.pageIndex`
  przestaje być martwe — ustawiane przy każdej zmianie strony. Przeżywa rotację (ViewModel)
  **i** process death (SavedStateHandle) — zweryfikowane `adb am kill` + powrót z recents.
- **Domyślna strona = ostatnia** dla dokumentów wielostronicowych.
- **Pager (`HorizontalPager`) + licznik „Strona X / Y".** Licznik sterowany
  `pagerState.currentPage` (natychmiastowy), a stan podpisywanej strony `pagerState.settledPage`
  (stabilny). Pułapkę z [[viewer-pager-restore-sync]] (settledPage kontra restore) rozwiązano
  inaczej niż w viewerze: pager tworzony **po** load z `initialPage = przywrócona/domyślna
  strona`, więc nie potrzeba synchronizacji VM→pager (scroll-request).
- **`InvalidPlacement`** dostał własny komunikat (`signature_error_invalid_page`, 8 języków)
  zamiast wspólnego `signature_error_save`.

**Weryfikacja na urządzeniu (A065, wymagana dla S2):** native_28p — domyślnie strona 28/28;
przewijanie płynne (render per-strona ~100 ms), licznik natychmiastowy; podpis ustawiony na
stronie 14 trafił **wyłącznie** na stronę 14; rotacja i process death (nowy PID po `am kill`,
powrót z recents) zachowały stronę i pozycję; zero crashy.

**Testy:** `LoadSigningSessionUseCaseTest` (domyślna strona = ostatnia/0, render właściwego
indeksu), `SignDocumentViewModelTest` (zmiana strony zachowuje placement per strona; restore
z `SavedStateHandle`; zapis podpisuje bieżącą stronę).

**Problem:** #1, #2. To jest slice, który zamienia demo w produkt.

**Kluczowa decyzja techniczna: nie budować drugiego renderera.** `core/storage` ma już `PdfPageRepository` z sesją, cache LRU 5 stron, `prefetchAdjacent`, priorytetami renderu i obsługą `onTrimMemory` (`PdfPageRepository.kt:31-81`). Podpisywanie ma dziś własną, uboższą kopię tej logiki. Przechodzimy na wspólną.

**Zmiany — domena**

```kotlin
interface PdfSigningRepository {
    suspend fun openSigningSession(pdfPath: String): SigningSessionResult   // pageCount + walidacja
    suspend fun renderPage(pdfPath: String, pageIndex: Int, targetWidth: Int): SignaturePagePreview?
    suspend fun findSignatureField(pagePreview: SignaturePagePreview): SignatureFieldSuggestion?
    suspend fun createSignedCopy(document: DocumentItem, signaturePath: String, placement: SignaturePlacement): SignedPdfOutcome
}
```

`renderFirstPage` znika. `SigningSessionResult` niesie `pageCount` i powód niedostępności z S1.

**Zmiany — data**

- `PdfSigningRepository` (impl) deleguje render do `PdfPageRepository` zamiast otwierać własny `PdfRenderer`. Zachować `ReadablePdfPurpose.SIGNING`.
- Uwaga na cykl zależności: `:data:signatures` → `:core:storage` jest dozwolone (już importuje `SecureDocumentStore`, `PdfProcessingPolicy`).

**Zmiany — UI/stan**

- `SignDocumentUiState`: dodaj `pageCount: Int`, `currentPageIndex: Int`, `placementByPage: Map<Int, SignaturePlacement>` (docelowo pozwoli na wiele podpisów — patrz §D2; na razie mapa z jednym wpisem, ale struktura gotowa).
- `SignaturePlacement.pageIndex` przestaje być martwe — ustawiane przy każdej zmianie strony.
- Podgląd: `HorizontalPager` po stronach. Wskaźnik „Strona 4 / 12" nad podglądem.
- **Domyślna strona = ostatnia**, jeśli dokument ma > 1 stronę i OCR (S3) nie wskaże inaczej. To jest zachowanie zgodne z tym, jak podpisuje się umowy. Do potwierdzenia produktowego, ale rekomendacja jednoznaczna.
- Prefetch sąsiednich stron przez `prefetchAdjacent`.

**Zmiany — zapis**

- `createSignedCopy` już waliduje `placement.pageIndex` — teraz walidacja przestaje być teoretyczna. `InvalidPlacement` musi mieć własny, sensowny komunikat zamiast wspólnego `signature_error_save`.

**Ryzyka**

- Pamięć: pager + bitmapy stron. `PdfPageRepository` ma cache 5 stron i `onTrimMemory`, ale `SignDocumentUiState` trzyma dziś `Bitmap` bezpośrednio w `StateFlow`. Przy pagerze to musi przestać być pole stanu — bitmapa strony należy do warstwy renderu, nie do stanu ekranu. Przeprojektować na `pageBitmap` pobierane per-strona w composable przez `produceState`, ze stanem trzymającym tylko `pageIndex`.
- Process death: `placementByPage` i `currentPageIndex` **muszą** trafić do `SavedStateHandle` (są serializowalne — same liczby). Dziś pozycja podpisu przepada bez śladu.

**Testy**

- `LoadSigningSessionUseCaseTest` — domyślna strona = ostatnia dla >1 strony, = 0 dla 1 strony.
- `SignDocumentViewModelTest` (nowy) — zmiana strony zachowuje placement poprzedniej; `pageIndex` w zapisanym placement zgadza się z widoczną stroną; restore z `SavedStateHandle` odtwarza stronę i pozycję.
- `SaveSignedCopyUseCaseTest` — podpis na stronie 12 z 20 trafia na stronę 12 (asercja na przekazanym `placement`).

**Weryfikacja na urządzeniu:** 28-stronicowy PDF, podpis na ostatniej stronie, sprawdzenie wynikowego pliku; przewijanie pagera bez zacięć; rotacja ekranu i powrót z tła zachowują stronę i pozycję.

**Kryteria akceptacji:** można podpisać dowolną stronę dokumentu w limicie; pozycja i strona przeżywają rotację i process death.

---

## Slice 3 — OCR pola podpisu: asynchronicznie i we właściwym zakresie

**Stan: ✅ zrobione (2026-08-02).** Testy zielone, żaden wcześniej zielony test nie spadł.

**Co zrobiono:**

- **OCR wyjęty ze ścieżki load.** `LoadSigningSessionUseCase` już nie woła `findSignatureField` —
  renderuje domyślną (ostatnią) stronę tylko po to, by sprawdzić czytelność (`Unreadable`).
  `preview_ready` = sam render (~100 ms) zamiast ~500 ms z OCR (por. §M / S0). Nowy
  `DetectSignatureFieldUseCase` odpalany z ViewModelu **po** ustawieniu stanu, na osobnym `launch`
  (flaga `detectionStarted` — jeden przebieg na sesję, przeżywa rotację).
- **`SignatureFieldScanPolicy`** (testowalna, bez Androida): `pageCount ≤ 3` → wszystkie strony,
  `> 3` → ostatnie 3, kolejność last-first, twardy budżet 3 strony.
- **`SignatureFieldSuggestion` + `pageIndex`.** `DetectSignatureFieldUseCase` renderuje i OCRuje
  strony z policy, zwraca pierwszy trafiony wynik otagowany stroną.
- **Słowa kluczowe wyjęte do `SignatureFieldKeywords`** (domain, czysty Kotlin, testowalny) i
  rozszerzone na 7 języków (m.in. `firma, handtekening, assinatura, unterzeichnet, sygnatura,
  miejscowość i data, signé, firmato, ondertekend`).
- **Nie kradnie kontroli.** Jeśli użytkownik **nie ruszył** podpisu → auto-skok na wskazaną stronę
  (VM→pager `scrollToPage` + `animateScrollToPage`, ustawienie pozycji, `foundSignatureField=true`).
  Jeśli **ruszył** (flaga `userMovedSignature`, persystowana w `SavedStateHandle`) → nieinwazyjny
  przycisk „Przejdź do znalezionego pola" (`signature_go_to_found_field`, 8 języków). Flaga
  ustawiana przy każdej ręcznej zmianie (drag/slider).
- **VM→pager scroll-request wprowadzony tutaj** (w S2 świadomie pominięty jako niepotrzebny) —
  bo dopiero teraz jest realny programowy skok na stronę. Wzorzec jak w viewerze
  ([[viewer-pager-restore-sync]]), ale lżejszy (`Channel<Int>` → `animateScrollToPage`).

**Testy:** `SignatureFieldScanPolicyTest` (kolejność i budżet dla 1/3/4/30 stron);
`SignDocumentViewModelTest` (auto-skok gdy użytkownik nie ruszył; brak nadpisania + opt-in gdy ruszył).

**Problem:** #2. Dziś OCR jest w ścieżce blokującej i szuka na stronie, na której pola podpisu zwykle nie ma.

**Zmiany**

- `LoadSigningSessionUseCase` przestaje wołać `findSignatureField`. Zwraca sesję natychmiast po renderze pierwszej widocznej strony.
- Nowy `DetectSignatureFieldUseCase` odpalany z ViewModelu **po** ustawieniu stanu, na osobnym `launch`.
- Zakres skanowania: nowa policy `SignatureFieldScanPolicy` (testowalna bez Androida):
  - dla `pageCount ≤ 3` — wszystkie strony
  - dla `pageCount > 3` — ostatnie 3 strony, w kolejności od ostatniej
  - twardy budżet: maks. 3 strony na sesję (koszt ML Kit)
- Wynik: `SignatureFieldSuggestion` rozszerzone o `pageIndex`.
- Gdy sugestia przyjdzie: jeśli użytkownik **nie ruszył** jeszcze podpisu, przeskocz na wskazaną stronę i ustaw pozycję z animacją + komunikat `signature_field_found`. Jeśli już ruszył — nie ruszaj mu nic, pokaż nieinwazyjną akcję „Przejdź do znalezionego pola".
- Słowa kluczowe: obecna lista (`signature, signed by, podpis, data i podpis, unterschrift`) jest niepełna wobec 7 obsługiwanych języków. Uzupełnić o `firma, signature, handtekening, assinatura, unterzeichnet, sygnatura, miejscowość i data`. Lista do osobnego pliku z policy, nie inline w repozytorium data.

**Testy:** `SignatureFieldScanPolicyTest` — kolejność i budżet stron dla 1/3/4/30 stron. `SignDocumentViewModelTest` — sugestia po ręcznej zmianie pozycji nie nadpisuje wyboru użytkownika.

**Kryteria akceptacji:** podgląd pojawia się bez czekania na OCR; sugestia dojeżdża później i nie kradnie kontroli.

---

## Slice 4 — rozdzielenie podpisu jednorazowego od zapisanego

**Problem:** #5. „Neu scannen" w ekranie podpisywania trwale kasuje podpis z ustawień. Bez ostrzeżenia, bez undo, przy jednoczesnym dialogu potwierdzenia dla tej samej operacji w ustawieniach.

**Zmiany — kontrakt repozytorium**

```kotlin
interface SavedSignatureRepository {
    val savedSignatureFlow: Flow<SignatureItem?>
    suspend fun getDefaultSignature(): SignatureItem?
    suspend fun saveAsDefault(source: SignatureSource): SignatureItem?     // jawny zapis
    suspend fun prepareTransient(source: SignatureSource): SignatureItem?  // katalog tymczasowy
    suspend fun promoteToDefault(transient: SignatureItem): SignatureItem?
    suspend fun deleteDefaultSignature()
    suspend fun clearTransient()
}
```

- Podpis jednorazowy trafia do `cacheDir/signatures-transient/`, czyszczony przy wyjściu z ekranu i przy starcie aplikacji.
- `SelectSigningSignatureUseCase` domyślnie woła `prepareTransient` — **nigdy** nie nadpisuje domyślnego bez jawnej intencji.
- Po udanym zapisie kopii, jeśli użyto podpisu jednorazowego, `SignedCopyReadyDialog` dostaje trzecią opcję: „Zapisz ten podpis na przyszłość" → `promoteToDefault`. To jest moment, w którym użytkownik ma kontekst, żeby podjąć tę decyzję.
- Jeśli §D2 rozstrzygnie na wiele slotów, `saveAsDefault` staje się `save(name)` a `default_signature.png` migruje do katalogu z indeksem. Struktura wyżej to przewiduje.

**Zmiany — UI**

- Panel źródła podpisu: `BeamQuickActions` → **segmented control** źródła (`Zapisany | Skanuj | Zdjęcie`) zamiast trzech przycisków o różnej wadze. „Gespeicherte nutzen" przestaje być przyciskiem-CTA dla stanu, który już zachodzi.
- Etykiety ujednolicone między ustawieniami a podpisywaniem (dziś `scan_signature` vs `change_signature_scan` — dwa stringi na tę samą czynność).

**Testy:** `SelectSigningSignatureUseCaseTest` (nowy) — wybór zdjęcia w sesji podpisywania **nie** zmienia `getDefaultSignature()`; `promoteToDefault` zmienia; `clearTransient` czyści katalog.

**Kryteria akceptacji:** żadna ścieżka w ekranie podpisywania nie modyfikuje zapisanego podpisu bez jawnej akcji użytkownika.

### Nota implementacyjna S4 (zrobione)

Kontrakt zgodny z planem: `SavedSignatureRepository` ma `saveAsDefault/prepareTransient/promoteToDefault/clearTransient` + domenowy `SignatureSource {Image|Pdf}` (w `core/platform`, bo owija `OperationalUri`; `domain/signatures` zostaje czystym JVM). Transient trafia do `cacheDir/signatures-transient/transient_signature.png` — pojedynczy, nadpisywany plik.

Rozbieżności i decyzje projektowe:

* **Kto stempluje który podpis.** `SaveSignedCopyUseCase` NIE czyta już domyślnego podpisu z repo — dostaje `signaturePath` z UI state (jawny „aktywny podpis": transient jeśli był skan/zdjęcie w tej sesji, inaczej domyślny). Usunięto z niego zależność `SavedSignatureRepository`. To celowe: sygnatura do ostemplowania jest wyborem ekranu, nie ukrytym stanem repo. VM trzyma `signaturePath` + `signatureIsTransient`, a prywatnie `activeTransient` do promocji.
* **Czyszczenie transientu „przy wyjściu z ekranu"** zrealizowane jako **wejście na ekran (`VM.load`) + start aplikacji (`ScannerApp.onCreate`)** zamiast hooka na wyjściu. Powód: `onCleared` nie ma bezpiecznego scope'u na suspend I/O, a plik jest pojedynczy i nadpisywany. Efekt równoważny: żaden transient nie przeżywa restartu appki ani ponownego wejścia w podpisywanie. Jeśli kiedyś potrzebny twardy clear dokładnie na wyjściu — dodać w `SignDocumentRoute` przez app-scoped scope.
* **Segmented control (`Zapisany | Skanuj | Zdjęcie`) przełożony do S10.** Kryterium akceptacji jest funkcjonalne (brak cichej mutacji), a przebudowa panelu na segmented control to kosmetyka wymagająca weryfikacji wizualnej (której S4 nie wymaga). Zrobione tu tylko ujednolicenie etykiet: panel podpisu używa stałych `scan_signature`/`pick_signature` zamiast wariantów `change_signature_scan/photo`. Martwe stringi `change_signature_scan/photo` zostawione do usunięcia w S10 (martwy kod/stringi).
* **Nowa opcja w `SignedCopyReadyDialog`:** „Zapisz ten podpis na przyszłość" (`signature_save_for_future`, +7 tłumaczeń) pojawia się tylko gdy podpis był transientem (`canPromoteSignature`) i chowa się po kliknięciu. Woła `VM.promoteSignatureToDefault` → `promoteToDefault`.
* **Instrumentacja:** marker `signature_saved_from_image` (z `duration_ms`) został na ścieżce `saveAsDefault` (ustawienia) — zgodnie z §M. Transient loguje `signature_transient_prepared`, promocja `signature_promoted_to_default` (bez treści).

Testy: `SelectSigningSignatureUseCaseTest` (nowy) — routing image/pdf→`prepareTransient`, brak wywołań mutujących domyślny; `Saved`→`getDefaultSignature`. `SignDocumentViewModelTest` +2: skan w podpisywaniu trzyma transient i nie zapala `hasSavedSignature`; promocja po zapisie pisze do domyślnego. `SaveSignedCopyUseCaseTest` przerobiony na `signaturePath` (null→`SignatureMissing`). Filesystemowe zachowanie `promoteToDefault`/`clearTransient` (kopia/kasowanie plików) nie objęte unit-testem — `data:signatures` bez Robolectric, `isReturnDefaultValues=true`; weryfikacja manualna/na urządzeniu.

---

## Slice 4a — podpis rysowany odręcznie

**Status feature'a: nie istnieje.** Dziś jedyne źródła podpisu to skan (ML Kit scanner) i zdjęcie z galerii. Oba wymagają, żeby użytkownik **miał już podpis na papierze** i był w stanie go sfotografować w dobrym świetle. To jest najgorszy możliwy pierwszy kontakt z feature'em: chcę podpisać PDF-a, a aplikacja każe mi znaleźć kartkę, długopis i światło.

Rysowanie palcem/rysikiem to ścieżka „mam podpis za 8 sekund". Po wdrożeniu **staje się opcją domyślną** w pustym stanie, a skan/zdjęcie schodzą do wariantów dla użytkowników, którzy chcą wiernie odwzorować podpis z dowodu.

### Dlaczego to nie jest „mały canvas"

Naiwna implementacja (`Path` + `drawPath` + zapis bitmapy z ekranu) daje podpis, który wygląda źle i jest bezużyteczny w druku. Trzy powody, każdy do zaadresowania osobno:

1. **Rozdzielczość.** Zrzut canvasu ma rozdzielczość ekranu (~400×200 px użytecznego obszaru). Wklejony w A4 przy 240 dpi to rozmazana plama. Rozwiązanie: przechowywać **ścieżki wektorowo**, renderować do bitmapy dopiero na końcu, w rozdzielczości docelowej.
2. **Kreska o stałej grubości wygląda jak flamaster, nie jak długopis.** Prawdziwy podpis ma zmienną szerokość. Rozwiązanie: szerokość z prędkości ruchu (szybciej = cieniej) i z `pressure`/`tilt` gdy dostępne (rysik).
3. **Odrzucanie dłoni.** Na tablecie z rysikiem dłoń oparta o ekran rysuje kleksy. Rozwiązanie: gdy w zdarzeniu jest `TOOL_TYPE_STYLUS`, ignoruj `TOOL_TYPE_FINGER` do końca gestu.

### Model danych

```kotlin
// domain/signatures
data class SignatureStroke(val points: List<StrokePoint>)
data class StrokePoint(val x: Float, val y: Float, val pressure: Float, val timestampMs: Long)

data class DrawnSignature(
    val strokes: List<SignatureStroke>,   // znormalizowane 0..1 względem obszaru rysowania
    val aspectRatio: Float,
    val inkColor: SignatureInkColor       // Black | Blue
)
```

**Normalizacja do 0..1 jest kluczowa** — pozwala wyrenderować ten sam podpis w dowolnej rozdzielczości i na dowolnym rozmiarze strony. To jest ta sama decyzja, którą już podjęto dla `SignaturePlacement`, i z tego samego powodu.

**Persystencja:** zapisujemy **oba** — wektor (JSON, kilka kB) i wyrenderowany PNG. Wektor pozwala:
- przerenderować podpis w wyższej rozdzielczości dla dokumentu o dużym formacie,
- edytować istniejący podpis zamiast rysować od zera,
- zmienić kolor tuszu bez utraty jakości.

PNG jest cache'em dla podglądu. Oba idą do szyfrowanego magazynu (S6).

### Renderer

Osobna, czysta funkcja `renderDrawnSignature(signature: DrawnSignature, targetWidthPx: Int): Bitmap`:

- interpolacja punktów krzywą Béziera (kwadratową między punktami środkowymi) — surowe `lineTo` daje kanciastą kreskę na wolnym ruchu
- szerokość kreski: `baseWidth * f(velocity, pressure)`, wygładzana między punktami (skok szerokości między segmentami widać gołym okiem)
- antyaliasing włączony, tło **przezroczyste**
- trim do bounding boxa ścieżek + stały margines (analogicznie do `trimLightMargins`, ale bez analizy pikseli — granice znamy z geometrii)

**Ważne:** ścieżka rysowana **omija cały pipeline `cleanSignature()`**. Progowanie jasności, estymacja tła i usuwanie marginesów są potrzebne tylko dla skanów i zdjęć. Podpis rysowany ma już alfę i znane granice. Wpięcie go w `cleanSignature` pogorszyłoby wynik i marnowało czas.

### Ekran rysowania

```
┌─────────────────────────────┐
│ ✕  Narysuj podpis      ↺ ⟲  │  ← cofnij ostatnią kreskę / wyczyść
├─────────────────────────────┤
│                             │
│                             │  ← obszar rysowania, jak najwyższy,
│  ╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌  │    linia bazowa + znacznik ✕ przy lewej
│  ✕                          │
│                             │
├─────────────────────────────┤
│ Kolor:  ● czarny  ○ niebieski│
│ [Anuluj]        [Zapisz]    │
└─────────────────────────────┘
```

Decyzje UI:

- **Orientacja.** Podpis jest szeroki i niski; portret na telefonie daje śmiesznie ciasny pasek. Dwa warianty: (a) osobny ekran wymuszający landscape, (b) portret z szerokim obszarem i wskazówką „obróć telefon dla większego pola". Rekomendacja: **(b) z auto-obsługą obu orientacji** — wymuszanie obrotu jest agresywne, a użytkownik i tak obróci sam, gdy zobaczy, że jest ciasno. Obszar rysowania musi poprawnie przeskalować istniejące kreski przy obrocie (dzięki normalizacji 0..1 to jest darmowe).
- **Linia bazowa i znacznik ✕** — konwencja z papierowych formularzy, natychmiast czytelna, kosztuje dwie linie kodu.
- **Cofnij (per kreska), nie tylko wyczyść.** Skasowanie całości po jednej nieudanej kresce to najczęstsza frustracja w tego typu widgetach.
- **Kolor tuszu: czarny / niebieski.** W DE i PL niebieski tusz jest powszechnie preferowany na dokumentach papierowych, bo odróżnia oryginał od kopii. Domyślnie czarny.
- Brak przycisku „gotowe" dopóki nie ma ani jednej kreski; CTA nieaktywne z helper textem, nie nieme wyszarzenie (spójnie z S8).

### Wpięcie w istniejącą architekturę

- `SignatureSource` z S4 dostaje trzeci wariant: `Drawn(DrawnSignature)`. Reszta kontraktu (`prepareTransient`, `saveAsDefault`, `promoteToDefault`) działa bez zmian — to jest dokładnie ten zysk, dla którego S4 wprowadza `SignatureSource`. **Dlatego S4a zależy od S4** i nie da się jej zrobić wcześniej bez podwójnej pracy.
- Segmented control z S4 rozszerza się do `Rysuj | Zapisany | Skanuj | Zdjęcie`. Cztery opcje to granica; jeśli okaże się za dużo, `Zdjęcie` schodzi do menu przepełnienia — nie `Rysuj`.
- Pusty stan (dzisiejszy ekran „Füge deine Unterschrift hinzu"): **`Rysuj` jako akcja główna**, `Skanuj` i `Zdjęcie` jako drugorzędne. Copy do przepisania — dzisiejsze „Scanne sie oder wähle einmal ein Foto" zakłada, że podpis już istnieje na papierze.
- Ustawienia (`SignatureSettingsScreen`): to samo źródło, ten sam komponent — nie druga implementacja (S10 pilnuje, żeby nie powstał trzeci wariant tego wyboru).

### Dostępność

Rysowanie jest z natury gestem ciągnięcia i **nie ma sensownej alternatywy klawiszowej** — nie da się narysować podpisu akcjami dostępności. To jest dopuszczalne pod WCAG 2.2 SC 2.5.7 tylko dlatego, że istnieje ścieżka równoważna: skan i zdjęcie prowadzą do tego samego rezultatu bez rysowania. **To musi zostać zapisane jako świadoma decyzja**, a ekran rysowania musi mieć czytelne wyjście do pozostałych źródeł (nie tylko „Anuluj" wracające do pustego stanu).

Obszar rysowania: `contentDescription` opisujący stan („Obszar rysowania podpisu, 3 kreski"), przyciski cofnij/wyczyść z pełną semantyką i celami ≥ 48 dp.

### Prywatność

Wektor podpisu to dane biometryczne behawioralne — zawiera **dynamikę pisania** (timestampy, prędkość, nacisk), która jest bardziej identyfikująca niż sam obraz. Konsekwencje:

- Nigdy nie opuszcza urządzenia. Żadnych logów z zawartością, żadnej telemetrii z liczbą punktów.
- Idzie do szyfrowanego magazynu razem z PNG (S6).
- **Rozważyć nie zapisywanie `timestampMs` w persystencji** — jest potrzebny tylko podczas rysowania, do wyliczenia szerokości kreski. Po wyrenderowaniu szerokości można go odrzucić, zachowując `pressure`. To usuwa najbardziej wrażliwy wymiar danych przy zerowej stracie funkcjonalnej. **Rekomendacja: odrzucać.**

### Testy

- `DrawnSignatureRendererTest` — ten sam `DrawnSignature` renderowany w 400 px i 2400 px daje geometrycznie zgodne wyniki (bounding box i proporcje w tolerancji); tło w pełni przezroczyste; pusta lista kresek → `null`, nie pusta bitmapa.
- `StrokeWidthPolicyTest` — szerokość maleje z prędkością, rośnie z naciskiem, mieści się w zadanym zakresie, jest ciągła między segmentami.
- `SignatureNormalizationTest` — kreski narysowane w portrecie i odtworzone w landscape zachowują kształt.
- `SelectSigningSignatureUseCaseTest` — wariant `Drawn` **nie** przechodzi przez `cleanSignature`.
- Compose UI test — cofnij usuwa dokładnie ostatnią kreskę; CTA nieaktywne przy zerze kresek.

### Weryfikacja na urządzeniu

- Płynność rysowania: brak zauważalnego opóźnienia kreski za palcem (docelowo < 1 klatka; jeśli widać opóźnienie, rozważyć `Modifier.drawWithCache` i rysowanie tylko przyrostu zamiast całej ścieżki co klatkę).
- Rysik (jeśli dostępne urządzenie): zmienna szerokość reaguje na nacisk, dłoń oparta o ekran nie rysuje.
- Jakość końcowa: podpis narysowany palcem, wklejony w A4 i wydrukowany/obejrzany przy 100% zoomu — kreska gładka, bez schodków i bez pikselozy.

### Kryteria akceptacji

Użytkownik bez podpisu na papierze przechodzi od otwarcia PDF-a do podpisanej kopii **bez opuszczania aplikacji i bez aparatu**, w mniej niż 30 sekund. Wynikowy podpis jest ostry przy 240 dpi na A4.

### Nota implementacyjna S4a (zrobione)

Zrealizowane w dwóch inkrementach (commity `c786b3a9`, `3c8971cc`). Weryfikacja na urządzeniu (A065): pełny flow rysuj → transient → podpisz → promuj, `signature_transient_prepared` + `signature_promoted_to_default`, brak `signature_saved_from_image` z ekranu podpisu, brak `signature_drawing_render_failed`. Kryterium akceptacji spełnione.

Zgodne z planem: model wektorowy `DrawnSignature` (strokes 0..1 + `aspectRatio` + `SignatureInkColor`), persystencja jako PNG (renderowany z wektora), `SignatureSource.Drawn` wpięty w istniejące `prepareTransient`/`saveAsDefault`, ścieżka rysowana **omija `cleanSignature`**. Cała matematyka (szerokość z prędkości/nacisku, Bézier, normalizacja, trim bboxa) w czystym JVM `domain:signatures` z testami (`StrokeWidthPolicyTest`, `DrawnSignatureGeometryTest`, `SignatureNormalizationTest`); cienki `DrawnSignatureRenderer` (Canvas) w `data:signatures`.

Rozbieżności i decyzje:

* **Dialog pełnoekranowy, nie osobna trasa nawigacji.** `DrawSignatureDialog` (Compose `Dialog`, `usePlatformDefaultWidth=false`) zamiast destynacji w grafie nav. Powód: `DrawnSignature` zostaje w procesie (zero serializacji przez nav-result), komponent jest reużywalny, a orientacja obraca się „za darmo" bez wymuszania (rekomendacja planu (b)). Obszar rysowania przeskalowuje kreski przy obrocie dzięki normalizacji 0..1.
* **Renderer bez Robolectric.** Zgodnie z §2 — geometria testowana w JVM, warstwa Canvas pokryta weryfikacją na urządzeniu. Nie dodano Robolectric (stała cena, zerowy zysk ponad testy geometrii).
* **Podgląd na żywo rysuje stałą grubością**, finalny render ma zmienną (prędkość/nacisk). Świadoma różnica WYSIWYG dla płynności — finał używa pełnego `DrawnSignatureGeometry`.
* **Obszar rysowania to biała kartka niezależnie od motywu.** W dark mode czarny tusz znikał na ciemnym tle; kartka jest zawsze biała (i tak podpis ląduje na białym PDF). Chrome dialogu pozostaje motywowany.
* **Wejście z Ustawień odłożone** (drobny follow-up, ten sam `DrawSignatureDialog` + `saveAsDefault(SignatureSource.Drawn)`; S10 pilnuje braku duplikatu). Kryterium akceptacji dotyczy ścieżki podpisywania, która jest w pełni pokryta.
* **Dostępność (świadoma decyzja, WCAG 2.2 SC 2.5.7):** rysowanie nie ma alternatywy klawiszowej — jest dopuszczalne, bo skan i zdjęcie prowadzą do tego samego rezultatu, a dialog ma czytelne wyjście (✕/Anuluj) do pozostałych źródeł. Obszar ma `contentDescription`; cofnij/wyczyść z semantyką i celami ≥48 dp. Dynamiczny stan („N kresek") w `contentDescription` pominięty — statyczny opis, do rozważenia w S8/S10.
* **Prywatność:** wektor (timestampy/nacisk) nie opuszcza urządzenia, logi bez zawartości (`signature_saved_from_drawing`/`signature_drawing_render_failed` bez danych). Rekomendacja planu „odrzucać `timestampMs` w persystencji" nieaktualna na tym etapie — persystujemy tylko PNG (wektor żyje w pamięci sesji); pełna persystencja wektora + odrzucenie timestampów wchodzi z S6 (szyfrowany magazyn).

Testy jednostkowe (bez urządzenia): `domain:signatures` 3 klasy zielone; `SelectSigningSignatureUseCaseTest` +1 (routing `Drawn`→`prepareTransient`, brak mutacji domyślnego). UI (canvas gesty, płynność, jakość druku, rysik) — weryfikacja na urządzeniu.

---

## Slice 5 — nakładka bez rasteryzacji całego dokumentu

**Problem:** #4. Największy zysk jakościowy w całym planie i największe ryzyko. **Nie zaczynaj bez rozstrzygnięcia §D1.**

**Dlaczego to nie jest do zrobienia obecnymi narzędziami:** `android.graphics.pdf.PdfRenderer` tylko czyta, `android.graphics.pdf.PdfDocument` tylko tworzy od zera. Nie ma w platformie API do dopisania zawartości do istniejącej strony. Stąd obecna rasteryzacja — to nie było lenistwo, to ograniczenie platformy. Wyjście wymaga biblioteki.

**Rekomendacja: `com.tom-roush:pdfbox-android` (Apache-2.0).**

- Nakładka: `PDPageContentStream(doc, page, AppendMode.APPEND, true, true)` + `PDImageXObject.createFromByteArray` z PNG podpisu (alfa zachowana).
- Wszystkie pozostałe strony nietknięte — bit w bit.
- Licencja Apache-2.0, zgodna z produktem komercyjnym. **iText odpada** (AGPL wymusiłby otwarcie kodu albo płatną licencję).

**Koszty do zmierzenia w S0/spike:**

- rozmiar APK (pdfbox-android ciągnie zasoby fontowe; realnie kilka–kilkanaście MB — do zmierzenia, nie do zgadywania)
- `PDFBoxResourceLoader.init(context)` — jednorazowy koszt startu, musi być leniwy i poza główną ścieżką startu aplikacji
- zachowanie na PDF-ach zaszyfrowanych/uszkodzonych — musi degradować się do obecnej ścieżki, nie do crasha

**Architektura zmiany**

- `PdfSigningRepository.createSignedCopy` rozdziela się na strategię:
  - `OverlaySigningStrategy` (pdfbox) — ścieżka domyślna
  - `RasterSigningStrategy` (obecny kod) — fallback, gdy overlay rzuci wyjątek albo PDF jest nieobsługiwany
- Wybór strategii i fallback w jednym miejscu, z `PrivacyLogger` odnotowującym **tylko** kod ścieżki (`signing_strategy_overlay` / `signing_strategy_raster_fallback`), bez nazw plików.
- Wejście dalej przez `documentStore.withReadablePdf(..., SIGNING)` — pdfbox pracuje na odszyfrowanym pliku tymczasowym, wynik wraca przez `securePdf`. Brak zmian w modelu bezpieczeństwa.

**Uwaga na współrzędne:** pdfbox używa układu PDF (origin lewy-dolny, jednostki punktowe), a `SignaturePlacement` jest procentowy z origin lewy-górny. Konwersja idzie do osobnej, czystej funkcji z testem jednostkowym — to jest miejsce, w którym łatwo o odbicie w pionie i trudno je zauważyć na jednym dokumencie.

**Testy**

- `SignaturePlacementPdfMappingTest` — konwersja procent→punkty dla A4, A5, landscape, strony z niezerowym `CropBox` i z rotacją 90/180/270. Rotacja stron to najczęstsze źródło błędów w tej klasie zadań.
- `CreateSignedCopyStrategyTest` — wyjątek overlay → fallback na raster, wynik nadal poprawny.
- Test integracyjny: natywny PDF → podpisana kopia **zachowuje warstwę tekstową** (asercja: ekstrakcja tekstu ze strony niepodpisanej jest identyczna z wejściem).

**Weryfikacja na urządzeniu:** porównanie rozmiaru i czasu z tabelą S0. Oczekiwane: czas przestaje rosnąć liniowo z liczbą stron, rozmiar wyjścia ≈ wejście + kilkadziesiąt kB.

**Kryteria akceptacji:** podpisana kopia natywnego PDF pozostaje przeszukiwalna; strony inne niż podpisana są niezmienione; ścieżka rasterowa dalej działa jako fallback.

### Nota implementacyjna S5 — Increment 1 (zrobione)

Rozdzielono `PdfSigningRepository.createSignedCopy` na strategie: `OverlaySigningStrategy` (pdfbox, domyślna) + `RasterSigningStrategy` (wyciągnięty istniejący kod, fallback). Orkiestracja przez czystą, testowaną `signWithFallback` (overlay → na dowolnym błędzie raster; `CancellationException` nie łykane). Marker ścieżki `signing_strategy_overlay`/`signing_strategy_raster_fallback` (bez danych). Wejście dalej przez `documentStore.withReadablePdfSuspending(..., SIGNING)` — bez zmian w modelu bezpieczeństwa. Konwersja współrzędnych (procent/top-left → punkty/bottom-left + offset CropBox) w czystej `SignatureOverlayGeometry` z `SignaturePlacementPdfMappingTest` (A4/A5/landscape/CropBox/flip). Leniwa inicjalizacja `PdfBoxInitializer` (marker `pdfbox_init`).

Weryfikacja na urządzeniu (A065): natywny 2-str → overlay, 2→113 KB, 217 ms; skan 5-str → overlay, 1108→1186 KB (+78 KB podpisu, obrazy skanu nietknięte), 139 ms. **Czas nie rośnie liniowo ze stronami** (overlay nie re-renderuje stron). `pdfbox_init=0 ms`. Fallback raster pokryty testem jednostkowym (na urządzeniu nie wywołany — brak dokumentu z rotacją pod ręką).

**Rozbieżności / do Increment 2:** (wszystko poniżej zrobione w Increment 2)

### Nota implementacyjna S5 — Increment 2 (zrobione)

* **Rotacja 0/90/180/270 w overlay.** `SignatureOverlayGeometry` dostał `visibleSize` (zamiana wymiarów dla ćwierćobrotów), `pagePlacementMatrix` (macierz składająca offset CropBox + rotację strony) i `normalizeRotation` (nie-wielokrotność 90° → 0). `toPdfRect` liczony w przestrzeni widocznej (crop 0,0, wymiary visible), macierz aplikowana przez `PDPageContentStream.transform`. Overlay rzuca fallback tylko dla rotacji nie-będącej ćwierćobrotem. Testy: `SignaturePlacementPdfMappingTest` +4 — mapowanie 4 narożników strony widocznej dokładnie na CropBox dla 0/90/180/270 (łapie flip/offset deterministycznie) + kontrola narożnika przy 90°. Uwaga: pozycjonowanie zweryfikowane testami geometrii; wizualnej kontroli na realnym obróconym natywnym PDF nie było (brak dokumentu pod ręką) — ścieżka przejścia potwierdzona testem instrumentalnym (patrz niżej).
* **Test integracyjny warstwy tekstowej** — `OverlayTextLayerTest` (instrumentalny, A065, 2 testy): pdfbox tworzy natywny PDF ze znanym tekstem, overlay podpisuje stronę 2, `PDFTextStripper` potwierdza tekst na niepodpisanej stronie 1 (== wejście); drugi wariant z rotacją strony 90° potwierdza poprawny PDF + zachowany tekst. Bez Robolectric — test na urządzeniu; dodano `androidTest` deps do `data:signatures`.
* **Rozmiar release + ProGuard**: `-dontwarn` dla desktopowych/opcjonalnych klas pdfbox; `assembleRelease` (R8) przechodzi. **Delta release +5,75 MiB** (51,86 → 57,61 MiB) — zmierzone i zapisane w §D1. (`assembleRelease` wymaga `-x lintVitalRelease` przez pre-istniejący crash lintu, niezwiązany z pdfbox.)
* **Downscale wbudowanego podpisu**: skalowanie do pikseli potrzebnych przy 240 dpi dla danego placementu (bez upscalingu) przed `LosslessFactory`. Na urządzeniu: natywny 2-str **113 KB → 27 KB** (4,2×), ścieżka nadal overlay.

**Odłożone (opcjonalne, poza kryterium akceptacji):** wykluczenie assetów cmap CJK (~1,4 MiB) przez `androidResources`/`packaging` — do zrobienia po weryfikacji, że pdfbox ich nie dotyka przy `drawImage`. Naprawa crasha `lintVitalRelease` (bump AGP/lint) — osobno, poza planem podpisów.

---

## Slice 6 — podpis w szyfrowanym magazynie

**Problem:** #6. Dokumenty są szyfrowane, podpis odręczny — nie. Dla produktu, którego cały komunikat to „Lokal und privat", to najsłabsze ogniwo i jednocześnie najwrażliwszy artefakt.

**Zmiany**

- `SecureDocumentStore` jest dziś PDF-centryczny; ma `saveTextArtifact`/`readTextArtifact`/`deleteTextArtifact` (`SecureDocumentStore.kt:41-45`). Dodać analogiczną parę binarną: `saveBinaryArtifact(kind, bytes): String?` / `readBinaryArtifact(ref): ByteArray?` / `deleteBinaryArtifact(ref)`, reużywając tej samej koperty co artefakty tekstowe. **Sprawdź implementację `saveTextArtifact` przed projektowaniem** — interfejs ma default zwracający wejście, prawdziwe szyfrowanie jest w implementacji.
- `SignatureRepository` przestaje trzymać goły plik. `SignatureItem.filePath` → `SignatureItem.ref` (nieprzezroczysty uchwyt).
- Konsumenci dekodują przez repozytorium, nie przez `BitmapFactory.decodeFile` na surowej ścieżce (dziś: `SelectSigningSignatureUseCase.kt:25`, `LoadSigningSessionUseCase.kt:36`, `MySignatureSection.kt:115` przez Coil).
- Coil w `MySignatureSection` potrzebuje albo custom `Fetcher`, albo przekazania `ByteArray`/`ImageBitmap` zamiast ścieżki. Prostsze: repozytorium wystawia `suspend fun loadSignatureBitmap(): Bitmap?` i sekcja renderuje `Image` zamiast `AsyncImage`. Podpis jest mały i jeden — cache Coila nie jest tu potrzebny, a ścieżka przez Coila oznaczałaby odszyfrowany plik w cache na dysku.
- `deleteDefaultSignature` — nadpisanie zerami przed usunięciem, nie samo `File.delete()`.
- **Migracja:** istniejący `default_signature.png` przy pierwszym uruchomieniu po aktualizacji → przeniesienie do magazynu + secure-delete oryginału. Jednorazowa, idempotentna, bez UI.

**Testy:** migracja z istniejącego pliku; `deleteDefaultSignature` nie zostawia czytelnych bajtów; brak odszyfrowanego podpisu w `cacheDir` po zamknięciu ekranu.

**Kryteria akceptacji:** żaden czytelny obraz podpisu nie leży na dysku poza czasem operacji.

### Nota implementacyjna S6 (zrobione)

Podpisy (domyślny + transient) szyfrowane at-rest kopertą v2 (`.enc`), odczyt tylko przez repo do bajtów w pamięci. Weryfikacja na urządzeniu (A065, `SignatureEncryptionTest`): plik na dysku zaszyfrowany (nie PNG), odczyt zwraca dekodowalny PNG, brak plaintextu `sig-*` w cache po operacji, migracja legacy round-trip, delete usuwa plik.

Rozbieżności / decyzje:

* **Cipher wstrzyknięty wprost do `SignatureRepository`, nie API `saveBinaryArtifact` na `SecureDocumentStore`.** Powód: podpis to pojedynczy domyślny + pojedynczy transient (nie artefakty per-dokument z unikalnymi nazwami), więc stała ścieżka `.enc` + `DocumentEnvelopeCipher.encrypt/decrypt` jest prostsze i nie rozdyma API storage ani nie wymaga rozwiązywania problemu unikalnych nazw. Nadal „ta sama koperta co artefakty tekstowe" (ten sam `DocumentEnvelopeCipher`, format v2).
* **`SignatureItem.filePath → ref`** (nieprzezroczysty uchwyt). Nowa metoda kontraktu `SavedSignatureRepository.loadSignatureBytes(ref): ByteArray?` — jedyna droga odczytu. Konsumenci: `LoadSigningSessionUseCase`, `SelectSigningSignatureUseCase`, `PdfSigningRepository.createSignedCopy` (dekoduje bajty w pamięci, nigdy plik plaintext), `SettingsViewModel` (dekoduje do `Bitmap` w stanie).
* **Ustawienia: `Image(bitmap)` zamiast Coil `AsyncImage(path)`** — Coil na ścieżce zostawiłby odszyfrowaną kopię w disk-cache. VM dekoduje bajty do bitmapy w `signatureSettingsState`. Przy okazji znika bug nieświeżego podglądu z `bbef3d03` (nie ma już cache po ścieżce).
* **Secure-delete:** nadpisanie zerami przed `delete()` (`deleteDefaultSignature`, `clearTransient`, plainTemp po odczycie/zapisie). **Migracja:** przy pierwszym `getDefaultSignature` po aktualizacji `default_signature.png` → szyfrowanie do `.enc` + secure-delete oryginału, idempotentnie.
* **Legacy store (nieszyfrujący fallback):** `loadSignatureBytes` w kontrakcie ma default zwracający `null`; na urządzeniach z prawdziwym magazynem repo zawsze używa realnego `DocumentEnvelopeCipher`, więc podpis działa. Markery: `signature_migrated_to_encrypted`, `signature_decrypt_failed`, `signature_migration_failed`.

---

## Slice 7 — podgląd pełnoekranowy, zoom, realne gesty

**Problem:** #7, #8. Precyzja pozycjonowania jest dziś fizycznie ograniczona do ~5 mm na papierze, a uchwyty narożne kłamią.

**Nowa architektura ekranu**

```
┌─────────────────────────────┐
│ ← Dokument signieren    ⋮   │
├─────────────────────────────┤
│                             │
│      DOKUMENT               │  ← powierzchnia robocza, pinch-zoom,
│      (pager stron)          │    podpis jako overlay z uchwytami
│                             │
│         Strona 12 / 20      │  ← wskaźnik, nie zabiera wysokości
├─────────────────────────────┤
│ ▁▁▁▁ (uchwyt sheetu)        │
│ [Zapisany|Skanuj|Zdjęcie]   │  ← bottom sheet, zwijany do ~120 dp
│ Oryginał pozostaje…         │
│ [Anuluj]  [Zapisz kopię]    │
└─────────────────────────────┘
```

**Zmiany**

- `DocumentPreview` przestaje mieć stałe `height(postScanHeight)`. Dostaje `weight(1f)` i pełną szerokość.
- Panel źródła i CTA do `ModalBottomSheet`/`BottomSheetScaffold` ze stanem zwiniętym jako domyślnym po wybraniu podpisu.
- `detectTransformGestures` na overlayu podpisu: pan + pinch do skalowania + opcjonalna rotacja (rotacja — dopiero po potwierdzeniu, że nie koliduje z pinch; jeśli koliduje, wypada).
- **Suwak „Größe der Unterschrift" znika.** Zastąpiony gestem. Zakres skalowania zostaje ten sam (`0.18f..0.62f`) jako clamp w gestach, przeniesiony do policy.
- Zoom dokumentu: osobny stan transformacji kontenera, oddzielony od transformacji podpisu. Gest na podpisie ma pierwszeństwo, gest poza nim skaluje stronę.
- Nudge: przy zoomie ≥ 2× dostępne mikro-przesunięcia (patrz S8 — ten sam mechanizm obsługuje dostępność).

**Ryzyko:** konflikt gestów pager ↔ zoom ↔ drag podpisu. To jest realny, znany problem w Compose. Kolejność rozstrzygania musi być jawna i przetestowana ręcznie: drag podpisu > pan strony przy zoomie > przewijanie pagera przy zoomie 1×.

**Weryfikacja na urządzeniu:** ustawienie podpisu w polu 4 mm wysokości na skanie A4 — musi być wykonalne w < 10 s bez frustracji.

**Kryteria akceptacji:** uchwyty narożne faktycznie skalują; suwak usunięty; pozycjonowanie z dokładnością do ~1 mm papieru przy zoomie.

> **Supersedes 2026-09-11 (Design Consistency Slice 17b):** cztery niewidoczne strefy narożne 48 dp z Increment B zniknęły. Przy domyślnym podpisie (~86 × 29 dp) zakrywały cały obraz i żaden drag go nie przesuwał. Obowiązuje `SignatureGrabPolicy`: obraz przesuwa, rozmiar zmienia tylko gałka w prawym dolnym rogu, −/+ i pinch. Źródło prawdy: `BeamDocs_Project_Memory.md`.

### Nota implementacyjna S7 — Increment A+B+C (C zrobione 2026-08-03; zoom wycofany 2026-08-03)

Layout przerobiony na wzór viewera (`PdfViewerRoute`): dokument w zaokrąglonej karcie (`Surface`, `palette.surface`, `BeamRadius.lg`) na `weight(1f)`, prawie pełna szerokość; licznik jako pill w prawym górnym rogu (`SigningPageIndicator`, reużywa `R.string.pdf_viewer_page_indicator` i styl viewera). Panel źródła + suwak + Zapisz/Anuluj w `BottomSheetScaffold` — rozwinięty w pustym stanie, `partialExpand()` po wybraniu podpisu (`LaunchedEffect(hasSignature)`). `SignSheetPeekHeight = 132.dp`. Weryfikacja: iteracja na screenshotach użytkownika (ekran ma `FLAG_SECURE`, `adb screencap` wychodzi czarny — agent nie podejrzy sam, potrzebne zrzuty od użytkownika). Wszystko w `SignDocumentScreen.kt`, gesty NIETKNIĘTE (suwak zostaje, narożniki dekoracyjne).

**Increment B:** `detectTransformGestures` działa na overlayu podpisu: pan przesuwa podpis, pinch zmienia `widthPercent` i skaluje wokół środka podpisu. `SignatureEditCorners` przestają być wyłącznie dekoracyjne: cztery przezroczyste 48dp strefy w rogach skalują podpis drag-handle'em, z zakotwiczeniem przeciwnego rogu i tym samym clampem. Suwak `signature_size` został usunięty z UI podpisywania; sam string zostaje do późniejszego porządku S10. Zakres `0.18f..0.62f` przeniesiony do czystej `SignatureScalePolicy` w `feature/signatures/policy`, z testem jednostkowym i dodatkowym clampem w `SignDocumentViewModel.updatePlacement` / aplikacji sugestii OCR.

**Increment C (pierwsza wersja — WYCOFANA):** dodano lokalny `SigningPageTransform` (zoom dokumentu do 4×, pan w granicach viewportu) oraz pływający nudge pad przy zoomie ≥2×. Priorytet gestów realizowany przez konsumpcję eventów overlaya + bramkę bounds na geście strony + `userScrollEnabled` zależny od zoomu.

**Increment C (obowiązująca wersja — zatwierdzona dotykowo 2026-08-03):** zoom dokumentu i nudge pad **usunięte na życzenie użytkownika**. Powód: na telefonie gest zoomu strony walczył z manipulacją podpisu — próba skalowania podpisu zoomowała całą stronę, a podpis (zakotwiczony w % strony) wyjeżdżał poza widok (potwierdzone wideo QA). Zamiast łatać priorytet gestów, uproszczono model interakcji: **dokument jest statyczny** (dopasowany do viewportu, bez zoom/pan), a interaktywny jest tylko overlay podpisu — jeden palec przesuwa, pinch/narożniki skalują. `HorizontalPager` znów ma pełny `userScrollEnabled`. Usunięto z `SignDocumentScreen.kt`: `SigningPageTransform`, `transformBy`, `clampSigningPagePan`, `SignatureNudgePad`/`SignatureNudgeButton`, stan `currentPageZoomed`, próg zoomu, bramkę bounds oraz nieużywane importy. `SignatureScalePolicy.scaleWidth`/`clampWidth` bez zmian; `nudgePlacement`/`SignatureNudgeDirection` zostają w policy (używane przez test JVM), ale UI ich nie wywołuje — kandydat do sprzątnięcia w S10. Kompilacja `:app` + `:feature:signatures` testy zielone; QA dotykowe: „wszystko passuje".

---

## Slice 8 — dostępność i naprawa strefy dotyku

**Problem:** #9, #10.

**Zmiany**

- Naprawa clampu: strefa dotyku i granice ograniczenia liczone na **tym samym** prostokącie. Gdy podpis jest mniejszy niż `minTouchTarget`, powiększaj strefę symetrycznie i uwzględnij nadmiar w clampie — albo, prościej, clampuj rzeczywisty box, nie grafikę.
- Semantyka overlayu: `contentDescription` z opisem stanu („Podpis, strona 12, pozycja 40% od lewej, 72% od góry"), `stateDescription` aktualizowany przy zmianie.
- **Alternatywa dla gestu ciągnięcia** (WCAG 2.2 SC 2.5.7): custom accessibility actions na overlayu — przesuń w górę/dół/lewo/prawo o 1%, zwiększ/zmniejsz o 2%. Te same akcje wystawione jako widoczne przyciski nudge w bottom sheecie, w sekcji rozwijanej „Precyzyjne ustawienie". To służy nie tylko TalkBackowi — to jest realnie przydatne każdemu.
- Kontrast: `signature_size` / disabled CTA / `premium_status_saved_locally` — sprawdzić 4.5:1 w obu motywach. Disabled CTA nie musi być nieczytelne; użyj wariantu z widoczną etykietą i osobnym helper textem mówiącym, czego brakuje.
- Helper text pod nieaktywnym CTA: „Najpierw dodaj podpis" zamiast niemego wyszarzenia.

**Testy:** Compose UI test — akcje dostępności zmieniają `placement`; screenshot-test lub asercja na `semantics` dla stanu.

**Kryteria akceptacji:** cały przepływ podpisania wykonalny wyłącznie przez TalkBack, bez gestu ciągnięcia.

### Nota implementacyjna S8 — Increment A+B (zaimplementowane 2026-08-03; czeka na QA TalkBack)

**A — fix clampu (#9):** overlay podpisu stracił `.sizeIn(minWidth/​minHeight = 48dp)`; prostokąt dotyku = prostokąt grafiki, ten sam, na którym liczy się clamp — koniec rozjazdu. Dostępność małych podpisów pokrywają narożniki 48dp (już były) + akcje a11y (niżej). *(Supersedes 2026-09-11, Design Slice 17b: prostokąt dotyku to teraz strefa chwytu z `SignatureGrabPolicy`, co najmniej 48 dp, a clamp dalej liczy się na prostokącie grafiki; narożniki usunięte.)*

**A — semantyka overlaya (#10):** overlay ma `contentDescription` ze stanem (`signature_overlay_state` = „Podpis, strona N, X% od lewej, Y% od góry", odczytywany z bieżącego `placement`, więc re-anonsuje przy zmianie) i sześć `CustomAccessibilityAction` (przesuń ↑↓←→ o 1%, powiększ/zmniejsz o 2%) — alternatywa dla gestu ciągnięcia (WCAG 2.2 SC 2.5.7).

**Logika w policy (testowana JVM):** `SignatureScalePolicy` dostał `MOVE_STEP_PERCENT = 1%`, `RESIZE_STEP_PERCENT = 2%`, parametr `stepPercent` w `nudgePlacement` oraz `resizePlacement` (rośnie/maleje z re-clampem pozycji). VM: `moveSignature(direction)`, `resizeSignature(delta)`, `onPageAspectRatio(ratio)`; nowe pole `currentPageAspectRatio` w stanie (raportowane przez `SigningPage`, domyślnie A4 pionowo), żeby kontrolki w sheecie clampowały pionowo bez posiadania bitmapy strony. Testy: `SignatureScalePolicyTest` (+4), `SignDocumentViewModelTest` (+3).

**B — kompaktowy pasek precyzyjny (`SignaturePreciseBar`):** wąska pigułka (←↑↓→ + separator + −/+) zadokowana **nad peekiem panelu**, w obszarze głównym, widoczna tylko gdy podpis jest wybrany. Kluczowe: dokument i pasek widać **naraz**, więc widać jak podpis się przesuwa podczas stepowania (pierwsza wersja B miała rozwijaną sekcję *w* panelu, ale rozwinięty panel zasłaniał dokument — QA użytkownika 2026-08-03; przeniesione nad panel). Każda kontrolka to 48dp z etykietą mowy, ta sama akcja co a11y, przez te same metody VM — jedno źródło prawdy. Świadomie **nie** wraca pływający pad na dokument (wycofany w S7-C); pasek jest w strefie panelu, nie na dokumencie. Etykieta sekcji `signature_precise_positioning` usunięta (pasek jej nie ma).

**Stringi:** wskrzeszone `signature_nudge_*` (etykiety ruchu, a11y + widoczne) + nowe `signature_grow`, `signature_shrink`, `signature_precise_positioning`, `signature_overlay_state` we wszystkich 8 locale.

**Weryfikacja:** `:app:compileDebugKotlin` + `:feature:signatures:testDebugUnitTest` zielone. **QA TalkBack u użytkownika wciąż wymagane** (kryterium akceptacji), bo instrumentalnego testu Compose tu nie ma (moduł nie ma infry `createComposeRule`) — pokryto logikę na poziomie policy + VM. Compose UI/screenshot test = kandydat na osobny krok.

**Increment C (zrobione 2026-08-03):** Helper text pod nieaktywnym CTA — gdy brak podpisu, pod przyciskiem „Zapisz" pojawia się `signature_add_first_hint` („Najpierw dodaj podpis, aby zapisać podpisaną kopię.") w kolorze `textSub`, zamiast niemego wyszarzenia; znika po wybraniu podpisu (wtedy panel i tak się zwija). Widoczny tylko w stanie rozwiniętym, gdzie CTA jest wyszarzone. 8 locale.

**Audyt kontrastu (obliczony, WCAG 1.4.3, oba motywy):** `textSub`/`onSurfaceVariant` — 6.32 (light) / 9.86 (dark) → **PASS**; dotyczy to m.in. `premium_status_saved_locally` (subtitle w ustawieniach) → **bez zmian, spełnia 4.5:1**. Główny `text` 16.4/16.6, `textMuted` 4.96/6.20 → PASS. `textDisabled` 3.00/3.57 → poniżej 4.5, ale disabled CTA jest **wyłączony z wymogu kontrastu (WCAG 1.4.3 inactive)**; czytelność zapewnia helper text. `signature_size` — **0 użyć w kodzie** (suwak usunięty w S7-B), więc nie ma kontrastu do audytu; martwy string → S10.

---

## Slice 9 — wydajność importu podpisu i progres zapisu

**Problem:** #11, #12.

**Zmiany — `cleanSignature`**

- `trimLightMargins` i `cleanSignature`: `getPixel`/`setPixel` → jeden `getPixels(IntArray)`, przetworzenie w pętli po `IntArray`, jeden `setPixels`. Oczekiwany rząd wielkości: ~50× szybciej. Oba przebiegi można scalić w jeden (histogram tła liczony przy okazji pierwszego przelotu).
- Algorytm progowania **bez zmian** — to refaktor wydajnościowy, nie zmiana wyniku. Test regresyjny: dla ustalonej bitmapy wejściowej wyjście identyczne bajt w bajt jak przed zmianą (utrwal hash w S0).

**Zmiany — UI importu**

- Stan `isImportingSignature` w obu miejscach (ustawienia i ekran podpisywania) → wskaźnik postępu. Dziś użytkownik wybiera zdjęcie i patrzy w zamrożony ekran.

**Zmiany — progres zapisu**

- `createSignedCopy` przyjmuje `onProgress: (current: Int, total: Int) -> Unit`. Po S5 przy ścieżce overlay progres jest niemal natychmiastowy — ale ścieżka rasterowa zostaje jako fallback i tam progres jest potrzebny.
- CTA w stanie zapisu pokazuje postęp; obok pojawia się anulowanie. `ensureActive()` w pętli już jest — brakuje tylko przycisku i przechowania `Job`.

**Kryteria akceptacji:** import zdjęcia 12 Mpx < 500 ms (mierzone na urządzeniu z S0) i zawsze z widocznym wskaźnikiem; zapis możliwy do anulowania.

### Nota implementacyjna S9 — Increment A (zrobione 2026-08-03)

`cleanSignature` i `trimLightMargins` w `SignatureRepository` czytają teraz cały bitmap jednym `getPixels(IntArray)` i (dla `cleanSignature`) zapisują jednym `setPixels`, zamiast `width*height` wywołań JNI `getPixel`/`setPixel`. Matematyka per-piksel i kolejność (row-major) **bez zmian** — wynik logicznie bit-w-bit identyczny; to refaktor wyłącznie mechanizmu dostępu do pikseli. `estimateBackgroundBrightness` zostaje na strided `getPixel` (próbkuje ~80×80; bulk-read czytałby więcej pikseli niż próbkuje → wolniej). `DrawnSignatureRenderer` rysuje po Canvasie, bez pętli per-pixel — nietknięty.

**Test regresyjny bit-w-bit:** niewykonany jako automat — moduł nie ma Robolectrica (a `Bitmap`/`Color` są stubami w JVM unit-testach), więc rzetelny test wymaga instrumentacji na urządzeniu. Odłożone; równoważność opiera się na identyczności logiki + wizualnej weryfikacji użytkownika. Kandydat: instrumentalny test hashujący wyjście dla ustalonej bitmapy.

**Increment B1 — ekran podpisu (zrobione 2026-08-03, potwierdzone wideo):** stan `isImportingSignature` w `SignDocumentUiState`; ustawiany w `selectSignature(showImporting=true)` dla photo/scan/drawn (Try/finally), „użyj zapisanego" bez spinnera (natychmiastowe). UI: przyciemniona nakładka `SignatureImportingOverlay` (spinner + `signature_importing`) nad kartą dokumentu. Anulowanie zapisu: `saveJob` trzymany w VM, `cancelSave()` go anuluje; `finally` w `saveSignedCopy` czyści `isSaving` także przy anulowaniu (raster ma `ensureActive()`). Przycisk „Anuluj" podczas zapisu przerywa zapis zamiast wracać wstecz (zawsze aktywny). **Procenty `onProgress` świadomie pominięte** — po S5 overlay jest natychmiastowy, a to duży ripple przez domain/data; indeterminate spinner spełnia kryterium „widoczny wskaźnik". Nowy string `signature_importing` w 8 locale.

**Increment B2 — Ustawienia → Mój podpis (zrobione 2026-08-03):** `SettingsViewModel` dostał `_isImportingSignature` (MutableStateFlow) wpięty przez `combine` w `signatureSettingsState`; `saveSignatureFromImage`/`saveSignatureFromPdf` ustawiają go w try/finally. `SignatureSettingsScreen` dostaje `isImportingSignature` i renderuje przyciemniony overlay ze spinnerem + `signature_importing` (reużyty string), pochłaniający dotyk. Uwaga: `:feature:settings` ma **zastany, niezwiązany** czerwony test (`SettingsViewModelBackupFlowTest` — `Unresolved reference 'isPro'`, obecny na czystym HEAD), którego wg handoffu nie ruszamy; kod główny `:feature:settings:compileDebugKotlin` + `:app:compileDebugKotlin` zielone.

---

## Slice 10 — porządki

- Jeden komponent wyboru źródła podpisu, używany w ustawieniach i w podpisywaniu (dziś `SignatureSourceSelectionSheet` vs `BeamQuickActions` — dwa UI, dwa zestawy stringów, jedna czynność).
- `BeamIcons.Sparkle` w `SignatureSourcePanel` → ikona podpisu. Sparkle to dziś uniwersalny sygnał „AI"; tu wprowadza w błąd.
- `signature_local_private_note` pojawia się w `SignatureTrustCard` **i** w `SignatureSourcePanel` — zostawić jedno wystąpienie, w ekranie podpisywania. Powtórzona obietnica zaufania przestaje być czytana.
- Słownictwo: tytuł „Dokument signieren" vs CTA „Signierte Kopie speichern". Ujednolicić w 7 językach.
- Martwy kod: `MAX_SIGNING_PAGES` w companion `PdfSigningRepository` (nieużywany), nieużywany `val palette` w `SignatureSettingsScreen.kt:73`, import `MySignatureSection` w `SettingsScreen.kt`, `BackupSettingsScreen.kt`, `SettingsPrivacyScreen.kt`, `SettingsSharedComponents.kt` (4 importy, 1 użycie).
- Zapisać w `BeamDocs_Component_Patterns.md` wzorzec „powierzchnia robocza + zwijany sheet" — po S7 to będzie drugi ekran w aplikacji z tą strukturą i warto, żeby trzeci nie wymyślał go od nowa.

### Nota implementacyjna S10 (częściowe, 2026-08-03)

**Zrobione (bezpieczne usunięcia, kompilacja zielona):**
- `BeamIcons.Sparkle` → `BeamIcons.Signature` w `SignatureSourcePanel` (Sparkle mylił z „AI").
- Martwy string `signature_size` usunięty z 8 locale (0 użyć po usunięciu suwaka w S7-B). Wcześniej w tej sesji usunięto też `signature_precise_positioning`.
- Nieużyty `val palette = settingsPalette()` w `SignatureSettingsScreen` (był 2. deklaracją; `SignatureTrustCard` ma własną).
- 4 nieużywane importy `MySignatureSection` (`SettingsScreen`, `BackupSettingsScreen`, `SettingsPrivacyScreen`, `SettingsSharedComponents`) — jedyne użycie jest w `SignatureSettingsScreen`.

**Nieaktualne / N-A:**
- `MAX_SIGNING_PAGES` w companion `PdfSigningRepository` — **nie istnieje** (jedyny to `PdfProcessingPolicy.MAX_SIGNING_PAGES`, używany). Punkt planu nieaktualny.
- Deduplikacja `signature_local_private_note` — string jest teraz na **dwóch różnych** ekranach (Ustawienia `SignatureTrustCard` + podpis `SignatureSourcePanel`), raz na każdym; to nie duplikat na jednym ekranie (rozwiązane przez refaktor S7). Zostawione.

**Świadomie pominięte (decyzja Rafaela 2026-08-03 — nie „sprzątanie", realna zmiana):**
- **Unifikacja komponentu źródła:** `SignatureSourceSelectionSheet` (Ustawienia: Skan/Foto) vs `BeamQuickActions` w `SignatureSourcePanel` (Podpis: Rysuj/Użyj zapisanego/Skan/Foto) — różne zestawy akcji dla różnych zadań (ustaw domyślny vs wybierz do stemplowania), więc unifikacja zmieniłaby UX i niesie ryzyko regresji. Pozostawione osobno.
- **Ujednolicenie słownictwa** tytuł „Dokument signieren" vs CTA „Signierte Kopie speichern" w 7 językach — opisują różne rzeczy (ekran vs akcja), subiektywne, niski zysk. Pozostawione.

---

## D. Decyzje do potwierdzenia

**D1 — biblioteka PDF do nakładki (blokuje S5). ROZSTRZYGNIĘTE: GO z `com.tom-roush:pdfbox-android:2.0.27.0` (Apache-2.0).**

Pomiar spike'u (2026-08-03, `data:signatures` + dependency, debug APK, urządzenie A065):

* **Wzrost APK (debug, nieminifikowany): +7 799 424 B ≈ 7,4 MiB** (90 574 170 → 98 373 594). To górna granica — debug nie minifikuje.
* Rozbicie: **assets (fonty/cmapy) ~1,74 MiB skompresowane** (~4,4 MiB rozpakowane; dominują cmapy CJK + `LiberationSans-Regular.ttf` jako fallback), **klasy pdfbox/fontbox ~5,6 MiB dex** — R8 w release przytnie użyty podzbiór.
* **Wzrost release (R8, minify+shrinkResources): +5,75 MiB** (51,86 → 57,61 MiB; zmierzone diff-em baseline `ceb710d7` vs `61d2983d`). R8 ściął z dexu tylko ~1,65 MiB względem debug (pdfbox core jest duży i w większości referowany). Z delty: **~1,54 MiB to assety fontów/cmap** (przetrwają R8/shrinkResources, bo są w `assets/` nie `res/`), reszta ~4,2 MiB to dex. Reguły ProGuard: `-dontwarn` dla desktopowych/opcjonalnych klas (java.awt, javax, bouncycastle, jp2) — R8 przechodzi, keep-rules fontów pochodzą z consumer-rules AAR. **Redukcja do zrobienia:** cmapy CJK (~1,4 MiB) są zbędne dla nakładki obrazu — wykluczyć przez `androidResources`/`packaging` po weryfikacji, że pdfbox ich leniwie nie dotyka przy `drawImage` (Increment 2). Uwaga: `assembleRelease` w tym środowisku wymaga `-x lintVitalRelease` — lintVital crashuje na `NonNullableMutableLiveDataDetector` (bug narzędzia lint z Kotlin analysis API, niezwiązany z pdfbox; do naprawy osobno przez bump AGP/lint).
* **Koszt `PDFBoxResourceLoader.init(context)`: ~0 ms** (zmierzone w S5, marker `pdfbox_init`, urządzenie A065). Init tylko rejestruje loader assetów; realne ładowanie fontów jest leniwe, a nakładka obrazu (`PDImageXObject`) fontów nie dotyka. Praktycznie darmowe, i tak trzymane poza ścieżką startu (leniwie przy pierwszym podpisie overlay).

Decyzja: 7,4 MiB w najgorszym przypadku (release mniej) mieści się w budżecie „kilka–kilkanaście MB". Zysk (podpis zachowuje warstwę tekstową, linki, rozmiar; spójny z OCR jako osobnym feature'em) uzasadnia koszt. **Idziemy w S5.** Fallback rasteryzacji zostaje dla PDF-ów, których pdfbox nie obsłuży.

**D2 — liczba slotów podpisu.**
Dziś: jeden plik, jeden podpis. Realne potrzeby: parafa + pełny podpis, ewentualnie drugi podpisujący. Po S4a dochodzi czwarty scenariusz: użytkownik ma zeskanowany podpis „oficjalny" **i** narysowany „szybki", i chce oba. Rekomendacja: 3 nazwane sloty. Wpływa na kształt API w S4 — struktura tam zaproponowana to przewiduje, ale warto rozstrzygnąć przed implementacją, żeby nie robić migracji dwa razy.

**D4 — czy podpis rysowany zastępuje skan jako opcja domyślna (dotyczy S4a).**
Rekomendacja: **tak.** Skan wymaga, żeby podpis już istniał na papierze — to bariera na samym wejściu do feature'a. Rysowanie zdejmuje ją całkowicie. Skan zostaje dla użytkowników, którym zależy na wiernym odwzorowaniu. Decyzja wpływa tylko na hierarchię przycisków i copy pustego stanu, więc jest tania do odwrócenia — ale warto ją podjąć świadomie, bo zmienia to, czym ten feature jest w oczach nowego użytkownika.

**D3 — limit 30 stron przy podpisywaniu.**
Dziś limit istnieje, bo rasteryzacja kosztuje liniowo. Po S5 ten koszt znika. Rekomendacja: po zamknięciu S5 podnieść limit podpisywania do `MAX_PDF_PAGES` (150) dla ścieżki overlay, zostawiając 30 dla fallbacku rasterowego. Wymaga świadomej zgody — komunikaty i testy z S1 muszą wtedy rozróżniać obie ścieżki.

---

## M. Pomiary

Kolumna „Po" do uzupełnienia po S5 i S9.

**Urządzenie referencyjne:** A065 „Pong", Android (fizyczne). **Zimny start** (proces ubijany
`am force-stop` przed każdą próbą — potwierdzone zmianą PID w logach). **n = 3, p50** (plan
wspomina 10× — decyzją zespołu 3× przyjęte jako wystarczające: rozrzut między próbami
jest znikomy, a liczby jednoznaczne). Data: 2026-08-02.

**Metodyka:** czasy z instrumentacji `PrivacyLogger` w `data:signatures` (markery
`sign_render`, `sign_ocr`, `sign_save` z `duration_ms` + `in_kb`/`out_kb`/`pages`;
`signature_saved_from_image` dla importu). `preview_ready` liczone jako
`sign_render + sign_ocr` — dwa blokujące koszty, po których ViewModel ustawia stan gotowy
(pomija drobny odczyt z DB i dekod bitmapy). OCR jest dziś **w ścieżce blokującej** (diagnoza #2),
więc jego udział = cały czas OCR.

| Metryka | Dokument | Przed | Po | Próg akceptacji |
|---|---|---|---|---|
| `sign.enter` → `preview_ready` | native_28p | **494 ms** (render 103 + OCR 391) | | ≤ 800 ms |
| udział OCR w powyższym | native_28p | **391 ms (~79%)** | | 0 ms (po S3) |
| `save_start` → `save_done` | native_2p | **47 ms** | | |
| `save_start` → `save_done` | native_28p | **378 ms (≈ 8,0× czasu 2 stron)** | | ≤ 2× czasu dla 2 stron (po S5) |
| rozmiar wyjścia / wejścia | native_28p | **2318 kb / 25 kb ≈ 92,7×** | | ≤ 1,1× (po S5) |
| warstwa tekstowa zachowana | native_28p | nie | tak | tak |
| import zdjęcia 12 Mpx | — | **486 ms** (n=1) | | ≤ 500 ms |

**Pełne dane p50 (render / OCR / zapis / rozmiar):**

| Dokument | render | OCR | zapis | wejście → wyjście | strony |
|---|---|---|---|---|---|
| native_2p | 102 ms | 396 ms | 47 ms | 2 kb → 179 kb (**89×**) | 2 |
| native_28p | 103 ms | 391 ms | 378 ms | 25 kb → 2318 kb (**93×**) | 28 |
| scan_5p | 159 ms | 322 ms | 191 ms | 1108 kb → 564 kb (**0,51×**) | 5 |

**Wnioski dla decyzji D1 (uzasadnienie S5):**

1. **Rasteryzacja niszczy natywny PDF:** wyjście puchnie ~90× (2 kb→179 kb, 25 kb→2318 kb)
   i traci warstwę tekstową. Dla skanu jest odwrotnie — wyjście *maleje* (0,51×), bo wejście
   to już JPEG-i. To potwierdza, że raster to zło **wyłącznie** dla natywnych — dokładnie
   klasa dokumentów, którą S5 ratuje.
2. **Zapis rośnie liniowo z liczbą stron** (47 ms @2 str → 378 ms @28 str, ~8×), bo każda
   strona jest rasteryzowana. Po S5 (overlay) koszt przestaje rosnąć z liczbą stron.
3. **OCR dominuje czas do podglądu** (~79% z 494 ms) i blokuje go — to sedno S3.
   Render pierwszej strony jest tani i stały (~102 ms niezależnie od liczby stron, bo tylko
   strona 0). Po S3 podgląd powinien pojawiać się w ~100–160 ms.
4. **Import 12 Mpx = 486 ms** — ledwo pod progiem 500 ms; S9 (`getPixels`/`setPixels`) ma tu
   zapas na regresję i margines.

**Walidacja Slice 1 na urządzeniu (przy okazji S0):** native_45p (45 str) → karta
„Zu viele Seiten zum Signieren" wyskoczyła natychmiast; w logach **brak** `sign_render`,
`sign_ocr` i `secure_pdf_materialize` — dokument ponad limit nie dotknął nawet odszyfrowania.

---

## Kolejność pracy — rekomendacja

1. **S0** — bez tego reszta jest na wyczucie.
2. **S1** (mały, natychmiastowy zysk) → **S2** (największy zysk funkcjonalny) → **S3**.
3. Równolegle, niezależnie: **S4** → **S4a** → **S6**. Ten łańcuch nie dotyka renderu PDF, więc może iść w pełni równolegle do toru S1–S3 (jeśli jest dwoje ludzi — inaczej patrz niżej).
4. **Spike D1** w tle podczas S2–S3; **S5** dopiero po decyzji.
5. **S7** → **S8** po zamknięciu S2 (S7 przebudowuje ten sam ekran — robienie go przed S2 to podwójna praca).
6. **S9**, **S10** — do wpięcia gdziekolwiek, nie blokują nikogo.

**Jeśli pracuje jedna osoba i trzeba wybrać, co pierwsze:** S4 → **S4a** przed S2. Uzasadnienie: S2 naprawia feature dla użytkownika, który już go używa, a S4a sprawia, że użytkownik w ogóle go zaczyna używać. Dziś pusty stan wymaga kartki, długopisu i aparatu — to jest lejek, w którym większość osób odpada przed pierwszym podpisem. Naprawa strony 12 nie ma znaczenia dla kogoś, kto nigdy nie doszedł do strony 1.

Po S1–S4a feature jest **użyteczny**. Po S5–S6 jest **poprawny**. Po S7–S9 jest **dobry**.
