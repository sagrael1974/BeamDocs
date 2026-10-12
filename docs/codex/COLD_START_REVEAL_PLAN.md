# Zimny start → gotowy Start — plan wykonania

## 1. Problem, cel i granice

**Zgłoszenie (Rafael, 2026-10-12):** przy zimnym starcie najpierw widać pusty
Start, a lista PDF pojawia się chwilę później.

**Pomiar (A065, debug z `main` edf12463, 5 zimnych startów, tylko logcat,
czasy od `activity.on_create.start`):**

| Faza | Mediana | Co widać |
| --- | --- | --- |
| Pierwsza klatka (`Displayed`) | ~+138 ms | pusta powłoka; `StartupState.Loading` czeka na App Lock i flagę powitania |
| `documents.enter` | ~+245 ms | nadal pusto; pierwsze złożenie Start trwa ~145 ms |
| `documents.first_frame` | ~+395 ms | fałszywy „pusty Start”: `HomeEmptyDashboard`, bez Szukaj/Import |
| pierwsza emisja `home_success` | ~+435 ms | prawdziwa lista, zwykle 1–3 klatki po fałszywym stanie |

Wartości pojedynczych przebiegów: `Displayed` 134–152, `documents.enter` 236–254,
`documents.first_frame` 383–402, `home_success` 425–438 ms.

**Przyczyny potwierdzone w kodzie:**

1. `DocumentsListStreams.home()` startuje od
   `initialValue = DocumentsUiState.Success(documents = emptyList())`, więc przed
   pierwszym odczytem bazy Start uznaje bibliotekę za pustą:
   `HomeDashboardContent` rysuje `HomeEmptyDashboard`, a `DocumentsScreenTopBar`
   chowa Szukaj i Import (`libraryEmpty`). UI System wymaga przycisku od
   pierwszej klatki.
2. `DocumentsViewModel.folders` startuje od `emptyList()`, więc pierwsza emisja
   Start ma `folderCount=0` (karty bez nazw folderów), a kolejna już z folderami.
3. Przez ~260 ms przed pierwszą klatką Start `AppShellContent` celowo nie
   rysuje nic (App Lock i flaga powitania jeszcze nieznane), a potem trwa
   złożenie Start.

**Cel:** przy zwykłym zimnym starcie są dokładnie dwa widoczne stany: systemowy
splash i gotowy Start z prawdziwą listą, właściwym nagłówkiem i nawigacją. Bez
pustej powłoki, bez fałszywego ekranu pustej biblioteki i bez migania
przycisków.

**Przebieg docelowy (uzgodniony 2026-10-12):**

- Szybki start: splash → gotowa biblioteka, bez skeletona pomiędzy.
- Wolny start, po limicie splasha: nagłówek Start i statyczny skeleton kilku
  wierszy, dopasowany do geometrii kart. Bez shimmera, nazw i liczników.
- Dane gotowe: wiersze zastępują skeleton bez przesuwania nagłówka i nawigacji.
- Pusta biblioteka albo błąd: odpowiedni ekran dopiero po wyniku z bazy.
- App Lock i powitanie mają pierwszeństwo i nie czekają na bibliotekę.
- Animowane logo na splashu zasłania oczekiwanie; nie dokładamy sztywnego
  opóźnienia, żeby je dokończyć.

**Granice:**

- Priorytety `resolveStartupState` (App Lock → flaga powitania → Start)
  zostają 1:1. Nowy kod tylko je czyta.
- Bez zmian tras, semantyki zapisu/skanu, onboardingu, App Lock, deep linku
  przypomnień, kluczy lokalizacji i analityki.
- Splash nie przyspiesza aplikacji. Czas do użytecznego Start mierzymy osobno;
  jego skracanie (~100 ms czekania na `StartupState`, ~145 ms pierwszego
  złożenia Start) to osobny, mierzony follow-up, nie część tego planu.
- Żadnego nagrywania ekranu biblioteki Rafaela bez jego wyraźnej zgody w danym
  kroku. Domyślny dowód to logi stanów rysowanych klatek, bez treści.

## 2. Architektura docelowa

**Jeden właściciel decyzji o zdjęciu splasha.** W `:app` (`navigation/`) czysta
funkcja, testowana jednostkowo:

```kotlin
internal fun shouldHoldStartupSplash(
    startupState: StartupState,
    currentRoute: String?,
    startContentReady: Boolean,
    elapsedSinceCreateMillis: Long
): Boolean
```

| Wejście | Wynik |
| --- | --- |
| `elapsed >= STARTUP_SPLASH_CAP_MS` | puść (limit wygrywa ze wszystkim) |
| `StartupState.Loading` | trzymaj |
| `StartupState.Locked` | puść; App Lock rysuje się od razu |
| `StartupState.Welcome` | puść; powitanie nie czeka na bibliotekę |
| `Documents`, trasa Start, `startContentReady == false` | trzymaj |
| `Documents`, trasa Start, `startContentReady == true` | puść |
| `Documents`, inna trasa (np. Detail z przypomnienia, odtworzony stos) | puść |

