# PostScan — intuicyjny przegląd: plan wdrożenia podzielony na slice'y

**Closed — not part of the default read path.** Slices 0-5 done. Current rules live in the owner documents (`docs/README.md`).

Data: 2026-09-25. Branch: `codex/postscan-intuitive-review`.
Plan zastępuje poprzednią wersję ustaleń dla układu PostScan. Wykonawca wdraża
poniższy wariant bez ponownego projektowania układu.

## Stan slice'ów

| Slice | Stan |
|---|---|
| 0 — kontrakt, dokumentacja, punkt odniesienia | ✅ dokumenty, kontrakt i zrzuty punktu odniesienia (patrz §Punkt odniesienia) |
| 1 — pomiar formularza i dolnych akcji | ✅ `PostScanReviewLayout` (review + handoff), `postScanPreviewHeightLimit`, snackbar z pomiaru; gate kotlin zielony; A065 DE: 100% karta i notka nad Save, 200% stos, PDF 252 dp, całość przewijalna. Snackbar nad przyciskami niesprawdzony na urządzeniu |
| 2 — płynne oddawanie miejsca przez PDF | ✅ kod: `PostScanPreviewHeight` (220 ms `easingStandard` w fazie layoutu, bez rekompozycji i renderu), `postScanPreviewResize` (nowe okno = od razu; blokady: fokus w formularzu, IME, dotyk PDF, przewinięcie, overlay/dialog; animacje wyłączone = od razu); gate kotlin zielony; A065 QA Rafaela 2026-09-25 zaliczone (pierwszy układ bez animacji, pisanie nie zmienia wysokości, odrzucenie sugestii = płynny wzrost bez błysku i skoku strony, obrót od razu). Nagrania nie zrobiono |
| 3 — wartości zapisu oddzielone od propozycji | ✅ kod: wiersz `Folder` pokazuje tylko wybrany folder albo `Brak folderu`; karta pokazuje `Proponowana nazwa` / `Proponowany folder` z już przefiltrowanej propozycji (istniejące klucze `smart_row_suggested_*`), nazwa ukryta przez prywatność nie trafia do karty; cała karta = jeden węzeł z rolą Button, `Sprawdź` bez własnej semantyki, przy dużej czcionce pod treścią, bez ellipsis; `PostScanReviewValuesTest`; gate kotlin zielony; A065 QA Rafaela 2026-09-25 zaliczone (DE: `Kein Ordner` przy propozycji, karta z nazwą i folderem, `Abbrechen` zostawia propozycję, ręczny wybór folderu usuwa folder z karty, 200% `Prüfen` pod treścią bez ucięcia, dokument bez sugestii bez karty) |
| 4 — spójny arkusz sugestii | ✅ kod: wspólne `PostScanNameField` (ekran + arkusz, etykieta nad polem, `BeamRadius.lg`, Done tylko opuszcza pole), arkusz = jeden `verticalScroll` (foldery jako wiersze tej samej listy, bez `LazyColumn`/`folderSheetListMaxHeight`), akcje `Zastosuj` / `Odrzuć sugestię` / `Zamknij` (nowy `smart_sheet_close`) bez ellipsis + notka `smart_sheet_close_hint` (8 lokalizacji), licznik PostScan `1 / N` przez opt-in `PdfViewerPageIndicatorFormat.Compact` (Detail bez zmian, TalkBack pełne zdanie); gate kotlin zielony; A065 QA Rafaela 2026-09-25 zaliczone (pole nazwy spójne z ekranem, Done zamyka klawiaturę bez zastosowania, jeden przewijany obszar, `Schließen` zostawia kartę, licznik `1 / N` w PostScan i „1 von N” w Detail, 200% wszystkie foldery i akcje osiągalne bez ucięcia) |
| 5 — pełna weryfikacja i zamknięcie | ✅ gate kotlin i ui zielone; limity OK (najdłuższy composable `PostScanSmartSuggestionSheet` 113/120, pliki < 400). A065 QA Rafaela 2026-09-25: PL jasny 100% pion (karta, zastosowanie, odrzucenie, potwierdzenie porzucenia, zapis, dokument bez sugestii, skan 3 stron `3 / 3`), DE ciemny 1.15 + landscape (przewijanie, akcje przypięte), EN 200% + 320 dp (arkusz z klawiaturą, wszystkie akcje, karta „Review” pod treścią), usunięte animacje (odrzucenie bez animacji). Znalezione i naprawione: `ca94e36d` ciało przeglądu wyśrodkowywało się, gdy treść była niższa od okna — po odrzuceniu cała treść spadała o pół karty na klatkę (nagranie A065, krawędź tray per klatka); po poprawce górna krawędź stała (y = 320 px), dół rośnie 1082→1399 px w ~230 ms. `a989d7f4` opis opcji folderu zawija się zamiast ellipsis. Pominięte: TalkBack (decyzja Rafaela; `uiautomator dump` zablokowany przez uprawnienia), błąd renderowania PDF, nazwa ukryta przez politykę prywatności, wiele folderów (tylko `test`). Poza zakresem: arkusz sugestii w Detail ucina „Ignore suggestion” przy 320 dp/200% (osobne zadanie) |

