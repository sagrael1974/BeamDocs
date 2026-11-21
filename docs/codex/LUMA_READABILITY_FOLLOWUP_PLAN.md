# BeamDocs — dopracowanie list, liczników i dolnej nawigacji

**Closed — not part of the default read path.** Slices 0-5 done 2026-09-30; the manual TalkBack pass stays open. Current rules live in the owner documents (`docs/README.md`).

## Cel i ustalone decyzje

Poprawić czytelność ekranów Start i Foldery, zachowując spokojny charakter BeamDocs oraz istniejące zachowanie aplikacji.

Ustalony kierunek:

- Foldery: ikona, nazwa i kolorowy licznik w jednej linii.
- Start: osobny badge z liczbą przypomnień.
- Lista dokumentów: spokojniejszy nagłówek sekcji, czytelniejsze metadane i statusy.
- Ciemny bottom nav: neutralny grafit, ciemniejszy niż w Lumie, bez górnej linii.
- Zachować miniatury, separatory listy, wyrównanie tekstu do góry, gwiazdkę, zaznaczenie zakładki i przycisk Skanuj.

Plan opiera się na przesłanych screenach, aktualnym kodzie, AI Lessons, Project Memory, Development Rules, UI System, App Flow i zasadach planowania oraz weryfikacji.

## Izolacja od pracy OCR

- Wdrożenie w osobnym worktree, na gałęzi `codex/luma-ui-readability`, utworzonej z zapisanego SHA aktualnego `HEAD`. Niezacommitowane zmiany OCR nie są kopiowane.
- Nie przełączać gałęzi w obecnym katalogu — trwa tam praca nad OCR.
- Zakres kodu: wspólne komponenty i tokeny `core:ui`, prezentacja list w `feature:document`, rysowanie dolnej powierzchni w `app`.
- Nie zmieniać OCR, nazw dokumentów, liczników domenowych, terminów, powiadomień, tras, skanowania, importu ani danych.
- Decyzje wizualne promować do UI System. Project Memory jest obecnie edytowane przez pracę OCR; ten plan nie przewiduje jego edycji.
- Każdy zakończony slice otrzymuje osobny commit. Instalacje na wspólnym telefonie wykonywać w uzgodnionym oknie QA, żeby nie zastępować builda testowanego przez drugiego agenta.

## Slice’y wdrożenia

### Slice 0 — punkt odniesienia i kontrakt zmian

**Zakres**

- Utworzyć odizolowany worktree i zapisać bazowy SHA.
- Zapisać plan jako `docs/codex/LUMA_READABILITY_FOLLOWUP_PLAN.md` i dodać go do indeksu dokumentacji.
- Dopisać do UI System datowaną decyzję zastępującą dotychczasowy układ liczników i ciemnego bottom nav.
- Zebrać obrazy „przed” z bazowego builda: Start z przypomnieniem i statusami, Foldery z oboma skrótami, dolna nawigacja.
- Użyć danych testowych; screenshotów i APK nie commitować.

**Weryfikacja i warunek zakończenia**

- Gate dokumentacji: `codex_check.ps1 -Mode docs`.
- Potwierdzony brak zmian OCR w worktree.
- Utrwalone stany do porównania przy tej samej szerokości, skali tekstu i pozycji przewijania.

### Slice 1 — wspólny licznik i kafelki Folderów

**Zakres**