`STARTUP_SPLASH_CAP_MS` ustala Slice 0 z pomiaru (propozycja wyjściowa 800 ms
od `onCreate`, czyli ~1,8× mediany gotowości). Funkcja nie ma stanu, a warunek
`setKeepOnScreenCondition` tylko czyta gotową wartość, bo system wywołuje go
przed każdym rysowaniem na głównym wątku.

**Jeden sygnał gotowości Start.** `:feature:document` raportuje gotowość tak
samo jak dziś `onHomeEmptyChanged`: przez `AppNavHostChrome` i
`DocumentsScreenEffects`. „Gotowe” znaczy: bieżący strumień ekranu (Start albo
lista) ma stan inny niż `Loading`. `Empty`, `Success` i `Error` są gotowe, bo to
już wynik z bazy. Sygnał nie czeka na miniatury, OCR ani przypomnienia
w tle.

**Prawdziwe `Loading` dla Start.** `home()` startuje od
`DocumentsUiState.Loading`. Pierwsza emisja liczy się z prawdziwymi folderami
(źródło folderów dla `home()` nie może zaczynać od sztucznej pustej listy). Na
Start `Loading` daje:

- nagłówek Start (`HomeTopBar`) zamiast ogólnego `DocumentsTopBar`; Szukaj
  i Import widoczne. Przy faktycznie pustej bibliotece znikają po wyniku. To
  rzadki przypadek i dzieje się pod splashem albo po limicie.
- treść: najpierw pustą, a statyczny skeleton dopiero, gdy `Loading` trwa
  dłużej niż `HOME_SKELETON_DELAY_MS` (propozycja 150 ms). Chroni to wejścia
  na Start poza zimnym startem przed mignięciem skeletona.
- bez spinnera: `LoadingContent` zostaje dla pozostałych ekranów.

## 3. Slice'y

### Slice 0 — baseline i sonda klatek

**Cel:** porównywalny punkt odniesienia i dowód „który stan Start narysowała
każda klatka”, bez treści dokumentów.

1. Branch `codex/cold-start-reveal` od `main` edf12463.
2. Tymczasowa sonda (nie commitowana do `main`): `Log.d` w `drawWithContent`
   na treści Start z nazwą stanu (`shell-blank`, `home-empty-welcome`,
   `home-loading`, `home-skeleton`, `home-content`) i czasem klatki. Tylko
   nazwy stanów i liczby.
3. 10 zimnych startów (`am force-stop` → `am start -W`), zapis: `Displayed`,
   `documents.enter`, `documents.first_frame`, pierwsza `home_success`,
   sekwencja stanów klatek. Tabela median i p95 do sekcji 5.
4. Wyznaczyć `STARTUP_SPLASH_CAP_MS` z p95 gotowości.

**Done:** tabela baseline w sekcji 5; sekwencja klatek pokazuje
`shell-blank → home-empty-welcome → home-content`.

### Slice 1 — prawdziwe `Loading` dla Start (`:feature:document`)

**Zakres:**

- `DocumentsListStreams.home()`: `initialValue = DocumentsUiState.Loading`;
  pierwsza emisja z prawdziwymi folderami.
- `DocumentsScreenModes`: Start w `Loading` to Start (nagłówek Start), nie
  ogólna lista; `showHomeEmptyWelcome` tylko przy `Empty`.
- `DocumentsScreenContent` / `HomeDashboardContent`: gałąź Start-`Loading`
  z opóźnionym statycznym skeletonem. Skeleton złożony z istniejących tokenów
  geometrii kart (wzorzec: statyczny `FolderHubLoadingRow`), zero raw `.dp`
  ponad ratchet.
- `DocumentsScreenTopBar`: Start-`Loading` używa `HomeTopBar` z akcjami.
- Sygnał gotowości: nowy callback obok `onHomeEmptyChanged`, wołany
  z `DocumentsScreenEffects`.

**Testy:**

- `DocumentsScreenModesTest`: Start-`Loading` nie pokazuje powitania ani
  spinnera, daje nagłówek Start.
- Test strumienia `home()`: pierwszy stan to `Loading`; pierwsza emisja nie ma
  `folderCount=0`, gdy foldery istnieją.
- Compose test (wzorzec z `compose-test-traps`): skeleton dopiero po
  `HOME_SKELETON_DELAY_MS`; wiersze zastępują go bez zmiany pozycji nagłówka.
- Sprawdzić, czy przejście Folder/Ulubione → Start tworzy nowy ViewModel
  (osobne destynacje w `DocumentListDestinations`). Jeśli tak, w teście
  potwierdzić brak widocznego skeletona przy szybkim odczycie.

**Done:** sonda pokazuje `shell-blank → home-loading → home-content`, bez
`home-empty-welcome` przy niepustej bibliotece; `home-empty-welcome` tylko po
wyniku `Empty`.

### Slice 2 — splash do pierwszego gotowego ekranu (`:app`)