Nie oznaczać QA jako zaliczonego bez dowodu.

## Właściciele kontraktu

Plan jest referencją wdrożeniową. Wiążący kontrakt został przeniesiony do
właścicieli (wpisy `Supersedes, 2026-09-25 (PostScan intuitive review)`):

- `BeamDocs_UI_System.md` → sekcja PostScanReview: układ, wysokość PDF,
  animacja, karta sugestii, arkusz.
- `BeamDocs_App_Flow.md` → PostScanReview: co pokazują wiersze wartości, a co
  karta propozycji; zastępuje zasadę „banner zastępuje wiersze nazwy/folderu”
  oraz „propozycja folderu widoczna w wierszu Folder”.
- `BeamDocs_Project_Memory.md` → krótka decyzja z odsyłaczem.

Kontrakt opisuje stan docelowy. Do czasu wylądowania slice'ów 1–4 kod jest
bazą implementacyjną opisaną niżej.

## Stan kodu na starcie (zweryfikowany 2026-09-25 na `4fbe21a9`)

- `postScanReviewSections` (`content/PostScanReviewFormContracts.kt`) już
  renderuje wiersze wartości bezwarunkowo, a `SmartReviewStrip` pod nimi.
  Zapisy w UI System/App Flow, że banner zastępuje wiersze nazwy i folderu, były
  nieaktualne względem kodu — wiersze nie są już ukrywane.
- `PostScanReviewFolderRow` (`components/PostScanReviewSummary.kt`) pokazuje
  `selectedFolderName ?: proposedFolderName ?: Brak folderu` — proponowany
  folder podstawia się jako wartość wybrana. Cel slice 3.
- `SmartReviewStrip` pokazuje ogólny tytuł i opis (`smart_postscan_title`,
  `smart_postscan_banner_body`), bez wartości propozycji; etykieta akcji ma
  `maxLines = 1` z ellipsis. Cel slice 3.
- Wysokość PDF: `postScanPreviewHeight` = 70% wysokości nad paskiem, minimum
  `BeamUi.Preview.postScanHeight` (252 dp), bez górnego limitu i bez zależności
  od formularza. Cel slice 1.
- Wysokość paska Save/Discard jest szacowana przez `postScanBottomBarHeight`
  (`components/PostScanSmartLayout.kt`) z `useStackedActionCta`, a nie z
  rzeczywistego pomiaru reguły `beamLabelledBarLayoutFor` w `SaveActions`.
  Tej samej wartości używają: `PostScanReviewFormColumn` (padding treści i
  wysokość PDF), `PostScanReviewSnackbarHost` (`PostScanReviewChrome.kt`) oraz
  `PostScanReviewHandoffSurface` (ekran przejściowy musi mieć ten sam układ co
  finalny). Slice 1 musi objąć wszystkich trzech konsumentów.
- Pasek akcji jest nałożony na przewijaną kolumnę (`Box` + `align(BottomCenter)`),
  kolumna rezerwuje jego wysokość paddingiem.
- Arkusz `PostScanSmartSuggestionSheet`: osobna `LazyColumn` folderów z
  `heightIn(max = BeamUi.folderSheetListMaxHeight)`, akcje Zastosuj / Odrzuć
  sugestię / globalne `R.string.cancel`. Cel slice 4.
