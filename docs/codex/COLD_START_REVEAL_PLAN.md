# Zimny start → gotowy Start — plan wykonania

**Closed — not part of the default read path.** Closed 2026-10-13; follow-up candidates in section 8. Current rules live in the owner documents (`docs/README.md`).

Wersja 2 (2026-10-12): po recenzji kolegi i ponownej analizie kodu. Zastępuje
wersję 1 z commita 7a6977d9 w całości.

## 1. Problem, pomiar i przyczyny

**Zgłoszenie (Rafael, 2026-10-12):** przy zimnym starcie najpierw widać pusty
Start, a lista PDF pojawia się chwilę później.

**Pomiar wstępny (A065, debug z `main` edf12463, 5 zimnych startów, tylko
logcat, czasy od `activity.on_create.start`):**

| Faza | Mediana | Zakres | Co widać |
| --- | --- | --- | --- |
| `Displayed` (pierwsza klatka) | +138 ms | 134–152 | pusta powłoka (`StartupState.Loading`) |
| `nav.route route=` | +131 ms | — | trasa jeszcze nieznana (`currentRoute == null`) |
| `documents.enter` | +245 ms | 236–254 | nadal pusto, trasa nadal `null` |
| `documents.first_frame` | +395 ms | 383–402 | fałszywy „pusty Start” |
| `nav.route route=documents` | +388 ms | 384–404 | trasa rozpoznana |
| pierwsza emisja `home_success` | +435 ms | 425–438 | prawdziwa lista, karty z zaślepkami |
| emisja z miniaturami | +656 ms | 643–666 | miniatury dochodzą do kart |

To jest pomiar diagnostyczny (debug, 5 prób). Nie zastępuje Slice 0; jego
wyniki są w sekcji 9 i korygują punkty 4 i „1–3 klatki” poniżej.

**Przyczyny potwierdzone w kodzie:**

1. **Fałszywy wynik Start.** `DocumentsListStreams.home()` startuje od
   `initialValue = DocumentsUiState.Success(documents = emptyList())`.
   `HomeDashboardContent` rysuje wtedy `HomeEmptyDashboard`, a
   `DocumentsScreenTopBar` chowa Szukaj i Import (`libraryEmpty`).
2. **Fałszywe foldery.** `DocumentsViewModel.folders` to
   `stateIn(..., emptyList())` i trafia do `home()`. Pierwsza emisja ma
   `folderCount=0`, następna już foldery.
3. **Pusta powłoka.** Do rozpoznania App Lock i flagi powitania
   `AppShellContent` celowo nie rysuje nic, a potem przez ~140 ms
   (`documents.enter` → `route=documents`) trasa jest `null`.
4. **Animacje wejścia na starcie — obalone przez Slice 0.** Sonda nie
   zarejestrowała żadnej animacji powłoki w 11/11 zimnych startów (hak
   sprawdzony testem na urządzeniu). Powód: przy `currentRoute == null`
   prezentacja to `TaskFullscreen`, więc dolny slot i Skanuj nie są złożone;
   składają się dopiero z trasą `documents`, od razu widoczne, a
   `animateFloatAsState` i `AnimatedVisibility` startują wtedy od wartości
   docelowej. `AnimatedContent` w `DocumentsScreenContent` też nie animuje,
   bo stan treści zostaje `Success` (fałszywy → prawdziwy). Pozostaje
   `AnimatedVisibility(heroVisible)` fałszywego pustego Startu. Uwaga: Slice 1
   wprowadza `Loading → Success`, więc fade 220 ms treści zacznie działać —
   ten wiersz 4.4 jest potrzebny, wiersze paska i Skanuj tylko obronnie.
5. **Miniatury po liście.** Karta prosi o miniaturę dopiero po złożeniu
   (`HomeDocumentCard` → `thumbnails.onRequest`). Resolver aktualizuje mapę,
   `home()` emituje ponownie, a potem Coil czyta plik. Między listą a
   miniaturami mija ok. 220 ms.
6. **Praca w tle w ścieżce startu.** `DocumentsRouteEffects` po pierwszej
   klatce Start woła `prewarmFullLibraryState()` (pełna biblioteka, emisja
   `success` ~+660 ms). Konkuruje to z miniaturami pierwszego ekranu.

## 2. Kontrakt UX

**Zwykły zimny start:** systemowy splash, potem gotowy Start. Lista,
miniatury pierwszego ekranu, nagłówek z akcjami, dolna nawigacja i Skanuj są
od pierwszej odsłoniętej klatki w spoczynku. Nic nie wjeżdża, nie zanika i
nie dochodzi po odsłonięciu.

**Wolny start (limit splasha minął):**

- Dane są, ale miniatury nie: Start z listą i zaślepkami miniatur, które
  dochodzą same.
- Danych nie ma: nagłówek Start bez akcji i statyczny skeleton kilku wierszy
  (bez shimmera, nazw, liczników i folderów). Wynik zastępuje skeleton jedną
  zmianą. Nagłówek, nawigacja i górna krawędź listy nie przesuwają się. Akcje
  nagłówka pojawiają się razem z wynikiem.