- Dodać mały, prezentacyjny komponent `BeamCountBadge` w `core:ui`, używany później także na Start.
- Parametry: liczba, wariant kolorystyczny i `Modifier`. Warianty: `Primary` oraz `Secondary`.
- Komponent otrzymuje gotową liczbę; nie oblicza jej, nie odczytuje danych i nie jest osobnym przyciskiem.
- Rozmiar bazowy: minimum 28 dp wysokości; tekst 13/18 sp, SemiBold. Przy dużej czcionce wysokość rośnie do tekstu i paddingu.
- Jedna cyfra: kółko. Dwie lub więcej: kapsułka z pełną liczbą, bez skrótu `99+`.
- Kolory: `primary/onPrimary` dla przypomnień, `secondary/onSecondary` dla nieprzypisanych dokumentów. Kontrast tekstu minimum 4,5:1.
- W `FolderHubShortcutRow` zastąpić nazwę i liczbę w kolumnie jednym wierszem: ikona → nazwa → badge po prawej.
- Wszystkie elementy wyśrodkować pionowo. Zachować gradient, padding i aktualną prezentację powierzchni.
- Zachować istniejące przejście do pełnej szerokości kafelków od 150% czcionki. Długie nazwy mogą się zawijać; licznik pozostaje widoczny.
- Cały kafelek pozostaje jednym celem dotyku i jednym elementem TalkBack, odczytującym nazwę oraz pełną liczbę.

**Weryfikacja i warunek zakończenia**

- Render liczb 1, 9, 10, 60 i 1000 w obu motywach.
- PL/DE/EN, 100/150/200% czcionki: brak obcinania i ściskania badge’a.
- Zachowane widoczność, kolejność oraz cele nawigacji skrótów.
- Istniejący `FolderHubSortTest`, test kontrastu badge’a i pełny gate Kotlin.

**Commit:** wspólny badge i jego pierwszy rzeczywisty konsument razem.

### Slice 2 — podsumowanie przypomnień na Start

**Zakres**

- W `HomeReminderSummaryBar` rozdzielić nazwę i licznik.
- Pierwsza linia: nazwa oraz miętowy `BeamCountBadge`; druga: aktualna informacja o najpilniejszym terminie.
- Przy braku szerokości badge przechodzi do następnej linii w obrębie nagłówka. Nie ucinać nazwy, liczby ani daty.
- Zachować dzwonek, chevron, istniejące tło i cały wiersz jako jeden przycisk.
- Usunąć obrys w ciemnym motywie; w jasnym zachować aktualny, delikatny obrys.
- Informacja o terminie: 13/18 sp, Normal, obecny kolor drugorzędny. Stan po terminie zachowuje tekst i kolor ostrzegawczy.
- Licznik pozostaje miętowy również przy zaległościach — stan komunikuje informacja o terminie.
- Nie zmieniać wyboru najpilniejszego przypomnienia ani lokalizowanych komunikatów.

**Weryfikacja i warunek zakończenia**

- Zaktualizować test oczekujący połączonego tekstu „Erinnerungen · 1”.
- Sprawdzić: jutro, dzisiaj, przyszła data, po terminie oraz większy licznik.
- TalkBack odczytuje nazwę, liczbę i termin jeden raz.
- `ReminderSummaryLineTest`, `HomeReminderSummaryBarInstrumentedTest` oraz pełny gate Kotlin.

### Slice 3 — hierarchia i czytelność list dokumentów

**Zakres**

- Tylko nagłówek „Ostatnio dodane”: zmniejszyć ciężar z SemiBold do Medium, zachowując 20/26 sp.
- Skorzystać z istniejącego parametru stylu `BeamSectionHeader`; nie zmieniać wszystkich nagłówków sekcji aplikacji.
- W rolach `BeamDocumentListType` ustawić:
  - metadane: **14/20 sp, Normal**, obecnie 13/18;
  - statusy: **13/18 sp, Medium**, obecnie 12/16;
  - nagłówki grup dat: **14/20 sp, Medium**, obecnie 13/18.
- Tytuły dokumentów zostają **16/22 sp, Medium**.
- Wspólne role obejmują wszystkie zapisane dokumenty: Start, foldery, Ulubione, wyszukiwanie i Przypomnienia.
- Zachować aktualne kolory, odstępy i kolejność informacji. Wiersze mogą rosnąć wraz z treścią.
- Zachować zawijanie statusów oraz przenoszenie liczby stron pod folder, gdy brakuje szerokości.