- Licznik stron to wspólny `PdfViewerPageIndicator` w `:ui:pdf-viewer`
  (`pdf_viewer_page_indicator` = `%1$d z %2$d`). Zmiana na `1 / N` tylko jako
  opcja włączona w PostScan (slice 4).
- `:feature:postscan` ma testy JVM bez Compose UI (junit, mockito, coroutines).
  Reguły układu trzeba wyrazić jako czyste funkcje i testować je; dowód
  wizualny z urządzenia albo z androidTest w module biblioteki.

## Punkt odniesienia (QA przed zmianą)

Wymagane: nagranie obecnego ekranu na **syntetycznym** dokumencie w trzech
stanach — bez sugestii, z sugestią, z otwartym arkuszem. Materiał QA pozostaje
poza commitem.

Stan 2026-09-25: **wykonane (zrzuty, bez nagrania wideo).** A065, 1080×2412,
DE, 100% tekstu, ciemny motyw, `screencap` przy zezwoleniu na zrzuty w
aplikacji, syntetyczne dokumenty testowe Rafaela. Pliki poza repo.

| Stan | Obserwacja |
|---|---|
| Bez sugestii (import) | PDF ~1010 px, nazwa, `Kein Ordner` (kolor primary), notka importu, pasek Save/Discard; wszystko mieści się w pierwszym widoku. |
| Z sugestią | Wiersz `Ordner` pokazuje proponowane `Rechnungen` jak wybrany folder (cel slice 3). Karta sugestii ucięta pod paskiem `Dokument speichern` — widoczna tylko górna połowa (cel slice 1). Karta pokazuje ogólny tekst, nie wartość propozycji. |
| Otwarty arkusz | `Vorschlag prüfen`, pole nazwy M3 outlined (inne niż pole ekranu), proponowany folder zaznaczony z góry, `Kein Ordner`, akcje `Übernehmen` / `Vorschlag ablehnen` / `Abbrechen`. |

Uwagi dla porównania po zmianach:

- `FLAG_SECURE` czerni `screencap` PostScan, dopóki w aplikacji nie są
  dozwolone zrzuty ekranu.
- Nigdy nie wykonywać `uiautomator dump` na prawdziwej bibliotece; tylko
  syntetyczne dokumenty.
- Powtórzyć te same trzy stany na tych samych dokumentach i w tej samej
  konfiguracji; nagranie animacji dochodzi w slice 2.

## Cel i wiążące decyzje

**Efekt:** użytkownik widzi dokument, rzeczywistą nazwę i miejsce zapisu oraz
opcjonalną propozycję zmiany. Gdy formularz potrzebuje więcej przestrzeni,
dolna krawędź podglądu podnosi się, a cała strona PDF proporcjonalnie maleje.

Decyzje:

- Zmiana wysokości wynika z zawartości formularza. Nie dodawać zwijania
  podglądu sterowanego przewijaniem.
- Zachować pełną stronę w trybie dopasowania, bez cropowania, rozciągania i
  przycinania rogów.
- Zachować obecny wygląd BeamDocs: kolory, fonty, komponenty i tokeny.
  Referencja dotyczy zachowania układu.
- Zachować istniejące reguły Smart, ręczne decyzje użytkownika, zapis,
  tworzenie folderów i potwierdzenie odrzucenia dokumentu.
- Zmiany tekstów PL/DE/EN i prezentacji folderu są częścią zakresu.
- Bez zmian bazy, OCR, nawigacji, podpisów, uprawnień i zachowania Detail.

## Slice 0 — kontrakt, dokumentacja i punkt odniesienia

**Cel:** przygotować jednoznaczny punkt startowy dla implementacji.

**Prace:**

- Przeczytać `AI_LESSONS.md`, Project Memory, Development Rules, UI System,
  App Flow oraz instrukcje planowania i weryfikacji.
- Sprawdzić stan Git. Przy cudzych zmianach w plikach objętych pracą
  zastosować zasady repozytorium; nie nadpisywać ich.