- Pusta biblioteka albo błąd: odpowiedni ekran dopiero po wyniku z bazy. Pusty
  Start nadal bez Szukaj i Importu (decyzja z #123 bez zmian).

**Reguła nadrzędna:** żaden element nie pojawia się po to, żeby za chwilę
zniknąć, i żaden stan domyślny nie udaje wyniku z bazy.

**Pierwszeństwo:** App Lock, powitanie, Detail z przypomnienia, odtworzony
stos i trwający przepływ skanu/importu nie czekają na bibliotekę.

**Animowane logo:** zasłania oczekiwanie na Androidzie 12+. Splash znika na
gotowości, nie na końcu animacji.

## 3. Granice

- Priorytety `resolveStartupState` zostają 1:1. Nowy kod tylko je czyta.
- Bez zmian tras, semantyki skanu/importu/zapisu, onboardingu, App Lock,
  deep linku przypomnień, kluczy lokalizacji i analityki.
- Splash nie przyspiesza aplikacji. Skracanie startu (~100 ms
  `StartupState.Loading`, ~145 ms pierwszego złożenia Start, wcześniejsze
  rozwiązywanie miniatur) to osobny follow-up, mierzony po Slice 4.
- Nagranie ekranu biblioteki Rafaela tylko za jego wyraźną zgodą w danym
  kroku. Domyślny dowód to sonda stanów (same nazwy i czasy).
- Logi i ślady: nazwy stanów, powody, czasy i liczby. Bez tytułów, folderów,
  ścieżek, URI i treści.

## 4. Architektura

### 4.1 Bramka odsłonięcia — jeden właściciel w `:app`

`navigation/StartupReveal.kt`: model, czysta funkcja decyzji i stan bramki.

```kotlin
internal sealed interface StartupRevealDecision {
    data object Hold : StartupRevealDecision
    data class Release(val reason: StartupRevealReason) : StartupRevealDecision
}

internal enum class StartupRevealReason {
    READY, LOCKED, WELCOME, OTHER_ROUTE, ACQUISITION, CAP_THUMBNAILS, CAP_LOADING
}

internal sealed interface RouteResolution {
    data object Pending : RouteResolution
    data class DocumentsTab(val entryId: String) : RouteResolution
    data object Welcome : RouteResolution
    data object Other : RouteResolution
}

internal enum class DocumentsReadiness { NONE, DATA_PLACED, SETTLED }

internal fun startupRevealDecision(
    startupState: StartupState,
    route: RouteResolution,
    deepLinkPending: Boolean,
    acquisitionInProgress: Boolean,
    readyEntryId: String?,
    readiness: DocumentsReadiness,
    elapsedMillis: Long,
    capMillis: Long
): StartupRevealDecision
```

Tabela decyzji, w tej kolejności:

| # | Warunek | Decyzja |
| --- | --- | --- |
| 1 | `elapsed >= cap` i `readiness >= DATA_PLACED` dla bieżącego wejścia | `Release(CAP_THUMBNAILS)` |
| 2 | `elapsed >= cap` | `Release(CAP_LOADING)` |
| 3 | `StartupState.Loading` | `Hold` |
| 4 | `StartupState.Locked` | `Release(LOCKED)` — nakładkę rysuje powłoka, nie NavHost |
| 5 | `acquisitionInProgress` | `Release(ACQUISITION)` — ekran należy do przepływu skanu |
| 6 | `route == Pending` | `Hold` |
| 7 | `route == Welcome` | `Release(WELCOME)` |
| 8 | `route == Other` | `Release(OTHER_ROUTE)` |
| 9 | `DocumentsTab` i `deepLinkPending` | `Hold` — za chwilę nawigacja do Detail (wtedy wiersz 8) |
| 10 | `DocumentsTab(id)`, `readyEntryId == id`, `readiness == SETTLED` | `Release(READY)` |
| 11 | w pozostałych przypadkach | `Hold` |

Zasady:

- **Zatrzask.** `StartupRevealGate` (jedna instancja na Activity) po
  pierwszym `Release` już nigdy nie wraca do `Hold`. Powód i
  `startup.reveal reason=...` publikuje dokładnie raz.
- **Zegar monotoniczny.** Punkt zero to `SystemClock.uptimeMillis()`
  zapisane jako pierwsza instrukcja `MainActivity.onCreate`. Funkcja dostaje
  gotowe `elapsedMillis`, testy wstrzykują liczby.
- **Lekki warunek.** `setKeepOnScreenCondition { gate.holding }` tylko czyta
  pole. Decyzja jest liczona w kompozycji `NavGraph`, gdy zmienia się
  któreś wejście. Limit sprawdza jednorazowy `Handler.postAtTime` na
  `start + cap`, żeby zadziałał także bez rekompozycji.
- **Gotowość z bieżącego wejścia.** `readyEntryId` to `NavBackStackEntry.id`
  wejścia, które zgłosiło gotowość. Zgłoszenie z innego wejścia albo z
  poprzedniej Activity nie zwalnia splasha.
- **Rotacja i odtworzenie.** Nowa Activity ma nową bramkę w `Hold`.
  ViewModele przeżywają, więc Start zgłasza `SETTLED` w pierwszym layoucie i
  splash puszcza w tej samej klatce. Przy rotacji system nie pokazuje splasha;
  bramka nie może wstrzymać rysowania o więcej niż jedną klatkę (test w Slice 3).

`RouteResolution` mapuje się raz, w jednym miejscu, z `currentBackStackEntry`:
`null` → `Pending`, `Routes.DOCUMENTS` / `Routes.FOLDERS` / `Routes.FAVORITES`
→ `DocumentsTab(entry.id)`, `Routes.WELCOME_VALUE` → `Welcome`, każda inna →
`Other`. Bez porównywania surowych tras w innych miejscach.

`deepLinkPending` pochodzi z istniejącego `ReminderDeepLinkRequests.pending`.
`acquisitionInProgress` to istniejące `documentAcquisitionInProgress` z
`NavGraph`.

### 4.2 Gotowość zgłaszana przez ekran list — `:feature:document`

Granica przez jawny parametr (wzorzec `SettingsPlatformHost`, nie
CompositionLocal): `DocumentsRouteChrome` dostaje
`startupReveal: DocumentsStartupReveal`:

```kotlin
class DocumentsStartupReveal(
    val pending: Boolean,
    val onReadiness: (DocumentsReadiness) -> Unit
)
```

`:app` wiąże `onReadiness` z `gate.report(entryId, readiness)` dla tego
`backStackEntry`. Domyślna wartość to `pending = false` i no-op, więc testy i
inne miejsca bez splasha działają jak dziś.

Jak ekran ustala gotowość (tylko gdy `pending == true`):

- `DATA_PLACED`: ekran dostał stan różny od `Loading` (`Success`, `Empty`,
  `Error`), a korzeń rozstrzygniętej treści został ułożony
  (`Modifier.onPlaced` na korzeniu gałęzi wyniku, nie na skeletonie). Nie
  czeka na draw, bo trzymany splash blokuje pre-draw.
- `SETTLED`: `DATA_PLACED` oraz wszystkie karty pierwszego ekranu mają
  rozstrzygniętą miniaturę. Karta jest rozstrzygnięta, gdy
  `thumbnailRef == null` (zaślepka to stan końcowy) albo obraz zgłosił sukces
  lub błąd. Pierwszy ekran to elementy widoczne w
  `listState.layoutInfo.visibleItemsInfo` po pierwszym layoucie. Dla
  `Empty` i `Error` `SETTLED` następuje razem z `DATA_PLACED`.

Do tego `BeamThumbnail` (`:core:ui`) dostaje opcjonalne
`onLoadSettled: ((success: Boolean) -> Unit)?`, wołane z `onSuccess` i
`onError` `SubcomposeAsyncImage`. Istniejące `onLoadFailed` zostaje bez zmian.

To samo zgłoszenie obsługuje Foldery i Ulubione (ten sam `DocumentsRoute`):
odtworzony stos na innej zakładce też czeka na swój wynik, nie na Start.

### 4.3 Prawdziwe `Loading` i kompletny pierwszy wynik

- `home()` startuje od `DocumentsUiState.Loading`.
- Foldery dla strumieni bez sztucznej wartości: w `DocumentsViewModel`
  prywatne `loadedFolders: StateFlow<List<FolderItem>?>` (`stateIn(...,
  null)` z `folderActions.observeFolders()`) jest jedynym źródłem.
  `home()` i `library()` dostają `loadedFolders.filterNotNull()`. Publiczne
  `folders: StateFlow<List<FolderItem>>` zostaje, wyprowadzone z
  `loadedFolders` przez `orEmpty()`, więc jego konsumenci
  (`DocumentsRouteBinding:82`, akcje w ViewModelu `:267`/`:273`, wyszukiwanie
  folderów) działają jak dziś. Jedna subskrypcja Room, bez drugiego zapytania.
- `library()` już startuje od `Loading`. Bez zmian, poza folderami.
- Miniatury i daty nie blokują `DATA_PLACED`. Miniatury liczą się dopiero do
  `SETTLED` (4.2).

### 4.4 Odsłonięcie w spoczynku

Dopóki `startupReveal.pending == true` (Start) albo `gate.holding == true`
(powłoka), animacje wejścia działają jak przy ograniczonym ruchu, czyli
skokowo. Wykorzystujemy istniejące gałęzie `reducedMotion`, bez nowych
ścieżek:

| Miejsce | Dziś | Pod splashem |
| --- | --- | --- |
| `shellLayerMotion` (pasek dolny) | `tween(durationSelectionSwap)` | `snap()` |
| `ShellScanActionWithMenu` (Skanuj) | `fadeIn()` | `EnterTransition.None` |
| `DocumentsScreenContent` `Loading → wynik` | fade 220 ms | bez animacji |
| `HomeEmptyDashboard` (`heroVisible`) | wejście animowane | widoczny od razu |

Po odsłonięciu wszystko wraca do dzisiejszego zachowania. Na wolnej ścieżce
(po limicie) zamiana skeleton → wynik używa dzisiejszego fade.

### 4.5 Start w `Loading`

- `DocumentsScreenModes`: Start w `Loading` to nadal Start, z `HomeTopBar`,
  a nie ogólnym `DocumentsTopBar`. Akcje nagłówka `null` aż do wyniku.
- Treść: pusta, a skeleton dopiero, gdy `Loading` trwa ≥
  `HOME_SKELETON_DELAY_MS` od złożenia Start (start 150 ms, strojone na
  urządzeniu). Chroni to wejścia poza zimnym startem przed mignięciem.
- Skeleton: statyczne wiersze z tokenów geometrii karty Start (wzorzec
  `FolderHubLoadingRow`), zaczyna się w tym samym miejscu co pierwszy element
  listy. Bez spinnera; `LoadingContent` zostaje dla innych ekranów.
- `documentsScreenModesOf` ma już 8 parametrów (limit z Development Rules).
  Nowe wejście idzie w istniejący obiekt albo przez wyodrębnienie, nie jako
  dziewiąty parametr.

### 4.6 Praca w tle po odsłonięciu

`prewarmFullLibraryState()` i podobna praca uruchamiana „po pierwszej klatce
Start” startuje po odsłonięciu, nie pod splashem. Pod splashem pierwsza
klatka jest tylko złożona, nie pokazana. Po odsłonięciu (albo od razu, gdy
`pending == false`) zachowanie jak dziś. Znacznik `documents.first_frame`
zostaje; dochodzą `documents.data_ready` i `documents.settled`.

### 4.7 Splash, motyw i TTFD

- `androidx.core:core-splashscreen` w `gradle/libs.versions.toml` (AndroidX,
  bez sieci). Przed dodaniem sprawdzić licencję, rozmiar APK i brak
  uprawnień wg Development Rules → Dependency Rules.
- `Theme.BeamDocs.Starting` (parent `Theme.SplashScreen`,
  `postSplashScreenTheme = @style/Theme.BeamDocs`) w `values` i
  `values-night`. Tło równe tłu Start (`MaterialTheme.colorScheme.background`
  z `:core:ui`), ikona statyczna do Slice 5.
- `MainActivity`: `installSplashScreen()` przed `super.onCreate`, zaraz po
  zapisaniu punktu zero zegara.
- `ReportDrawnWhen { gate.released }` (activity-compose 1.9.3 to wspiera), więc
  TTFD = moment odsłonięcia.
- `Displayed`/TTID po zmianie przesunie się świadomie w okolice odsłonięcia.
  To nie jest regresja; porównujemy TTFD i `documents.settled`.

### 4.8 Limit splasha

- Mierzony od `onCreate`, zegar monotoniczny.
- Wartość z Slice 0: `cap = min(1000, max(900, 1,3 × max(settled)))` ms
  z serii pomiarowej. Twarda górna granica 1000 ms (całość od dotknięcia
  ikony ~1,1 s).
- Po limicie wiersze 1–2 tabeli: z danymi Start z zaślepkami, bez danych
  skeleton.

## 5. Slice'y

Każdy slice to osobny commit na `codex/cold-start-reveal` i działa
samodzielnie. PR po Slice 4, zanim zaczniemy animację logo.

### Slice 0 — sonda i baseline

1. Sonda tylko w debug: zapis zmian stanu do bufora w pamięci (nie log na
   klatkę). Stany: `shell-blank`, `home-empty-welcome`, `home-loading`,
   `home-skeleton`, `home-content-placeholders`, `home-content-settled`,
   `chrome-animating`. Bufor wypisany jednym logiem po 3 s od `onCreate`.
2. Tor A, funkcjonalny (debug + sonda): 10 zimnych startów, sekwencja stanów.
3. Tor B, czasowy (`benchmarkRelease`, bez sondy):
   `ColdStartBenchmark` w `:benchmark` ze `StartupTimingMetric`, 2 serie po
   15 iteracji (z ochroną powiadomień jak w istniejących benchmarkach).
   Raport: mediana, min, max i wszystkie wartości. Bez p95 przy < 30
   próbach.
4. Z toru B wyznaczyć `cap` (4.8) i próg szumu (różnica median dwóch serii).

**Done:** tabela w sekcji 9; sekwencja dziś: `shell-blank →
home-empty-welcome → home-content-placeholders → home-content-settled`.

Odstępstwo (2026-10-12): tor B nie może być „bez sondy”, bo Slice 4
porównuje TTFD z dzisiejszym `settled`, a `StartupTimingMetric` bez
`reportFullyDrawn` zna tylko TTID. Sonda otwiera okno także w release, ale
wyłącznie gdy `Trace.isEnabled()` (Macrobenchmark); wtedy nie loguje, tylko
emituje sekcje async `StartupProbe.ToContent`, `StartupProbe.ToSettled`,
`StartupProbe.EmptyWelcome`, które czyta `StartupProbeMetric` w
`ColdStartBenchmark`. Zwykły start użytkownika release jej nie uruchamia.

### Slice 1 — prawdziwe `Loading` i kompletny wynik (`:feature:document`)

Zakres: 4.3 i 4.5 bez skeletona (treść `Loading` pusta). Pliki:
`DocumentsListStreams`, `DocumentsViewModel`, `DocumentsScreenModes`,
`DocumentsScreenContent`, `DocumentsScreen` (nagłówek).

Testy jednostkowe:

- `home()`: pierwszy stan `Loading`; dokumenty przed folderami nadal dają
  `Loading`; `Empty` dopiero po wyniku obu źródeł; `Error` z `catch`.
- `DocumentsScreenModesTest`: Start-`Loading` daje nagłówek Start, bez
  powitania, bez spinnera i bez akcji.
- Publiczne `folders` emituje to samo co dziś (pusta lista przed odczytem).

**Done:** sonda: brak `home-empty-welcome` przy niepustej bibliotece.

### Slice 2 — skeleton i stabilność nagłówka (`:feature:document`)

Zakres: skeleton z opóźnieniem (4.5), akcje razem z wynikiem.

Testy Compose (`mainClock.autoAdvance = false`, `advanceTimeBy`):

- przed `HOME_SKELETON_DELAY_MS` brak skeletona, w pierwszej klatce po
  granicy jest (asercje na granicy klatki, bo zegar zaokrągla);
- skeleton nie zawiera tekstu, liczników ani nazw folderów;
- bounds `HomeTopBar` (lewy górny róg, wysokość), dolnej nawigacji i górnej
  krawędzi listy identyczne w `Loading`, skeletonie i wyniku;
- brak `LoadingContent` na Start;
- przy wyniku `Empty` akcje nagłówka nie pojawiają się w żadnej klatce.

**Done:** testy zielone, PL/DE i 150%/200% czcionki dla nagłówka w `Loading`.

### Slice 3 — bramka i splash (`:app` + kontrakt w `:feature:document`)

Zakres: 4.1, 4.2 (tylko `DATA_PLACED`; `SETTLED = DATA_PLACED` do Slice 4),
4.4, 4.6, 4.7.

Przed dodaniem kodu: `NavGraph.kt` ma 441 linii (> 400). Wiring bramki idzie
do nowego `StartupReveal.kt`; jeśli gate rozmiaru obejmuje `NavGraph.kt`,
najpierw wyodrębnić niezwiązane funkcje czyste z dołu pliku
(`shouldMoveTaskToBackOnTopLevelBack` i sąsiednie) do istniejącego pliku
pomocniczego.

Testy jednostkowe `startupRevealDecision` — każdy wiersz tabeli 4.1 oraz:

- limit przy `cap-1`, `cap`, `cap+1` dla każdego `StartupState`;
- `Pending` trzyma bez względu na gotowość;
- gotowość z innego `entryId` nie zwalnia;
- `deepLinkPending` trzyma na Start, a po trasie Detail zwalnia z
  `OTHER_ROUTE`;
- `acquisitionInProgress` zwalnia;
- `Error` i `Empty` zwalniają jako `READY`;
- zatrzask: po `Release` żadna kombinacja nie daje `Hold`, powód publikowany
  raz.

Testy instrumentalne (`:app` androidTest):

- App Lock: nakładka widoczna bez czekania na bibliotekę, Start nie jest
  złożony pod spodem (istniejąca reguła `AppShellContent`);
- rotacja po odsłonięciu: brak ponownego trzymania;
- zimny start z przypomnieniem: odsłonięcie na Detail.

**Done:** tor A: `splash → home-content-placeholders → home-content-settled`
bez `shell-blank`, `home-empty-welcome` i `chrome-animating` po odsłonięciu;
debugowe spowolnienie bazy daje `splash → cap → home-skeleton → wynik`.

### Slice 4 — miniatury pierwszego ekranu w gotowości

Zakres: `SETTLED` z 4.2 i `BeamThumbnail.onLoadSettled`.

Testy:

- karta bez `thumbnailRef` jest rozstrzygnięta od razu;
- błąd obrazu też rozstrzyga (zaślepka błędu to stan końcowy);
- `SETTLED` tylko dla elementów z `visibleItemsInfo`, nie całej listy;
- `:core:ui` contract test `BeamThumbnail`: `onLoadFailed` bez zmian.

Pomiar: tor A i B jak w Slice 0, plus 3 starty z App Lock, 1 z powiadomienia
i, jeśli Rafael udostępni czystą instalację testową, 1 pierwsze uruchomienie.

**Done (kryteria akceptacji):**

- zwykły start: 0 klatek `shell-blank`, `home-empty-welcome`,
  `home-skeleton`, `home-content-placeholders` i `chrome-animating` po
  odsłonięciu, w 10/10 startów toru A;
- powód `READY` w ≥ 9/10 startów toru A; każdy `CAP_*` opisany;
- TTFD (mediana toru B) ≤ dzisiejsza mediana `settled` + próg szumu;
- App Lock, powitanie i przypomnienie: powód `LOCKED` / `WELCOME` /
  `OTHER_ROUTE`, bez czekania na bibliotekę;
- device QA Rafaela, potem PR.

### Slice 5 — animowane logo (osobny PR, po akceptacji ruchu)

1. Wektor obecnego logo. Dziś to PNG (`ic_launcher_selected_art.png`), a
   `ic_launcher_foreground.xml` to stara, nieużywana ikona.
2. Projekt ruchu w canvas/mockupie do akceptacji Rafaela przed kodem.
   Długość z mediany TTFD toru B (dziś ~0,5 s), maksymalnie 1000 ms. Sylwetka
   logo czytelna w każdym momencie przerwania.
3. Zasoby: statyczny wektor w `res/drawable` (Android 8–11),
   `AnimatedVectorDrawable` w `res/drawable-v31`
   (`windowSplashScreenAnimatedIcon`).
4. Splash znika na gotowości, nie na końcu animacji.

**Done:** zatwierdzony ruch, QA na Androidzie 12+ (A065) i, jeśli dostępny,
na starszym.

### Slice 6 — dokumentacja

- `BeamDocs_App_Flow.md` → First Launch / Start: bramka, pierwszeństwo,
  limit, wolna ścieżka.
- `BeamDocs_UI_System.md` → Empty, Loading And Error States: wiersz „Start
  loading”; reguła „odsłonięcie w spoczynku”.
- `BeamDocs_Project_Memory.md`: decyzja, liczby z sekcji 9, semantyka
  TTID/TTFD.
- Sekcja 9 tego planu.

## 6. Ryzyka

| Ryzyko | Kontrola |
| --- | --- |
| Splash wisi | limit przez `Handler.postAtTime` niezależny od kompozycji; zatrzask; testy `cap±1` |
| Nothing OS (`NtStartingWindowManagerImpl`) obsługuje starting window po swojemu; przy relaunchu nie rysował go wcale | QA na A065 w Slice 3: zimny, ciepły, rotacja, powrót z tła |
| Tryb ciemny aplikacji przy jasnym systemie: splash rysuje system | zmierzyć w Slice 3; poprawka przez `UiModeManager#setApplicationNightMode` (API 31+) jako osobny follow-up |
| Dłuższy splash bez zysku | TTFD toru B; brak regresji ponad próg szumu |
| Sonda zaburza pomiar | tor A i tor B rozdzielone |
| Zmiana źródła folderów zmienia konsumentów | publiczne `folders` bez zmiany typu; test, że konsumenci widzą to samo |
| Benchmark na prywatnej bibliotece | tylko czasy i nazwy sekcji, bez zrzutów i dumpów UI |

## 7. Weryfikacja

Podczas pracy:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:compileDebugKotlin --console=plain
git diff --check
```

Przed uznaniem slice'a za gotowy:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
```

Slice 2: androidTest `:feature:document` dla nowych testów Compose.
Slice 3: androidTest `:app` dla testów instrumentalnych. Slice 2 i 5: gate
`ui` przed PR.

## 8. Poza zakresem (kandydaci na follow-up po Slice 4)

- Krótszy `StartupState.Loading` (~100 ms: App Lock i flaga powitania).
- Lżejsze pierwsze złożenie Start (~145 ms).
- ~~Rozwiązywanie miniatur pierwszego ekranu już przy emisji danych zamiast po
  złożeniu karty.~~ Zrobione 2026-10-13, wynik w 9.8.
- Tryb ciemny aplikacji na splashu.

## 9. Status

- 2026-10-12: wersja 2 planu; pomiar wstępny w sekcji 1.
- 2026-10-12: Slice 0 zrobiony (A065, Android 16, gałąź
  `codex/cold-start-reveal`). Biblioteka testowa = prawdziwa biblioteka
  Rafaela; zapisano tylko nazwy stanów, liczby i czasy.

- 2026-10-13: Slice 6 — dokumenty właścicielskie: `BeamDocs_App_Flow.md`
  (Cold Start Reveal), `BeamDocs_UI_System.md` (Start loading, reguła
  odsłonięcia w spoczynku, ruch logo splasha), `BeamDocs_Project_Memory.md`
  (decyzja, liczby, semantyka TTID/TTFD). Plan zamknięty; dalsze skracanie
  startu to sekcja 8.

### 9.1 Tor A — sekwencja stanów (debug + sonda, 11 zimnych startów)

Czasy od pierwszej instrukcji `onCreate`. Sekwencja identyczna w 11/11:
`shell-blank → nav-other → home-empty-welcome → home-content-placeholders →
home-content-settled`, `chrome-rest` przez cały czas.

| Stan (pierwsze wejście) | Mediana | Min | Max |
| --- | --- | --- | --- |
| `shell-blank` | +193 | 182 | 210 |
| `nav-other` (NavHost złożony, Start bez treści) | +304 | 281 | 313 |
| `home-empty-welcome` (fałszywy pusty Start) | +353 | 327 | 360 |
| `home-content-placeholders` | +602 | 583 | 622 |
| `home-content-settled` (5/5 kart) | +920 | 883 | 965 |

Fałszywy pusty Start w debug trwa 251 ms (242–282), nie 1–3 klatki.
Wszystkie wartości: `shell-blank` 193, 195, 191, 194, 197, 210, 204, 187,
182, 184, 193; `settled` 925, 919, 915, 917, 965, 922, 920, 935, 964, 883,
907.

### 9.2 Tor B — czasy (`benchmarkRelease`, `CompilationMode.Partial()`, 2 × 15)

| Metryka | Seria A med (min–max) | Seria B med (min–max) | Różnica median |
| --- | --- | --- | --- |
| `timeToInitialDisplayMs` | 306,3 (247,8–364,3) | 304,2 (249,6–351,6) | 2,1 |
| `probeToContentMs` (od `onCreate`) | 165,2 (145,1–202,4) | 166,1 (144,2–195,4) | 0,9 |
| `probeToSettledMs` (od `onCreate`) | 252,4 (225,5–297,4) | 249,6 (222,6–292,7) | 2,8 |
| `launchToSettledMs` (od `launching:`) | 453,7 (429,3–496,3) | 463,4 (397,3–501,7) | 9,7 |
| `probeEmptyWelcomeMs` | 60,7 (57,1–76,8) | 61,8 (60,5–79,7) | 1,1 |

Wszystkie wartości `launchToSettledMs`: A 454, 454, 447, 478, 451, 439, 432,
429, 494, 464, 444, 468, 454, 496, 448; B 479, 486, 442, 397, 471, 448, 474,
430, 489, 455, 463, 502, 441, 445, 471 (mediana łączna 454). W release
fałszywy pusty Start stoi ~61 ms, a od `launching:` do `onCreate` mija
~200 ms (proces i `Application`), poza zasięgiem bramki.

### 9.3 Wnioski dla kolejnych slice'ów

- **Limit:** `max(probeToSettledMs) = 297,4` → `1,3 × 297,4 = 387` →
  `cap = min(1000, max(900, 387)) = 900 ms` od `onCreate`.
- **Próg szumu:** 10 ms dla czasów od `launching:` (różnica median
  `launchToSettledMs`), 3 ms dla czasów od `onCreate`.
- **Kryterium TTFD w Slice 4:** mediana TTFD ≤ 454 + 10 ms.
- Przyczyna 4 z sekcji 1 obalona (patrz tam).
- Powiadomienia: brak nowych `notification_alert` w czasie toru B.

### 9.4 Slice 1 — tor A (debug + sonda, 10 zimnych startów)

`home()` startuje od `Loading`, foldery czekają na pierwszy odczyt, Start w
`Loading` to nagłówek Start bez akcji nad pustą treścią. Sekwencja w 9/9
pełnych startach: `shell-blank → nav-other → home-loading →
home-content-placeholders → home-content-settled`. **`home-empty-welcome`:
0/10** (Done Slice 1).

| Stan (pierwsze wejście) | Mediana (9 startów) | Min | Max |
| --- | --- | --- | --- |
| `home-loading` | +354 | 345 | 940 |
| `home-content-placeholders` | +565 | 551 | 1202 |
| `chrome-animating(content-fade)` | +752 | 739 | 1413 |
| `home-content-settled` (5/5 kart) | +911 | 872 | 1529 |

- Start 5: okno sondy (3 s) skończyło się w `shell-blank` od +952 ms, start 6
  też wolny (`shell-blank` +669). Oba przed NavHost, więc poza zmianą tego
  slice'a; nie liczone do median.
- Zgodnie z sekcją 1 pkt 4: `Loading → Success` uruchamia teraz fade treści
  (`content-fade` do ~+990). Usuwa go Slice 3 (4.4).

### 9.5 Slice 2 — skeleton Startu

- `HomeLoadingContent` (`home/HomeLoadingContent.kt`): pusto, a po
  `HOME_SKELETON_DELAY_MS = 150` statyczny skeleton: blok nagłówka sekcji
  (wysokość jednej linii `BeamType.sectionHeader`, mierzona, nie rysowana) i 4
  wiersze z geometrii karty Start. Blok wspólny z hubem folderów
  (`components/ListSkeletonBlock.kt`). Stan sondy `home-skeleton`.
- Decyzja o pokazaniu zapada w kompozycji: strona, którą wynik już zastępuje
  (`EnterExitState.PostExit`), nie zaczyna pokazywać skeletonu. Test
  `fastResultReplacesTheBlankPageWithoutASkeleton` złapał wersję z warunkiem
  w `LaunchedEffect` (opóźnienie kończyło się przed kompozycją wyniku).
- `HomeStartLoadingInstrumentedTest` (6 testów × czcionka 1 / 1,5 / 2): granica
  opóźnienia, szybki wynik bez skeletonu, brak tekstu i spinnera, stały
  nagłówek (lewo, góra, wysokość), górna krawędź listy i pierwszy wiersz w tym
  samym miejscu co pierwsza karta (±1 px), akcje nagłówka nigdy przy `Empty`,
  razem z wynikiem przy `Success`. Mutacje (bez warunku `PostExit`; akcje w
  `Loading`) dają 9 porażek.
- Dolna nawigacja: należy do powłoki w `:app` i nie zależy od stanu treści;
  nie da się jej sprawdzić w teście `:feature:document`.
- PL/DE: nagłówek w `Loading` to sam znak słowny BeamDocs, skeleton nie ma
  tekstu, więc język nie zmienia układu. Skala czcionki pokryta testem.
- Do Slice 3: przy zimnym starcie debug `Loading` trwa ~210 ms (9.4), więc
  skeleton mignie na ~60 ms przed listą. Pod splashem ze Slice 3 nie będzie
  widoczny; opóźnienie stroić po Slice 3.

### 9.6 Slice 3 — bramka i splash

- `navigation/StartupReveal.kt` w `:app`: tabela 4.1 jako czysta
  `startupRevealDecision`, `routeResolutionOf` (jedyne miejsce mapowania tras),
  `StartupRevealGate` z zatrzaskiem i jednorazową publikacją powodu
  (`startup.reveal reason=...` i wpis `reveal(...)` w sondzie),
  `StartupRevealEffect` (wejścia z `SideEffect` po każdej kompozycji do
  odsłonięcia). `MainActivity`: zegar `SystemClock.uptimeMillis()` jako
  pierwsza instrukcja `onCreate`, `installSplashScreen()` przed
  `super.onCreate`, widok splasha przejęty przez `setOnExitAnimationListener`
  i trzymany nad treścią do odsłonięcia (zdejmowany przez `post`), limit przez
  `Handler.postAtTime` (`STARTUP_REVEAL_CAP_MILLIS = 900`), `ReportDrawnWhen`.
- Kontrakt `DocumentsStartupReveal(pending, onReadiness)` i `DocumentsReadiness`
  w `:ui:document-contract` (gate `:app` dopuszcza z pakietu listy tylko punkty
  wejścia trasy), przekazywany w `DocumentsRouteChrome` dla Start, Folderów i
  Ulubionych (lista filtrowana to trasa `Other`, bez kontraktu). Zgłoszenie
  robi `StartupReadinessReport` w `:feature:document`. Pod splashem: `Loading → wynik` bez fade,
  powitanie pustego Startu bez wjazdu, `prewarmFullLibraryState()` po
  odsłonięciu. Znaczniki `documents.data_ready` i `documents.settled`.
- `androidx.core:core-splashscreen` 1.0.1: AndroidX, Apache 2.0, bez uprawnień
  i bez sieci. `Theme.BeamDocs.Starting` na `MainActivity`, ikona = ikona
  aplikacji (statyczna do Slice 5).

Odstępstwa od 4.x, świadome:

- **Bez `setKeepOnScreenCondition`** (korekta 4.1/4.2 po torze A). Warunek
  blokuje każde rysowanie, a Compose mierzy i układa zmieniony ekran podczas
  rysowania: Start pod splashem nigdy nie ułożył wyniku, a każdy start kończył
  się `CAP_LOADING` (pierwszy pomiar: `nav-other` aż do odsłonięcia). Splash
  jest teraz widokiem nad treścią, która normalnie się składa, układa i rysuje.
  Testy bez prawdziwego splasha tego nie łapią; dowodem jest tor A.
- **„Inna trasa” liczy się dopiero, gdy host nie pokazuje nic innego**
  (`visibleEntries.size <= 1`). Przypomnienie otwiera Detail nad Startem;
  zwolnienie przy samej zmianie trasy pokazywało przez ~300 ms Start w
  `Loading` ze skeletonem, zanim Detail go zastąpił. Przejścia NavHost
  rozpoczęte pod splashem używają gałęzi ograniczonego ruchu.
- **Gotowość klatkę po wyniku.** Znacznik gotowości uzbraja się w klatce po
  złożeniu wyniku i zgłasza przy ułożeniu. Powód: powłoka dowiaduje się o
  pustym Starcie (Skanuj znika) z opóźnieniem jednej klatki; zgłoszenie w
  klatce wyniku pokazałoby Skanuj, który zaraz zanika. Koszt: jedna klatka
  splasha więcej. Test łapie zgłoszenie w klatce wyniku.
- **`SETTLED` razem z `DATA_PLACED`** do Slice 4 (miniatury).
- **Powłoka pod splashem** dostaje `snap` przez `LocalStartupRevealHolding`
  (CompositionLocal tylko w `:app`): `BottomShellSlot` i
  `ShellScanFloatingAction` mają już po 8 parametrów. Korzysta z istniejących
  gałęzi `reducedMotion` (`rememberShellReducedMotion`), także w szynie.
- **Kolor splasha** to zasób `beam_start_background` w `values` i
  `values-night` zamiast dwóch stylów; `StartingThemeColorsTest` pilnuje
  równości z `BackgroundLight`/`BackgroundDark` z `:core:ui`.
- **Powód `NO_SPLASH`** dla hosta bez splasha (domyślny `NavGraph`, testy).
- `NavGraph.kt` 441 → 268 linii: nakładki przepływu skanu przeniesione bez
  zmian do `ScanFlowCovers.kt`, warunek trwającego skanu/importu do
  `ScanFlowUiState.documentAcquisitionInProgress` (funkcja `NavGraph` mieści
  się w limicie 120 linii). `AppShellSurface` podaje
  `LocalStartupRevealHolding` i deleguje do `AppShellLayers`. `NavGraph` jest
  teraz `internal` (typ bramki jest `internal`).

Testy: `StartupRevealDecisionTest` (10, każdy wiersz tabeli, limit `cap-1`/
`cap`/`cap+1` dla każdego `StartupState`, obce wejście, przypomnienie,
mapowanie tras), `StartupRevealGateTest` (8: zatrzask, powód raz, limit bez
rekompozycji, raport z innego wejścia, brak obniżenia gotowości),
`StartingThemeColorsTest`, `StartupStateRecorderTest` (+1),
`DocumentsStartupRevealInstrumentedTest` (6, A065: zgłoszenie dopiero klatkę
po wyniku i raz, brak fade pod splashem i fade bez niego, powitanie w miejscu,
`Error` jako wynik, hub folderów w trakcie ładowania nie zgłasza). Mutacje:
4 w `:feature:document` → 4 porażki; 4 w tabeli i bramce → 7 porażek.
`StartupRevealInstrumentedTest` w `:app` (App Lock bez hosta nawigacji,
przypomnienie odsłania na Detail, gotowy Start trzyma najwyżej jedną klatkę)
— 3/3 na A065 (za zgodą Rafaela; aplikacja debug została zainstalowana).

Tor A (A065, Android 16, debug + sonda, dane testowe; tylko nazwy stanów i
czasy, od `onCreate`):

| Scenariusz | Wynik | Odsłonięcie |
| --- | --- | --- |
| Zimny start, 10 × | `READY` 9/10, `CAP_THUMBNAILS` 1/10 | +786…+912 ms |
| Ciepły start (Back, ponowne uruchomienie), 3 × | `READY` 3/3 | +350…+422 ms |
| Gorący start (z tła) | bez `onCreate`, bez splasha | — |
| Rotacja, 4 × | `READY` 4/4, system nie pokazuje splasha, treść rysuje się od razu | 12–35 ms po trasie |
| Zimny start z przypomnienia, 3 × | `OTHER_ROUTE` 3/3, Start znika pod splashem | ~+690 ms |
| Zimny start z włączonym App Lock, 3 × | `LOCKED` 3/3, Start niezłożony pod nakładką (`shell-locked`, bez `nav-other`) | +253…+263 ms |
| Spowolniony odczyt Startu (+1,5 s, łatka tylko lokalna), 3 × | `CAP_LOADING` 3/3: skeleton spod splasha, wynik z fade ~+2000 | +894 ms |

- Po odsłonięciu w zwykłym starcie: 0 × `shell-blank`, `home-empty-welcome`,
  `home-skeleton`, `chrome-animating`; zostają `home-content-placeholders`
  (miniatury, Slice 4).
- W debugu złożenie 5 kart to jedna długa klatka (~160 ms, karty co ~20 ms w
  jednym przebiegu pomiaru); raport przychodzi klatkę po niej
  (`documents.result_composed` → `documents.readiness_armed` →
  `documents.data_ready`). Czasy release mierzy tor B w Slice 4.
- Pierwszy start po instalacji: `StartupState.Loading` trwał > 2 s (49
  pominiętych klatek), limit zwolnił splash na pustą powłokę (`shell-blank` do
  +2350). **Decyzja Rafaela (2026-10-12, wariant b):** póki App Lock i flaga
  powitania są nierozstrzygnięte, limit 900 ms nie obowiązuje; splash trzyma do
  `STARTUP_REVEAL_STARTUP_STATE_CAP_MILLIS = 3000` (powód `CAP_STARTUP_STATE`).
  To zmienia wiersze 2–3 tabeli 4.1: `StartupState.Loading` → `Hold` do 3000
  ms, dopiero potem limit. Na urządzeniu przypadek się nie powtórzył (także po
  `cmd package compile --reset`); zachowanie pokrywają testy jednostkowe.

Otwarte: odblokowanie i przejście do Startu (poświadczenia Rafaela), Nothing OS przy ręcznym uruchomieniu z launchera (wizualnie), tryb ciemny
aplikacji przy jasnym systemie.

### 9.7 Slice 4 — miniatury pierwszego ekranu

- `StartupThumbnails` (`:feature:document`): karty zgłaszają przez
  `ThumbnailCallbacks.startup`, czy pokazują ostateczną miniaturę (brak
  miniatury albo obraz wczytany lub nieudany; ta sama reguła co sonda).
  `SETTLED` dopiero, gdy wszystkie dokumenty z `visibleItemsInfo` listy są
  rozstrzygnięte; karty poza ekranem się nie liczą. `BeamThumbnail` dostaje
  `onLoadSettled(success)` obok niezmienionego `onLoadFailed`.
- Karta czekająca na czytelną kopię miniatury, której resolver nie zwróci
  (np. uszkodzony plik), trzyma pierwszy ekran do limitu (`CAP_THUMBNAILS`).
- `DocumentsStartupReveal` nie jest już wartością przekazywaną w dół:
  `pending` czytane na żądanie (jedna instancja na wejście), decyzje
  jednorazowe przez `pendingNow` bez obserwacji. Odsłonięcie nie unieważnia
  listy ani kart; prewarm pełnej biblioteki rusza klatkę po odsłonięciu.

Testy: `StartupThumbnailsTest` (8), `DocumentsStartupRevealInstrumentedTest`
(10 na A065: obraz wczytany, brakujący plik — także `onLoadFailed`, karta
czekająca na kopię trzyma, karta poza pierwszym ekranem nie trzyma). Mutacje:
liczenie kart spoza ekranu (łapie test jednostkowy; instrumentalny nie, bo
Lazy nie składa kart poza ekranem w 3 klatkach), brak zgłoszenia przy błędzie
obrazu (łapie instrumentalny).

Tor B (release, `CompilationMode.Partial()`, 2 × 15, App Lock wyłączony; czasy
z jednej osi od `launching:` czytane `trace_processor_shell` ze śladów
benchmarku):

| Metryka | Mediana | Min–max |
| --- | --- | --- |
| baza Slice 0 (c66774b3) zmierzona teraz: `launching:` → komplet miniatur | 499,4 | 454–570 |
| Slice 4: `launching:` → komplet miniatur | 492,7 | 448–550 |
| Slice 4: `launching:` → `reportFullyDrawn` (odsłonięcie) | 515,6 | 472–572 |
| Slice 4: komplet miniatur → `reportFullyDrawn` | 25,3 | 19–34 |

- Rano baza miała 454 ms; ta sama baza po południu 499 ms. Porównanie tylko w
  tych samych warunkach.
- `timeToFullDisplayMs` z `StartupTimingMetric` (607–610) liczy od
  `launchingActivity`, ~30 ms przed `launching:`, i kończy klatkę po
  zgłoszeniu; nie porównywać go z `launchToSettledMs`.
- Kryterium „TTFD ≤ settled + próg szumu” (499,4 + 10 = 509,4): 515,6, czyli
  6 ms ponad. Narzut bramki to ~2 klatki przy 120 Hz: rekompozycja znacznika
  po ostatnim obrazie i zdjęcie splasha w następnej klatce. Rafael przyjął
  ten wynik (2026-10-12); szybsze miniatury pierwszego ekranu to osobny krok
  (sekcja 8).

Tor A (debug, 10 zimnych startów): w debugu miniatury pierwszego ekranu kończą
się ~+870…+970 ms od `onCreate`, więc 8/10 startów zwalnia na limicie
(`CAP_THUMBNAILS`), 2/10 `READY`. W release komplet miniatur wypada ~+268 ms od
`onCreate`, daleko przed limitem.

### 9.8 Follow-up — miniatury podglądu Start w pierwszej emisji (2026-10-13)

Gałąź `codex/startup-thumbnails-early`. Pomiar: A065, debug, 10 zimnych
startów na wariant tego samego ranka, czasy od `onCreate` (mediany);
znaczniki pomiarowe tylko lokalnie, poza commitami.

Rozkład bazy (`main` a298bd15): emisja danych Start 497 ms, pierwsze żądanie
miniatury z karty 722 ms, ostatnie rozwiązanie 742 ms, komplet miniatur 876 ms.
Samo IO rozwiązania to ~5–7 ms na miniaturę; 225 ms to czekanie na złożenie
kart.

| Wariant | Ostatnie rozwiązanie | Komplet miniatur (sonda) | Odsłonięcie | `READY` |
| --- | --- | --- | --- | --- |
| baza | 742 | 876,5 | 880,5 | 6/10 |
| żądanie przy emisji (odrzucone) | 768,5 | 920 | 906 | 2/10 |
| pierwsza emisja z miniaturami | 513 | 845,5 | 872 | 10/10 |

- Samo wcześniejsze żądanie pogorszyło wynik: IO kończyło się ~515 ms, ale
  wynik czekał na wątek główny do końca pierwszego złożenia listy (~750 ms) i
  potem składał ją ponownie kilka razy.
- Przyjęte: `DocumentThumbnailResolver.resolvePreview` rozwiązuje nowe refy
  podglądu (6 dokumentów) przed mapowaniem w `DocumentsListStreams.home()`,
  poza wątkiem głównym, więc pierwsze złożenie listy ma już miniatury
  (`data_ready` = `settled`). Czekanie ograniczone do 100 ms
  (`PREVIEW_THUMBNAIL_WAIT_MILLIS`); rozwiązania trwające dłużej publikują się
  jak dotąd. Ref już znany liście nie wstrzymuje kolejnych emisji. Pełna
  biblioteka bez zmian: karty proszą o miniatury same.
- Koszt: lista pojawia się ~40–60 ms później (sonda
  `home-content-placeholders` 555 → 614), pod splashem, więc niewidocznie.
- Sprawdzone i odrzucone: start rozwiązania bez dispatchowania
  (`CoroutineStart.UNDISPATCHED`) dał −8 ms (837 vs 845,5), w granicach szumu.
- Pozostały koszt to pierwsze złożenie listy w debugu (~280 ms); to osobny
  kandydat z sekcji 8 („Lżejsze pierwsze złożenie Start”).

Testy: `DocumentsViewModelThumbnailTest` (34): pierwsza emisja podglądu niesie
miniatury rozwiązane w kolejności listy; limit czekania; ref rozwiązany na nic
nie jest rozwiązywany ponownie przy kolejnej emisji. Mutacje: brak czekania,
brak limitu, brak filtra nowych refów — każda łapana.

Tor B (release, 2026-10-15): `ColdStartBenchmark`, `CompilationMode.Partial()`,
2 × 15 na wariant, A065, App Lock wyłączony, Wi-Fi wyłączone, oba warianty tego
samego ranka. Baza `a298bd15` (rodzic merge #183), po zmianie `0655b6fb`.
Odsłonięcie czytane `trace_processor_shell` ze śladów: `launching:` →
`reportFullyDrawn`.

| Metryka (mediana, ms) | Baza A / B | #183 A / B | Łącznie baza → #183 |
| --- | --- | --- | --- |
| `launching:` → `reportFullyDrawn` | 522,3 / 512,6 | 511,9 / 535,4 | 517,1 → 517,2 |
| `launchToSettledMs` | 493,9 / 484,7 | 481,0 / 502,8 | — |
| `timeToFullDisplayMs` | 641,1 / 617,6 | 564,5 / 576,4 | 629,0 → 572,1 |
| `timeToInitialDisplayMs` | 342,7 / 324,4 | 336,0 / 340,3 | — |

- W release #183 nie przyspiesza odsłonięcia: 517,1 → 517,2, przy różnicy
  między seriami tego samego wariantu do 23 ms. Zysk z debugu (`READY` 6/10 →
  10/10) się nie przenosi, bo w release miniatury kończą się na długo przed
  limitem.
- `timeToFullDisplayMs` spada o ~57 ms (mediany łączne 629,0 → 572,1), choć znacznik
  `reportFullyDrawn` stoi w miejscu. Ta metryka kończy się na klatce po
  zgłoszeniu, więc spadek oznacza krótszą klatkę po odsłonięciu, nie
  wcześniejsze odsłonięcie. Przyczyny nie badano.

### 9.9 Slice 5 — animowane logo (2026-10-13)

Gałąź `codex/splash-animated-logo`. Ruch wybrany przez Rafaela z makiety trzech
wariantów (A „Promień”, B „Skan”, C „Impuls”): **A**.

- Wektor: `drawable/splash_logo.xml`, logo z `ic_launcher_selected_art.png`
  odtworzone na siatce ikony adaptacyjnej 108 × 108 (kontury z PNG dopasowane
  krzywymi; różnice tylko na brzegach, poniżej piksela PNG). Pięć kształtów:
  promień, połysk, dwa brzuśce, podstawa. Kolory z PNG. Tło ikony to kolor
  `splash_icon_background` (#0D1B24, tło tej grafiki), a nie
  `ic_launcher_background` (#0D1117, nieużywane przez wybraną ikonę).
- Ruch: jasne pasmo z gradientem przechodzi po skosie 45° wzdłuż promienia,
  przycięte do liter (`clip-path` w wektorze). Start 160 ms, przejście 840 ms
  (`accelerate_decelerate`), koniec 1000 ms; widoczność pasma klatkami
  kluczowymi `fillAlpha` 0 → 1 → 0. Pierwsza wersja (60 + 420 ms) była dla
  Rafaela za szybka: AVD rusza z oknem startowym, a launcher powiększa okno
  przez pierwsze ~300 ms, więc pasmo przechodziło głównie w trakcie
  powiększania. Start przesunięty na granicę wytycznych (166 ms), ruch
  rozciągnięty do 1000 ms. Samo logo się nie zmienia, więc odsłonięcie w
  dowolnej klatce zostawia pełne logo, a przy wyłączonych animacjach system
  pokazuje ostatnią klatkę, czyli logo statyczne.
- Zasoby: `drawable/splash_logo_animated.xml` (AVD odwołujący się do
  `@drawable/splash_logo`, bez kopii ścieżek). Wybór wersji przez alias
  `splash_icon` w `values` (statyczny) i `values-v31` (animowany), zamiast
  dwóch plików w `drawable` i `drawable-v31` z 5.3 — tak ścieżki są w jednym
  miejscu. Motyw startowy: rodzic `Theme.SplashScreen.IconBackground`,
  `windowSplashScreenIconBackgroundColor`, `windowSplashScreenAnimationDuration`
  1000 (czyta go tylko Android 12L).
- Splash znika na gotowości jak dotąd (`StartupRevealGate`), nie na końcu
  animacji; kod `MainActivity` bez zmian.
- Test `SplashLogoResourcesTest` (4): pierwsza klatka AVD = wektor statyczny,
  pasmo niewidoczne w spoczynku i w ostatniej klatce, długość ≤ 1000 ms i start
  ≤ 166 ms (wytyczne Androida) zgodne z `windowSplashScreenAnimationDuration`,
  animowana ikona tylko od API 31. Mutacje (start przesunięty, pasmo widoczne
  na końcu, 1100 ms) → 3 porażki.
- A065 (Android 16, debug, motyw ciemny, `am start` z zimnego startu,
  `screenrecord`, 3 starty na wersję): splash stoi ~1,2 s od dotknięcia.
  Wersja 1000 ms: pasmo widać na stojącym splashu ~330–700 ms od
  uruchomienia (ok. 600 ms wobec ~150 ms w wersji 480 ms); logo przed i po
  ruchu identyczne. W release (odsłonięcie ~515 ms od uruchomienia, sekcja
  9.7) splash zniknie, gdy pasmo jest mniej więcej w połowie liter.

Obserwacja poza zakresem: okrągła maska (promień 36 z 108) ucina czubek
promienia (~10 jednostek poza kołem). Tak samo jest w ikonie launchera i było
na statycznym splashu; poprawka zmienia ikonę aplikacji, więc to osobny slice.

Otwarte: QA Rafaela (jasny motyw, uruchomienie z launchera Nothing OS, App
Lock, wyłączone animacje), starszy Android niedostępny.