**Weryfikacja i warunek zakończenia**

- Zaktualizować `DocumentListStatusContractTest` razem z tokenami.
- Sprawdzić krótki i długi tytuł, długi folder, oba statusy, zaległy termin oraz menu.
- Porównać wszystkie powierzchnie używające wspólnych ról, także w jasnym motywie.
- Istniejące testy dużego tekstu, zawijania tytułów i statusów oraz pełny gate Kotlin.

### Slice 4 — ciemna powierzchnia bottom nav

**Zakres**

- Wprowadzić osobny token powierzchni dolnego shellu: neutralny grafit **`#181A1D`**.
- Nie zmieniać istniejącego `bottomNavContainer`: korzysta z niego również Detail.
- W `BottomShellSlot`, w ciemnym motywie:
  - rysować nową powierzchnię zamiast tła ekranu;
  - usunąć górną linię;
  - objąć tym samym wypełnieniem obszar systemowej nawigacji.
- Jasny motyw zachowuje obecne tło i linię.
- Nowe tło obejmuje również warstwę akcji zaznaczenia, żeby przełączenie trybu nie zmieniało powierzchni.
- Zachować aktualną wysokość slotu, insets, animację widoczności i położenie snackbarów.
- Ukryty shell nadal zachowuje pomiar, ale nie rysuje powierzchni ani nie przechwytuje interakcji.
- Bez zmian w railu poziomym, Detail, ikonach, etykietach, zaznaczeniu zakładki i Skanuj.

**Weryfikacja i warunek zakończenia**

- Zaktualizować istniejący test pikselowy oczekujący tła ekranu i linii.
- Potwierdzić brak linii oraz jednolite tło paska i dolnego insetu.
- Sprawdzić przełączanie zakładek, zaznaczenie, wyszukiwanie, snackbar i nawigację gestami oraz trzema przyciskami.
- Potwierdzić brak przesunięcia listy i regresji w jasnym motywie oraz landscape.
- `BottomShellSlotInstrumentedTest` i pełny gate Kotlin.

### Slice 5 — końcowa weryfikacja i przygotowanie do review

**Zakres**

- Porównać końcowe screeny ze stanem bazowym.
- Sprawdzić współdziałanie zmian: większe metadane, statusy, badge’e i nowy pasek na jednym ekranie.
- Uzupełnić statusy slice’ów i wyniki w planie.
- Sprawdzić diff względem bazowego SHA, listę commitów i zakres dokumentacji.
- Przygotować zakres PR; bez merge do `main`.

**Warunek zakończenia**

- Pełny gate Kotlin jest zielony.
- Wykonane testy urządzeniowe i QA są opisane oddzielnie od kompilacji testów.
- Brak zmian OCR i chronionych zachowań.
- Brak nowych naruszeń rozmiarów, zależności i granic warstw.
- Każdy slice można wycofać własnym commitem; slice 1 wycofywać dopiero po zależnym slice 2.

## Weryfikacja wspólna i ograniczenia