- Utworzyć gałąź `codex/postscan-intuitive-review`.
- Zapisać ten plan w `docs/codex/POSTSCAN_INTUITIVE_REVIEW_PLAN.md` i dodać go
  do indeksu dokumentacji.
- Uaktualnić właścicieli kontraktów: UI System — układ i animacja; App Flow —
  sposób prezentacji wartości i propozycji; Project Memory — krótka decyzja z
  odsyłaczem.
- Jawnie zastąpić historyczną zasadę, według której banner sugestii ukrywa
  nazwę i folder.
- Zarejestrować obecny ekran na syntetycznym dokumencie: bez sugestii, z
  sugestią oraz z otwartym arkuszem. Materiał QA pozostaje poza commitem.

**Zaliczenie:** dokumenty opisują jeden zgodny wariant; gate dokumentacji
przechodzi.

**Commit:** `docs: define intuitive post-scan review contract`

## Slice 1 — rzeczywisty pomiar formularza i dolnych akcji

**Cel:** usunąć przyczynę wypychania sugestii poza pierwszy widok. Ten etap
jeszcze bez animacji.

**Główne miejsca:** `PostScanReviewFormColumn`, `PostScanSmartLayout`,
`PostScanReviewChrome`, kontrakty formularza (oraz
`PostScanReviewHandoffSurface` — patrz „Stan kodu”).

**Prace:**

- Wydzielić lokalny kontener układu PostScan, który mierzy:
  - dostępną wysokość po nagłówku i systemowych insetach,
  - rzeczywistą wysokość akcji Save/Discard wraz z ich odstępami,
  - wysokość formularza przy rzeczywistej szerokości, języku i skali czcionki.
- Zachować obecną regułę przechodzenia przycisków z dwóch kolumn do pionowego
  stosu. Nie kopiować jej do kalkulatora wysokości.
- Zastąpić szacunkowe `postScanBottomBarHeight` faktycznym pomiarem. Tę samą
  wartość przekazać do pozycjonowania snackbarów.
- Formularz obejmuje nazwę, folder, widoczną sugestię, informację o imporcie
  oraz odstępy. Pomiar nie może zależeć od aktualnie animowanej wysokości PDF.

**Reguła wysokości PDF:**

- `A` — wysokość dostępna ponad dolnymi akcjami.
- `F` — zmierzony formularz wraz z odstępami.
- Minimum: istniejące `BeamUi.Preview.postScanHeight`, obecnie **252 dp**.
- Maksimum: `max(252 dp, 70% A)`.
- Docelowy limit wysokości: `clamp(A − F, minimum, maksimum)`.
- Jeśli minimum PDF wraz z formularzem przekracza `A`, cała zawartość nad
  akcjami przewija się. Nie zmniejszać tekstu ani celów dotykowych.
- Zachować dopasowanie tacki do proporcji strony: limit wysokości nie oznacza
  obowiązkowego pustego miejsca pod poziomym dokumentem.

Dolne akcje zajmują własny obszar układu. Treść kończy się nad nimi, bez
podwójnego dolnego paddingu.

**Testy:**

- Krótki i długi formularz; brak sugestii i obecna sugestia.
- Przyciski w wierszu i stosie, również stos wymuszony szerokością niemieckiej
  etykiety.
- Mała wysokość okna, 200% tekstu, informacja o imporcie.
- Snackbar nie przykrywa przycisków.

**Zaliczenie:** na telefonie referencyjnym przy 100% tekstu główne pola i cała
karta sugestii są widoczne nad zapisem; przy niedoborze miejsca wszystko jest
osiągalne przewijaniem.

**Commit:** `fix: measure post-scan content and save actions`

## Slice 2 — płynne oddawanie miejsca przez PDF

**Cel:** uzyskać zaakceptowany efekt wizualny.

**Główne miejsca:** nowy lokalny kontener układu, `PostScanPreviewSurface` i
połączenie z istniejącym viewerem.

**Prace:**

- Animować zmianę limitu wysokości PDF przez **220 ms**, z
  `BeamMotion.easingStandard`, bez sprężyny.
- Pierwszy układ wyświetlać od razu w poprawnej wysokości; nie animować wejścia
  od zera.
