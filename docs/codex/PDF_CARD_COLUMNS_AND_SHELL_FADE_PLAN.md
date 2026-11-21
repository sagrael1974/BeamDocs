# Karta PDF w kolumnach i zanikanie pod dolnym shellem — plan wdrożenia

**Closed — not part of the default read path.** Stages 0-2 done 2026-09-15. Current rules live in the owner documents (`docs/README.md`).

Status: etapy 0–2 wdrożone 2026-09-15 (etap 1: PR #84; etap 2:
`codex/bottom-shell-edge-fade`), QA urządzeniowe Rafaela potwierdzone dla obu. Właściciel: `:feature:document`
dla karty, `:app` dla shellu. CI na GitHubie wstrzymane do ok. 2026-09-27, więc lokalne
bramki `codex_check` są obowiązkowe przed każdym commitem z Kotlinem.

## Problem

Zrzut Rafaela z 2026-09-15 (Start, DE, jasny motyw, skala tekstu 1,0; poza repozytorium)
pokazuje pięć niespójności, które wynikają z decyzji etapów 2–3
`PDF_LIST_VISUAL_POLISH_PLAN.md`, a nie z długości nazw:

1. **Luka pod nazwą w jednej linii.** `DOCUMENT_CARD_TITLE_MIN_LINES = 2` rezerwuje drugą
   linię, więc folder i liczba stron spadają o 20 dp. Wysokość karty i tak wyznacza
   miniatura: kolumna tekstu to 40 + 4 + 16 = 60 dp < 76 dp.
2. **Chipy terminu i kopii pod miniaturą.** `DocumentCardStatusRegion` leży pod całym
   wierszem i zaczyna się od krawędzi karty, a reszta tekstu od kolumny za miniaturą.
3. **Gwiazdka skacze.** `documentCardStarPlacement` stawia ją za ostatnią linią albo w
   osobnej kolumnie przy ⋮. Nazwa kopii ma dopisek `- signiert`, nie mieści się, a
   kolumna gwiazdki zabiera jej jeszcze szerokość.
4. **⋮ nie jest wyśrodkowane w pionie.** Slot 48 dp jest wyrównany do góry
   (`offset(y = -verticalPadding)`), co pasowało tylko do nazwy zawsze w dwóch liniach.
5. **Karty zlewają się z dolnym paskiem przy przewijaniu.** W jasnym motywie pill ma
   `palette.surface`, tak jak karta, i tylko cienką ramkę.

## Cel i odbiór

- Pod nazwą nie ma pustej linii; nazwa nadal nie jest obcinana wcześniej niż dziś.
- Nazwa, folder i chipy zaczynają się w jednej kolumnie; nic poza miniaturą nie leży pod nią.
- Gwiazdka jest zawsze w tym samym miejscu i nie zabiera nazwie szerokości.
- ⋮ stoi na środku wysokości miniatury, w jednej linii w dół listy.
- Lista przewijana pod dolnym shellem zanika przed górną krawędzią kontrolek; na końcu
  listy ostatni element pozostaje w pełni widoczny, a przewijanie działa w całym pasie.

## Granice

Bez zmian: generator i polityka nazw, OCR, Room/migracje, nazwy plików, trasy,
zawartość menu karty, stan i semantyka ulubionych, przypomnienia, zaznaczanie, zawartość
i działanie kontrolek shella, końcowy odstęp list z etapu 3 (`h + 24 dp`), wariant
`DocumentCardPresentation` i jego zakres menu.

## Decyzje zastępowane

Każdy wpis `supersedes` trafia do właściciela w tym samym commicie co kod, nie wcześniej.