Przed uznaniem każdego slice’a z Androidem za zakończony:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
git diff --check
```

Gate kompiluje także `androidTest`, ale **nie uruchamia testów urządzeniowych**. Wymienione testy instrumentacyjne uruchomić osobno na wskazanym urządzeniu.

Macierz wizualna:

- Start i Foldery: PL/DE/EN, 100/150/200%, jasny i ciemny motyw.
- Dane: krótkie i długie nazwy, oba statusy, większe liczniki.
- Shell: cztery zakładki, zaznaczenie, wyszukiwanie, snackbar, portrait i landscape.
- Dostępność: pojedynczy odczyt liczników, kontrast i cele dotyku minimum 48 dp.

Nowe rozmiary i style należą do małych, odpowiedzialnych tokenów lub istniejących ról. Nie dopisywać ich do rozbudowanego `BeamUi.kt` ani nie podnosić ratchetów dla wygody.

Ramka miniaturek pozostaje poza tym wdrożeniem. Plan nie wymaga migracji, nowych zasobów lokalizacyjnych, feature flag ani zmian API domeny.
## Realizacja — 2026-09-30

### Slice 0 — zakończony

- Bazowy SHA: `e25752c9691c62bdfe249c43512b512bfa61974d`.
- Gałąź: `codex/luma-ui-readability`.
- Worktree: `C:\Users\lucky\.codex\worktrees\luma-ui-readability\BeamDocs`.
  Utworzony z zapisanego SHA, bez kopiowania niezacommitowanej pracy OCR
  z `codex/ocr-title-header-r3`. Istniejący katalog nie zmienił gałęzi.
  Bazowy commit zawiera już wcześniejsze, zacommitowane prace OCR; izolacja
  dotyczy aktualnych niezacommitowanych zmian, nie usuwania historii OCR.
- Plan zapisany i dodany do `docs/README.md`; zaakceptowany kontrakt
  `supersedes` z datą 2026-09-30 zapisany w `BeamDocs_UI_System.md` jako cel
  wdrożenia slice'ów 1-4. Project Memory pozostaje poza diffem.
- Rafael potwierdził wolne okno QA oraz testowy charakter obecnych dokumentów
  i folderu. Wykorzystano istniejące dane testowe; nie zmieniano ich ani
  ustawień prywatności. Zainstalowano bazowy debug APK przez `adb install -r`.
- Obrazy i drzewa UI zapisane lokalnie, w ignorowanym
  `qa-luma-readability-baseline/` worktree. APK pozostaje w ignorowanym
  `app/build/outputs/apk/debug/app-debug.apk`. Żaden artefakt QA nie trafia
  do commita. Po zebraniu obrazów telefon wrócił na Start; bazowy APK
  pozostaje zainstalowany.

#### Punkt odniesienia do późniejszego porównania

| Parametr | Zapisany stan |
| --- | --- |
| Urządzenie | A065, Android 16 / API 36 |
| Ekran | 1080 × 2412 px, 420 dpi, szerokość około 411.43 dp; bez override |
| Orientacja / nawigacja systemowa | portrait, gesty (`navigation_mode = 2`) |
| Język / motyw / tekst | DE / ciemny / `font_scale = 1.0` |
| Data urządzenia | 2026-09-30, CEST; zapis około 16:10-16:11 |
| Przewijanie | Start i Foldery od góry, bez wyszukiwania i zaznaczenia |
| Start | 3 dokumenty testowe; pierwszy ulubiony, z terminem 2026-10-01 i statusem podpisanej kopii; przypomnienia = 1, „jutro” |
| Foldery | oba skróty: nieprzypisane = 1, przypomnienia = 1; jeden folder z 2 dokumentami |
| Shell | Start lub Foldery zaznaczone, Skanuj widoczny, górna linia i dolny inset widoczne na obu obrazach |

- `start-dark-de-100.png` — sprawdzony wizualnie cały ekran Start, miniatury,
  separatory, podsumowanie przypomnień, metadane, oba statusy i dolny shell.
  SHA-256: `8373C125C28FE6677EE2AAB70FAA67C98B6C162B6D8F6C49557A2C6402D95B51`.
- `folders-dark-de-100.png` — sprawdzone wizualnie oba skróty, liczniki,
  folder i dolny shell.
  SHA-256: `1B8FB7BDDF90C935810DB78085EB53C4D11F688248AE36F4928F83159E15644B`.
- Obok są drzewa UI o tych samych nazwach z rozszerzeniem `.xml`; utrwalają
  bounds i semantykę do odtworzenia stanu. Są lokalne i ignorowane.
- Bazowy APK SHA-256:
  `D879AF6FD8C6F101041ACF971063D45E2DE1FBEFA8512B9F17DD5B4F214F9D8F`.

Przy porównaniu zachować rozmiar, dpi, język, motyw, skalę tekstu, dane,
wybraną zakładkę i pozycję listy. Przypomnienie „jutro” jest względne do daty
urządzenia: późniejszy capture wymaga równoważnego testowego terminu jutro;
nie porównywać go jako tego samego stanu po przejściu w „dzisiaj”/„po terminie”.
Pliki są celowo poza Git — zachować lokalny worktree i katalog QA do slice 5.

#### Weryfikacja i zakres

- PASS: `powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode docs`.
- PASS: `git diff --check` i kontrola listy plików; diff wyłącznie dokumentacyjny.
- PASS: `:app:assembleDebug --console=plain` z bazowego kodu (2 min 32 s),
  instalacja na A065 i wizualna kontrola obu lokalnych screenshotów.
- Brak zmian Kotlin, zasobów, testów, OCR lub chronionych zachowań w worktree;
  nie wprowadzono naruszeń rozmiarów, zależności ani granic warstw.
- Pełny gate Kotlin i testy instrumentacyjne nie były uruchamiane: slice 0
  nie zmienia kodu Android. Build APK nie zastępuje tych gate'ów w slice'ach 1-4.
- PL/EN, jasny motyw, 150/200%, landscape i nawigacja trzema przyciskami
  pozostają macierzą weryfikacji slice'ów wdrożeniowych; zapisany baseline
  dokumentuje konkretnie DE/ciemny/100%/portrait/gesty, nie pełną macierz.
- Na koniec slice 0: slice'y 1-5 oczekiwały; renderowanie nie było jeszcze zmienione.
### Slice 1 — zakończony 2026-09-30

- `core:ui`: prezentacyjny `BeamCountBadge` z wariantami `Primary`/`Secondary`
  i osobnym `BeamCountBadgeTokens` (28 dp minimum, SemiBold 13/18 sp).
  Jednocyfrowa liczba jest okrągła; dłuższa mieści się w kapsułce. Badge
  rośnie wraz z tekstem; nie ma akcji, odczytu danych ani skracania `99+`.
- `FolderHubShortcutRow`: ikona, nazwa i badge w jednym wierszu kafelka,
  wyśrodkowane pionowo. Zachowane gradient, padding, granice, jeden cel
  dotyku i jeden opis nazwy oraz pełnej liczby. Istniejący `FlowRow` i próg
  150% pozostają; w standardowym układzie oba kafelki są obok siebie.
- Badge udostępnia pomiary intrinsic dla `FlowRow`. Pełne porównanie z
  baseline ujawniło początkowe, niezamierzone ułożenie pionowe przy 100%:
  brak tych pomiarów zawyżał potrzebną szerokość. Poprawiono właściciela
  pomiaru, a test urządzeniowy zabezpiecza dwa kafelki w jednym rzędzie
  przy bazowej szerokości dla PL/DE/EN, razem z pełną etykietą i liczbą.
- Zaktualizowany `ColorMigrationGuardTest`: kontrakt śledzi gotową liczbę
  przekazaną do badge i primary/secondary zamiast dawnego lokalnego Text.
- Kontekst: AI Lessons, Project Memory (bez edycji), Development Rules,
  UI System, App Flow, COMMANDS, playbook planowania i zatwierdzony plan;
  skill `beamdocs-screen-architect` do mapowania właścicieli komponentów.

Weryfikacja:

- PASS: pełny `codex_check.ps1 -Mode kotlin`, także po końcowym uzupełnieniu
  asercji; wszystkie źródła testów, w tym androidTest, i testy wszystkich
  modułów. Początkowy błąd starego kontraktu koloru naprawiony w tym slice.
- PASS: `FolderHubSortTest` (36 testów), `CountBadgeContrastTest`.
  Kontrast primary/secondary: jasny 5.91:1 / 6.14:1, ciemny 9.01:1 / 8.78:1.
- PASS na A065: `BeamCountBadgeInstrumentedTest` — 1, 9, 10, 60, 1000,
  oba warianty, jasny/ciemny i 100/150/200%; pełne glify, rozmiary,
  kółko/kapsułka, wzrost wysokości i brak osobnej akcji.
- PASS na A065: `FolderHubShortcutRowInstrumentedTest` — 18 stanów
  PL/DE/EN × jasny/ciemny × 100/150/200%, szerokość treści 288 dp,
  liczby 1000/60; brak obcinania, poprawna kolejność/cel kliknięć i pojedynczy
  opis semantyczny. Dodatkowy test 379 dp / 100% / liczby 1/1 utrzymuje
  dwa kafelki obok siebie w PL/DE/EN i kontroluje całe nazwy oraz liczby.
  Skala i język są wstrzykiwane w scenie testowej; ustawienia telefonu nie
  są zmieniane. Przy bardzo wąskiej treści istniejący FlowRow może zawinąć
  kafelki wcześniej, jeżeli pełna treść nie mieści się w dwóch kolumnach.
- PASS: `:app:assembleDebug`, instalacja poprawionego APK i porównanie
  pełnych Folderów z bazowym obrazem: DE/ciemny/100%, 1080 × 2412 px,
  420 dpi, listy od góry, te same dane testowe. Oba kafelki ponownie
  w jednym rzędzie: bounds `[42,336][529,474]` i `[550,336][1038,474]`.
  Telefon pozostaje na Folderach z poprawionym buildem do oceny Rafaela.
- Lokalne obrazy: `qa-luma-readability-slice1/` — 6 zestawów badge,
  18 stanów macierzy, 3 dodatkowe sceny bazowej szerokości i pełne Foldery
  (`folders-dark-de-100.png`); APK, PNG i drzewa UI poza Git.
- PASS: scoped diff, `git diff --check`; 3 pliki produkcyjne, 4 pliki testów
  i 3 pliki dokumentacji. Brak zmian OCR, domenowych liczników, danych,
  lokalizacji, tras, przypomnień, Start i dolnego shellu. Bez nowych
  zależności, podnoszenia ratchetów i naruszeń rozmiarów/granic warstw.
- Ręczny odsłuch TalkBack nie był wykonywany; pojedynczy opis i dwa cele
  akcji zostały sprawdzone w testach semantyki. Macierz całego shellu
  pozostaje w kolejnych slice'ach, a nie weryfikacji samych skrótów.
- Na koniec slice 1 slice'y 2-5 oczekiwały.

### Slice 2 — kod i macierz wizualna ukończone 2026-09-30, odsłuch TalkBack oczekuje

- `HomeReminderSummaryBar`: nazwa i miętowy `BeamCountBadge` są osobnymi
  elementami nagłówka. `FlowRow` przenosi badge do kolejnej linii, gdy brakuje
  szerokości; tekst nazwy i terminu może się zawijać. Termin ma 13/18 sp,
  Normal i zachowuje dotychczasowy kolor stanu. Ciemny motyw nie rysuje obrysu;
  jasny zachowuje dotychczasowy. Dzwonek, chevron, tło i jeden cel dotyku
  pozostały. Nie zmieniono wyboru terminu ani lokalizowanych komunikatów.
- Semantyka całego przycisku podaje nazwę, pełny licznik i termin jeden raz.
  Test instrumentacyjny sprawdza jutro, dziś, późniejszą datę, zaległość,
  większy licznik i kliknięcie; test jednostkowy zachowuje mapowanie statusów.
- PASS: kompilacja `:feature:document:compileDebugKotlin` i
  `:feature:document:compileDebugAndroidTestKotlin`, pełny
  `codex_check.ps1 -Mode kotlin` (w tym `ReminderSummaryLineTest`) oraz
  `git diff --check`. Nie dodano zależności ani naruszeń rozmiarów lub warstw.
- PASS na A065: `HomeReminderSummaryBarInstrumentedTest` — 7 testów. APK z
  commita `aac6fc21` zbudowano i zainstalowano z zachowaniem danych; po testach
  otwarto aplikację na telefonie. Na Start drzewo UI potwierdziło obecność
  paska przypomnień. Poniższa macierz wizualna została wykonana później;
  ręczny odsłuch TalkBack nadal oczekuje.
- Macierz Start PL/DE/EN × 100/150/200% × jasny/ciemny motyw została
  zebrana na A065 po instalacji APK ze slice 3. Obrazy i drzewa UI są w
  ignorowanym `qa-luma-readability-baseline/slice3-matrix/` (18 par
  `start-<język>-<motyw>-<skala>`). Język i motyw zmieniano przez Ustawienia
  BeamDocs, ponieważ aplikacja zapisuje je niezależnie od systemowego locale
  i motywu. W każdym stanie drzewo potwierdziło pasek oraz nagłówek Start;
  kontrola obrazów nie wykazała obcięcia nazwy, badge'a ani terminu.
  Testowy termin pozostawał „jutro”; innych stanów terminu nie odtwarzano
  ręcznie w tej macierzy (ich kontrakt sprawdzają testy slice 2).
- Ręczny odsłuch TalkBack nadal oczekuje. Testy semantyki potwierdzają jeden
  opis przycisku, ale nie zastępują odsłuchu na urządzeniu.

### Slice 3 — kod i QA wizualne ukończone 2026-09-30

- Tylko nagłówek Start „Ostatnio dodane” używa `BeamSectionHeader` ze stylem
  Medium 20/26 sp. W `BeamDocumentListType` metadane mają Normal 14/20 sp,
  statusy Medium 13/18 sp, a nagłówki dat Medium 14/20 sp. Tytuł 16/22 sp
  Medium, kolory, odstępy, kolejność treści i logika zawijania są bez zmian.
- PASS: pełny `codex_check.ps1 -Mode kotlin`, `git diff --check`,
  `:app:assembleDebug`; APK zainstalowano na A065 przez `adb install -r` bez
  czyszczenia danych. PASS na A065: 6 testów dużego tekstu, tytułu i nagłówka
  oraz 12 testów markerów/statusów, w tym zawijanie przy 200%.
- Wizualnie sprawdzono macierz Start opisaną wyżej oraz jasny DE/100% na
  ekranach folderu, Ulubionych, wyszukiwania i Przypomnień, w tym menu wiersza.
  W prawdziwych danych były oba statusy (termin i podpisana kopia), krótki
  tytuł i folder; długi tytuł/folder oraz zaległy status sprawdzono testami
  komponentów, bez zmiany danych testowych na telefonie. Długi folder zachowuje
  dotychczasowy limit dwóch linii z ellipsą; liczba stron przechodzi pod niego.
- Po QA przywrócono `font_scale = 1.0`, systemowy DE i ciemny motyw.
  BeamDocs uruchomiono ponownie na Start; po końcowym teście telefon wygasił
  i zablokował ekran, z aplikacją pod blokadą. Artefakty QA są ignorowane
  przez Git. Bez zmian OCR, tras, danych,
  zachowania przypomnień i zależności; brak nowych naruszeń rozmiarów i warstw.
- Slice'y 4-5: oczekują.

### Slice 4 — kod i podstawowa weryfikacja urządzeniowa ukończone 2026-09-30

- `BottomShellSurfaceDark` ma osobny token `#181A1D`; `bottomNavContainer`
  pozostał bez zmian dla Detail. `BottomShellSlot` w ciemnym motywie rysuje
  grafit również pod systemowym insetem i nie rysuje górnej linii. W jasnym
  motywie zachowuje tło strony i linię. Ta sama powierzchnia obejmuje warstwę
  zaznaczenia; pusty slot nadal nie rysuje powierzchni. Przy widocznym ciemnym
  shellu wyłączono systemową nakładkę kontrastową paska trzech przycisków;
  poprzednia wartość okna wraca, gdy shell jest ukryty.
