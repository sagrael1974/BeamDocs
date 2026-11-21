# Lista dokumentów — polish i nazewnictwo

**Closed — not part of the default read path.** Closed 2026-09-17; finding 7 deferred. Current rules live in the owner documents (`docs/README.md`).

Status: **zamknięty 2026-09-17: slice'y 0–12 wdrożone (0–2 2026-09-16, reszta 2026-09-17), znaleziska 1–6 z QA zrobione i otagowane. Otwarte zostają tylko dwie pozycje: znalezisko 7 (odłożone decyzją Rafaela, patrz niżej) oraz QA TalkBack (pominięte — A065 nie pozwala wyjść z ekranu opcji po włączeniu czytnika; wymaga innego urządzenia).** Właściciele: `:feature:document`
(prezentacja list), `:app` (dolny shell), `:domain:documents` (propozycje
nazw), `:data:signatures` / `:app` (zapis podpisanej kopii).

## Cel i granice

Plan poprawia czytelność list dokumentów oraz nazwy wyłącznie nowych sugestii
Smart Naming i nowo tworzonych podpisanych kopii. Nie zmienia tras, migracji
Room, uprawnień, OCR w tle, reguł Smart Organization, zapisu/importu,
podpisywania PDF, limitów ani istniejących nazw użytkownika.

## Decyzje obowiązujące od slice'a 0

- Nowa propozycja OCR ma schemat `Wystawca · Typ/tytuł`, bez automatycznie
  dodanej daty, okresu, daty importu ani daty wystawienia.
- Wspólna karta zapisanego dokumentu jest zmieniana konsekwentnie we wszystkich
  listach; Start nie dostaje lokalnego wariantu.
- Nowa podpisana kopia dziedziczy zapisaną nazwę logiczną oryginału. Nie wolno
  używać technicznego `output.name`, rozszerzenia ani dopisku podpisania jako
  tytułu dokumentu.
- Istniejące dokumenty i ręczne nazwy użytkownika nie są automatycznie
  przemianowywane.

## Slice'y

| Slice | Zakres | Stan |
| --- | --- | --- |
| 0 | Baseline, fixture'y, promowanie decyzji i analiza odpowiedzialności. | Zrobiony |
| 1 | Geometria fade'u dolnego shella: start 12 dp nad widocznym paskiem, pełne tło 8 dp w nim; osobny pomiar obszaru i krawędzi fade'u. | Zrobiony |
| 2 | Jeden scroll Startu: nagłówek, przypomnienie, sekcja i karty w jednej `LazyColumn`; pusty Start bez zmian. | Zrobiony |
| 3 | Przypięty pasek Importuj/Wyszukaj w pozycji spoczynkowej nagłówka; nagłówek tylko rezerwuje miejsce, więc przewijanie nie podmienia kopii (zastępuje próg 16 dp, który dawał przeskok). | Zrobiony |
| 4 | Domenowe krótkie propozycje OCR bez dat, limit 50 znaków, Unicode i ochrona nazw ręcznych. Tytuł/typ nie jest skracany; wystawca oddaje końcowe całe słowa; za długi tytuł zastępuje etykieta typu; propozycja przed zapisem bierze decyzję domenową. | Zrobiony; QA A065 2026-09-17, `device-ok/2026-09-17-ocr-names-signed-copy` |
| 5 | Jedna walidacja wystawcy odrzucająca warunki płatności PL/DE/EN (`IssuerValueGuard` w obu ekstraktorach wystawcy; słownik terminów bez zmian). | Zrobiony; QA A065 2026-09-17, `device-ok/2026-09-17-ocr-names-signed-copy` |
| 6 | Podpisana kopia dziedziczy nazwę logiczną bez końcowego `.pdf`/`.bdpdf`, bez dopisku podpisania. Pisownia oryginału (podkreślenia, odstępy, wielkość liter) bez zmian; nazwa pliku fizycznego nie jest tytułem. | Zrobiony; QA A065 2026-09-17, `device-ok/2026-09-17-ocr-names-signed-copy` |
| 7 | Wspólne karty: róg 16 dp, jasny cień 1 dp, hierarchia kolorów i `SurfaceDark` dla nawigacji. | Zrobiony; tokeny `documentCardRadius`/`BeamElevation.subtle`, nagłówek Startu `textPrimary`, nawigacja `palette.surface`; QA A065 2026-09-17 (jasny i ciemny Start) |
| 8 | Wspólne tokeny: miniatura 72 dp, minimalna karta 88 dp; bez przycinania przy dużym tekście. | Zrobiony; `documentRowMinHeight` też 72 dp (inaczej karta zostawała 92 dp), test spójności w `:core:ui`; QA A065 2026-09-17 (72/88 dp zmierzone), 150/200 % przez `DocumentCardLargeTextInstrumentedTest` (suwaki A065 nie dają 150/200 %) |
| 3a | Pełnoekranowe wyszukiwanie: wspólny `SearchOverlay` dla Startu, Ulubionych i Folderów; dolna nawigacja chowa się na czas wyszukiwania; zakres wyszukiwania każdej zakładki bez zmian. | Zrobiony; QA urządzenia w slice'u 9 |
| 9 | Całościowe QA: motywy, PL/DE/EN, 100/150/200%, 360/412 dp, landscape, listy, statusy, scroll, wyszukiwanie (otwarcie z przewiniętej listy, Wstecz, obrót, zaznaczanie w wynikach, `Utwórz folder` z wyszukiwania), TalkBack i pełny flow. | Zrobiony 2026-09-17 na A065 (49445ea2) poza TalkBack: motywy, DE/PL/EN, 100/115/130 %, 150/200 % testem, 320 dp, landscape, scroll, wyszukiwanie (z przewiniętej listy, Wstecz, obrót, zaznaczanie, `Utwórz folder` w Folderach). TalkBack pominięty: po włączeniu A065 nie pozwala wyjść z ekranu opcji (błąd telefonu). Znaleziska niżej |
| 10 | Wystawca skracany o całe słowa nie kończy się spójnikiem ani przyimkiem (np. `und`, `and`, `i`, `oraz`, `&`); domenowy test PL/DE/EN w `:domain:documents`. Znalezione w QA 2026-09-17: `Nordwind Stadtwerke Versorgung und · Rechnung`. | Zrobiony; QA A065 2026-09-17: świeży import daje `Nordwind Stadtwerke Versorgung · Rechnung` |
| 11 | Arkusz „Sprawdź propozycję” po skanie/imporcie zaznacza na starcie proponowany folder, gdy dokument nie ma jeszcze folderu ani jawnego `Brak folderu`. Proponowana nazwa równa istniejącemu folderowi wskazuje ten folder zamiast drugiego wiersza. Obszar chroniony (Smart Organization): wymaga zatwierdzenia zakresu i wpisu `supersedes` w `BeamDocs_App_Flow.md`; „Zastosuj” pozostaje jawnym potwierdzeniem. Najpierw test potwierdzający, czy wybór proponowanego istniejącego folderu zapisuje dziś `folderId = null`. | Zrobiony; hipoteza potwierdzona testem (`null` zamiast id), propozycja bez dopasowania jest tworzona przy „Zastosuj”, jawne `Brak folderu` z arkusza i pickera; QA A065 2026-09-17: start na propozycji, istniejący `Rechnungen` raz i zapisany, nowy `Verträge` utworzony przy „Übernehmen”, `Kein Ordner` z pickera zostaje w arkuszu |
| 12 | Zawinięta nazwa na karcie nie zaczyna linii od separatora `·` (QA 2026-09-17: `Versorgung` / `· Rechnung`). Tylko wyświetlanie: spacja przed separatorem jest twarda, zapisana nazwa, wyszukiwanie i eksport bez zmian. | Zrobiony; `DocumentCardTitleWrapInstrumentedTest` czerwony bez poprawki przy 378–384 dp, zielony z nią; `:feature:document` androidTest 158/158 na A065 |