**Zakres:**

- Zależność `androidx.core:core-splashscreen` (AndroidX, bez sieci; sprawdzić
  licencję i rozmiar APK wg `BeamDocs_Development_Rules.md` → Dependency
  Rules) w `gradle/libs.versions.toml`.
- Motyw startowy `Theme.BeamDocs.Starting` (parent `Theme.SplashScreen`,
  `postSplashScreenTheme = @style/Theme.BeamDocs`), tło zgodne z tłem Start
  w trybie jasnym i ciemnym; manifest wskazuje go dla `MainActivity`.
- `MainActivity`: `installSplashScreen()` przed `super.onCreate`,
  `setKeepOnScreenCondition { holdSplash }`, gdzie `holdSplash` aktualizuje
  `NavGraph` z `shouldHoldStartupSplash(...)`.
- Znaczniki `DebugTimelineLogger`: `startup.splash_released reason=<...>`
  (`ready`, `locked`, `welcome`, `other_route`, `cap`) i `documents.ready`.

**Testy:**

- Jednostkowe `shouldHoldStartupSplash`: każdy wiersz tabeli z sekcji 2, w tym
  limit wygrywający z `Loading` i z `Locked`.
- Istniejące `StartupStateTest` bez zmian i zielone.

**Ryzyka do sprawdzenia na urządzeniu:**

- Wybrany w aplikacji tryb ciemny przy jasnym systemie: splash rysuje system,
  więc jego tło może nie znać trybu aplikacji. Zmierzyć i opisać; nie ruszać
  `AppNightMode` w tym slice.
- Rotacja i powrót do żyjącego procesu: splash nie może się pojawić ani
  zawisnąć.
- Start z powiadomienia o terminie: splash znika na Detail, nie czeka na Start.

**Done:** sonda pokazuje `splash → home-content` przy zwykłym starcie; przy
sztucznie spowolnionej bazie (debug) `splash → cap → home-skeleton →
home-content`.

### Slice 3 — pomiar po zmianie

1. 10 zimnych startów tak jak w Slice 0, plus 3 starty z App Lock, 1 pierwsze
   uruchomienie (powitanie) na czystej instalacji testowej, jeśli Rafael ją
   udostępni, i 1 start z powiadomienia.
2. Kryteria: przy zwykłym starcie 0 klatek `shell-blank`,
   `home-empty-welcome`, `home-skeleton` i 0 przeskoków nagłówka; czas do
   `documents.ready` bez regresji względem baseline (próg szumu z Slice 0);
   App Lock pojawia się bez czekania na bibliotekę.
3. Nagranie klatek (`screenrecord` + `ffmpeg`) tylko za wyraźną zgodą Rafaela
   w tym kroku; analiza wyłącznie jasności klatek, plik usunięty od razu.

**Done:** tabela przed/po w sekcji 5; device QA Rafaela.

### Slice 4 — animowane logo na splashu (osobno, po Slice 3)

1. Obecne logo to PNG (`ic_launcher_selected_art.png`);
   `ic_launcher_foreground.xml` to stara, nieużywana ikona. Potrzebny wektor
   obecnego logo.
2. Najpierw projekt ruchu do akceptacji Rafaela (canvas/mockup), dopiero potem
   kod. Założenia: `AnimatedVectorDrawable`, długość z pomiaru Slice 3 (dziś
   ~500 ms), czytelny w każdym momencie przerwania, subtelny.
3. Tylko Android 12+ (`windowSplashScreenAnimatedIcon`); 8–11 pokazują ikonę
   statyczną.
4. Splash znika na gotowości, nie na końcu animacji.

**Done:** zatwierdzony ruch, device QA na Androidzie 12+ i jednym starszym, jeśli
dostępny.

### Slice 5 — dokumentacja i zamknięcie

- `BeamDocs_App_Flow.md` → First Launch / Start: splash trzyma do pierwszego
  gotowego ekranu, priorytety App Lock/powitania, limit i skeleton.
- `BeamDocs_UI_System.md` → Empty, Loading And Error States: wiersz „Start
  loading” (splash, potem opóźniony statyczny skeleton).
- `BeamDocs_Project_Memory.md`: decyzja i zmierzone liczby.
- Status planu w sekcji 5.

## 4. Weryfikacja

Na każdy slice z kodem:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:compileDebugKotlin --console=plain
git diff --check
```

Przed uznaniem slice'a za gotowy i przed PR:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
```

Slice 1 dodatkowo: `:feature:document` androidTest dla nowego Compose testu.
Slice 2 i 4: build i ręczny start na A065. Zmiany wizualne: PL/DE, 150%/200%
czcionki dla nagłówka Start w `Loading`.

Prywatność: sonda i znaczniki logują tylko nazwy stanów, powody i liczby. Bez
tytułów, folderów, ścieżek i URI.

## 5. Status

- 2026-10-12: plan zapisany; baseline z sekcji 1 (5 startów, logcat) to pomiar
  wstępny, nie zastępuje Slice 0.