- Zaktualizowano kontrakt właściciela powierzchni oraz test pikselowy dla
  ciemnego shellu, insetu, przejścia do zaznaczenia i ukrytego slotu, wraz z
  przywróceniem systemowej nakładki kontrastowej.
- PASS: pełny `codex_check.ps1 -Mode kotlin`, `:app:assembleDebug`,
  `BottomShellSlotInstrumentedTest` na A065 (11 testów) oraz
  `NavigationRailInstrumentedTest` (7 testów). Pierwszy gate wykrył
  nieaktualne założenie testu kontraktowego; po jego aktualizacji cały gate
  przeszedł. Zrzut rzeczywistego Start: ignorowany
  `qa-luma-readability-baseline/slice4-start-dark-de-100.png` — DE, ciemny,
  100%, portrait, gesty. Widoczny jednolity pasek i inset bez górnej linii;
  nie ma przesunięcia listy ani zmiany przycisku Skanuj.
- Kontrola rzeczywistego paska trzech przycisków ujawniła systemowy scrim
  (`26/27/32` RGB zamiast `24/26/29`) mimo wypełnienia insetu. Po poprawce
  zrzut `qa-luma-readability-baseline/slice4-threebutton-fixed-dark-de-100.png`
  potwierdza `24/26/29` RGB zarówno pod zakładkami, jak i pod przyciskami.
  Po zrzucie przywrócono gesty (`navigation_mode = 2`) i otwarto BeamDocs.