- Górna krawędź obszaru PDF pozostaje nieruchoma względem zawartości. Dolna
  przesuwa się; formularz podąża za nią.
- Zachować szerokość obszaru. Cała strona skaluje się proporcjonalnie i
  pozostaje wyśrodkowana.
- Zachować tożsamość viewera, numer strony i cache bitmap. Zmiana układu nie
  otwiera dokumentu ponownie i nie inicjuje renderowania na każdą klatkę.
- Nie wymuszać wyjścia z ręcznego powiększenia. Pełna widoczność strony jest
  gwarantowana w trybie dopasowania.

**Stabilność interakcji:**

- Odroczyć zmianę wysokości, gdy pole ma fokus, klawiatura jest otwarta, trwa
  dotyk PDF, otwarty jest overlay albo użytkownik przewinął formularz poza
  początek.
- Zapamiętać najnowszą wysokość docelową; zastosować ją po ustaniu blokad. Nie
  wykonywać kolejki wcześniejszych animacji.
- Dotyk PDF obserwować bez przejmowania gestów viewera.
- Przy zmianie orientacji lub rozmiaru okna przeliczyć układ od razu, bez
  animacji.
- Przy wyłączonych animacjach systemowych zmienić wysokość natychmiast.

**Testy i QA:**

- Sugestia pojawia się, znika i zmienia długość.
- Sugestia przychodzi podczas pisania, przewijania, gestu PDF i otwartego
  arkusza.
- PDF pionowy, poziomy i wielostronicowy.
- Nagranie potwierdza brak błysków, skoków strony i oscylowania wysokości.

**Commit:** `feat: animate adaptive post-scan preview height`

## Slice 3 — oddzielenie wartości zapisu od propozycji

**Cel:** użytkownik rozumie, co zapisze bez akceptowania sugestii.

**Główne miejsca:** `PostScanReviewSummary`, `PostScanReviewContent`,
`PostScanReviewFormContracts`, `SmartReviewStrip` i prezentacja folderu.

**Prace:**

- Główne pole nazwy pokazuje aktualny draft.
- Główny wiersz folderu pokazuje wybrany folder albo „Brak folderu”. Usunąć
  podstawianie proponowanego folderu jako wartości wybranej.
- Kliknięcie głównego folderu nadal otwiera obecny picker.
- Przekazać do karty istniejące, już przefiltrowane dane sugestii. Nie
  wyprowadzać nazw ponownie z OCR ani omijać reguł prywatności.
- Karta zawiera:
  - nazwę z etykietą „Sugerowana nazwa”, maksymalnie dwa wiersze;
  - folder z etykietą „Sugerowany folder”, jeśli występuje;
  - jedną akcję „Sprawdź”, otwierającą istniejący arkusz.
- Cała karta jest jednym celem dotykowym i jednym węzłem dostępności z rolą
  przycisku. Nie tworzyć drugiego przycisku dostępności wewnątrz.
- Przy dużej czcionce akcja przechodzi pod treść; etykiety akcji nie są
  obcinane.
- Dłuższą propozycję można skrócić wizualnie w karcie; pełna wartość pozostaje
  dostępna w arkuszu i opisie dostępności.
- Dla stanów analizy lub ukrycia nazwy przez politykę prywatności zachować
  istniejący komunikat i reguły widoczności. Nie pokazywać pustych pól
  propozycji.
- Zastosowanie, odrzucenie i zamknięcie korzystają z obecnych handlerów oraz
  obecnej polityki widoczności.

**Zmiany interfejsów:** tylko wewnętrzne dane formularza/karty, przenoszące
bezpieczną propozycję nazwy i folderu. Bez nowych modeli domenowych.

**Testy:**

- Wyświetlony główny folder odpowiada `folderId` w żądaniu zapisu.
- Nierozstrzygnięta propozycja nie staje się wybranym folderem.
- Nazwa-only, folder-only, oba, explicit-no-folder, ręczna edycja.
- Zamknięcie nie jest odrzuceniem; zapis nie tworzy proponowanego folderu.
- Sugestia ukryta przez politykę nie ujawnia się w karcie ani semantyce.

**Commit:** `fix: distinguish saved values from smart proposals`

