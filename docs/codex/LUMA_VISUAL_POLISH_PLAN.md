# BeamDocs — plan dopracowania UI po porównaniu z Luma

**Closed — not part of the default read path.** Stages 0-4 merged 2026-09-25 (#121); stage 5 deferred. Current rules live in the owner documents (`docs/README.md`).

Data: 2026-09-25. Status: etapy 0–3 wykonane (kierunek 1–3 zaakceptowany); etap 4 zaakceptowany; etap 5 osobno, później.
Zakres zlecenia: przygotowanie planu pięciu sugestii z porównania screenów.
Plan nie zmienia obowiązującego kontraktu UI ani nie oznacza akceptacji wariantów.

## Cel i kontekst

Odciążyć wizualnie Start: mocny nagłówek sekcji, spokojniejsze tytuły dokumentów
i akcje pomocnicze, jedno wyraźne CTA Skanuj. Zachować czytelność oraz wspólny
język wszystkich list dokumentów. Luma jest odniesieniem dla hierarchii,
nie wzorem do kopiowania kontrastu, funkcji czy kolorowych miniatur.

Podstawa: cztery screenshoty dostarczone przez Rafaela (Luma i BeamDocs,
jasny/ciemny motyw), AI_LESSONS, Project Memory, UI System, playbook analizy,
TASK_ROUTING, ACCEPTANCE_CRITERIA, COMMANDS i wskazane niżej komponenty.
Aktualną bazą są wiersze bez kart i stały shell z decyzji 2026-09-24.
Historyczny mockup v3 nie jest celem tego zadania.

## Granice

- Zachować miniatury 80dp, obecne odstępy, separatory, menu dokumentów,
  oznaczenia przypomnień/podpisanych kopii, logo i zielone Skanuj.
- Zachować callbacki, pozycje akcji, obszary dotykowe co najmniej 48dp,
  etykiety TalkBack, stany disabled/selected i adaptację dużego tekstu.
- Bez zmian tras, scan/import/save, OCR, Smart, przypomnień, danych,
  prywatności, Pro, kluczy lokalizacji i semantyki sortowania/grupowania.
- Nie zmieniać globalnego Material titleMedium lub buttonLabel tylko po to,
  by poprawić pojedynczą rolę. Rozszerzać właściciela komponentu/tokena.
- Przed implementacją przeczytać Development Rules i sprawdzić rozmiary
  dotykanych plików/funkcji oraz konsumentów. BeamSectionHeader ma już
  rozbudowane API: nie dopisywać kolejnych parametrów ponad limit; potrzebne
  uporządkowanie API wykonać w tym samym etapie, bez zmiany domyślnych stylów
  innych konsumentów. Bez nowych wyjątków architektonicznych.
- Screenshotów prywatnych dokumentów nie kopiować do repo ani zewnętrznych
  usług. Powtarzalne QA wykonać na syntetycznej bibliotece.

## Etapy

### 0. Punkt odniesienia — przed zmianami

- Przygotować syntetyczny zestaw: krótkie/długie tytuły, folder/brak folderu,
  1/wiele stron, ulubiony, podpisana kopia, termin dziś/zaległy, grupy
  Dzisiaj/Wczoraj/starszy rok oraz lista bez daty dokumentu.
- Zapisać lokalne porównanie Startu w obu motywach, przy tym samym przewinięciu,
  rozmiarze okna, języku i skali fontu. Odnotować commit i ustawienia telefonu.
- Zmierzyć kontrast tokenów zamiast oceniać go wyłącznie ze skompresowanego JPEG.
- Wynik: baza do zestawienia przed/po. Brak screenshotów oznacza brak wizualnej
  weryfikacji, nawet jeśli kompilacja przechodzi.

#### Wynik etapu 0 (2026-09-25)

- Render: lokalny test-sonda `LumaBaselineCaptureProbe` w `:feature:document`
  androidTest, wyłącznie na gałęzi `probe/luma-baseline` (commit 8aed085d, nie do
  scalenia). Renderuje prawdziwe `DocumentsScreen` z syntetyczną biblioteką;
  instaluje tylko APK testowy biblioteki, bez BeamDocs i bez danych Rafaela.
- Baza kodu: fbf4310a. Urządzenie A065, Android 16 (API 36), 1080x2412 px,
  420 dpi (ok. 411x918 dp), portret, systemowy font 1.0, data 2026-09-25.
- Macierz: Start u góry, Start przewinięty do końca, lista „Dokumenty” z
  sortowaniem po dacie dokumentu (grupa bez daty) × jasny/ciemny × PL/DE ×
  font 100/150/200%. Skala fontu przez `Density(context)`, czyli z nieliniowym
  skalowaniem Androida 14+. 36 PNG w `qa/luma-baseline/before-fbf4310a/`
  (ignorowane przez git, tylko lokalnie).
- Zestaw: krótkie/długie tytuły, folder i Nieprzypisane, 1/2/3/7/12 stron,
  ulubiony, podpisana kopia, przypomnienie dziś i po terminie (pasek
  Przypomnień), Dzisiaj/Wczoraj/dwie daty poprzedniego roku, miniatura białej
  strony i placeholder bez miniatury.
- Ograniczenia: aktywność testowa nie ma shellu `:app` (dolna nawigacja, Skanuj),
  landscape/rail, zaznaczenia ani stanu pustego. Te stany sprawdzić na urządzeniu
  w etapie, który ich dotyczy.
- Po zmianie etapu: `git checkout probe/luma-baseline -- <ścieżka sondy>`,
  `installDebugAndroidTest`, `am instrument`, zrzuty do `qa/luma-baseline/<etap>-<sha>/`,
  a następnie usunąć sondę z drzewa roboczego przed commitem etapu.

Kontrast tokenów (WCAG, bez kompresji JPEG). Wartości tła i pigułki potwierdzone
pikselami renderu (#F5F7FA/#E8EDF3, #090D12/#101720).

| Rola | Jasny | Ciemny | Jasny na #FFFFFF |
| --- | --- | --- | --- |
| Tytuł dokumentu, nagłówek sekcji (onSurface) | 15.31:1 | 17.97:1 | 16.43:1 |
| Metadane i nagłówek daty (onSurfaceVariant/textSub) | 5.89:1 | 10.69:1 | 6.32:1 |
| „Zobacz wszystkie” (primary) | 5.50:1 | 10.23:1 | 5.91:1 |
| Ikona Import/Szukaj na pigułce (iconPrimary) | 8.94:1 | 13.29:1 | — |
| Pigułka Import/Szukaj względem tła | 1.10:1 | 1.08:1 | 1.18:1 |
| Separator wiersza (borderSoft) względem tła | 1.33:1 | 2.47:1 | 1.42:1 |
| Przypomnienie dziś (warning na warningContainer) | 4.72:1 | 6.10:1 | — |
| Po terminie (error na errorContainer) | 4.92:1 | 5.36:1 | — |

Wnioski dla kolejnych etapów: tekst ma zapas (etap 1 zmienia wagę, nie kolor);
pigułka tła już jest prawie niewidoczna tonalnie (1.1:1), więc etap 3 zmienia
głównie kształt plamy, a nie kontrast ikon. Separator jasny 1.33:1 jest
dekoracyjny; przy etapie 5 biała miniatura na białym tle zależy wyłącznie od
obramowania miniatury — to trzeba ocenić na zrzutach.

### 1. Lżejsze tytuły dokumentów — priorytet wysoki

- W `BeamDocumentListType.cardTitle` porównać aktualne SemiBold 600 z Medium 500.
  Zachować 16/22sp, kolor, font, odstępy i adaptacyjny limit linii; dwie linie
  dotyczą standardowego tekstu, istniejące wyjątki large-font pozostają.
- Właściciel: `core/ui/.../theme/Type.kt`. `BeamUi.kt` i
  `home/card/DocumentCardMeta.kt` są istniejącymi konsumentami do kontroli.
- Zakres oddziaływania: Start, listy, Ulubione, folder/search i Przypomnienia.
  Nie tworzyć odmiennego tytułu dokumentu tylko na Start.
- Akceptacja: tytuł łatwo odróżnić od metadanych, nagłówek sekcji ma większą
  wagę wizualną; brak nowych ucięć oraz pogorszenia czytelności w dark mode.
- Weryfikacja: wspólny gate Kotlin, porównanie screenów i istniejące testy
  DocumentCardTitleWrap/DocumentCardLargeText; kontrakty fontów, jeśli dotknięte.

#### Wynik etapu 1 (2026-09-25)

- `BeamDocumentListType.cardTitle` = `titleMedium` z wagą Medium 500; rozmiar,
  interlinia, kolor i limit linii bez zmian. Jedyny konsument to
  `DocumentCardTitle`, więc zmiana obejmuje każdą listę dokumentów naraz.
  Material `titleMedium` i `BeamType.cardTitle` (foldery, paywall, PostScan)
  zostają SemiBold.
- Kontrakt `DocumentListStatusContractTest` zaktualizowany do Medium.
- Weryfikacja: `codex_check -Mode kotlin` zielony; DocumentCardTitleWrap,
  DocumentCardLargeText i SectionHeaderTitleFit 5/5 na A065. Zrzuty po:
  `qa/luma-baseline/stage1-medium/`; bez nowych ucięć w PL/DE 100–200%.
- Rafael zaakceptował Medium 2026-09-25; decyzja zapisana w
  `BeamDocs_UI_System.md` (sekcja 2026-09-25).

### 2. Spokojniejsze „Zobacz wszystkie” — priorytet wysoki

- Kandydat: Medium 500 zamiast obecnego ciężaru etykiety; zachować rozmiar,
  zielony kolor, chevron, hitbox i zasady pojawiania się akcji.
- Pliki: `core/ui/.../components/BeamSectionHeader.kt`,
  `feature/document/.../list/home/RecentDocumentsSection.kt`; ewentualny
  semantyczny styl w `core/ui/.../theme/Type.kt`.
- Ten sam styl musi zasilać pomiar szerokości i renderowanie akcji w układzie
  poziomym oraz pionowym. Nie zmieniać globalnej typografii przycisków.
- Sprawdzić konsumenta `FolderHubHeaders.kt`; zachować jego wygląd domyślny.
- Akceptacja: nagłówek dominuje nad linkiem; link jest nadal czytelny i wygląda
  na aktywny. Niemieckie teksty i duża czcionka nie powodują kolizji.
- Weryfikacja: gate Kotlin, SectionHeaderTitleFitInstrumentedTest, QA PL/DE.

#### Wynik etapu 2 (2026-09-25)

- `BeamSectionHeader` nie dostał dziewiątego parametru: `showActionChevron: Boolean`
  zastąpiono `actionPresentation: BeamSectionActionPresentation` (`Button` domyślnie,
  `Link` = chevron + `BeamType.sectionLinkLabel`, czyli `labelLarge` Medium 500).
  Jeden prywatny wybór stylu zasila pomiar szerokości i render w rzędzie oraz w stosie.
- Konsument `Link`: tylko `RecentDocumentsSection`. `FolderHubHeaders` (bez akcji)
  i globalne `buttonLabel`/`labelLarge` bez zmian.
- Weryfikacja: `codex_check -Mode kotlin` zielony; DocumentCardTitleWrap,
  DocumentCardLargeText i SectionHeaderTitleFit 5/5 na A065. Zrzuty po:
  `qa/luma-baseline/stage2-link-medium/`, arkusz `qa/luma-baseline/stage2_sheet.png`.
  Różnica pikseli względem etapu 1 obejmuje wyłącznie link; decyzja rząd/stos bez
  zmian w PL/DE 100–200%.
- Rafael zaakceptował Medium 2026-09-25; decyzja zapisana w
  `BeamDocs_UI_System.md` (sekcja 2026-09-25, etap 2).

### 3. Lżejsze tło Import/Szukaj — priorytet wysoki

- Porównać obecny pasek z wariantem bez wspólnego tła kapsuły. Zachować
  wymiary i rozmieszczenie obu IconButton, ripple/focus oraz stałą wysokość
  nagłówka. Jeśli odkrywalność spadnie, porównać wariant z subtelnym tonalnym
  tłem z istniejącej palety zamiast zmniejszać obszary dotyku.
- Pliki: `core/ui/.../components/TopActionPill.kt` (przeniesione z `:feature:document`, postscan-b P1) oraz
  `.../list/home/HomeTopBar.kt`.
- `DocumentsRootTopBars.kt` również używa TopActionPill. Wariant Startu
  przekazać przez jawny styl prezentacji z dotychczasowym domyślnym wyglądem;
  nie kopiować implementacji akcji ani zmieniać pozostałych nagłówków ukradkiem.
- Akceptacja: logo i zawartość odzyskują pierwszeństwo, Import/Szukaj pozostają
  łatwe do znalezienia; stan wyłączony i aktywna kropka nadal są rozróżnialne.
- Weryfikacja: gate Kotlin, QA Start oraz smoke-check pozostałych konsumentów,
  TalkBack, import/search, selekcja i wąskie okno/landscape.

#### Wynik etapu 3 (2026-09-25)

- `TopActionPill` dostał jawne `presentation: TopActionPillPresentation`
  (`Pill` domyślnie, `Bare` bez kapsuły). `Bare` zachowuje padding 4/2 dp, więc
  oba IconButton 48 dp, ripple, kolory ikon, stan wyłączony i kropka aktywności
  zostają bez zmian. Tylko `HomeTopBar` przekazuje `Bare`; `DocumentsRootTopBars`
  (Dokumenty, Foldery, Ulubione) zostaje przy pigułce.
- Weryfikacja: `codex_check -Mode kotlin` zielony. Zrzuty po:
  `qa/luma-baseline/stage3-bare-actions/`, arkusz `qa/luma-baseline/stage3_sheet.png`.
  Różnica pikseli względem etapu 2 obejmuje wyłącznie obszar kapsuły; ikony nie
  zmieniły położenia w PL/DE, jasnym/ciemnym, 100/200%.
- Niesprawdzone sondą: stan wyłączonego importu, TalkBack, landscape/rail i
  selekcja (selekcja zastępuje akcje przyciskiem Zamknij, bez zmian w kodzie).
- Wspólna ocena 1–3 (2026-09-25): Rafael zaakceptował kierunek wizualny i
  poprosił o ten sam wygląd na Folderach i Ulubionych. Osobny commit usunął
  kapsułę z `TopActionPill` całkowicie (bez przełącznika Pill/Bare, bo nie
  zostałby żaden konsument pigułki). Sonda na `probe/luma-baseline` (7cfdad3b)
  renderuje teraz też Foldery i Ulubione; zrzuty `qa/luma-baseline/roots-*`,
  arkusz `roots_sheet.png`; Start bez różnic względem etapu 3.
- Poza zakresem: spacja przed wielokropkiem w tytułach Medium.
- Niepotwierdzone niezależnie: wartości kontrastu z etapu 0. Osobno do
  sprawdzenia na urządzeniu: 200% w pełnym shellu, dotyk i TalkBack, kropka
  aktywnego filtra Folderów (sonda nie ma folderów, więc filtr się nie pokazuje).

### 4. Hierarchia dat — po ocenie etapów 1–3

- Dzisiaj/Wczoraj: istniejąca waga Medium i kolor tekstu głównego; starsze
  daty oraz brak daty: obecny kolor pomocniczy. Zachować rozmiar i odstępy.
- Właściciel: `feature/document/.../list/components/DocumentListGroupHeader.kt`.
  Odczytać istniejące `DateAddedHeader.relativeDay` z `DocumentListItems.kt`.
  Nie porównywać tłumaczonych napisów ani ponownie obliczać daty w rendererze.
- Bez nowych etykiet dni tygodnia, formatów, sticky headers i kluczy tekstowych.
- Akceptacja: bieżące grupy są łatwiejsze do znalezienia, starsze pozostają
  czytelne; daty nie konkurują z nazwami dokumentów.
- Weryfikacja: gate Kotlin, istniejące testy DocumentListItems, zrzuty wszystkich
  typów nagłówków. Test nowej mapy prezentacji tylko jeśli powstanie logika.

#### Wynik etapu 4 (2026-09-25)

- Decyzja Rafaela: wyróżnić Dzisiaj/Wczoraj wyłącznie kolorem, bez zmiany
  rozmiaru i wagi. `DocumentListGroupHeader` bierze `textPrimary`, gdy
  `Header.isCurrentDay` (czyli `DateAddedHeader.relativeDay` Today/Yesterday);
  starsze daty, daty bieżącego roku i „Bez daty dokumentu” zostają `textSub`.
  Styl `documentListDayHeading` (13/18 sp Medium) i odstępy bez zmian.
- Test `DocumentListGroupHeaderTest` (2) sprawdza mapę relativeDay → wyróżnienie.
- Weryfikacja: `codex_check -Mode kotlin` zielony. Zrzuty
  `qa/luma-baseline/stage4-current-days/`, arkusze `stage4_start.png` i
  `stage4_detail.png`. Różnica pikseli obejmuje tylko etykiety Dzisiaj/Wczoraj
  (Start i Ulubione); lista po dacie dokumentu i koniec Startu bez zmian.
- Rafael zaakceptował 2026-09-25; decyzja zapisana w `BeamDocs_UI_System.md`.

#### Ikony akcji nagłówka (2026-09-25, po QA)

- Po porównaniu z Lumą Rafael wybrał wariant C z trzech renderów
  (`qa/luma-baseline/icons_sheet.png`, `icons_zoom.png`): ikony `TopActionPill`
  24 dp w `textPrimary` zamiast 20 dp w `textSub`. Kompromis: w jasnym motywie
  ikony są ciemniejsze niż logo; do ponownej oceny po czasie.
- Weryfikacja: `codex_check -Mode kotlin` i `-Mode ui` zielone; zmiana po
  device QA etapów 1–4. Build debug 75d54724 na A065: Rafael ocenił na
  urządzeniu „wygląda bardzo dobrze” (2026-09-25).

#### Device QA etapów 1–4 (2026-09-25)

- Build debug z PR #121 na A065 (font 1.0): Rafael zgłosił QA jako zaliczone.
  Lista kontrolna: Import/Szukaj na Starcie, Szukaj i Filtr z kropką aktywnego
  filtra na Folderach, Szukaj na Ulubionych — trafienie, ripple, czytelność.

### 5. Neutralniejsze tło jasnego motywu — opcjonalne, na końcu

- Obecny `BackgroundLight` to #F5F7FA. Porównać go z neutralną bielą #FFFFFF
  jako kandydatem, a nie przesądzoną wartością produkcyjną.
- Właściciel: `core/ui/.../theme/Color.kt`; sprawdzić mapowanie w Theme/BeamUi
  oraz istniejące dokumenty tokenów `docs/design.md` i `docs/design.html`.
- To zmiana całego jasnego motywu. Nie dodawać lokalnego białego tła Startu
  ani nie kompensować kontrastu przypadkowymi kolorami w poszczególnych ekranach.
- Akceptacja: białe PDF-y mają czytelną granicę, zaznaczenia i powierzchnie nadal
  są rozróżnialne. Tekst zwykły >=4.5:1, duży >=3:1; wymagające rozróżnienia
  kontrolki i stany >=3:1. Brak zmian dark mode.
- Weryfikacja: gate Kotlin, pomiar kontrastu oraz jasne Start, Foldery,
  Ulubione, Ustawienia, Detail, PostScan, wyszukiwanie, sheet/dialog i selekcja.
  Jeśli całość traci hierarchię, pozostawić dotychczasowe tło.

#### Wynik etapu 5 (2026-09-25) — odrzucony

- Porównano `BackgroundLight` #F5F7FA z #FFFFFF przez sondę (Start, koniec
  Startu, Foldery z folderami, Ulubione, lista po dacie dokumentu; jasny, PL 100%
  i DE 200%) oraz build debug na A065. Zrzuty `qa/luma-baseline/stage5-before/`,
  `stage5-white/`, arkusze `stage5_pair_*.png`, `stage5_sheet_*.png`.
- Biel czyściła Start, ale grupy Folderów (`surface` #FFFFFF) odcinało od tła
  już tylko obramowanie. Decyzja Rafaela: zostaje #F5F7FA, bo „foldery są
  trochę za płaskie”. Kod bez zmian.


## Weryfikacja i zamknięcie każdego etapu

Ścieżki skrócone powyżej odnoszą się do pakietu
`src/main/java/com/rafaelpaula/beamdocs/` w podanym module. Przed zmianą
odszukać wszystkie użycia zmienianego symbolu przez `rg`.

Każdy etap z Android code kończyć pełnym gate, nie samą kompilacją:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
git diff --check
```

Celowane testy ekranowe etapu 1 i 2 (podłączony testowy telefon/emulator):

```powershell
.\gradlew.bat :feature:document:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.rafaelpaula.beamdocs.documents.ui.list.DocumentCardTitleWrapInstrumentedTest,com.rafaelpaula.beamdocs.documents.ui.list.DocumentCardLargeTextInstrumentedTest,com.rafaelpaula.beamdocs.documents.ui.list.home.SectionHeaderTitleFitInstrumentedTest" --console=plain
```

- Macierz dotkniętych ekranów: PL/DE, light/dark, font 100/150/200%, wąski
  portrait i landscape/rail; zaznaczenie, pusta i zapełniona lista.
- Screeny przed/po w tym samym stanie. Osobno zapisać wynik automatyczny,
  wizualny i akceptację Rafaela; nie oznaczać QA jako zaliczonego po compile.
- Po wyborze wariantu promować konkretną decyzję do `BeamDocs_UI_System.md`;
  tokeny synchronizować z `docs/design.md` i `docs/design.html`, jeśli zmienione.
  Project Memory aktualizować tylko dla istotnej decyzji przekrojowej.
- Każdy zweryfikowany etap to osobny commit na `codex/*`; powrót przez revert
  jego commita. Bez zmian danych i migracji. Zaproponować PR, nie scalać main.
- Nie dodawać testów kopiujących wartości stylistyczne. Zachować sensowne
  kontrakty, przetestować zmienioną logikę i oprzeć ocenę wyglądu na device QA.

## Kolejność i status

0 → 1 → 2 → 3 → ocena wspólnego efektu → 4 → opcjonalnie 5.
Etapy 1–3 stanowią podstawowy pakiet; 4 i 5 można odrzucić niezależnie.

| Etap | Implementacja | Automatyczne sprawdzenie | Device QA / wybór |
| --- | --- | --- | --- |
| 0 — baza | wykonana (sonda na `probe/*`) | nie dotyczy | 36 zrzutów bazy; bez shellu i landscape |
| 1 — tytuły | Medium 500 w `BeamDocumentListType.cardTitle` | gate kotlin, 5/5 testów ekranowych | zaakceptowane przez Rafaela 2026-09-25 |
| 2 — link sekcji | Medium 500 przez `BeamSectionActionPresentation.Link` | gate kotlin, 5/5 testów ekranowych | zaakceptowane przez Rafaela 2026-09-25 |
| 3 — akcje nagłówka | bez kapsuły na Starcie, Folderach i Ulubionych | gate kotlin | zaakceptowane; device QA zaliczone przez Rafaela 2026-09-25 |
| 4 — daty | Dzisiaj/Wczoraj w `textPrimary` | gate kotlin, test mapy | zaakceptowane przez Rafaela 2026-09-25 |
| 5 — jasne tło | porównanie #FFFFFF, bez zmiany kodu | nie dotyczy | odrzucone przez Rafaela 2026-09-25 (Foldery za płaskie) |