| Dziś (źródło) | Po tym planie | Etap |
| --- | --- | --- |
| Dwa zarezerwowane wiersze nazwy (`PDF_LIST_VISUAL_POLISH_PLAN.md` decyzje + etap 2, `UI_System`) | Bez rezerwy; limit 2 / 3 przy 150 % / 4 przy 200 % bez zmian | 1 |
| Obszar statusów pod całym wierszem (to samo) | Chipy w kolumnie tekstu pod folderem | 1 |
| Gwiazdka przy nazwie, `documentCardStarPlacement` (`UI_System` 2026-09-15) | Znaczek w lewym dolnym rogu miniatury | 1 |
| Ulubione, podpis i termin poza miniaturą (`UI_System` 2026-08-10) | Tylko ulubione wraca na miniaturę, w lewy dolny róg; podpis i termin zostają poza nią | 1 |
| Miniatura i slot menu wyrównane do góry (etap 2) | Slot menu wyśrodkowany na miniaturze | 1 |
| „Między kontrolkami nie powstaje panel, rozmycie ani gradient” (decyzje, etap 3; `Project_Memory` „transparent gap”) | Gradient w kolorze tła bez obsługi dotyku, tylko w hostach z treścią pod shellem | 2 |

Powód zmiany decyzji z 2026-08-10: znaczniki kolidowały wtedy, bo ulubione, podpis i
znacznik zaznaczenia trafiały w ten sam prawy dolny róg. Teraz OCR ma lewy górny róg,
zaznaczenie prawy dolny, a ulubione lewy dolny; podpis i termin zostają słowami w chipach.

Odrzucone alternatywy:
- nazwa w jednej linii z wielokropkiem: łamie zasadę, że nazwa mieści się cała;
- skrócenie sugestii OCR do 2 wyrazów: nie zmienia wysokości karty, gubi datę lub
  wystawcę i dotyka chronionej polityki nazw;
- gwiazdka w prawej kolumnie pod ⋮: obok przycisku wygląda na klikalną (Gmail, Dysk);
- serce lub pinezka: gwiazdka jest w nawigacji, Ulubionych, Ustawieniach, menu Detail i
  karty; pinezka znaczy kolejność (Keep);
- ⋮ wyśrodkowane na całej karcie: skakałoby na kartach z chipami;
- prawdziwe rozmycie (Haze): nowa zależność, na API ≤ 31 tylko półprzezroczysta warstwa,
  znany błąd zamrożenia na API 31, `minSdk = 26`.

## Etap 1 — karta (`codex/card-layout-columns`)

Przed kodem: przegląd projektu skillem `android-ui-ux-pro` dla stanów bez statusu, z
terminem, po terminie, z kopią, z oboma chipami, ulubiony, zaznaczony, 150 % i 200 %.
Przegląd rozstrzyga tylko odstęp chipów od folderu i kontener znaczka; nie otwiera
nowego kierunku wizualnego.

1. **Nazwa.** Usunąć `DOCUMENT_CARD_TITLE_MIN_LINES` i `minLines`;
   `documentCardTitleMaxLines` bez zmian. Usunąć `documentCardStarPlacement`,
   `DocumentCardStarPlacement` oraz pomiar tekstu w `DocumentCardTitle`.
2. **Statusy.** `DocumentCardStatusRegion` przenieść do `DocumentCardHeadline` pod
   folder i liczbę stron; szerokość to kolumna tekstu. Kolejność, chipy, kolory, semantyka
   i dzielenie `Po terminie · 31.08` bez zmian. Karta ma 92 dp, dopóki kolumna nie
   przerośnie miniatury.
3. **Gwiazdka.** `DocumentCardThumbnail` rysuje znaczek `Alignment.BottomStart` przez
   istniejący `DocumentThumbnailCornerIcon` (rozmiar i ramka jak OCR),
   `BeamIcons.FavoriteFilled` w `badgeFavoriteContent`, opis `R.string.favorites`. Warunek
   bez zmian: `document.isFavorite && presentation.showsFavoriteMarker`. Znaczek leży
   poza modyfikatorem przejścia współdzielonego.
