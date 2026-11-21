# Karty PDF, grupy dat i pływający dół — plan wdrożenia

**Closed — not part of the default read path.** Stages 0-4 merged 2026-09-15 (#81-#83). Current rules live in the owner documents (`docs/README.md`).

Status: etapy 0–2 wdrożone 2026-09-15 (PR #81); etap 3 wdrożony i potwierdzony
QA urządzeniowym Rafaela 2026-09-15; etap 4 scalony w PR #83. Właściciel: `:feature:document`
dla prezentacji listy/karty, `:app` dla shellu.

## Cel i granice

Ten plan zmienia wyłącznie prezentację zapisanych dokumentów: grupy po dniu
dodania, wspólną kartę oraz geometrię treści pod dolnym shellem. Nie zmienia
bazy, migracji, nazw plików PDF, OCR, podpisywania, przypomnień, sortowania,
limitów, importu, zapisu, uprawnień ani tras.

## Decyzje promowane do właścicieli

- Grupowanie po `createdAtMillis` następuje po filtrach, wyszukiwaniu, sortowaniu
  i limitach; korzysta z lokalnego dnia, strefy i języka urządzenia. Kluczem
  nagłówka jest typ grupy i lokalny dzień, nigdy przetłumaczona etykieta.
- Przy sortowaniu po dacie dodania nagłówki to `Dzisiaj`, `Wczoraj` albo
  lokalizowane `d. MMM yyyy`; „wczoraj” jest poprzednim dniem kalendarzowym,
  a daty przyszłe zawsze są pełne. Przy pozostałych sortowaniach grup nie ma,
  z wyjątkiem istniejącego `Bez daty dokumentu` przy sortowaniu po dacie
  dokumentu.
- W karcie nie ma daty dodania ani daty dokumentu. Obie pozostają w informacjach
  dokumentu; brak daty dokumentu nie może zostać zastąpiony datą dodania.
- Wspólna karta ma miniaturę wyrównaną do góry, dwa wiersze tytułu przy skali
  100% (trzy przy 150%, cztery przy 200%), metadane folder + strony oraz osobny
  obszar statusów w kolejności termin → podpisana kopia. Menu zachowuje 48 dp i
  swój slot również podczas zaznaczania.
  **Zastąpione 2026-09-15** przez etap 1 `PDF_CARD_COLUMNS_AND_SHELL_FADE_PLAN.md`:
  bez zarezerwowanego drugiego wiersza, statusy w kolumnie tekstu pod folderem,
  gwiazdka jako znaczek w lewym dolnym rogu miniatury, slot menu wyśrodkowany na
  miniaturze.
- Shell pozostaje właścicielem czterech opisanych zakładek i osobnego działania
  `Skanuj`. Treść przewija się pod kontrolkami; jej końcowy padding to jedna
  zmierzona wysokość dolnego obszaru z insetem systemowym + 24 dp. Między
  kontrolkami nie powstaje panel, rozmycie ani gradient blokujący listę.
  **Zastąpione 2026-09-15** przez etap 2 `PDF_CARD_COLUMNS_AND_SHELL_FADE_PLAN.md`:
  treść pod shellem zanika w gradiencie koloru tła (od 24 dp nad górą shella do
  24 dp w nim), który tylko rysuje i nie blokuje przewijania; panelu i rozmycia
  nadal nie ma.

## Reguły zastąpione

Ten plan zastępuje wyłącznie wizualne reguły Slice 7 i Slice 8 w
`DESIGN_CONSISTENCY_PLAN.md`: metadane `z dnia`/`Dodano` na karcie oraz zakaz
grupowania dni. Nie zastępuje kolejności sortowania, formatu pełnej daty,
grupy `Bez daty dokumentu`, ani kontraktów przypomnień. W historycznym planie
oznaczono oba punkty odsyłaczem tutaj.

## Punkt odniesienia etapu 0

| Dowód | Wynik |
| --- | --- |
| Urządzenie | `7280e13d`, 1080 × 2412 px, 420 dpi, Androidowa skala tekstu 1,0 |
| Stan | Start, jasny motyw, DE, lista z przypomnieniem i dokumentami |
| Artefakt | lokalny, nieśledzony zrzut `pdf-list-stage0-before.png` poza repozytorium |
| Render | pełnoszeroki, nieprzezroczysty pas shella zasłania początek ostatniej karty; dolna nawigacja i `Scannen` są poprawnie opisane |
| Kod | `DocumentsList` przekazuje własny `bottomContentPadding`; `BeamDocsBottomNavigation` układa pionowo akcję Scan i pill z zachowanym slotem. Wymaga jednego pomiaru przekazanego do treści, nie kolejnej stałej rezerwy. |

Zrzut może zawierać prywatne dane urządzenia, więc nie jest artefaktem
repozytorium ani załącznikiem do PR. Kolejne rendery użyją wyłącznie macierzy
syntetycznej poniżej.

## Macierz syntetycznych dokumentów

| ID | Tytuł / folder | Dodano względem dnia odniesienia | Data dokumentu | Stan |
| --- | --- | --- | --- | --- |
| `today-short` | `Rachunek energia.pdf` / `Dom` | dziś | 2026-09-15 | termin dziś |
| `today-long` | długi wielowierszowy tytuł bez danych osobowych / długi folder | dziś | brak | ulubiony, podpisana kopia |
| `yesterday` | `Polisa.pdf` / `Ubezpieczenia` | wczoraj | 2026-09-14 | termin przyszły |
| `month-boundary` | `Podatek.pdf` / brak folderu | 2026-09-01 | 2026-08-31 | po terminie |
| `year-boundary` | `Umowa.pdf` / `Praca` | 2025-12-31 | niepoprawna | bez statusu |
| `future` | `Plan.pdf` / `Dom` | 2026-09-16 | 2026-09-16 | podpisana kopia |

Te identyfikatory i neutralne wartości są fixturem prezentacji, nie rekordami
Room ani plikami użytkownika. Etap 1 doda je przy właścicielu testów listy,
z animowanym dniem odniesienia, strefą i językiem.

## Kolejność wdrożenia

1. **Etap 1 — model listy i daty.** Przed rozbudową wydzielić z
   `DocumentsListStreams.kt` budowanie elementów listy. Jeden właściciel tworzy
   dokumenty, nagłówki dni i istniejący nagłówek braku daty na
   `dispatchers.default`, poza Compose. Dodać czysty kontekst daty i odświeżenie
   przy wznowieniu, zmianie języka/strefy/daty oraz najbliższej północy.
2. **Etap 2 — karta.** Przebudować tylko wspólny `HomeDocumentCard`; użyć
   istniejących ról semantycznych kolorów (`badgeDeadline*`,
   `badgeFavoriteContent`, success i overdue), lokalizowanej podpisanej kopii
   oraz wspólnego renderera statusów.
3. **Etap 3 — dolny obszar.** Najpierw wydzielić dotykaną odpowiedzialność z
   ponadlimitowego `AppShellComponents`. Następnie przekazać jeden zmierzony
   slot do Startu, list, Folderów, Ulubionych i Ustawień oraz snackbarów.
4. **Etap 4 — porządki.** Usunąć zastąpione elementy po wyszukaniu konsumentów,
   zaktualizować kontrakty testów i zweryfikować granice modułów/rozmiary.

## Weryfikacja i QA

- Logika: pusta/jedno-/wielodniowa lista, kierunki sortowania i remisy,
  filtry/wyszukiwanie/limity, OCR kontra data dodania, północ/koniec miesiąca i
  roku/DST, język/strefa oraz stabilność klucza przy zmianie etykiety.
- Compose: wszystkie statusy, długie nazwy/foldery, brak miniatury,
  zaznaczanie/menu, nagłówki semantyczne i brak pustych nagłówków.
- Urządzenie: PL/DE/EN, jasny/ciemny, 320 dp i typowy telefon, 100/150/200%,
  dodatkowo landscape; ostatnia karta/menu/działanie, klawiatura, Back,
  zachowanie scrolla i TalkBack.
- Każdy etap z Kotlinem: `codex_check.ps1 -Mode kotlin`, `-Mode ui` oraz
  `git diff --check`. Etap 0: `-Mode docs` oraz przegląd scoped diff.

## Etap 0 — odbiór

- [x] Czysty Git i gałąź `codex/pdf-cards-date-groups`.
- [x] Jeden plan, fixture syntetyczny i lokalny baseline bez prywatnych artefaktów w Git.
- [x] Decyzje promowane do Project Memory, UI System i App Flow.
- [x] Historyczne reguły Slice 7/8 oznaczone jako zastąpione.
- [x] `codex_check.ps1 -Mode docs`.

## Etap 1 — odbiór

- [x] `DocumentsListStreams.kt` zmniejszony przed rozbudową: kolejność sortowania
  w `DocumentListOrdering.kt`, mapowanie wierszy w `DocumentListUiMapping.kt`.
- [x] Jeden właściciel grupowania: `documentListGrouping(sortOrder, quickFilter)`
  (data dodania, także `Ostatnie` przy każdym sortowaniu; `Bez daty dokumentu`
  tylko przy dacie dokumentu) i `buildDocumentListItems` na `dispatchers.default`.
  Nagłówki dni powstają wyłącznie, gdy dni biegną w jednym kierunku, więc klucz
  nigdy się nie powtarza.
- [x] Klucze: `document-<id>`, `date-added-<lokalny dzień>`,
  `without-document-date`. Etykiety rozwiązuje wspólny `DocumentListGroupHeader`
  w chwili renderu (`Dzisiaj`/`Wczoraj` z zasobów, pełna data przez
  `DocumentDayFormat` i bieżący `LocalConfiguration`), więc zmiana języka nie
  czeka na nową emisję i nie zmienia klucza.
- [x] Kontekst daty bez typów Androida w `:feature:document`: kontrakt
  `SystemTimeChangeSignals` w `:core:platform`, odbiornik daty/czasu/strefy w
  `:app`, najbliższa lokalna północ i odświeżenie przy `ON_START` trasy listy.
- [x] Start, lista PDF/folder/Ulubione, wyszukiwanie na Starcie i wyszukiwanie
  w Folderach korzystają z tych samych elementów i renderera; podgląd Startu
  obcina elementy po limicie bez pustego nagłówka.
- [x] Karta bez daty dodania i daty dokumentu; arkusz informacji zachowuje datę
  dodania i pokazuje poprawną datę dokumentu tylko po zakończonym OCR, bez
  zastępowania jej datą dodania.
- [x] Testy logiki: puste/jedno-/wielodniowe listy, oba kierunki, remisy,
  filtry/limity, `Ostatnie` przy sortowaniu po nazwie, kolejność niemonotoniczna,
  data dodania kontra data dokumentu, `Dzisiaj`/`Wczoraj`/przyszłość, północ,
  granice miesiąca/roku/dnia przestępnego, obie zmiany czasu, zmiana strefy,
  sygnał systemowy, odświeżenie po uśpieniu i stabilny klucz.

## Etap 2 — odbiór

- [x] `HomeDocumentCard` zachowuje warianty `DocumentCardPresentation`, zakresy
  menu, gesty, zaznaczanie i przejście współdzielone wyłącznie na miniaturze.
  Miniatura i slot menu 48 dp są wyrównane do góry; slot pozostaje
  zarezerwowany przy zaznaczaniu. (Wyrównanie slotu, rezerwa wiersza nazwy,
  gwiazdka przy nazwie i obszar statusów pod całym wierszem zastąpione
  2026-09-15 etapem 1 `PDF_CARD_COLUMNS_AND_SHELL_FADE_PLAN.md`.)
- [x] `DocumentCardHeadline`: nazwa 14/20 semibold z dwoma zarezerwowanymi
  wierszami (3 przy 150 %, 4 przy 200 %, potem wielokropek), gwiazdka bez
  kapsułki przy nazwie (ukryta w Ulubionych; po QA 2026-09-15 stoi za ostatnią
  linią z miejscem i nie skraca mieszczącej się nazwy), pod spodem folder + liczba stron w
  jednej linii albo liczba stron pod folderem (folder do dwóch wierszy).
- [x] `DocumentCardStatusRegion`: osobny obszar pod całym wierszem, kolejność
  termin → podpisana kopia, zawijanie przez szerokość karty, brak obszaru bez
  statusów. Chipy bez ramek, cieni i roli przycisku; opis terminu czytany raz.
  `Podpisana kopia` to lokalizowany tekst w 8 językach, bez ikony podpisu.
- [x] Role `BeamDocumentListType` (tytuł, metadane, status, nagłówek dnia 13/18
  medium) bez zmiany globalnego `titleSmall`. Nagłówek dnia zawija tekst.
- [x] `badgeDeadline*` i `badgeFavoriteContent` pochodzą z rodziny warning w obu
  motywach; zaległość zachowuje `overdue*`, podpisana kopia `successCont`.
  Kontrast i mapowanie pilnuje `DocumentListStatusContractTest`.
- [x] Jeden rytm list `documentListGapBefore`: 12 dp między kartami, 8 dp od
  nagłówka do karty, 20 dp przed kolejną grupą — Start, lista/folder/Ulubione i
  wyszukiwanie w Folderach.
- [x] UI System: zastąpione ikony-pigułki markerów, oliwkowy odcień ulubionego i
  linia daty na karcie oznaczone jako `supersedes`.

## Etap 3 — odbiór

- [x] `BottomShellSlot` wydzielony z ponadlimitowego `AppShellComponents.kt`
  (625 → 519 linii) osobnym commitem, zanim zmieniło się jego zachowanie.
- [x] Kontrakt hosta rozdziela krawędzie od obszaru zasłanianego:
  `UnderBottomShellDestination` stosuje boczne i górne odstępy shella, zużywa
  `shellPadding` jako insets (wewnętrzny Scaffold nie dolicza paska nawigacji
  drugi raz) i przekazuje treści zmierzoną przez Scaffold wysokość dolnego
  obszaru razem z insetem systemowym. `Scaffold` pozostaje właścicielem dolnego
  obszaru; zasady widoczności i działania `Skanuj` bez zmian.
- [x] Jeden pomiar zamiast szacunków: `DocumentsRouteChrome.bottomShellHeight`
  → `BeamUi.topLevelContentBottomPadding(h)` = h + 24 dp dla Startu, list PDF,
  folderu, Ulubionych, wyszukiwania i hubu Folderów; Ustawienia tym samym
  helperem. Usunięte `topLevelScrollableBottomPadding`,
  `topLevelBottomShellHeight` i stała rezerwa hubu Folderów, więc stara i nowa
  rezerwa się nie sumują.
- [x] Puste stany listy, Ulubionych i pustego Startu, ładowanie oraz błąd
  pozostają ponad kontrolkami. Snackbar shella stoi nad `bottomBar`; własny
  snackbar Ustawień podnosi ta sama zmierzona wysokość.
- [x] Slot mierzy obie warstwy (przełączenie zaznaczenia nie zmienia wysokości),
  ale umieszcza tylko warstwę aktywną lub jeszcze wygasającą. Wyłączone
  przyciski ukrytego paska zaznaczenia wygrywały wcześniej hit-test w przerwie
  obok `Skanuj`; teraz ta przestrzeń przepuszcza przewijanie.
- [x] Przypomnienia i widoki bez normalnego shella zachowują własne insets
  (`TopLevelDestination`), poza zakresem tego planu.
- [x] `BottomShellSlotInstrumentedTest` (A065, `am instrument` bez
  odinstalowania): przeciągnięcie z przerwy obok `Skanuj` przewija listę pod
  slotem, a aktywny pasek zaznaczenia nadal przyjmuje dotyk. Na slocie sprzed
  poprawki test przewijania pada, po poprawce 2/2. `LightModePaletteContractTest`
  pilnuje kontraktu `topLevelContentBottomPadding`. `codex_check -Mode kotlin`
  zielone.
- [x] QA urządzeniowe etapu 3 potwierdzone przez Rafaela 2026-09-15 na A065
  (ostatnia karta, menu i końcowe działania ponad `Skanuj`, zaznaczanie,
  Ustawienia). Szczegółowa macierz PL/DE/EN, ciemny motyw, 150/200 %, 320 dp,
  poziom i TalkBack nie została osobno zaraportowana.

## Etap 4 — odbiór

- [x] Konsumenci sprawdzeni wszystkimi modułami względem stanu sprzed PR #81
  (`98e53e5f`): planem osierocone były tylko zasoby `document_added_date` i
  `document_date` (dawna linia daty karty) oraz token `overdueBorder` (chipy
  bez ramek). Usunięte w 8 językach, z `BeamColors` (oba motywy), `Color.kt`
  i wzmianek w App Flow, UI System oraz `docs/design`.
  `PrivacySafetyEvaluator.FIELD_DOCUMENT_DATE` to inna rzecz i zostaje.
- [x] Pozostałe nieużywane tokeny `BeamUi`/`BeamColors` i zasoby (m.in.
  `layoutFor().cardSpacing`, `folderChip*`) były nieużywane już przed planem —
  poza zakresem, bez zmian.
- [x] Bez zmian wymiarów `.dp`, limitów, baseline ani nowych wyjątków.
