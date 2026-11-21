# Otwieranie dokumentu (Home → Detail → podgląd PDF) — plan wdrożenia

**Closed — not part of the default read path.** Closed 2026-08-02; slice 4 reverted, 1b and 5 skipped. Current rules live in the owner documents (`docs/README.md`).

Status: **Slice 0, 3, 1a, 2 i 6 ukończone (2026-08-01). Decyzje wstępne zatwierdzone 2026-07-31** (próg akceptacji §3.4, los trasy `PDF_VIEWER` §10.1, kolejność 3 → 1a, warunkowość 1b i Slice 5). Slice 0: baseline zmierzony, próg 40 ms (§11). Slice 3: `PdfPreviewRenderWidthPolicy` + FitHeight-aware pomiar, dedup renderu strony 0, T zimny bez regresji. Slice 1a: warmup na kliknięciu — **T zimny 842→570 ms (−272 ms)**, otwarcie sesji zeszło z krytycznej ścieżki (F2), testy zielone (§11 „Po Slice 1a"). Slice 2: `openResolvedDocument` — Detail przekazuje rozwiązany wiersz wprost do viewera, drugi odczyt `documentResolver.getDocument` znika z krytycznej ścieżki (F3), akceptacja przez test (wyjątek §3.4), testy zielone (§11 „Po Slice 2"). **Slice 4: WYCOFANY** (2026-08-01) — kod F6/F7 napisany i przetestowany, ale pomiar na urządzeniu wykazał **0 odpaleń `dropPending`** (normal/stress/slow-render) i zero zysku; cofnięty wg precedensu F12 (§7.6). Slice 6: dodany moduł `:benchmark`, Baseline Profile i lokalny macrobenchmark gate (§9, §11 „Po Slice 6"). **SERIA DOMKNIĘTA 2026-08-02:** Slice 1b i Slice 5 **pominięte** (warunki uruchomienia niespełnione — przypis ⁶). Bilans: zrealizowane 0/3/1a/2/6, wycofane 4, pominięte 1b/5. Dodatkowo naprawiony rozjazd pager↔restore (bugfix `7e3ae941`). **Następny, osobny cel: deszyfracja wielostronicowych PDF-ów (§11.4) — patrz `DECRYPTION_STRONGBOX_TICKET.md`.** **Slice 1b (warunkowy) — do rozważenia:** T zimny 570 ms jest już bardzo dobry, więc ryzyko fałszywych wyzwoleń przy scrollu (§4.1) prawdopodobnie nie jest warte ostatnich ms; decyzja przy Slice 2/4. Punkt wejścia: §0. Uwagi po baseline: F4 istnieje, ale manifestuje się jako anulowany render #1 — kryterium §6.6 zrewidowane (§11.3); deszyfracja dominuje O dla dużych plików (§11.4, kandydat na osobny ticket).
Branch bazowy: `codex/document-viewer-flow`
Data ustaleń: 2026-07-31
Podstawa: analiza statyczna kodu + review korygujący (trzy tezy pierwotnej analizy obalone, patrz §2.1)

---

## 0. Start tutaj

Ten dokument opisuje przyspieszenie jednej ścieżki: **dotknięcie kafelka dokumentu na Home → widoczna pierwsza strona PDF w Document Detail**.

### Co trzeba wiedzieć, zanim cokolwiek ruszysz

1. **Home prowadzi do Detail, nie do pełnego viewera. I tak ma zostać.** `Routes.PDF_VIEWER` istnieje w grafie nawigacji, ale **nie jest osiągalna** — w całym repo nie ma ani jednego `navigate(Routes.pdfViewer(...))`. Jedynym miejscem, gdzie użytkownik ogląda PDF, jest `PdfWorkspaceContent` osadzony w `DocumentDetailScreen`. Nie „naprawiamy" tego przez prowadzenie kafelka wprost do viewera — przyspieszamy wejście w Detail.
2. **Precedens F12 z planu PostScan obowiązuje.** Tam zmiana szerokości renderu 720→1200 dała w Detail tylko −21 ms p50 i **została odrzucona**. Ten plan przyjmuje tę samą dyscyplinę: każdy slice ma próg akceptacji, a slice, który go nie osiąga, jest wycofywany, nie „zostawiany, bo już napisany".
3. **Slice 0 (baseline pomiarowy) jest obowiązkowy przed Slice 1.** Bez liczby wyjściowej nie da się odrzucić zmiany, która nic nie daje — a dokładnie to jest ryzyko tej serii.
4. **Numery linii w tym dokumencie pochodzą z 2026-07-31 i dryfują.** Odwołania do symboli (`PdfPageWarmupCoordinator.warmUpFirstPage`) są trwałe, numery traktuj jako wskazówkę.

### Kolejność slice'ów

Kolejność **wykonania** (nie numeracji — numery slice'ów są stałymi identyfikatorami):

| # | Slice | Zakres | Zależności | Ryzyko |
|---|---|---|---|---|
| 1. | **0** | Baseline pomiarowy + brakujący marker | — | brak |
| 2. | **3** | Jeden render strony 0 pod faktyczny rozmiar | 0 | niskie |
| 3. | **1a** | Warmup na kliknięciu | 0, 3 | niskie |
| 4. | **2** | Usunięcie drugiego odczytu z bazy | 0 | niskie |
| 5. | **4** | Czyszczenie i priorytety kolejki renderów | 0 | średnie |
| 6. | **1b** | Warmup na press-starcie (**warunkowy**) | 1a | średnie |
| 7. | **5** | Budżet pamięci bitmap (**warunkowy**) | 0, 4 | średnie |
| 8. | **6** | Baseline Profile + macrobenchmark | 0 | niskie |
| — | **7** | Sprzątanie i długi techniczne | — | niskie |

**Dlaczego Slice 3 przed Slice 1 — ustalone, nie do renegocjacji w trakcie.** Kolejność produktowo naturalna to „najpierw warmup", ale warmup renderujący w innej szerokości niż finalny podgląd jest w połowie bezużyteczny: LRU sesji trafia po dokładnej szerokości (`renderedPageWidths[pageIndex] == targetWidthPx`), a dyskowy cache po buckecie 100 px. Warmup zmierzony przed Slice 3 pokazałby sztucznie niski zysk i mógłby zostać niesłusznie odrzucony progiem z §3.4.

### Zastane czerwone testy — to nie Ty

Na czystym drzewie padają: `PrivacyLoggingStaticTest`, `ReleaseBillingBoundaryTest`, `ColorMigrationGuardTest`, `DocumentAnalyzerTest`, `DocumentIntelligenceBenchmarkTest`. Pierwszy wyłącznie przez zalegający katalog `.claude/worktrees/unruffled-tu-210f9b`. Szczegóły w `POSTSCAN_SMART_REVIEW_PLAN.md` §0. Weryfikując „czy to moja awaria", używaj `--rerun-tasks` — bez tego Gradle zwróci zielone bez wykonania testów.

---

## 1. Zakres

### W zakresie

Ścieżka od `awaitFirstDown` na kafelku dokumentu na Home do momentu, w którym pierwsza strona PDF jest narysowana w Detail. Obejmuje: nawigację, bramkowanie startu sesji PDF, odczyty z bazy, deszyfrację, otwarcie `PdfRenderer`, render strony 0, kolejkę prefetchu, budżet pamięci bitmap.

### Poza zakresem

- Zmiana modelu produktowego (Home → Detail zostaje).
- Zmiana jakości renderu (F12 to rozstrzygnął — 720 w PostScan zostaje; ten plan nie podnosi ani nie obniża jakości, tylko eliminuje pracę duplikowaną).
- PostScan Review — osobny plan, domknięty.
- Ścieżka powrotu Detail → Home (poza jednym znanym artefaktem migotania miniatur, wspomnianym w §7.3 jako obserwacja, nie zadanie).
- Usunięcie martwej trasy `PDF_VIEWER` — patrz §7.1, wymaga decyzji Rafaela, dotyka `core:security`.

---

## 2. Mapa findingów

| # | Finding | Dowód | Slice |
|---|---|---|---|
| **F1** | `PdfPageWarmupCoordinator.warmUpFirstPage()` nie jest wołane z żadnego miejsca kodu produkcyjnego; `onPrepareDocumentDetail` jest puste w 4 miejscach `AppDestinations.kt` | grep po repo: zero wywołań | 1 |
| **F2** | Cały łańcuch IO startuje dopiero po pierwszej klatce shella — bramka `previewDocument != null && hasStableShellDrawn && isRouteForeground` | `DocumentDetailScreen.kt:212` | 1 |
| **F3** | Ten sam wiersz bazy czytany dwa razy, sekwencyjnie: `loadDocumentForPreview(id)`, potem `documentResolver.getDocument(id)` | `DocumentDetailScreen.kt:208` + `PdfViewerViewModel.kt:57` | 2 |
| **F4** | Strona 0 renderowana dwukrotnie: raz przy `DEFAULT_TARGET_WIDTH_PX = 1200`, drugi raz po zmierzeniu realnej szerokości kontenera | `PdfViewerViewModel.kt:253, :387` + `PdfViewerRoute.kt:332-352` | 3 |
| **F5** | `targetWidthPx` liczony z szerokości **panelu**, mimo że przy `FitHeight` strona jest węższa — render większy niż wyświetlany | `PdfViewerRoute.kt:332` | 3 |
| **F6** | Zakolejkowane prefetche nie są usuwane, gdy stają się nieaktualne — `prefetchJob.cancel()` anuluje korutynę, nie zadania już w `PdfRenderJobQueue` | `PdfViewerViewModel.kt:305` | 4 |
| **F7** | `pendingRenderWidths.clear()` przy `VISIBLE` czyści deduplikację bez anulowania korutyn — ta sama strona może zostać zakolejkowana ponownie | `PdfViewerViewModel.kt:261` | 4 |
| **F8** | Brak wywłaszczania biegnącego renderu: `renderMutex` trzymany przez cały render, worker jednowątkowy; priorytety porządkują tylko zadania czekające | `PdfViewerSessionManager.kt:222` | 4 (częściowo — patrz §6.3) |
| **F9** | ARGB_8888 przy 1200 px ≈ 8,1 MB/strona; LRU 5 stron + prefetch promień 2 → ~40 MB bitmap w szczycie | `PdfProcessingPolicy.VIEWER_CACHE_PAGE_COUNT = 5`, `ADJACENT_PREFETCH_RADIUS = 2` | 5 |
| **F10** | `PdfPageRepository.onTrimMemory()` nie jest nigdzie wołane — `MainActivity.onTrimMemory` woła tylko `firstPagePreviewCache.onTrimMemory()` | `MainActivity.kt:132` | 5 |
| **F11** | `PdfPageWarmupCoordinator.job` / `jobDocumentId` mutowane bez synchronizacji z wielu wątków | `PdfPageWarmupCoordinator.kt:34-35` | 1 |
| **F12** | Fallback wejścia w Detail woła `completeDetailEntry()`, ale nie `releaseThumbnailHandoff()` — przy błędzie renderu strony 0 handoff nigdy się nie zwalnia | `AppDestinations.kt:515` vs `:546` | 7 |
| **F13** | Trasa `PDF_VIEWER` nieosiągalna — `PdfViewerRoute.kt` (~750 linii) to utrzymywany martwy kod | grep: zero `navigate(Routes.pdfViewer(...))` | 7 (decyzja) |
| **F14** | Brak Baseline Profile i modułu macrobenchmark w repo | brak `baseline-prof.txt`, brak `androidx.baselineprofile` | 6 |

### 2.1 Tezy obalone w review — nie wracać do nich

| Teza pierwotna | Dlaczego fałszywa |
|---|---|
| „Pełny viewer to drugi krok flow" | Trasa nieosiągalna (F13). Konsekwencja: obserwacja o purge sesji przy przejściu Detail → viewer jest **bezprzedmiotowa** i wypadła z planu. |
| „Fallback chrome 2 s to problem P0" | `completeDetailEntry()` przełącza `EnteringDetail`→`Detail`, a `listChromeVisible` sprawdza `== List` (oba różne), zaś `activeSharedThumbnailKeyFor` odpala się tylko przy `ExitingDetail`. Przejście **nie steruje niczym widocznym na wejściu**. Zostaje z tego wyłącznie F12 (niepełny fallback), i to jako dług, nie wydajność. |
| „RGB_565 jako krok optymalizacji" | Zbyt płasko postawione. Dokumenty tekstowe tracą na czytelności. Zostaje wyłącznie jako warunkowy Slice 5, ograniczony do low-RAM/prefetchu. |
| „Progi 300/700 ms do CI" | Ambicja, nie próg. Próg ustawiamy z baseline'u Slice 0. |

---

## 3. Slice 0 — baseline pomiarowy

**Cel:** mieć liczbę, względem której da się odrzucić każdą kolejną zmianę.

### 3.1 Co już istnieje

Markery `DebugTimelineLogger` (działają wyłącznie w `BuildConfig.DEBUG`):

- `detail.enter` — `DocumentDetailScreen.kt:207`
- `detail.pdf_first_page_rendered` — `DocumentDetailScreen.kt:357`

Sekcje `Trace` (widoczne w Perfetto/systrace): `PdfWorkspace.Open.IO`, `PdfWorkspace.ReadableScope.IO`, `PdfRenderer.Open.Renderer`, `PdfRenderer.Page0.Renderer`, `PdfCache.Read.IO`, `PdfCache.Write.IO`.

Logi timingowe przez `PrivacyLogger.debug`: `pdf_page_open_timing`, `pdf_first_page_render_timing` (z flagą `fromCache`), `pdf_render_worker_timing`, `pdf_viewer_readable_scope_timing`.

### 3.2 Czego brakuje

Metryka `detail.enter → detail.pdf_first_page_rendered` **nie obejmuje** tego, co użytkownik odczuwa jako opóźnienie: czasu od dotknięcia kafelka do wejścia w Detail (nawigacja + animacja + bramka shella).

**Krok:** dodać marker `home.document_open` w `DocumentsRoute.kt` w gałęzi `DocumentsAction.DocumentClick` (tam, gdzie leci `onNavigateToDetail`), z polem `documentId`.

To jedyna zmiana kodu w tym slice.

### 3.3 Protokół pomiaru

Zgodny z protokołem F12 z planu PostScan, żeby wyniki były porównywalne:

- Urządzenie: to samo co w F12 (Nothing Phone 2), build `:app:installDebug`.
- **10 powtórzeń na wariant**, raportujemy **p50** (mediana, nie średnia — pojedyncze GC psuje średnią).
- Warianty:
  - **A / zimny** — dokument nieotwierany od startu procesu, bez wpisu w readable cache (pierwsze otwarcie po restarcie aplikacji). Ten wariant zawiera pełną deszyfrację.
  - **B / ciepły** — powtórne otwarcie tego samego dokumentu w tej samej sesji.
- Metryki:
  - **T** = `home.document_open` → `detail.pdf_first_page_rendered` (pełne odczucie użytkownika)
  - **D** = `detail.enter` → `detail.pdf_first_page_rendered` (metryka B z planu PostScan, dla ciągłości historycznej)
  - **O** = `pdf_page_open_timing.durationMs` (otwarcie sesji: deszyfracja + `PdfRenderer`)
  - **R** = `pdf_first_page_render_timing.durationMs` + `fromCache` (sam render strony 0)
- Dokumenty testowe: **trzy** — 1-stronicowy skan (~200 KB), 10-stronicowy (~3 MB), 40-stronicowy (~15 MB). Deszyfracja skaluje się z rozmiarem pliku, render nie.

Odczyt: `adb logcat -s BeamDocsTimeline`.

### 3.4 Ustalenie progu akceptacji

Z baseline'u wyliczamy próg dla slice'ów 1–5. **Zatwierdzone przez Rafaela 2026-07-31:**

> **Próg główny.** Slice zostaje, jeśli poprawia **T (p50, wariant A)** o **≥ 10% albo ≥ 40 ms**, cokolwiek jest mniejsze — **z absolutnym minimum 30 ms**. Czyli przy bardzo szybkim baseline, gdzie 10% wypada poniżej 30 ms, obowiązuje 30 ms, nie 10%.
>
> **Wyjątek.** Próg nie obowiązuje slice'a, który usuwa **obiektywną duplikację pracy** — dwa rendery tej samej strony, dwa odczyty tego samego wiersza bazy. Taki slice zostaje niezależnie od zmierzonego zysku, bo jego uzasadnieniem jest usunięta praca, nie milisekundy. Dotyczy to Slice 3 (F4) i Slice 2 (F3); **nie** dotyczy Slice 1, 4, 5.
>
> Slice poniżej progu i bez wyjątku — wycofujemy, wynik zapisujemy w §11 i w komentarzu w kodzie (jak przy F12).

Uzasadnienie liczb: F12 użył progu 100 ms dla zmiany, która pogarszała inną metrykę (koszt w PostScan). Tutaj slice'y 1, 4 i 5 nie mają kosztu po drugiej stronie, więc próg procentowy może być niższy — ale **minimum 30 ms jest twarde**, bo szum pomiarowy przy 10 próbkach na tej ścieżce wynosi orientacyjnie ±20 ms. Bez tego minimum zostawialibyśmy w kodzie zmiany nieodróżnialne od szumu, płacąc za nie złożonością.

Dla dwóch metryk pomocniczych obowiązują progi jakościowe, nie czasowe: **R** (dokładnie jeden render strony 0 na wejście, §6.6) i liczba `pdf_render_worker_timing.ready` na sesję (§7.5).

### 3.5 Kryterium ukończenia Slice 0

Tabela w §11 wypełniona liczbami dla 3 dokumentów × 2 warianty × 4 metryki. Próg z §3.4 zatwierdzony.

---

## 4. Slice 1 — warmup przy otwarciu dokumentu

**Findingi:** F1, F2, F11.

**Cel:** wystartować deszyfrację + `PdfRenderer.open` + render strony 0 **przed** tym, aż Detail przejdzie bramkę `hasStableShellDrawn`.

### 4.1 Podział na 1a i 1b — to nie jest kosmetyka

`onPressStart` wisi na `awaitFirstDown(requireUnconsumed = false)` w `HomeDocumentRow.kt:158`. **Ten callback odpala się także wtedy, gdy użytkownik zaczyna przewijać listę** — palec ląduje na kafelku, gest zamienia się w scroll, kliknięcia nie ma. Podpięcie warmupu wprost pod `onPressStart` oznacza deszyfrację pliku i render bitmapy ~8 MB w tle **przy każdym dotknięciu listy podczas przewijania**. To zamienia jeden problem (wolne wejście) na gorszy (janku listy).

Dlatego:

- **Slice 1a — warmup na `onClick`.** Bezpieczny, bez ryzyka fałszywych wyzwoleń. Zysk: omija bramkę F2, czyli IO startuje równolegle z nawigacją i animacją wejścia zamiast po pierwszej klatce shella. To jest większa część zysku.
- **Slice 1b — przesunięcie na press-start.** Warunkowy. Wykonać **tylko** przy spełnieniu obu warunków naraz:
  1. po Slice 3 + 1a metryka **T** nadal nie osiąga oczekiwanego poziomu, czyli zostaje realny zysk do wzięcia;
  2. pomiar janku listy (§4.5) po 1a jest czysty.

  Jeśli Slice 3 + 1a wystarczą — **1b nie robimy w ogóle.** Ryzyko fałszywych wyzwoleń przy scrollu nie jest warte ostatnich kilkunastu milisekund.

### 4.2 Kroki — Slice 1a

1. W `AppDestinations.kt` pobrać koordynator: `PdfPageWarmupCoordinatorEntryPoints.from(context)` (EntryPoint już istnieje, `PdfPageWarmupCoordinator.kt:82`).
2. W czterech miejscach z `onPrepareDocumentDetail = {}` (`AppDestinations.kt:148, 262, 344, 430`) wpiąć wywołanie warmupu — **ale wołane z gałęzi kliknięcia, nie press-startu**. Ponieważ `onPrepareDocumentDetail` jest dziś podpięte do `onDocumentPressStart` (`DocumentsRoute.kt:357`), Slice 1a woła warmup **z `onNavigateToDetail`**, tuż przed `navController.navigate(...)`, a `onPrepareDocumentDetail` zostawia pustym do Slice 1b.
3. Przekazać szerokość docelową z `PdfPreviewRenderWidthPolicy` (Slice 3, §5.2) — **nie** domyślne 1200.
4. **F11:** oznaczyć `job`/`jobDocumentId` jako `@Volatile` albo — lepiej — skonfinować mutacje do jednego dispatchera (`scope` z `dispatchers.main.immediate`), bo `warmUpFirstPage` będzie wołane z wątku głównego, a `finally` z IO.

### 4.3 Ryzyko: jedna globalna sesja

`PdfPageRepository` trzyma **dokładnie jedną** aktywną sesję (`activeSession`). Warmup dokumentu B zamyka sesję dokumentu A. Scenariusze:

- Szybkie tapnięcie A, powrót, tapnięcie B — poprawne, A i tak już niepotrzebne.
- Tapnięcie A, natychmiastowy back, tapnięcie B zanim warmup A skończy — warmup A zostanie porzucony w połowie, ale `openDocument` w repozytorium jest pod mutexem i poprawnie zwolni zasoby. **Do sprawdzenia testem** (§4.4, przypadek 3).
- Slice 1b dokłada scenariusz „palec przesuwa się po kafelkach podczas scrolla" — dlatego 1b jest warunkowe.

KDoc `PdfPageWarmupCoordinator` twierdzi, że wyścig z `loadDocument` jest bezpieczny. To prawda **tylko dla tego samego dokumentu**. Zaktualizować KDoc, żeby nie wprowadzał w błąd.

### 4.4 Testy

Jednostkowe (`:feature:document`):

1. `warmUpFirstPage` dla tego samego id dwa razy pod rząd → drugi jest pomijany (guard `jobDocumentId` już to robi, test go zabezpiecza).
2. `warmUpFirstPage(A)` → `warmUpFirstPage(B)` → job A anulowany, sesja B otwarta.
3. `warmUpFirstPage(A)` → `loadDocument(A)` → **jedno** otwarcie sesji, render z cache (fake `PdfViewerPageLoader` liczy wywołania).
4. Nieistniejący dokument → warmup kończy się cicho, bez wyjątku i bez otwartej sesji.

### 4.5 Weryfikacja na urządzeniu

- Protokół §3.3, metryka **T**.
- **Dodatkowo dla 1b:** przewijanie listy 50 kafelków w górę i w dół, `adb shell dumpsys gfxinfo <pkg> framestats` — porównać liczbę klatek > 16 ms przed i po. Regresja janku listy dyskwalifikuje 1b niezależnie od zysku na T.

### 4.6 Kryterium akceptacji

T (p50, wariant A) poprawione o ≥ próg z §3.4, bez regresji janku listy. Inaczej: wycofać, zapisać wynik.

---

## 5. Slice 2 — usunięcie drugiego odczytu z bazy

**Finding:** F3.

**Cel:** nie czytać tego samego wiersza dwa razy sekwencyjnie na ścieżce krytycznej.

### 5.1 Wykonalność — potwierdzona

`DocumentDetailUiModel` (`ui/document-contract/.../DocumentDetailUiModel.kt:26`) ma wszystkie pola, których potrzebuje `PdfViewerViewModel.openDocument`: `fileUri:36`, `displayName:30`, `thumbnailUri:35`, `id:27`. Nie trzeba niczego dokładać do modelu.

### 5.2 Kroki

1. W `PdfViewerViewModel` udostępnić publiczne API przyjmujące już rozwiązany dokument. Prywatny `openDocument(documentId, pdfPath, initialPage, targetWidthPx, title, thumbnailUri)` już istnieje (`PdfViewerViewModel.kt:90`) — wystarczy publiczny wariant, np. `openResolvedDocument(...)`.
2. `DocumentDetailScreen.kt:213-217` woła `openResolvedDocument` z pól `previewDocument`, zamiast `loadDocument(documentId)`.
3. **Zachować `loadDocument(documentId)`** jako ścieżkę fallback — jest używana przez `restoreAfterBackgroundIfNeeded()` (`PdfViewerViewModel.kt:234`), która ma tylko id.

### 5.3 Uwaga o `activeExternalDocument`

`openDocument` w wariancie prywatnym **nie ustawia** `activeExternalDocument`, które obsługuje share/print/open-externally w `PdfViewerViewModel`. Sprawdzone: Detail używa do share/print **własnego** `DocumentDetailViewModel` (`handleShare(context, event.uiModel, viewModel, shareManager)`), więc pominięcie jest bezpieczne. Jedynym konsumentem `activeExternalDocument` jest `PdfViewerRoute` — trasa martwa (F13).

Mimo to: w `openResolvedDocument` ustawić `activeExternalDocument` z przekazanych pól, żeby nie zostawiać miny na wypadek ożywienia trasy. Koszt zerowy.

### 5.4 Testy

`:feature:document`, `PdfViewerViewModelTest`:

1. `openResolvedDocument` → resolver **nie** jest wołany (fake `PdfViewerDocumentResolver` liczy wywołania = 0).
2. `openResolvedDocument` ustawia `documentTitle`/`thumbnailUri` w `uiState` identycznie jak `loadDocument`.
3. `restoreAfterBackgroundIfNeeded()` nadal działa po `openResolvedDocument` (ścieżka fallback nietknięta).

### 5.5 Kryterium akceptacji

Test 1 z §5.4 — resolver nie jest wołany na ścieżce z Detail.

Ten slice **korzysta z wyjątku z §3.4** (usuwa obiektywną duplikację: dwa odczyty tego samego wiersza). Metrykę **D** mierzymy i zapisujemy w §11, ale jeśli okaże się, że odczyt snapshotu kosztuje < 10 ms, slice i tak zostaje — ryzyko zerowe, testy tanie, a duplikacja znika.

---

## 6. Slice 3 — jeden render strony 0 pod faktyczny rozmiar

**Findingi:** F4, F5. **To slice o największym stosunku zysku do ryzyka.**

### 6.1 Na czym polega duplikacja

1. `loadDocument(documentId)` bez `targetWidthPx` → domyślne `DEFAULT_TARGET_WIDTH_PX = 1200`.
2. Render strony 0 przy 1200 px.
3. `BoxWithConstraints` mierzy panel → `LaunchedEffect(..., targetWidthPx)` → `snapshotFlow { pagerState.currentPage }` emituje natychmiast `0` → `onVisiblePageChanged(0, zmierzonaSzerokość)`.
4. `renderPage` sprawdza `renderedPageWidths[0] == targetWidthPx` → **fałsz** → render ponownie.

Do tego F5: zmierzona szerokość to szerokość **panelu**, a przy `PdfWorkspacePageSizing.FitHeight` strona jest wpisana w wysokość z proporcją 0,707 — realnie węższa. Renderujemy więc więcej pikseli, niż wyświetlamy, i to dwa razy.

### 6.2 Rozwiązanie: jedna deterministyczna szerokość

Nowa czysta funkcja polityki, testowalna bez Compose — wzorem `PostScanPreviewRenderPolicy`:

```
PdfPreviewRenderWidthPolicy.predictedDetailPreviewWidthPx(
    screenWidthPx: Int,
    screenHeightPx: Int,
    density: Float
): Int
```

**Nazwa musi zawierać `predicted`, i to nie jest kosmetyka.** Ta funkcja **przewiduje**, jak szeroki będzie panel podglądu, żeby warmup i pierwszy render trafiły w tę samą wartość co późniejszy pomiar. Nie jest źródłem prawdy layoutowej — tą pozostaje `BoxWithConstraints` w `PdfWorkspaceContent`. Nazwa bez `predicted` zaprasza do tego, żeby ktoś kiedyś oparł na niej rozmiar widoku, i wtedy przewidywanie zaczyna sterować layoutem zamiast go tylko wyprzedzać. Ta sama zasada dotyczy KDoc funkcji: ma wprost mówić „prediction used to avoid a duplicate render; the measured width in `PdfWorkspaceContent` remains authoritative".

Wymagania:
- wynik **bucketowany do 100 px** (`((w + 99) / 100) * 100`) — ten sam bucket, którego używa `PdfFirstPagePreviewCache.toTargetSizeBucket()`, żeby warmup i finalny render trafiały w ten sam wpis dyskowy;
- wyliczalna **bez composition**, z `Resources.displayMetrics` — bo potrzebuje jej warmup (Slice 1), który biegnie poza UI;
- uwzględnia `FitHeight`: `min(dostępnaSzerokość, dostępnaWysokość * 0.707)`;
- ograniczona od dołu przez `MinRenderWidthPx = 600` (istniejąca stała w `PdfViewerRoute.kt:744`).

Umiejscowienie: `:feature:document`, obok `PdfPageWarmupCoordinator` (potrzebują jej oba miejsca). **Nie** w `:core:storage` — to decyzja prezentacyjna, nie storage'owa.

### 6.3 Kroki

1. Dodać `PdfPreviewRenderWidthPolicy` + test jednostkowy.
2. `DocumentDetailScreen` przekazuje wyliczoną szerokość do `openResolvedDocument` (łączy się ze Slice 2).
3. `PdfWorkspaceContent`: `targetWidthPx` liczony wg trybu `pageSizing`, nie ślepo z `maxWidth` — dla `FitHeight` uwzględnić wysokość i proporcję.
4. Slice 1 używa **tej samej** funkcji.

Po tym kroku: warmup, pierwszy render i render po pomiarze trafiają w tę samą wartość → `renderedPageWidths[0] == targetWidthPx` → **drugi render nie zachodzi**.

### 6.4 Ryzyko: rozjazd przewidywania z pomiarem

Przewidziana szerokość rozjedzie się z rzeczywistą przy obrocie ekranu, trybie wielookiennym i zmianie gęstości. Wtedy wraca drugi render.

**To jest zaprojektowany fallback, nie regresja** — wynikiem rozjazdu jest dokładnie dzisiejsze zachowanie, czyli render pod poprawną, zmierzoną szerokość. Przewidywanie optymalizuje ścieżkę typową; ścieżka nietypowa degraduje się do stanu sprzed zmiany. Nie chronimy tego dodatkową logiką i **nie traktujemy jako buga zgłoszonego w review**.

Ta intencja ma być zapisana w dwóch miejscach, żeby nikt jej później nie „naprawił": w KDoc polityki i jawnie w teście (§6.5, przypadek 3).

**Nie ruszamy jakości.** F12 rozstrzygnął, że różnica 720↔1200 jest w Detail warta 21 ms. Ten slice nie zmienia poziomu jakości ustalonego w tamtym pomiarze — usuwa wyłącznie duplikat.

### 6.5 Testy

1. Polityka dla 3 typowych konfiguracji ekranu (360 dp / 411 dp / tablet) — bucketowanie do 100 px i dolne ograniczenie `MinRenderWidthPx`.
2. `PdfViewerViewModelTest`: dwa kolejne `renderPage` z tą samą szerokością → **jedno** wywołanie loadera.
3. **Test kontraktu fallbacku**, nazwany tak, żeby mówił o intencji (np. `predictionMissTriggersSecondRenderByDesign`): render przy szerokości przewidzianej, potem `onVisiblePageChanged` z inną szerokością → **drugi render zachodzi i to jest oczekiwane**. Komentarz w teście wskazuje §6.4. Bez tego testu ktoś w przyszłości zobaczy „podwójny render" jako regresję i zacznie ją usuwać.

### 6.6 Kryterium akceptacji (zrewidowane po weryfikacji w kodzie — patrz §11.3)

Pierwotne kryterium („dwa wpisy `pdf_first_page_render_timing fromCache=false` → jeden") **jest niemierzalne na urządzeniu testowym**: render #1 przy złej szerokości jest anulowany zanim się zaloguje, więc baseline już pokazuje jeden wpis (§11.3). Kryterium akceptacji Slice 3 to zamiast tego **test jednostkowy** `PdfViewerViewModelTest`:
- `entering detail at the predicted width renders page zero once` — dwa `renderPage(0, szer)` z tą samą (zbucketowaną) szerokością → loader renderuje stronę 0 **raz**;
- `prediction miss triggers a second render by design` — różne szerokości → dwa rendery (zachowany fallback §6.4).

Oba przechodzą (zrealizowano 2026-08-01). Ten slice **korzysta z wyjątku z §3.4** (usuwa obiektywną duplikację pracy), więc próg czasowy na **T** mierzymy i zapisujemy w §11, ale nie warunkuje on przyjęcia slice'a — T zimny wyszedł bez regresji (837 vs 842).

---

## 7. Slice 4 — kolejka renderów

**Findingi:** F6, F7, F8.

### 7.1 Czego się nie da zrobić — powiedzmy to wprost

`PdfRenderer` pozwala mieć otwartą jedną stronę naraz, stąd `renderMutex` obejmujący cały render (`PdfViewerSessionManager.kt:222`). **Biegnącego renderu nie da się wywłaszczyć** — `page.render()` jest nieprzerywalne. F8 nie znika; zmniejszamy tylko prawdopodobieństwo, że w chwili świeżego żądania `VISIBLE` trwa render, którego nikt już nie potrzebuje.

### 7.2 Kroki

1. **F6 — czyszczenie nieaktualnych prefetchów.** Dodać `PdfRenderJobQueue.dropPending(predicate)`, wołane z `PdfPageRepositoryDelegate` przy przyjęciu żądania `VISIBLE`: usuń z kolejki wszystkie `ADJACENT_PREFETCH` spoza nowego okna widoczności.
2. **Nowy powód zakończenia.** Zadania usunięte muszą kończyć się **inaczej niż `SESSION_CLOSED`** — dziś każdy `PdfPageResult.Error` ustawia w ViewModelu `PdfViewerPageSlot.Error`, co pokazałoby użytkownikowi komunikat błędu na anulowanym prefetchu. Dodać `PdfViewerPageRenderError.CANCELLED` i w `PdfViewerViewModel.renderPage` **nie** ustawiać slotu Error dla tego powodu (zostawić `Empty`, żeby leniwe `onPageNeedsRender` mogło ponowić).
3. **F7.** `pendingRenderWidths.clear()` przy `VISIBLE` zamienić na usunięcie wpisów wyłącznie dla stron, których korutyny faktycznie anulujemy.
4. **Promień prefetchu.** `ADJACENT_PREFETCH_RADIUS = 2` → zmierzyć wariant z `1`. Przy 5-elementowym LRU promień 2 wypełnia cały cache stronami sąsiednimi, przez co powrót do strony 0 po przewinięciu bywa cache-missem. **To pomiar, nie zmiana z góry.**

### 7.3 Ryzyko

Migotanie miniatur przy powrocie do listy jest już znane i obchodzone przez wczesne zwolnienie cache w `DocumentDetailScreen.kt:285-291`. Zmiana zachowania kolejki może na to wpłynąć — **QA wizualne powrotu Home ← Detail obowiązkowe** w tym slice.

### 7.4 Testy

`:core:storage`, `PdfPageRepositoryTest`:
1. `VISIBLE` dla strony 7 usuwa z kolejki prefetche stron 0-2, zostawia 6 i 8.
2. Usunięty prefetch kończy się `CANCELLED`, nie `SESSION_CLOSED`.
3. `CANCELLED` nie ustawia slotu `Error` w ViewModelu (`:feature:document`).
4. Regresja: zamknięcie sesji nadal kończy oczekujące zadania `SESSION_CLOSED`.

### 7.5 Kryterium akceptacji

Metryka pomocnicza: liczba wpisów `pdf_render_worker_timing` ze statusem `ready` na jedną sesję przeglądania 5 stron — powinna spaść. Plus brak regresji wizualnej na powrocie.

### 7.6 WYNIK: Slice 4 wycofany — F6 nie odpala się w praktyce (zmierzone 2026-08-01)

Kod Slice 4 (F6 `PdfRenderJobQueue.dropPending` + `PdfViewerPageRenderError.CANCELLED` + F7 celowane czyszczenie `pendingRenderWidths`) został w pełni napisany z testami jednostkowymi (deterministycznie zielone: dropPending wycina spoza okna i kończy `CANCELLED`; `CANCELLED` nie ustawia slotu `Error` w VM; regresja close→`SESSION_CLOSED`). Ale **pomiar na urządzeniu (Nothing Phone 2a) wykazał brak zysku i brak wykonania F6**:

- **Metryka §7.5 płaska:** worker `ready` na 5-stronicowe przeglądanie: baseline 20 → Slice 4 19 (szum). QA wizualne powrotu Home←Detail: **czyste** (bez migotania, bez komunikatów błędu).
- **Bezpośredni dowód (tymczasowy licznik w `dropPending`):** przez trzy przebiegi — normalny, „stress" (gwałtowne flingi przód/tył ×3–4), oraz na wolno-renderującym 12–14-stronicowym PDF ze skokami — `dropPending` wyciął **dokładnie 0 zadań**. Nigdy nie odpalił.
- **Mechanizm:** render pojedynczej strony to ~30–50 ms (R z baseline). Jednowątkowy worker opróżnia prefetche z kolejki szybciej, niż użytkownik zdąży przewinąć, więc w chwili żądania `VISIBLE` kolejka nie zawiera zaległych prefetchów spoza okna. F6 płaci się dopiero pod realnym zatorem kolejki renderów, którego ta aplikacja/urządzenie nie generuje. **Perceived „wolne przewijanie" wielostronicowych PDF-ów to NIE kolejka renderów — to deszyfracja (§11.4), która nie przechodzi przez `PdfRenderJobQueue`.**

Decyzja (§3.4 — Slice 4 bez wyjątku o duplikacji; §12.3; precedens F12): **wycofany**, `git restore` do stanu po Slice 2, bez commita. F7 (drobny fix VM) także cofnięty — bez F6 jego zysk jest marginalny i niepotwierdzony, a nie warto zostawiać połowy wycofanego slice'a.

**Konsekwencja dla kolejności:** realny ból użytkownika przy wielostronicowych PDF-ach to deszyfracja całego pliku przed udostępnieniem stron 1+ (§11.4) — kandydat na osobny plan/ticket, potencjalnie największy zysk. To następny cel po tej serii, poza slice'ami 1–5.

---

## 8. Slice 5 — budżet pamięci (warunkowy)

**Findingi:** F9, F10. **Wykonać wyłącznie, jeśli baseline lub Slice 4 pokażą presję GC / eviction.**

Sygnały, które uzasadniają ten slice: widoczne `GC_FOR_ALLOC` w logcat podczas przewijania stron, migotanie miniatur po powrocie mimo Slice 4, `dumpsys meminfo` pokazujący > 60 MB w bitmapach.

### 8.1 Kroki (w kolejności rosnącego ryzyka)

1. **F10, zerowe ryzyko.** Podpiąć `PdfPageRepository.onTrimMemory()` w `MainActivity.onTrimMemory` obok istniejącego `firstPagePreviewCache.onTrimMemory()`. Metoda istnieje i nie jest wołana.
2. **Rozmiar LRU zależny od urządzenia.** `VIEWER_CACHE_PAGE_COUNT` 5 → 3 przy `ActivityManager.isLowRamDevice`. Czysta polityka + test.
3. **Konfiguracja bitmapy — naprawdę ostatni krok.** RGB_565 **wyłącznie** dla stron prefetchowanych i **wyłącznie** na urządzeniach low-RAM. Strona widoczna zawsze ARGB_8888. Uzasadnienie ograniczenia: skany tekstu tracą przy 565 na antyaliasingu subpikselowym, a to jest podstawowa treść tej aplikacji.

Krok 3 wykonujemy **tylko wtedy**, gdy kroki 1-2 nie usunęły presji pamięciowej — nie „przy okazji", skoro i tak jesteśmy w pliku. Wymaga QA wizualnego: skan tekstu w light i dark, porównanie zrzutów. Jeśli różnica jest widoczna gołym okiem — krok 3 odpada, kroki 1-2 zostają.

### 8.2 Kryterium akceptacji

`dumpsys meminfo` — szczytowe zużycie bitmap podczas przeglądania 10-stronicowego dokumentu spadło o ≥ 30%, bez pogorszenia metryki **T** i bez widocznej różnicy jakości.

---

## 9. Slice 6 — Baseline Profile i macrobenchmark

**Finding:** F14.

**Cel:** utrwalić wynik i wyłapać regresję, zamiast mierzyć ręcznie przy każdej zmianie.

### 9.1 Kroki

1. Moduł `:benchmark` (`com.android.test`), plugin `androidx.baselineprofile`, zależność `ProfileInstaller` w `:app`.
2. Generator profilu: start → Home → tap pierwszego dokumentu → oczekiwanie na stronę 0 → back. To dokładnie ścieżka tego planu.
3. `MacrobenchmarkRule` z `TraceSectionMetric` na **istniejące** sekcje: `PdfWorkspace.Open.IO`, `PdfRenderer.Page0.Renderer`. Nie trzeba dokładać instrumentacji.
4. Próg CI wzięty z tabeli §11 (baseline po slice'ach 1-4), **nie z sufitu**.

### 9.2 Uwaga o CI

Macrobenchmark wymaga urządzenia albo emulatora. Jeśli CI go nie ma, slice kończy się na **lokalnej bramce przed release** udokumentowanej w `docs/codex/COMMANDS.md`, a nie na zielonym checku w PR. Nie udawajmy, że mamy gate, którego nie mamy.

### 9.3 Zysk niezależny od reszty planu

Sam Baseline Profile przy Compose + Hilt daje zwykle 20-35% na pierwszym wejściu w ekran, niezależnie od wszystkiego powyżej. To jedyny slice, który poprawia też ekrany spoza tego planu.

---

## 10. Slice 7 — długi techniczne

Bez wpływu na wydajność. Osobne, małe commity.

### 10.1 F13 — martwa trasa `PDF_VIEWER` (**decyzja podjęta: opcja A**)

Stan: `Routes.PDF_VIEWER`, destynacja w `AppDestinations.kt:573`, `PdfViewerRoute.kt` (~750 linii), wpis w `BeamSecurityPolicy` i dwa testy kontraktowe (`TopLevelNavigationContractTest`, `BeamSecurityPolicyTest`). Nieosiągalne z UI.

**Zatwierdzone 2026-07-31: opcja A.** Zostawiamy trasę z komentarzem `// Trasa zarezerwowana, obecnie nieosiągalna z UI — patrz DOCUMENT_OPEN_PERFORMANCE_PLAN §10.1` przy destynacji w `AppDestinations.kt` i przy `Routes.PDF_VIEWER`, plus wpis w `BeamDocs_Project_Memory.md`. Koszt: utrzymujemy martwy kod, świadomie i opisany.

Usunięcie (trasa, `PdfViewerRoute.kt`, wpisy w `BeamSecurityPolicy`, dwa testy kontraktowe) idzie jako **osobny ticket**, nie do tej serii. Powód: dotyka polityki bezpieczeństwa i testów kontraktu nawigacji, więc zmieszane z commitami wydajnościowymi zrobiłoby z review dwa niezależne przeglądy w jednym diffie. Zasada z `AGENTS.md` — nie poszerzać zadania, bo pobliski kod też dałoby się poprawić.

Konsekwencja dla tej serii: `PdfViewerRoute.kt` **nie jest optymalizowany** w żadnym slice. Jeśli slice dotyka współdzielonego `PdfWorkspaceContent`, zmiana obejmuje viewer „przy okazji" i to jest w porządku — ale nie piszemy kodu wyłącznie pod martwą trasę.

### 10.2 F12 — niepełny fallback wejścia

`AppDestinations.kt:515` woła `completeDetailEntry()`. Ścieżka sukcesu (`:546`) woła dodatkowo `releaseThumbnailHandoff(documentId)`. Przy błędzie renderu strony 0 handoff nigdy się nie zwalnia. Poprawka: dołożyć `releaseThumbnailHandoff(id)` do fallbacku.

Nie jest to problem wydajnościowy — przejście `EnteringDetail`→`Detail` nie steruje niczym widocznym na wejściu (§2.1).

### 10.3 KDoc `PdfPageWarmupCoordinator`

Twierdzi, że wyścig z `loadDocument` jest bezpieczny. Prawda tylko dla tego samego dokumentu — dla różnych dokumentów warmup odbiera sesję. Doprecyzować przy Slice 1.

---

## 11. Tabela wyników (do wypełnienia)

**Faktycznie użyte dokumenty** (dostępne w bibliotece testowej 2026-08-01; plan zakładał 1/10/40 str., ale historyczny import ograniczał do 30 str. i brak było dokumentów w tych rozmiarach): **A = 1 strona** (id 5), **B = 3 strony** (id 1), **C = 14 stron** (id 6). Liczby to **p50** (A/B z 10 powtórzeń, C z 5 — patrz §11.1). ms.

| Etap | Dok | T zimny | T ciepły | D zimny | O zimny | R zimny | Werdykt |
|---|---|---|---|---|---|---|---|
| Baseline (Slice 0) | A (1 str.) | 762 | 340 | 565 | 204 | 32 | — |
| Baseline (Slice 0) | B (3 str.) | 842 | 352 | 642 | 272 | 44 | — |
| Baseline (Slice 0) | C (14 str.) | 17350 | 387 | 17149 | 16782 | 35 | — |
| Po Slice 3 | B (3 str.) | 837 | 399¹ | 633 | 265 | 41 | **zostaje** (wyjątek §3.4; T zimny 837 vs 842 = bez regresji) |
| Po Slice 1a | B (3 str.) | 570 | 373 | 336 | 0² | 0² | **zostaje** (T zimny −272 ms vs 842 ≫ próg 40 ms) |
| Po Slice 2 | B (3 str.) | —³ | —³ | —³ | —³ | —³ | **zostaje** (wyjątek §3.4; usuwa drugi odczyt wiersza — F3; akceptacja = test §5.5) |
| Po Slice 4 | B (3 str.) | —⁴ | —⁴ | —⁴ | —⁴ | —⁴ | **WYCOFANE** (F6 nie odpala się w praktyce; precedens F12 — patrz §7.6) |
| Slice 1b | B | — | — | — | — | — | **POMINIĘTE** (warunek §4.1 niespełniony — patrz przypis ⁶) |
| Slice 5 | B | — | — | — | — | — | **POMINIĘTE** (brak sygnałów presji pamięci — patrz przypis ⁶) |
| Po Slice 6 | B | —⁵ | —⁵ | —⁵ | —⁵ | —⁵ | **zostaje** (Baseline Profile + lokalny macrobenchmark gate; patrz §9 i przypis ⁵) |

Kolumna „werdykt": **zostaje** / **wycofane** / **pominięte** wg progu z §3.4. Wycofane slice'y zostają opisane tutaj i w komentarzu w kodzie — tak jak F12 w planie PostScan.

⁶ Slice 1b i Slice 5: **pominięte, seria domknięta 2026-08-02** (decyzja Rafaela). Oba były warunkowe (§0, §4.1, §8):
- **Slice 1b** (warmup na press-starcie) wymagał, by po Slice 3+1a zostawał realny zysk na **T** ORAZ by pomiar janku listy był czysty (§4.1). Po Slice 1a T zimny = 570 ms (−272 ms vs baseline) — cel osiągnięty z zapasem, więc ryzyko fałszywych wyzwoleń warmupu przy scrollu listy nie jest warte ostatnich kilkunastu ms. Warunek uruchomienia niespełniony → nie robimy.
- **Slice 5** (budżet pamięci: F10 trim, LRU zależny od RAM, RGB_565) miał sens tylko przy zaobserwowanej presji GC/eviction (§8: `GC_FOR_ALLOC` przy scrollu, migotanie miniatur, >60 MB bitmap w `dumpsys meminfo`). Żaden z tych sygnałów nie wystąpił w pomiarach serii → nie robimy. (F10 — niepodpięte `PdfPageRepository.onTrimMemory()` — pozostaje drobnym długiem, do osobnego ticketu jeśli kiedyś pojawi się presja.) **Nieaktualne 2026-09-14:** `PdfPageRepository.onTrimMemory()` tylko deleguje do `firstPagePreviewCache.onTrimMemory()`, a ten sam cache czyści już `MainActivity.onTrimMemory` przy `TRIM_MEMORY_RUNNING_LOW`. Podpięcie repozytorium nie rozszerzyłoby czyszczenia; poprawka nie jest potrzebna.

Seria wydajnościowa **domknięta**: zrealizowane 0/3/1a/2/6, wycofane 4, pominięte 1b/5. Kolejny, osobny cel: deszyfracja (`DECRYPTION_STRONGBOX_TICKET.md`).

⁵ Slice 6: **ukończone 2026-08-01** jako infrastruktura profilowania, nie ręczny pomiar T/D/O/R. Dodano moduł `:benchmark`, regułę Baseline Profile i macrobenchmark Home → Detail z metrykami trace `PdfWorkspace.Open.IO` oraz `PdfRenderer.Page0.Renderer`; `:app` używa `androidx.baselineprofile` i `ProfileInstaller`. Lokalna bramka jest udokumentowana w `docs/codex/COMMANDS.md`. CI może nie mieć urządzenia/emulatora, więc zgodnie z §9.2 nie udajemy zdalnego gate'u. Weryfikacja kodu: `:benchmark:compileBenchmarkReleaseKotlin`, `:feature:document:test :core:storage:test`, `:app:compileDebugKotlin`.

⁴ Slice 4: **wycofane 2026-08-01** po pomiarze na urządzeniu (Nothing Phone 2a). Kod (F6 `dropPending`+`CANCELLED`, F7 celowane czyszczenie `pendingRenderWidths`) był napisany, testy zielone, ale pomiar wykazał **zero zysku** i **zero odpaleń F6** — pełne rozliczenie w §7.6. Zgodnie z §3.4/§12.3 (Slice 4 nie ma wyjątku o duplikacji) i precedensem F12 slice cofnięty do stanu po Slice 2, `git restore`, bez commita. Metryki T/D/O/R niemierzone (bez sensu — slice dotyczy kolejki renderów, nie ścieżki wejścia).

³ Slice 2: akceptowany przez test (§5.5, wyjątek §3.4 — usuwa obiektywną duplikację: `documentResolver.getDocument` przestaje być wołane na ścieżce Detail, `DocumentDetailScreen` przekazuje już rozwiązane pola do `openResolvedDocument`). Pomiar na urządzeniu pominięty świadomie: po Slice 1a Detail reużywa sesji otwartej przez warmup (`reused=true`), więc drugi odczyt wiersza i tak nie leżał na krytycznej ścieżce po Slice 1a — zysk czasowy na T byłby w granicach szumu. Testy zielone: 3 nowe w `PdfViewerViewModelTest` (resolver 0 wywołań; documentTitle/thumbnailUri z przekazanych pól; `restoreAfterBackgroundIfNeeded()` nadal przechodzi przez resolver). Lint `:app:lintDebug` pada na zastanym crashu detektora `ComposableFlowOperatorDetector` (`IncompatibleClassChangeError`) — powtarza się identycznie na czystym drzewie (stash), nie jest skutkiem tej zmiany.

² Slice 1a: warmup na kliknięciu otwiera sesję na własnym wątku IO **równolegle z nawigacją/animacją**, więc na krytycznej ścieżce Detail otwarcie jest reużyte (`pdf_page_open_timing reused=true, durationMs=0`) a render trafia w cache (`durationMs=0`). Sam warmup mierzy `open ≈ 245–333 ms`, ale poza ścieżką odczuwaną przez użytkownika. Stąd O/R zimne = 0 w kolumnach, a cały zysk widać na T/D. Mierzony **lekko** (5 zimnych + 3 ciepłe, decyzja Rafaela 2026-08-01). Surowe: `scratchpad/slice1a_results.csv`. Ciepłe T 373 ≈ baseline 352 (warmup nie pomaga na ciepło — sesja i tak była szybka).

¹ Slice 3 mierzony **lekko** (3 zimne + 3 ciepłe, decyzja Rafaela 2026-08-01 — akceptacja tego slice'a to testy jednostkowe, wyjątek §3.4, więc pomiar potwierdza tylko brak regresji). T zimny p50 = 837 vs baseline 842 → bez regresji. T ciepły 399 jest zawyżony względem baseline 352, bo przy 3 iteracjach proces nie osiąga niskiego ogona JIT, który baseline łapał dopiero ~8-10 iteracji — to artefakt liczby próbek, nie regresja. Surowe: `scratchpad/slice3_results.csv` (niewersjonowane).

### 11.1 Metodologia baseline'u (zmierzone 2026-08-01)

- **Urządzenie:** Nothing Phone 2a (model A065), nie Phone 2 z F12. Liczby **nie są** porównywalne bezwzględnie z F12; są wewnętrznie spójne dla porównań slice-po-slice w tej serii.
- **Build:** `:app:installDebug` z markerem `home.document_open` (Slice 0).
- **Powtórzenia:** A i B po 10/wariant; **C po 5/wariant** (zimne otwarcie C trwa ~17 s przy znikomej wariancji deszyfracji — 5 próbek wystarcza na stabilne p50, decyzja Rafaela 2026-08-01). Raportowane p50. Zbiór surowy: `docs/codex/DOCUMENT_OPEN_baseline_results.csv` (50 pomiarów).
- **Definicja „zimno" (wariant A):** `am force-stop` **wykonany, gdy użytkownik jest na Home** (kluczowe — force-stop na ekranie Detail powoduje, że Android przywraca Detail przy restarcie i otwiera sesję PDF, zafałszowując pomiar jako „ciepły"). Każde zimne otwarcie = świeży proces + pełna deszyfracja (`pdf_page_open_timing reused=false`, O ≈ 190–290 ms).
- **Cache dyskowy podglądu przeżywa force-stop.** Zgodnie z literalną definicją §3.3 (czyścimy tylko *readable* cache) nie czyścimy dyskowego cache pierwszej strony. Skutek: w wariancie zimnym render trafia w cache (`fromCache=true`, R ≈ 30–50 ms) **poza pierwszym otwarciem dokumentu z zimnym dyskiem** (wtedy `fromCache=false`). Kolumna „R zimny" to p50 z 10 powtórzeń, więc odzwierciedla głównie trafienia w cache — realny zysk Slice 3 mierzymy kryterium jakościowym (§6.6 zrewidowane w §11.3), nie tą kolumną.
- **Dok C** (14 str.) zastąpił planowany 40-stronicowy (limit importu 30 str.). Zmierzony — patrz §11.4 (deszyfracja dominuje i skaluje się nieliniowo).

### 11.2 Próg akceptacji — ustalony z baseline'u

Wg reguły §3.4: próg = `max(30, min(40, 10%·T))`. Dla T zimny B = 842 ms → 10% = 84 ms → **próg = 40 ms** na **T (p50, wariant A)** dla slice'ów 1, 4, 5. Slice 2 i 3 korzystają z wyjątku o duplikacji pracy (§3.4).

### 11.3 F4 istnieje, ale manifestuje się jako anulowany render #1 — kryterium §6.6 wymaga rewizji (zweryfikowane w kodzie 2026-08-01)

W baseline widać **jeden** wpis `pdf_first_page_render_timing` na wejście, nie dwa. Weryfikacja w kodzie wyjaśnia dlaczego — i **potwierdza, że F4 zachodzi**, tylko inaczej niż zakłada §6.6:

- Na wejściu strona 0 renderowana jest dwa razy przy różnych szerokościach: (1) `DocumentDetailScreen.kt:215` woła `loadDocument(id)` bez szerokości → `DEFAULT_TARGET_WIDTH_PX = 1200` → `renderPage(0, 1200)` (render #1); (2) `PdfWorkspaceContent` mierzy panel (`PdfViewerRoute.kt:332` `targetWidthPx = maxWidth.toPx()`, ≥ `MinRenderWidthPx=600`) — na urządzeniu testowym ~1080 px, **≠ 1200** — i `snapshotFlow { currentPage }` emituje 0 → `onVisiblePageChanged(0, ~1080)` → `renderPage(0, ~1080)` (render #2).
- **Dlaczego jeden log:** render #2 (`VISIBLE`) w `PdfViewerViewModel.kt:260` robi `visibleRenderJob?.cancel()` — anuluje korutynę render #1 zanim ta się zaloguje. Ale `page.render()` jest **niewywłaszczalny** (§7.1): anulowanie korutyny nie zatrzymuje natywnego renderu w locie, więc zmarnowana praca jest realna, tylko niewidoczna jako drugi log. Na wolniejszym urządzeniu (render #1 kończy się przed pomiarem) pojawią się **dwa** logi — klasyczny F4. Manifestacja jest zależna od czasu.

Konsekwencje dla Slice 3:
- **Slice 3 pozostaje uzasadniony** (usuwa obiektywną duplikację — wyjątek §3.4). Przewidziana z góry szerokość = zmierzona → oba wywołania `renderPage` mają tę samą szerokość → drugie trafia w guard `PdfViewerViewModel.kt:252-258` (`renderedPageWidths`/`pendingRenderWidths`) i **zwraca się bez uruchamiania renderu** → nie ma anulowanego render #1.
- **Kryterium §6.6 zrewidowane:** „dokładnie jeden `pdf_first_page_render_timing fromCache=false`" **nie jest** wiarygodnym sygnałem przed/po na tym urządzeniu (baseline już pokazuje jeden). Zamiast tego kryterium akceptacji Slice 3 to **test jednostkowy §6.5 przypadek 2** (dwa `renderPage` z tą samą szerokością → loader wołany raz) **oraz** brak anulowanego widocznego renderu na wejściu (opcjonalnie dołożyć licznik/log anulowań `visibleRenderJob` na czas weryfikacji Slice 3). Zaktualizować §6.6 przy realizacji Slice 3.

### 11.4 UWAGA: deszyfracja dominuje O i skaluje się nieliniowo (nowy finding, poza §2)

Zmierzony rozkład **O zimny (deszyfracja + otwarcie sesji)**: A (1 str.) 204 ms → B (3 str.) 272 ms → **C (14 str.) 16 782 ms**. Skok B→C to **~60×** przy ~4-5× stron — silnie nieliniowy. Źródło widać w markerach: `secure_pdf_materialize_timing durationMs≈16700 encrypted=true fileSizeBucket=1mb_10mb status=decrypted`, tuż za nim `pdf_viewer_readable_scope_timing durationMs≈16700`. Czyli **cały plik jest deszyfrowany/materializowany zanim pojawi się pierwsza strona**, a wynik **nie jest cache'owany na dysku** — każde zimne otwarcie C powtarza pełne ~16,7 s (status `cache_miss` przy każdym force-stopie).

Konsekwencje dla tej serii:
- Dla dużych/zaszyfrowanych plików T zimny jest zdominowany przez deszyfrację, na którą **żaden slice tego planu nie wpływa istotnie** — Slice 1 (warmup) zacznie ją tylko ~200 ms wcześniej (nakład nawigacji), co przy 16,7 s jest nieistotne. Próg §3.4 (T zimny, wariant A) mierzymy na **Dok B**, nie C — i słusznie, bo C mierzy inny problem.
- **To jest osobny finding, spoza mapy §2.** Kandydat na osobny ticket: deszyfracja strumieniowa / leniwa (materializować tylko to, co potrzebne do strony 0) albo cache zdeszyfrowanego pliku. **Nie poszerzamy o to tej serii** (zasada §12.4), ale warto zapisać — potencjalnie największy pojedynczy zysk dla dużych dokumentów, rząd wielkości większy niż cokolwiek w slice'ach 1-5.
- Anomalia wymaga potwierdzenia, że dotyczy klasy plików, nie jednego uszkodzonego dokumentu (id 6). Do sprawdzenia na drugim ~10-15-stronicowym pliku, zanim powstanie ticket.

**ROZPOZNANE 2026-08-01 — przyczyna źródłowa ustalona, spisana w osobnym tickecie.** Podczas rozpoznania (po wycofaniu Slice 4) prześledzono ścieżkę materializacji. Przyczyna: **cały plik jest bulk-deszyfrowany kluczem AES-256 backed przez StrongBox** (`DocumentEncryptionKeyProvider` z `setIsStrongBoxBacked(true)`); bulk-crypto przez secure element ma przepustowość rzędu setek KB/s → ~600 KB/s → 16,7 s dla ~10 MB. Nie algorytm ani dysk — architektura klucza. Konieczność deszyfracji **całego** pliku wynika z `PdfRenderer`, który wymaga kompletnego seekowalnego pliku (deszyfracja strumieniowa tylko strony 0 — **niewykonalna**). Właściwy fix: **envelope encryption z per-dokument DEK** (StrongBox owija DEK, bulk-crypto DEK-iem w software → setki MB/s, ~17 s → <1 s także za pierwszym razem) — duży ticket (nowy format + migracja + review bezpieczeństwa). Tańsza półka: reużycie zdeszyfrowanego cache dyskowego między procesami (dziś `reusableReadablePdfLocked` sprawdza tylko mapę in-memory) — pomaga tylko powtórnym otwarciom w 10-min TTL, o ile app-lock nie wyczyści cache. **Pełne rozpoznanie, opcje, ryzyka i pytania do Rafaela: `docs/codex/DECRYPTION_STRONGBOX_TICKET.md`. Plan A (envelope+DEK) — zatwierdzony kierunek „na później" (Rafael, 2026-08-01), jako osobny plan poza tą serią.**

---

## 12. Zasady prowadzenia tej serii

1. **Jeden slice = jeden commit.** Odwracalny osobno.
2. **Pomiar przed i po każdym slice.** Bez pomiaru slice nie jest ukończony, nawet jeśli kod działa.
3. **Slice bez zysku jest wycofywany, nie „zostawiany"** — chyba że korzysta z wyjątku o duplikacji pracy (§3.4). Precedens F12.
4. **Zakres jest wąski.** Napotkane po drodze poprawki, które nie należą do findingów §2, idą do osobnego ticketu.
5. **Ten plan jest plikiem nieśledzonym, dopóki ktoś go nie doda.** `docs/codex/DOCUMENT_OPEN_PERFORMANCE_PLAN.md` powstał jako untracked — trzeba go jawnie zastage'ować razem ze zmianą w `docs/README.md`, inaczej wypadnie z review i pierwszy slice trafi do przeglądu bez kontekstu, na którym się opiera. Sprawdź `git status` przed commitem Slice 0.
6. **Weryfikacja lokalna po każdym slice:**

```bash
./gradlew :feature:document:test :core:storage:test --console=plain
```

```bash
./gradlew :app:compileDebugKotlin :app:lintDebug --console=plain
```

Sprawdzając, czy czerwony test jest Twój, użyj `--rerun-tasks` — inaczej Gradle zwróci zielone bez wykonania.

---

## 13. Czego ten plan świadomie nie robi

- **Nie prowadzi kafelka do pełnego viewera.** Home → Detail to poprawny flow produktowy.
- **Nie zmienia jakości renderu.** F12 to rozstrzygnął pomiarem.
- **Nie wprowadza globalnego RGB_565.**
- **Nie usuwa martwej trasy** — decyzja A, osobny ticket (§10.1).
- **Nie zakłada progów 300/700 ms.** Progi pochodzą z baseline'u, nie z ambicji.
- **Nie traktuje `predictedDetailPreviewWidthPx` jako prawdy layoutowej.** To przewidywanie redukujące duplikację; zmierzona szerokość w `PdfWorkspaceContent` pozostaje autorytatywna (§6.2, §6.4).