4. **Menu.** Slot 48 dp z górnym odstępem `(stableThumbnailSize − minTouchTarget) / 2`
   (76 dp → 14 dp, nie mniej niż 0) zamiast `offset(y = -verticalPadding)`. Wartość liczy
   czysta funkcja `documentCardMenuTopInset`; bez nowych surowych `.dp`.

Testy JVM (`DocumentCardTest`):
- test „two lines … three at 150 … four at 200” zastąpić testem samych limitów;
- usunąć trzy testy położenia gwiazdki;
- dodać `documentCardMenuTopInset`: 76 dp → 14 dp oraz miniatura mniejsza niż 48 dp → 0.

Testy androidTest (`DocumentCardMarkersInstrumentedTest`, biblioteka, bez dostępu do danych aplikacji):
- gwiazdka w lewej dolnej ćwiartce miniatury i rozłączna ze znacznikiem zaznaczenia;
- lewa krawędź chipu kopii równa lewej krawędzi nazwy;
- Ulubione ukrywają gwiazdkę; oba znaczniki widoczne przy 200 %;
- karta bez statusów ma 92 dp;
- nazwa w jednej linii: folder zaczyna się `space4` pod nazwą;
- środek ⋮ w pionie równy środkowi miniatury (±1 px);
- nazwa ulubionego dokumentu dostaje całą szerokość kolumny.

Nowe testy muszą raz paść na kodzie sprzed zmiany. Wynik trafia do odbioru.
`DocumentCardReminderMenuInstrumentedTest` uruchomić bez zmian.

Dokumenty w commicie z kodem: `BeamDocs_UI_System.md` (sekcja kart i znaczników),
`BeamDocs_Project_Memory.md` (hierarchia karty), odsyłacze „zastąpione” w
`PDF_LIST_VISUAL_POLISH_PLAN.md`.

## Etap 2 — zanikanie (`codex/bottom-shell-edge-fade`, od `main` po etapie 1)

1. **Właściciel.** `UnderBottomShellDestination`, jedyny host, którego treść przewija się
   pod shellem. Przypomnienia (`TopLevelDestination`, treść kończy się nad shellem) nie
   dostają zanikania bez dodatkowego warunku.
2. **Kształt.** Nakładka nad treścią i pod `bottomBar` Scaffolda. Pionowy gradient w
   `MaterialTheme.colorScheme.background` (to samo tło co Scaffold, listy i Ustawienia):
   alfa 0 na `górze shella − topLevelBottomShellFadeAbove`, 1 na `górze shella +
   topLevelBottomShellFadeInto`, dalej 1 do dołu ekranu. Nic nie jest rysowane przy
   `bottomShellHeight == 0`.
3. **Tokeny** w `BeamUi` obok `topLevelBottomShellListPadding`:
   `topLevelBottomShellFadeAbove = space24` (nie więcej niż końcowy odstęp listy, więc
   ostatni element na końcu listy nie zanika) i `topLevelBottomShellFadeInto`, start
   `space24`, ostrojony na QA i zapisany w odbiorze.
4. **Dotyk.** Nakładka tylko rysuje: bez `pointerInput`, `clickable`, fokusu i semantyki.

Testy:
- JVM: czysta funkcja punktów gradientu; kontrakt `topLevelBottomShellFadeAbove ≤
  topLevelBottomShellListPadding` w `LightModePaletteContractTest`.
- androidTest `:app` (tylko za zgodą Rafaela, `installDebug` + `am instrument`, nigdy
  `connectedAndroidTest`): przeciągnięcie zaczęte w pasie zanikania przewija listę; piksel
  na górze shella ma kolor tła, gdy pod nim jest karta; na końcu listy dolna krawędź
  ostatniej karty ma kolor karty. Istniejące dwa testy `BottomShellSlotInstrumentedTest`
  bez zmian.

Dokumenty w commicie z kodem: decyzje etapu 3 w `PDF_LIST_VISUAL_POLISH_PLAN.md`,
„transparent gap” w `BeamDocs_Project_Memory.md` i sekcja dolnego shella w
`BeamDocs_UI_System.md`.