- Do zamknięcia QA: ręczny odsłuch TalkBack z slice 2 oraz pełna macierz shellu
  (jasny motyw, zakładki i snackbar)
  na A065. Test instrumentacyjny obejmuje jasną linię, zamianę warstw,
  wyszukiwanie, cele dotyku i kotwicę snackbara, ale nie zastępuje kontroli
  całej aplikacji w tych stanach.

### Slice 5 — końcowe QA i review, 2026-09-30

- PASS na A065: cztery zakładki w jasnym motywie (Start, Ordner, Favoriten,
  Einstellungen) otwierają właściwe ekrany, a zaznaczenie przechodzi za
  wybraną zakładką. Zrzuty zapisano lokalnie w ignorowanym
  `qa-luma-readability-baseline/slice5-final/`. Jasna linia nad dolnym
  shellem pozostaje. Sprawdzono też Start w ciemnym motywie: grafitowa
  powierzchnia obejmuje pasek i dolny inset, bez górnej linii; badge,
  metadane i statusy są widoczne razem bez obcięcia.
- PASS: po zmianie motywu drzewo UI nadal pokazuje pojedynczy cel paska
  przypomnień z opisem nazwy, pełnej liczby i terminu. Ręczny odsłuch
  TalkBack pominięto na prośbę Rafaela, ponieważ TalkBack zacina A065;
  nie oznacza to potwierdzenia odsłuchu. Pozostają zielone testy semantyki.
- Snackbar: `BottomShellSlotInstrumentedTest` na A065 sprawdził kotwicę
  względem Skanuj, paska zaznaczenia i ukrytego shellu. Nie wykonano
  zrzutu snackbara w pełnej aplikacji; pozycja rzeczywistego komunikatu
  pozostaje niezweryfikowana wizualnie.
- PASS przed tą aktualizacją dokumentacji: pełny gate Kotlin, gate docs
  i `git diff --check` (slice 4). Zmiany w slice 5 są wyłącznie w planie;
  PASS po zapisie: `codex_check.ps1 -Mode docs` i `git diff --check`.
- Zakres commitów od bazy `e25752c9`: wyłącznie plan/UI System,
  `core:ui`, prezentacja `feature:document` i shell `app` oraz ich testy.
  Bez zmian OCR i chronionych zachowań; bez nowych naruszeń rozmiarów,
  zależności i granic warstw. Nie merge'ować do `main` przed review.