## Znaleziska z QA slice'a 9 (2026-09-17)

Kandydaci na osobne slice'y; żaden nie pochodzi ze slice'ów 7–8 ani 12.

1. Wstecz z dokumentu otwartego z wyników zostawia wyszukiwanie otwarte, ale
   z pustym polem i bez wyników; App_Flow nie opisuje tego przypadku.
   **Zrobione (2026-09-17, `codex/search-query-survives-detail`):** wspólny
   stan list czyści się tylko przy wejściu na inny ekran listy; powrót
   z Detail i obrót zachowują tekst, wyniki, filtry i zaznaczenie, a pasek
   wyszukiwania listy zagnieżdżonej zostaje otwarty. QA na A065 (Start →
   wynik → Wstecz; zamknięcie i ponowne otwarcie; „Zobacz wszystkie” →
   wynik → Wstecz; ponowne wejście czyste; obrót) zaliczone.
2. Przy 320 dp i skali 1,3 `BeamSectionHeader` obcina „Ostatnio dodane” do
   „Ostatnio” bez wielokropka: tytuł i akcja stają się kolumną dopiero od 1,7.
   **Zrobione (2026-09-17, `codex/section-header-title-fit`):** nagłówek
   mierzy tytuł i akcję i układa je w kolumnę, gdy nie mieszczą się w jednym
   wierszu. QA na A065 (skala 1,3, gęstość 540): Start i Foldery zaliczone.
3. Przy 320 dp i skali 1,3 nazwy kart kończą się wielokropkiem po 2 liniach
   (zgodnie z regułą < 1,5); do decyzji, czy limit 3 linie od 1,3.
   **Decyzja Rafaela (2026-09-17): 3 linie od 1,3**
   (`codex/card-title-three-lines-at-130`). QA na A065 (skala 1,3, gęstość
   540): karta Seewind ma 3 linie bez ucięcia i nie nachodzi na sąsiednie.