## Slice 4 — spójny i czytelny arkusz sugestii

**Cel:** uprościć wygląd oraz wyjaśnić trzy działania bez zmiany ich skutków.

**Główne miejsca:** `PostScanSmartSuggestionSheet`, komponent nazwy, centralne
zasoby PL/DE/EN.

**Prace:**

- Wyodrębnić lokalne pole nazwy używane na ekranie i w arkuszu: etykieta nad
  polem, obecny promień `BeamRadius.lg`, istniejące kolory, obrys i typografia.
- Zachować edycję wielowierszową oraz dostęp do pełnej nazwy. Klawiaturowe
  Done zamyka klawiaturę, nie zatwierdza sugestii.
- Pozostawić istniejące opcje folderów i ich reguły zaznaczenia.
- Uporządkować akcje:
  1. pełny primary „Zastosuj”;
  2. outlined „Odrzuć sugestię”;
  3. neutralny tekstowy „Zamknij”.
- Dodać krótkie objaśnienie: „Zamknięcie pozostawia sugestię do sprawdzenia.”
  Zlokalizować w PL/DE/EN.
- Zastosować osobny klucz dla zamknięcia tego arkusza; nie zmieniać globalnego
  „Anuluj”.
- Nagłówek, pole nazwy, foldery i działania tworzą jeden przewijany obszar.
  Zastąpić osobną przewijaną listę folderów elementami tej samej listy.
- Akcje mają minimum 48 dp i mogą rosnąć wraz z tekstem. Brak ellipsis na
  etykietach działań.
- Zachować wspólny `BeamBottomSheet` i jego powierzchnię; bez lokalnego nowego
  koloru.
- Licznik PDF prezentować jako `1 / N`, z pełnym opisem TalkBack. Jeśli
  współdzielony viewer wymaga zmiany, dodać opcję z dotychczasowym domyślnym
  zachowaniem i włączyć ją wyłącznie w PostScan.

**Zaliczenie:** arkusz obsługiwalny przy 200% tekstu i klawiaturze; wszystkie
foldery i trzy akcje osiągalne, główne pole i pole arkusza wyglądają spójnie.

**Commit:** `style: unify post-scan suggestion review`

## Slice 5 — pełna weryfikacja i zamknięcie

**Cel:** potwierdzić efekt na rzeczywistym Compose, a nie tylko przez
kompilację.

**Macierz QA:**

- PL/DE/EN; jasny i ciemny motyw.
- 100%, 150%, 200% tekstu.
- Telefon referencyjny, wąskie okno i landscape.
- Bez sugestii, analizowanie, propozycja nazwy/folderu/obu, nazwa chroniona
  polityką.
- Długie nazwy, wiele folderów, klawiatura.
- Import i skan, dokument jednostronicowy i wielostronicowy.
- Zastosowanie, odrzucenie, zamknięcie, zapis bez rozpatrzenia, potwierdzenie
  porzucenia.
- TalkBack, ograniczony ruch, błąd renderowania PDF.

**Weryfikacja techniczna:**

- Po każdym slice z kodem uruchomić pełny gate:
  `powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin`
- Po zmianach uruchomić `git diff --check`.
- Rozszerzyć istniejące testy układu, prezentacji i save request; nie
  duplikować logiki produkcyjnej w testach.
- Sprawdzić granice modułów i limity: plik Compose 400 linii, composable 120
  linii, do 8 parametrów. Potrzebne wydzielenia wykonać w slice, który dotyka
  komponentu.
- Porównać zrzuty przed/po w tych samych stanach i obejrzeć nagranie animacji.
- Aktualizować status każdego slice w planie. Nie oznaczać QA jako zaliczonego
  bez dowodu.

**Warunek końcowy:** rzeczywiste wartości zapisu są jednoznaczne, sugestia jest
łatwa do zauważenia, PDF płynnie oddaje jej przestrzeń, a żaden stan nie
odbiera dostępu do formularza lub zapisu.

Każdy zakończony slice jest osobnym commitem. Materiały QA i dokumenty
użytkownika nie trafiają do repozytorium. Na końcu przedstawić wyniki,
pominięte sprawdzenia i propozycję PR; nie scalać samodzielnie do `main`.