## Ryzyka

- **Kolejność czytania TalkBack.** Karta scala potomków, więc opis znaczka na miniaturze
  może być czytany przed nazwą. Sprawdzić na urządzeniu; kolejność ustawić semantyką
  karty, nie pozycją znaczka.
- **Znaczek na jasnej stronie PDF.** Kontrast pilnowany rozszerzeniem
  `DocumentListStatusContractTest` o treść gwiazdki na kontenerze znaczka.
- **Wyższe karty z chipami.** Nazwa w 2 liniach + chipy dają ok. +16 dp; to zamierzone.
- **Snackbar ekranu pod nakładką.** Snackbar Ustawień leży w treści i może wpaść w pas
  zanikania. Sprawdzić; jeśli tak, nakładka musi leżeć pod hostem snackbara.
- **Shell zmierzony, ale ukryty** (`listChromeVisible = false`, np. wyszukiwanie z
  klawiaturą): zanikanie bez kontrolek. Sprawdzić na QA; jeśli przeszkadza, warunek
  bierze stan widoczności shella.
- **Surowe `.dp` i limity rozmiaru.** Ratchet działa w obie strony; `DocumentCardMeta.kt`
  (314 linii) po etapie 1 się zmniejsza. Po każdym etapie sprawdzić bramki.

## Weryfikacja

- Każdy etap: `powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin`,
  `-Mode ui` oraz `git diff --check`; etap 0: `-Mode docs`.
- Urządzenie: PL/DE/EN, jasny i ciemny, 320 dp i typowy telefon, 100/150/200 %, poziom,
  TalkBack.
  - Etap 1: zaznaczanie, menu, przejście do Detail z miniatury.
  - Etap 2: Start, lista, Foldery, Ulubione i Ustawienia; tryb zaznaczania, ostatnia
    karta, nawigacja gestami i trzema przyciskami.
- Po potwierdzonym QA: tag `device-ok/<data>-<temat>`.

## Poza zakresem (osobne tematy)

- Jakość nazw z OCR: `Agentur fur Arbeit` bez `ü`, fraza `Zahlungsziel 30 Tage` jako
  wystawca, trzy formaty dat w nazwach (`2026-09-01`, `Scan 2026-09-12 17-36`) wobec
  `16.09` i `13. Sept. 2026` w interfejsie. Polityka nazw jest obszarem chronionym.
- Prawdziwe rozmycie tła i przełączanie ulubionych bezpośrednio z karty.

## Etap 0 — odbiór

- [x] Gałąź `codex/card-layout-columns` od czystego `main` (`0bba4084`).
- [x] Plan z problemem, decyzjami zastępowanymi, etapami, ryzykami i weryfikacją; wpis w `docs/README.md`.
- [x] `codex_check.ps1 -Mode docs`.

## Etap 1 — odbiór

- [x] Przegląd projektu stanów karty (`android-ui-ux-pro`, z kodu karty i tokenów). Rozstrzygnięcia:
  - **Odstęp chipów od folderu `space8`.** Chipy to osobna warstwa stanu, nie część
    metadanych; 8 dp to ten sam odstęp co między zawiniętymi chipami, więc pierwszy i
    kolejny rząd chipów mają jeden rytm. Nazwa w 1 linii + folder + chip = 20 + 4 + 20 +
    8 + 20 = 72 dp < 76 dp, więc karta z jednym chipem zostaje 92 dp. Nazwa w 2 liniach
    + chip = 92 dp kolumny, karta ok. 108 dp (zamierzone, ryzyko „wyższe karty”).
  - **Kontener znaczka: nowy token `badgeFavoriteContainer` = `surface`** w obu motywach,
    treść `badgeFavoriteContent`, ramka i rozmiar z `DocumentThumbnailCornerIcon`.
    Neutralny kontener (UI System: zwykłe znaczniki startują od neutralnego kontenera) nie
    tworzy bursztynowej pigułki na stronie PDF; nazwana para daje
    `DocumentListStatusContractTest` prawdziwy kontener do sprawdzenia (kontener = powierzchnia,
    gwiazdka ≥ 3:1 na nim). Odrzucone: `badgeDeadlineContainer` (bursztyn na bursztynie
    przypomina chip terminu), kontener bez tła (gwiazdka ginie na jasnej lub kolorowej stronie).
  - Stany: bez statusu, termin, po terminie (dzielenie `Po terminie · data` bez zmian, teraz w
    węższej kolumnie tekstu), kopia, oba chipy, ulubiony (znaczek lewy dół), zaznaczony
    (znaczek 4 + 24 dp od lewej, zaznaczenie 4 + 20 dp od prawej na 76 dp — rozłączne),
    150 % / 200 % (rozmiary znaczników w dp, nie rosną ze skalą tekstu).