4. Dolna nawigacja w układzie 2×2: prostokątne podświetlenie zaznaczonej
   pozycji w rogu jest ucinane łukiem kapsuły.
   **Zrobione (2026-09-17, `codex/bottom-nav-multirow-pill-shape`):** kapsuła
   zostaje tylko dla układu jednowierszowego; przy dwóch i więcej wierszach
   pigułka używa `BeamUi.bottomNavShellRadius`, więc zaokrąglony róg pozycji
   mieści się w łuku obudowy. `supersedes` w `BeamDocs_UI_System.md`
   (Shape And Elevation). QA na A065 (skala 1,3, gęstość 540, `5fcc4ef4`):
   układ 2×2, podświetlenie Startu zaokrąglone, żaden róg nie ucięty; tag
   `device-ok/2026-09-17-bottom-nav-pill-shape`.
5. EN: `View All` ma wielkie litery w każdym słowie obok `Recently added`.
   **Zrobione (2026-09-17, `codex/view-all-case-and-empty-folder-count`):**
   wartość EN to `View all`; klucz i tłumaczenia bez zmian. Reguła zdaniowej
   wielkości liter w `BeamDocs_UI_System.md`. QA na A065 (`f95b1c15`, język
   aplikacji EN): nagłówek Startu pokazuje `View all`.
6. Foldery: puste foldery nie mają podpisu z liczbą dokumentów, więc ich
   wiersze różnią się od pełnych.
   **Zrobione (2026-09-17, `codex/view-all-case-and-empty-folder-count`):**
   pusty folder dalej nie pokazuje liczby, ale rezerwuje wiersz meta (pusty
   `Text` z `clearAndSetSemantics`), więc wysokość wiersza zgadza się z
   folderem z licznikiem. Test `FolderRowMetaLineInstrumentedTest` (skala 2,0):
   bez poprawki 68 dp wobec 87,5 dp. QA na A065 (`f95b1c15`, skala 1,3,
   gęstość 540): wiersz pustego folderu równy wierszowi z licznikiem. Tag
   `device-ok/2026-09-17-view-all-and-folder-row`.
7. Landscape na telefonie: nagłówek i dolny pasek zostawiają miejsce na jedną
   kartę; `Skanuj` dotyka jej prawego dolnego rogu.
   **Odłożone (2026-09-17, decyzja Rafaela):** rozważa przeniesienie `Skanuj`
   na środek dolnej nawigacji, co i tak zmieni geometrię obudowy — nie ma sensu
   poprawiać poprzedniego układu. Ustalone przy okazji: dolny padding listy
   (`BeamUi.topLevelContentBottomPadding` = zmierzona obudowa + 24 dp) działa
   tylko przy przewijaniu; karta w spoczynku kończy się tam, gdzie kończy, a
   obudowa nad nią pływa, więc zwiększanie paddingu tej kolizji nie usuwa.
   Kierunek do rozważenia, gdy temat wróci: przy niskim oknie obudowa w jednym
   wierszu (pigułka + `Skanuj` na jej końcu) zamiast dwóch pięter.

## Fixture'y i baseline

Kanoniczna, wyłącznie syntetyczna macierz znajduje się w
[`docs/qa/pdf-list-visual-polish-fixtures.md`](../qa/pdf-list-visual-polish-fixtures.md).
Nie wolno zapisywać w Git zrzutów ani danych z realnego dokumentu.

Baseline z 2026-09-16: telefon `7280e13d`, 1080 × 2412 px, 420 dpi, skala
tekstu 1,0, język DE; Start z przypomnieniem i pełną listą. Zweryfikowano
początek i koniec w jasnym oraz ciemnym motywie. Aktualny Start trzyma duży
nagłówek poza listą, zaś `RecentDocumentsSection` posiada własną zagnieżdżoną
`LazyColumn`; ostatnia karta i jej menu są osiągalne nad shellem. Zrzuty były
tymczasowe, lokalne i usunięte po inspekcji.

## Wymagane wydzielenia przed rozbudową

- `HomeDashboardSurfaces.kt` (203 linie) miesza warianty pusty/jeden/wiele i
  składanie górnej części Startu. Slice 2 ma wydzielić wspólny `LazyListScope`
  dla elementów Startu, zamiast przenosić więcej logiki do tego pliku.
- `RecentDocumentsSection.kt` (146 linii) ma dwa renderery: `Column` i
  zagnieżdżoną `LazyColumn`. Slice 2 usuwa drugą odpowiedzialność; elementy
  listy pozostaną w jednym właścicielu.
- `DocumentsList.kt` (364 linie) łączy listę, puste stany i hinty. Slice'y 7–8
  dotykają wyłącznie wspólnej karty i tokenów; nie należy dodawać tu wariantu
  Startu ani logiki nazw.
- `UnderBottomShellDestination` należy poprzedzić małym modelem geometrii i
  testem w `:app`, aby slice 1 nie mieszał pomiaru slotu z rysowaniem fade'u.

## Weryfikacja slice'a 0

- `codex_check.ps1 -Mode docs`
- `git diff --check`
- przegląd fixture'ów: brak tytułów, OCR, URI, ścieżek, podpisów i danych
  pochodzących z urządzenia.

Każdy dalszy slice aktualizuje własny status, wykonuje wskazaną bramkę oraz
kończy się osobnym commitem. Dla Android/Kotlin obowiązuje pełne
`codex_check.ps1 -Mode kotlin` przed raportem ukończenia.