- [x] Nazwa bez rezerwy, chipy w kolumnie, gwiazdka na miniaturze, ⋮ na środku miniatury.
- [x] Testy JVM i androidTest; nowe testy padają na kodzie sprzed zmiany.
  - [x] JVM: `DocumentCardTest` (limity nazwy, `documentCardMenuTopInset` 76 → 14 dp,
    40 i 48 dp → 0), `DocumentListStatusContractTest` (kontener znaczka = powierzchnia,
    gwiazdka ≥ 3:1 na kontenerze) — zielone.
  - [x] `DocumentCardMarkersInstrumentedTest` przepisany (9 testów: znaczek w lewej dolnej
    ćwiartce i rozłączny z zaznaczeniem, chip kopii w kolumnie nazwy, Ulubione bez
    gwiazdki, 200 %, 92 dp bez statusów i z nazwą w 1 linii + chipem, folder `space4` pod
    jednoliniową nazwą, środek ⋮ = środek miniatury, pełna szerokość nazwy ulubionego);
    kompiluje się w bramce `kotlin`.
  - [x] A065 (Android 16), `connectedDebugAndroidTest` biblioteki 2026-09-15. Przed zmianą
    (pliki karty z `0a9ea258`, nowy test): 6/9 czerwonych, wszystkie asercje opisujące stary
    układ — gwiazdka przy nazwie (x = 154 dp), nazwa ulubionego 171 zamiast 192 dp, karta z
    chipem 120 zamiast 92 dp, folder 20 dp niżej, środek ⋮ 24 zamiast 46 dp, chip od 16 zamiast
    104 dp. Zielone już wtedy: Ulubione bez gwiazdki, 200 %, 92 dp bez statusów. Po zmianie
    (`673330c4`) razem z `DocumentCardReminderMenuInstrumentedTest` bez zmian: 13/13.
- [x] Wpisy `supersedes` w UI System, Project Memory i planie etapów 0–4.
- [x] Bramki `kotlin` i `ui`; QA urządzeniowe Rafaela.
  - [x] `codex_check.ps1 -Mode kotlin` i `-Mode ui` zielone 2026-09-15; `git diff --check` czyste.
  - [x] QA urządzeniowe Rafaela potwierdzone 2026-09-15 („QA wszystko w porządku”) dla kroków
    1–9: brak luki pod nazwą, chipy w kolumnie, znaczek ulubionych i zaznaczenie, ⋮ w linii,
    Ulubione, ciemny motyw, 150/200 %, TalkBack, przejście do Detail. Agent nie potwierdził
    czasu instalacji wersji na A065 (telefon odłączony przed sprawdzeniem).

## Etap 2 — odbiór

Gałąź `codex/bottom-shell-edge-fade` od `main` (`f4f99475`). Rozstrzygnięcia z kodu:

- **Snackbar Ustawień leżał pod nakładką.** `SettingsScreen` miał własny host w treści,
  uniesiony o `bottomShellHeight`, a M3 1.4 dodaje wokół `Snackbar` 12 dp, więc jego dolna
  krawędź była 12 dp nad górą shella, w pasie zanikania (ok. 25 % krycia). Listy już
  używają hosta shella, który Scaffold shella rysuje nad treścią i nad slotem. Ustawienia
  dostają ten sam `SnackbarHostState` z `AppNavHostChrome`; własny host i ręczne uniesienie
  znikają. Miejsce komunikatu bez zmian (Scaffold stawia go na wysokości slotu), a
  zejście z Ustawień nadal go zamyka, bo `showSnackbar` jest anulowane z trasą.
- **Nakładka to modyfikator rysujący** (`Modifier.bottomShellEdgeFade`, `drawWithCache` +
  `onDrawWithContent`) na pudełku `UnderBottomShellDestination`, nie osobny węzeł: nie ma
  czego trafić dotykiem ani fokusem. Punkty liczy `bottomShellEdgeFadeBand` w
  `BottomShellEdgeFade.kt`.
- **Piksel testu „na górze shella”** jest brany na linii pełnego krycia
  (`góra shella + topLevelBottomShellFadeInto`), obok Scan; na samej górze shella gradient
  ma z definicji połowę krycia.

- [x] Nakładka w `UnderBottomShellDestination`, tokeny i funkcja punktów gradientu.
- [x] Testy JVM; androidTest `:app` po zgodzie Rafaela.
  - `BottomShellEdgeFadeTest` (pas, brak shella, brak wysokości, przycięcie do celu),
    kontrakt `FadeAbove ≤ ListPadding` w `LightModePaletteContractTest`.
  - `BottomShellEdgeFadeInstrumentedTest` (3 testy: tło na linii pełnego krycia i karta nad
    pasem, kolor dolnej krawędzi ostatniej karty na końcu listy, przeciągnięcie z pasa
    przewija listę). Na kodzie sprzed zmiany ma paść pierwszy; dwa pozostałe pilnują,
    żeby zanikanie nie weszło w ostatnią kartę ani nie przejęło dotyku.
  - A065 (Android 16), 2026-09-15, za zgodą Rafaela: `installDebug` +
    `installDebugAndroidTest` + `am instrument`, telefon odblokowany i w pionie, bez obrotu w
    logcat. Na `0e5e062e` 5/5 zielonych (`BottomShellEdgeFadeInstrumentedTest` 3/3 i
    niezmieniony `BottomShellSlotInstrumentedTest` 2/2). Z wywołaniem
    `bottomShellEdgeFade` usuniętym tylko w drzewie roboczym:
    `cardUnderTheShellTopFadesIntoTheBackground` czerwony (na linii pełnego krycia kolor
    karty zamiast tła `#F5F7FA`), dwa pozostałe zielone, jak zamierzono. Plik przywrócony,
    na telefonie ponownie wersja z `main`.
- [x] `topLevelBottomShellFadeInto` zostaje `space24`: QA urządzeniowe przeszło na wartości
  startowej, bez ostrojenia.
- [x] Wpisy `supersedes`; bramki `kotlin` i `ui`; QA urządzeniowe Rafaela.
  - [x] Wpisy `supersedes` w UI System, Project Memory i `PDF_LIST_VISUAL_POLISH_PLAN.md`.
  - [x] `codex_check.ps1 -Mode kotlin` i `-Mode ui` zielone 2026-09-15; `git diff --check`
    czyste. Pierwszy przebieg `kotlin` padł na limicie 8 parametrów (`SettingsRoute` z
    `snackbarHostState` miał 9); wartości z shella przechodzą teraz w `SettingsRouteChrome`,
    bez nowego wpisu w bazie wyjątków.
  - [x] QA urządzeniowe Rafaela potwierdzone 2026-09-15 („QA w porządku”). Agent nie
    potwierdził czasu instalacji wersji na urządzeniu.
