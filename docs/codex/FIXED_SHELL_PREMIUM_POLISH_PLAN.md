# BeamDocs: stałe paski i dopracowanie listy dokumentów

**Closed — not part of the default read path.** Stages 0-6 done 2026-09-24; open items in section 17. Current rules live in the owner documents (`docs/README.md`).

Data: 2026-09-24. Plan do przekazania innej AI.
Baseline analizy: `main`, commit `b51ede37`; drzewo robocze było czyste.
Status: etapy 0-6 wykonane 2026-09-24 (sekcje 10-17); otwarte pozycje w sekcji 17.

## 1. Cel i zakres decyzji

Rafael porównał Start BeamDocs w jasnym i ciemnym motywie z Lumą.
Docelowo ekran ma stabilną ramę: stały górny pasek, stałą dolną nawigację
i przewijaną zawartość między nimi. Bez gradientów wygaszających listę,
bez dokumentów przechodzących pod górnymi akcjami lub dolnymi zakładkami.
Efekt premium ma wynikać z hierarchii, proporcji i spokojnej kompozycji.

Uzgodniony pierwszy zakres:
- stały nagłówek Start z obecnym wordmarkiem, importem i wyszukiwaniem;
- dolna nawigacja na pełnej szerokości, bez zewnętrznej pływającej kapsuły;
- wszystkie cztery etykiety: Start, Foldery, Ulubione, Ustawienia;
- tonalne zaznaczenie tylko pod ikoną aktywnej zakładki; aktywny tekst i ikona
  korzystają z istniejącego koloru akcji/wyboru;
- osobna akcja Skanuj, nigdy piąta zakładka;
- najpierw zachowanie obecnych kart, tytułów, miniatur i metadanych.

Drugi zakres to porównanie wizualne: lżejsze karty, wariant bez kart,
rytm grup dat i subtelniejsze powierzchnie light/dark. Lista bez kart NIE
została wybrana jako ostateczne rozwiązanie. Przygotować porównanie i dopiero
po wyborze Rafaela wdrożyć jeden wariant we wspólnym komponencie.

Ten dokument jest planem wykonania, nie informacją o wdrożonym zachowaniu.
Przed pierwszym kodem promować uzgodniony cel stałych pasków do dokumentów
właścicielskich z datą i jawnym `supersedes`. Nie traktować historycznych
reguł pływającego shellu jako powodu do przywrócenia gradientów.

## 2. Kontekst obowiązkowy dla wykonawcy

Przeczytać AGENTS.md, AI_LESSONS.md, BeamDocs_Project_Memory.md,
BeamDocs_Development_Rules.md, BeamDocs_UI_System.md i odpowiednie sekcje
BeamDocs_App_Flow.md. Dalej: docs/codex/ANALYSIS_AND_PLANNING.md,
COMMANDS.md, ACCEPTANCE_CRITERIA.md i REVIEW_CHECKLIST.md.
Zastosować android-ui-ux-pro; przy opracowaniu wariantów zastosować właściwy
skill projektowy zgodnie z AGENTS.md. Ten plan nie zastępuje tych reguł.

Ważne zastępowane kontrakty:
- UI System: dolny fade z 2026-09-15/18 i górny fade z 2026-09-23;
- UI System: pływająca kapsuła nawigacji i zaznaczenie całej zakładki;
- App Flow: przewijanie nagłówka Start i osobna przypięta kapsuła akcji.
Zachować ostatnią poprawę czytelności kart z 2026-09-23: tytuł 16/22 sp,
metadane 13/18 sp, statusy 12/16 sp, miniatura 64 dp, neutralne Bez folderu.
Nie zmniejszać tekstu w celu odzyskania miejsca.

## 3. Mapa istniejącej implementacji

Ścieżki poniżej są względem katalogu repozytorium.

| Obszar | Pliki i odpowiedzialność |
| --- | --- |
| Host aplikacji | `app/src/main/java/com/rafaelpaula/beamdocs/navigation/AppShellSurface.kt`: Scaffold, bottomBar, shellPadding, host snackbarów, istniejące blokady |
| Obszar treści | `app/src/main/java/com/rafaelpaula/beamdocs/navigation/AppDestinations.kt`: `TopLevelDestination`, `UnderBottomShellDestination`; drugi ignoruje dolny padding jako granicę viewportu i rysuje fade |
| Konsumenci hosta | `DocumentListDestinations.kt`, `ShellDestinations.kt` w tym samym pakiecie; wyszukać wszystkich wywołujących przed zmianą |
| Stabilny dolny slot | `BottomShellSlot.kt`: pomiar nawigacji i bulk actions, zamiana warstw bez skoku wysokości, accessibility i insets |
| Nawigacja i Scan | `AppShellComponents.kt`: `BeamDocsBottomNavigation`, `BottomNavPill`, `BeamDocsBottomNavigationItem`, akcja skanowania i menu importu |
| Widoczność | `BottomShellState.kt` oraz istniejące polityki `shouldShowEmbeddedScanAction` i `shouldEnableEmbeddedScanAction` |
| Dolny fade | `BottomShellEdgeFade.kt` w pakiecie navigation |
| Start | `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/home/HomeDashboardSurfaces.kt`: obecnie LazyColumn i nakładana kapsuła w Box |
| Nagłówek Start | `HomeTopBar.kt`, `HomeScrollActionPill.kt`, `HomeTopEdgeFade.kt`, `HomeDashboardListItems.kt` w powyższym katalogu |
| Lista i odstępy | `RecentDocumentsSection.kt`, `HomeDashboardContent.kt`, `HomeDashboardBinding.kt` |
| Wspólne karty | podkatalog `home/card/`: `HomeDocumentCard.kt`, `DocumentCardThumbnail.kt`, `DocumentCardMeta.kt`, `DocumentCardStatuses.kt`, `DocumentCardBinding.kt` |
| Adaptacja nawigacji | `core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/layout/LabelledBarLayout.kt` |
| Tokeny | `core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/BeamUi.kt`; właścicieli palety, powierzchni i `PremiumContentCard` odnaleźć przez rg |

Zweryfikowane: HomeTopBar obecnie rezerwuje niewidoczne miejsce na akcje;
rzeczywiste akcje rysuje HomeScrollActionPill. Nagłówek należy do LazyColumn.
BottomShellSlot mierzy obie warstwy i zachowuje większą wysokość. Nie zastępować
tego prostym warunkowym renderingiem, który powoduje skoki listy.

Lista plików jest mapą właścicieli, nie poleceniem edycji każdego z nich.
Przed edycją sprawdzić rozmiary. AppShellComponents zawiera wiele obowiązków;
jeśli przekracza limity, najpierw wyodrębnić spójne komponenty, bez kopiowania
polityk widoczności lub obsługi importu. Limity są w Development Rules.
Ekstrakcję z AppShellComponents wykonywać tylko dla spełnienia tych limitów
lub czytelności scoped diffu; nie dodawać refaktoru niezwiązanego z tym etapem.

## 4. Docelowy kontrakt układu

### Góra Start

- Jedna instancja nagłówka poza LazyColumn, w normalnym layoucie.
- Nieprzezroczyste tło istniejącego tokenu; brak gradientu, rozmycia i animacji
  chowania nagłówka przy scrollu. Wordmark i akcje pozostają nieruchome.
- Nagłówek obsługuje także aktualny stan zaznaczenia: licznik i wyczyszczenie.
- Tylko podsumowanie przypomnień, nagłówek ostatnich dokumentów, daty i dokumenty
  należą do przewijanej zawartości. Podsumowanie nie staje się drugim toolbar-em.
- Usunąć placeholder akcji i overlay, jeśli nie mają innych konsumentów.
- Zachować pełnoekranowe wyszukiwanie oraz jego zasięg, stan i Back.
- Pusty Start zachowuje własne CTA i dotychczasową politykę akcji nagłówka;
  nie dodawać tam automatycznie drugiego Skanuj lub importu.

### Dół: proponowany konkretny układ do pierwszego wdrożenia

- Jedna stała, pełnoszeroka nieprzezroczysta strefa shellu: obecny wiersz
  Skanuj wyrównany do prawej, pod nim cztery zakładki, dalej inset systemowy.
- Zachować aktualne tokeny wymiarów akcji i odstępów jako punkt startowy.
  Nie robić ogromnego nowego docka ani centralnego piątego przycisku.
- Tło wiersza Skanuj i nawigacji tworzy jedną spokojną powierzchnię; bez
  zewnętrznego kapsułowego obrysu i bez cienia całego dolnego kontenera.
- Skanuj nie zasłania dokumentów: viewport kończy się nad CAŁYM zmierzonym
  slotem. To świadomy pierwszy wariant, którego koszt wysokości ocenić w QA.
- Zachować obecną rezerwę slotu Skanuj tam, gdzie akcja jest ukryta (Ustawienia,
  pierwszy pusty Start), żeby nie zmieniać istniejącego kontraktu wysokości tabów.
  Ewentualne usunięcie pustej rezerwy to osobna decyzja po porównaniu.
- Zaznaczenie mieści się wokół ikony. Etykieta jest poza kolorowym kontenerem;
  cała zakładka nadal ma jeden obszar dotyku >=48 dp, Role.Tab i selected.
- W dostępnej semantics tree widocznej zwykłej nawigacji są dokładnie cztery
  Role.Tab i dokładnie jedna zaznaczona zakładka, także na listach zagnieżdżonych
  z wybranym origin. Skanuj ma Role.Button i znajduje się poza kolekcją tabów.
  Gdy zwykły shell jest ukryty (selection/search/fullscreen), jego taby nie są
  dostępne; nie wymagać wtedy jednej zaznaczonej zakładki ani obecności Skanuj.
- Zachować adaptację SingleRow/TwoRows/RowPerItem. Każdy wariant ma wszystkie
  etykiety; w RowPerItem wskaźnik nadal obejmuje ikonę, nie pełny wiersz.
- Nie wymieniać mechanicznie custom nav na Material NavigationBar, jeśli
  spowoduje to utratę fallbacków dużego tekstu lub polityki shellu.
- W trybie zaznaczania ten sam stabilny slot pokazuje istniejące bulk actions;
  niewidoczne kontrolki nie przejmują dotyku ani fokusu.
  Ukryta warstwa Scan/nav nie może mieć aktywnych clickable/long-click akcji,
  przyjmować fokusu ani być widoczna dla TalkBack. Sama alpha=0 nie wystarcza.
  Pomiar nieaktywnej warstwy dla stabilnego slotu pozostaje dozwolony, ale
  nie może udostępniać jej kontrolek. Sprawdzić semantics i rzeczywisty hit test,
  także podczas przejścia; niewidoczne akcje nie mogą wywołać callbacków.

### Insets i zakres globalny

- Jeden właściciel dolnego clearance: wysokość zmierzonego shellu z insetem.
  Nie dodawać jej drugi raz w paddingu listy po zmniejszeniu viewportu.
- Przed implementacją zapisać wybraną strategię Scaffold/insets: kto stosuje
  shellPadding, kto konsumuje insets, jak mierzy się slot i jakie lokalne
  odstępy pozostają. Dokładnie jeden mechanizm odsuwa content od shellu.
  W tym planie bounds viewportu kończą się nad zmierzonym slotem; zabronione
  jest dodatkowe dodanie jego wysokości do LazyColumn.contentPadding.
- Pozycja snackbara wynika z rzeczywistych zmierzonych bounds aktualnej
  warstwy shellu lub bulk actions, z poprawnym uwzględnieniem insets, nie
  ze stałej wysokości zakładanej dla normalnej nawigacji. Odróżnić ten pomiar
  od stabilnej rezerwy viewportu (maksimum obu warstw). Przy crossfade snackbar
  nie zasłania żadnej nadal widocznej warstwy; po ukryciu shellu nie zachowuje
  nieaktualnego odsunięcia. Sprawdzić też search/IME.
- Docelowo treść konsumentów wspólnego shellu kończy się nad nim, a fade znika.
  Obsłużyć wszystkie wywołania UnderBottomShellDestination razem; ewentualną
  zmianę nazwy helpera przeprowadzić atomowo we wszystkich konsumentach.
- Oddzielić niewielki oddech końca listy od rezerwy miejsca na shell.
- Pozostałe ekrany zachowują własne nagłówki. Nie narzucać logo Start Folderom
  lub Ustawieniom. Zmiana ich dołu wynika wyłącznie ze wspólnego shellu.
- Detail, PostScan, podpisywanie i inne fullscreen flows nie dostają nowego paska.
- Pełnoekranowy search nadal ukrywa zwykły shell; zaznaczenie wyników nadal
  korzysta ze swojej obecnej obsługi bulk actions. Bez pustego slotu po ukryciu.
- Nie zmieniać status/navigation bar icon contrast, IME i edge-to-edge na ślepo:
  ustalić obecnego właściciela insets i zweryfikować brak podwójnych marginesów.

## 5. Etapy i punkty odbioru

### Etap 0 — baseline i kontrakt

1. Sprawdzić git status, aktualny commit i różnice względem baseline planu.
2. Utworzyć roboczą gałąź codex; nie mieszać zmian użytkownika w tych samych plikach.
3. Utrwalić syntetyczne dane: 0, 1 i wiele dokumentów, długie PL/DE nazwy,
   podpisana kopia, ulubiony, termin dzisiaj i zaległy, folder i Bez folderu.
4. Zrobić lokalne screenshoty przed zmianą przy tych samych rozmiarach,
   font scale i pozycjach scrollu co późniejsze porównania. Nie commitować obrazów
   prywatnych dokumentów ani kopiować danych z WhatsApp do fixture'ów.
5. Dopisać datowane decyzje do UI System, Project Memory i odpowiedniego
   fragmentu App Flow; jasno odróżnić target od wdrożonego baseline.
6. Zapisać w planie strategię Scaffold/insets z sekcji 4, przed pierwszą zmianą
   layoutu: właściciela pomiaru, ograniczenia bounds, konsumpcji insets oraz
   pozycjonowania snackbara. Wskazać usuwany legacy padding u konsumentów.

Odbiór: znani konsumenci shellu, tabela stanów, baseline obrazów i jednoznaczne
reguły supersedes. Weryfikacja dokumentacji: gate docs.

### Etap 1 — stały nagłówek Start

Pliki: HomeDashboardSurfaces, HomeDashboardListItems, HomeTopBar oraz helpery
HomeScrollActionPill/HomeTopEdgeFade i ich bezpośrednie testy.

Przenieść header poza listę, osadzić prawdziwe akcje w headerze, usunąć górny
fade i duplikaty. Zachować LazyListState i stabilne klucze dokumentów; usunięcie
elementu header zmienia indeksy, więc sprawdzić restoration i powrót z Detail.
Test powrotu identyfikuje ten sam dokument po stabilnym kluczu/ID i jego offset
względem początku viewportu listy, przy niezmienionym zbiorze danych. Samo
porównanie firstVisibleItemIndex jest niewystarczające. Sprawdzić Back z Detail,
zamknięcie search oraz odtworzenie stanu; osobno przypadek, gdy kotwica została
usunięta, bez wymagania odtworzenia nieistniejącego dokumentu.
Nie zmieniać kart, dolnego shellu ani semantyki przypomnień.

Odbiór: logo i akcje nieruchome na początku/środku/końcu listy; żaden tytuł
nie przechodzi pod nimi; selection header i search działają; brak skoku po Back.
Testy: HomeDashboardContentTest, nowy test instrumentalny granic header/lista;
HomeTopEdgeFadeTest usunąć dopiero wraz z martwą implementacją.
Pełny gate kotlin i porównanie screenshotów; osobny commit.

### Etap 2 — stały dół i wskaźnik aktywnej zakładki

Pliki: AppShellComponents, BottomShellSlot, AppDestinations, konsumenci hosta,
BottomShellEdgeFade; AppShellSurface tylko jeśli konieczna zmiana integracji.
Tokeny core:ui wyłącznie przy rzeczywistej potrzebie; polityki tras bez zmian.

W jednym spójnym etapie: pełnoszeroka powierzchnia, mały wskaźnik pod ikoną,
Scan we własnym wierszu, ograniczony viewport, usunięcie dolnego fade,
usunięcie podwójnego clearance. To zależne zmiany, nie zostawiać stanu
pośredniego z listą nadal pod nowym nieprzezroczystym panelem.

Odbiór: pierwszy i ostatni dokument w pełni dostępne; stała geometria zakładek;
brak skoku listy przy zaznaczaniu; brak przenikania treści i gradientu; menu
importu zakotwiczone przy Scan; snackbar nad kontrolkami; brak shellu w Detail.
Zweryfikować także Foldery, Ulubione, listy zagnieżdżone, Ustawienia i Reminders.

Testy istniejące do aktualizacji: BottomNavigationInstrumentedTest,
BottomShellSlotInstrumentedTest, BottomNavPillShapeTest,
BottomShellEdgeFadeTest, BottomShellEdgeFadeInstrumentedTest.
Testy starej geometrii zastąpić testami nowego kontraktu, nie tylko usunąć.
Nowe asercje: viewport.bottom <= shell.top, niezmienny slot przy selection,
komplet etykiet i poprawny selected w fallbackach, brak podwójnego insetu.
Dodać asercje kontraktu semantics z sekcji 4: cztery taby/jeden selected tylko
dla widocznej zwykłej nawigacji, Skanuj jako osobny button, brak dostępnych
akcji/fokusu ukrytej warstwy. Sprawdzić snackbar przy różnych zmierzonych
wysokościach nav i bulk actions, także w trakcie ich zamiany.
Pełny gate kotlin oraz runtime QA; osobny commit.

### Etap 3 — odbiór pierwszego zakresu

Porównać ten sam zestaw danych i pozycje scrollu przed/po, light i dark.
Pokazać Rafaelowi Start oraz regresyjne screeny pozostałych tabów.
Obowiązkowo pokazać koszt wysokości wiersza Scan na niskim ekranie.
Nie maskować problemu mniejszym fontem lub usunięciem etykiet.
Zamknąć naprawy geometrii i dostępności przed zmianami kart.

Przy 200% font scale raportować dla każdej badanej konfiguracji: rozmiar okna,
density, język, wysokość headeru, shellu (z rozbiciem na Scan, zakładki i inset),
pozostałego viewportu oraz wysokość reprezentatywnego wiersza dokumentu.
Zapisać px i dp, zaznaczyć, czy pomiar headeru zawiera status-bar inset, i nie
liczyć żadnego insetu dwukrotnie. Dołączyć screenshot z tego samego pomiaru.

Punkt decyzyjny: jeśli pozostały viewport jest zbyt niski do wygodnego przeglądania
lub obsługi dokumentu (np. nie mieści pełnego reprezentatywnego wiersza wraz
z metadanymi), przedstawić Rafaelowi pomiary i warianty układu z ich kosztami.
To sygnał do decyzji, nie arbitralny uniwersalny limit dp. Nie zmniejszać fontu,
celów dotyku ani liczby etykiet i nie kompresować samodzielnie UI. Nie zmieniać
bez tej decyzji rezerwy Scan lub fallbacków. Wariant geometrii wymagający
decyzji pozostaje otwarty; można kontynuować niezależne testy i naprawy.

Odbiór: użytkownik może ocenić sam efekt stałych pasków; nie twierdzić, że
premium zostało dowiedzione samym buildem. Brak device QA jawnie oznaczyć.

### Etap 4 — porównanie wyglądu listy (decyzja projektowa)

Przygotować dwa porównywalne warianty na tym samym nowym shellu:
A. obecna struktura kart, bez resting shadow, subtelniejsze powierzchnie;
B. wiersze na wspólnym tle, delikatny separator od początku kolumny tekstu.

W obu zachować tytuły, miniatury 64 dp, metadane, overflow, badge terminów,
signed copy, favorite marker i rozpoznawalne zaznaczenie. Ograniczyć odstępy
grup dat za pomocą istniejącej skali; nie zmieniać grupowania i sortowania.
Bez nowej palety, globalnego przyciemniania PDF lub automatycznego cropu.
Pokazać obydwa motywy, długie tytuły i 200% tekst, nie tylko atrakcyjny happy path.

Odbiór: wybór A/B przez Rafaela przed zmianą produkcyjnej prezentacji kart.
Nie zostawiać produkcyjnego przełącznika wariantów, debug menu ani kopii
komponentów tylko dla eksperymentu. Mockup nie jest dowodem poprawności Compose.

### Etap 5 — wdrożenie wybranego wariantu i finalne QA

Zmienić wspólnego właściciela zapisanych dokumentów, nie robić osobnych kart
tylko dla Start. Wyszukać konsumentów PremiumContentCard, zanim zmiana jego
powierzchni wpłynie na elementy inne niż dokumenty; preferować scoped tokeny.
Sprawdzić listy Folderów, Ulubionych, search i Reminders z ich różnymi statusami.
W razie B zachować klik/long-press, ripple, menu, selected i hit targety.
Zaktualizować dokumentację wybranego wariantu, testy geometrii i granic.

Weryfikacja: DocumentCardLargeTextInstrumentedTest,
DocumentCardTitleWrapInstrumentedTest, DocumentCardMarkersInstrumentedTest,
DocumentCardReminderMenuInstrumentedTest oraz odpowiednie testy unit kart.
Pełny gate kotlin, lint i macierz QA poniżej. Osobny commit po weryfikacji.

## 6. Macierz QA i komendy

Sprawdzić light/dark; PL/DE/EN; font scale 100/150/200%; wąski telefon,
telefon z baseline oraz krótki viewport/landscape. Display density jest
osobną zmienną; nie wyciągać dp i font scale z rozmiaru JPEG.

| Grupa | Obowiązkowe przypadki |
| --- | --- |
| Start | 0/1/wiele, góra/środek/dół listy, długie nazwy, statusy |
| Nawigacja | cztery taby, ponowne tapnięcie Folderów, nested list i Back, zachowany wybór i scroll |
| Zaznaczenie | long-press, zmiana liczby, clear, bulk sheet i Back, brak skoków i niewidzialnych hit targetów |
| Search | otwarcie, wpisywanie/IME, brak wyników, selection wyników, zamknięcie i powrót do scrollu |
| Scan/import | tap Scan uruchamia raz, long-press otwiera menu, import dopiero po wyborze, anulowanie/powrót, stan disabled |
| Nakładki | overflow dokumentu i scrim, snackbar, powrót z Detail, reduced motion |
| Insets | gesty i nawigacja 3-przyciskowa, ostatni wiersz, klawiatura, brak podwójnego paddingu |
| Dostępność | TalkBack: jedna instancja akcji, etykiety, selected, kolejność fokusowania, cele >=48 dp |

Każdy ukończony etap z kodem Android:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
git diff --check
```

Finalnie również:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode ui
```

Same :app:compileDebugKotlin ani tryb ui nie zastępują pełnego gate kotlin.
Gate kompiluje androidTest, ale ich NIE uruchamia. Na dostępnym urządzeniu
uruchomić wybrane testy instrumentalne, np. (dostosować listę istniejących klas):

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.rafaelpaula.beamdocs.navigation.BottomNavigationInstrumentedTest,com.rafaelpaula.beamdocs.navigation.BottomShellSlotInstrumentedTest" --console=plain
.\gradlew.bat :feature:document:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.rafaelpaula.beamdocs.documents.ui.list.DocumentCardLargeTextInstrumentedTest,com.rafaelpaula.beamdocs.documents.ui.list.DocumentCardTitleWrapInstrumentedTest" --console=plain
```

Używać urządzenia testowego i syntetycznych dokumentów; bez resetowania danych
użytkownika. QA obrazy pozostają poza commitem. Jeśli urządzenie lub gate są
niedostępne, podać dokładny brak i nie oznaczać runtime QA jako zaliczonego.

## 7. Granice i ryzyka

Nie zmieniać tras, zapytań, modeli/DB, OCR, Smart Naming/Organization,
terminów i powiadomień, billing/Pro, App Lock, podpisów, backup/restore,
semantyki scan/import/save ani destrukcyjnych potwierdzeń. Nie dodawać SDK.
Nie zmieniać localization keys i nazw zakładek. Zmieniany jest layout shellu,
nie reguły nawigacji. Prywatne tytuły i obrazy nie trafiają do testów ani logów.

Główne ryzyka: podwójny dolny padding; za niski viewport przy 200%; skok
po usunięciu header item; ukryte warstwy blokujące dotyk; regresja search/IME;
globalna zmiana palety przypadkiem dotykająca innych komponentów.
Każde ma jawny przypadek QA powyżej. Nie dodawać drugiej polityki shellu.
Po usunięciu fade wyszukać wszystkie użycia jego helperów i tokenów, także
testy core:ui. Usuwać wyłącznie osierocone elementy, nie wspólny gradient
używany w innych zaakceptowanych komponentach.

Rollback przez revert commitów danego etapu; dla zależnych etapów w odwrotnej
kolejności. Brak migracji danych. Nie resetować lub nadpisywać pracy użytkownika.
Commity małe, jawne ścieżki w staging, kontrola diff --cached --stat.
Zaproponować PR; nie merge'ować do main bez polecenia.

## 8. Status i raport wykonawcy

- [x] 0: baseline, konsumenci i kontrakt właścicielski (2026-09-24, sekcja 10)
- [x] 1: stały nagłówek Start (2026-09-24, sekcja 11)
- [x] 2: stały dolny shell i wskaźnik zakładki (2026-09-24, sekcja 12; QA urządzenia zaliczone)
- [x] 3: odbiór z zachowaniem dotychczasowych kart (2026-09-24, sekcja 13)
- [x] 4: porównanie A/B i wybór Rafaela (2026-09-24, sekcja 14: wariant B)
- [x] 5: wybrana prezentacja wspólnej listy i końcowe QA (2026-09-24, sekcja 15; QA urządzenia zaliczone)
- [x] 6: zakładki jako NavigationRail w szerokim, niskim oknie (2026-09-24, sekcja 17; QA urządzenia zaliczone)

Przy każdym etapie dopisać commit, wykonane komendy, wyniki, ścieżkę do
lokalnych materiałów QA i niezweryfikowane przypadki. Raport końcowy ma
oddzielać: zaimplementowane, zweryfikowane na urządzeniu, oczekujące na decyzję.
Etap 0 musi zawierać zapis strategii Scaffold/insets, a etap 3 tabelę pomiarów
przy 200% i wynik punktu decyzyjnego dotyczącego dostępnej wysokości.
Nie raportować pełnego zakończenia po samym etapie 2.

## 9. Wiadomość do wklejenia innej AI

Przeczytaj `docs/codex/FIXED_SHELL_PREMIUM_POLISH_PLAN.md` i obowiązujące
AGENTS.md. Wykonaj etapy 0–3: stały nagłówek Start, pełnoszeroki dolny shell,
brak gradientów na granicach listy, wskaźnik tylko pod ikoną, osobne Skanuj.
Zachowaj obecne karty i wszystkie reguły działania aplikacji. Nie kopiuj
polityk nawigacji lub importu. Następnie przygotuj porównanie A/B z etapu 4;
nie wybieraj samodzielnie listy bez kart. Każdy etap zweryfikuj pełnym gate
kotlin i właściwym QA, commituj osobno, aktualizuj status planu. Braków
weryfikacji nie ukrywaj. Nie merge'uj samodzielnie do main.

## 10. Wynik etapu 0 (2026-09-24)

Gałąź `codex/fixed-shell` od `231b3cf8` (plan na `b51ede37`); drzewo czyste,
`origin/main` bez nowych commitów względem baseline. Zmiany wyłącznie w
dokumentacji; kodu nie dotykano.

### Dane i baseline obrazów

Rafael zdecydował (2026-09-24): baseline na A065 z jego obecną biblioteką
testową zamiast emulatora. Debug nie ma `applicationIdSuffix`, więc osobny
syntetyczny zestaw na tym telefonie wymieszałby się z jego danymi.
Build: `:app:installDebug` z `231b3cf8` (kod = `b51ede37`), dane zachowane.
Urządzenie: 1080x2412 px, 420 dpi (2,625 px/dp), język DE, nawigacja gestami.

Pokrycie tej biblioteki: 8 dokumentów, na Starcie 6 w 4 grupach dat; przypomnienie
na dziś, podpisana kopia, 2 ulubione, folder `Rechnungen` i `Unsortiert`, długie
niemieckie tytuły łamane na 2 wiersze (3 przy 200%). Brakuje: termin zaległy,
długie nazwy PL, stan 0 i 1 dokumentu. Stan pusty pokrywa
`HomeEmptyStateInstrumentedTest`; zaległy termin i PL trzeba dograć przed
etapem 3 albo jawnie oznaczyć jako niezweryfikowane. Lista mieści się w
niecałych dwóch ekranach, więc „środek” i „dół” przy 100% to ta sama pozycja.

Obrazy lokalnie w `qa-fixed-shell/baseline/` (ignorowane przez `/qa*`, poza
commitem). Nazwy: `<ekran>-<pozycja>-<motyw>-fs<skala>.png`:
- dark fs100: start top/mid/bottom/return, folders, favorites, settings,
  settings-bottom;
- light fs100: start top/bottom, start-selection-bottom, folders, favorites,
  settings, settings-bottom;
- light fs200: start top/bottom, folders, settings.

Powtórzenie pozycji: start = 10x swipe w dół; mid/bottom = kolejne
`input swipe 540 1800 540 700 600`. Motyw zmieniany w aplikacji
(Einstellungen → Design), nie przez `cmd uimode`; po zrzutach przywrócono
„Dunkel” i `font_scale 1.0`.

Przybliżone wymiary shellu odczytane ze zrzutów (±5 px, nie pomiar bounds;
dokładną tabelę daje etap 3): fs100 - górna krawędź Skanuj ~2049 px, kapsuły
nawigacji ~2210 px, cały shell od Skanuj do dołu okna ~363 px ≈ 138 dp;
fs200 (TwoRows) - Skanuj ~1832 px, shell ~580 px ≈ 221 dp. Dziś ta wysokość
nie zabiera viewportu, bo lista przewija się pod shellem; po etapie 2 zabierze.

Obserwacje baseline istotne dla etapów 1-2:
- Zaznaczenie po przewinięciu (`start-selection-bottom-light-fs100`): licznik i
  „wyczyść” są w nagłówku będącym elementem listy, więc po przewinięciu nie są
  widoczne. Etap 1 to naprawia z definicji (stały nagłówek).
- Przy 200% Skanuj zasłania status „Signierte Kopie” karty na górze listy
  (`start-top-light-fs200`), a karty przechodzą pod dwurzędową nawigacją.
- Pigułka Import/Szukaj wisi nad przewiniętymi kartami, a fade ich nie zasłania
  w całości (`start-bottom-dark-fs100`).

### Konsumenci wspólnego shellu

| Trasa | Host dziś | Dolny odstęp treści dziś |
| --- | --- | --- |
| `DOCUMENTS` (Start) | `UnderBottomShellDestination` | `topLevelContentBottomPadding(h)` przez `DocumentsRouteChrome.bottomShellHeight`; pusty Start: `HomeEmptyDashboard` `layout.bottomContentPadding` |
| `DOCUMENT_LIST` (zagnieżdżona) | `UnderBottomShellDestination` | jak wyżej (`DocumentsScreen`, 2 miejsca) |
| `FOLDERS` | `UnderBottomShellDestination` | jak wyżej (`FoldersRootContent`, `FolderHubContent`, `FolderHubSearchResults`) |
| `FAVORITES` | `UnderBottomShellDestination` | jak wyżej (`FavoritesRootContent`) |
| `SETTINGS` | `UnderBottomShellDestination` (`ShellDestinations.kt`) | `SettingsScreen` `topLevelContentBottomPadding(bottomShellHeight)` |
| `DOCUMENT_REMINDERS` | `TopLevelDestination` (pełny `padding(shellPadding)`) | własny, bez fade |

Detail, PostScan, podpisywanie, Welcome, Paywall i ekrany podrzędne Ustawień
to `TaskFullscreen`: slot nie jest renderowany (chyba że trwa selection chrome),
Detail ma własny host snackbarów (`shellRendersSnackbarHost`).

### Stan shellu (tabela stanów)

| Stan | `renderBottomShellSlot` | Warstwa żywa | Rezerwa slotu dziś |
| --- | --- | --- | --- |
| Top-level / nested, zwykły | tak | nawigacja + Skanuj | max(nav, bulk) |
| Selection | tak | bulk actions | max(nav, bulk), bez skoku |
| Pełnoekranowy search | tak | żadna (obie niewidoczne) | nadal max(nav, bulk) - pusty slot |
| Ustawienia / pierwszy pusty Start | tak | nawigacja, Skanuj ukryte, jego miejsce zarezerwowane | max(nav, bulk) |
| Przejście do/z Detail na trasie listy | tak, `bottomShellSlotEnabled=false` | żadna, semantics wyczyszczone | max(nav, bulk) pod Detail |
| TaskFullscreen | nie (poza selection chrome) | - | 0 |
| App Lock / Loading | tak, wyłączony | żadna | max(nav, bulk) |

### Strategia Scaffold/insets (obowiązuje etapy 1-2)

Dziś:
- Zewnętrzny `Scaffold` w `AppShellSurface` ma `contentWindowInsets = 0`.
  `bottomBar` = `BottomShellSlot`, który sam stosuje `navigationBarsPadding()`
  i mierzy max obu warstw. `shellPadding.bottom` = ta wysokość z insetem.
- `UnderBottomShellDestination` stosuje start/top/end, pomija bottom (treść
  sięga krawędzi okna), `consumeWindowInsets(shellPadding)` i rysuje dolny fade;
  wysokość idzie do treści, która dodaje `height + 24 dp` do `contentPadding`.
- Status bar: Foldery/Ulubione/Ustawienia i search - `statusBarsPadding()` w
  własnym nagłówku; Start - wewnętrzny `Scaffold` `DocumentsScreen` (pusty
  `topBar`, domyślne `contentWindowInsets`), więc padding górny = status bar.
- Snackbar: host w slocie `snackbarHost` zewnętrznego Scaffolda; Material
  kładzie go nad wysokością `bottomBar`, czyli nad stabilną rezerwą (max obu
  warstw), nie nad żywą warstwą. Search ma `imePadding()` w overlayu.

Cel:
1. **Jeden właściciel dolnej granicy:** zmierzona wysokość slotu z insetem
   (`shellPadding.bottom`). Wszyscy konsumenci z tabeli dostają pełny
   `padding(shellPadding)` + `consumeWindowInsets(shellPadding)` - bounds
   viewportu kończą się nad slotem. `UnderBottomShellDestination` znika
   (zbiega się z `TopLevelDestination`) atomowo we wszystkich 5 wywołaniach.
2. **Usuwany legacy padding:** `BeamUi.topLevelContentBottomPadding(h)` i
   parametr `bottomShellHeight` w `DocumentsRouteChrome`,
   `DocumentsScreenBinding`, `SettingsRouteChrome`, `SettingsScreen`;
   `bottomShellEdgeFade`/`BottomShellEdgeFade.kt`,
   `topLevelBottomShellFadeAbove`. Po przycięciu viewportu listy dostają tylko
   mały oddech końca listy (istniejący `topLevelBottomShellListPadding` = 24 dp,
   bez dodawania wysokości shellu). Zabronione: wysokość shellu w
   `LazyColumn.contentPadding`.
3. **Inset nawigacji:** nadal jedyny `navigationBarsPadding()` w
   `BottomShellSlot`; nieprzezroczyste tło slotu rysowane PRZED tym paddingiem,
   żeby wypełniało także strefę insetu. Żaden konsument nie dodaje insetu.
4. **Stabilna rezerwa vs. pusty slot:** rezerwa pozostaje max(nav, bulk) dla
   zwykłego stanu i selection (brak skoku). Pełnoekranowy search nie zostawia
   pustej nieprzezroczystej strefy: slot bez żywej warstwy nie rysuje tła, a
   overlay search i tak pokrywa całe okno. Rezerwy NIE zerować przy przejściu
   Detail ani App Lock: lista pod wysuwanym Detail skoczyłaby przy powrocie.
   Czy search ma dodatkowo zerować wysokość slotu, rozstrzyga etap 2 testem
   braku skoku listy po zamknięciu search.
5. **Góra Startu:** nagłówek Start (wordmark/akcje oraz stan zaznaczenia)
   przechodzi do `topBar` wewnętrznego Scaffolda `DocumentsScreen`, jak
   Foldery/Ulubione, z `statusBarsPadding()` na jego powierzchni; to jedyny
   właściciel insetu u góry Startu. Pusty Start używa tego samego slotu.
   Usuwane: `homeTopEdgeFade`/`HomeTopEdgeFade.kt`, `HomeScrollActionPill`,
   `PinnedActionsPlaceholder`, `topLevelTopEdgeFadeBelow`. `BeamEdgeFade`
   w `:core:ui` usunąć tylko, jeśli po obu etapach nie ma konsumentów.
6. **Snackbar:** `BottomShellSlot` raportuje zmierzone wysokości warstw
   aktualnie umieszczonych (żywej i wygasającej, z insetem); host shellu jest
   kładziony nad max z nich, nie nad stałą rezerwą. Gdy żadna warstwa nie
   jest umieszczona, odsunięcie = inset nawigacji (lub IME, gdy widoczne), bez
   starej wartości. Detail zachowuje własny host.

Ryzyko do sprawdzenia w etapie 1: przeniesienie nagłówka Start do `topBar`
zmienia indeksy `LazyListState` (znika element nagłówka) - test powrotu po
kluczu dokumentu z sekcji 5.

## 11. Wynik etapu 1 (2026-09-24)

Nagłówek Start (`HomeTopBar`: wordmark, Import/Szukaj, licznik zaznaczenia i
wyczyść) jest `topBar` wewnętrznego Scaffolda `DocumentsScreen`, z
`statusBarsPadding()` i stałym tłem `background`, bez stanu „scrolled”
(bez cienia i zmiany koloru). Warunek wyboru nagłówka = dotychczasowy warunek
Startu (`showHomeDashboard || showHomeEmptyWelcome || isHomeInlineSearchActive`).
Pusty Start (0 dokumentów, także Success z samymi folderami/przypomnieniami)
ma tylko Szukaj, jak dotąd. Lista zaczyna się od podsumowania przypomnień.

Usunięte: `HomeScrollActionPill.kt`, `HomeTopEdgeFade.kt` + `HomeTopEdgeFadeTest`,
`PinnedActionsPlaceholder`, token `BeamUi.topLevelTopEdgeFadeBelow` i jego
asercja w `LightModePaletteContractTest`; parametr `search` z
`HomeDashboardContent`/`HomeRootContent`. `BeamEdgeFade` zostaje (dolny fade,
etap 2).

Weryfikacja:
- `codex_check.ps1 -Mode kotlin` zielony, `git diff --check` czysty.
- Nowy `HomeStartHeaderInstrumentedTest` (5 testów, A065): nagłówek i Szukaj
  nieruchome po przewinięciu, lista zaczyna się pod nagłówkiem, jedna kopia
  Import/Szukaj; licznik/wyczyść w nagłówku po przewinięciu; restore stanu
  wraca do tego samego dokumentu z tym samym offsetem (±1 px); restore bez
  dokumentu-kotwicy pokazuje listę; zamknięcie search (2x Back: fokus, potem
  zamknięcie) wraca do tej samej kotwicy. Razem z `HomeEmptyStateInstrumentedTest`
  i `HomeReminderSummaryBarInstrumentedTest` zielone.
- Zrzuty `qa-fixed-shell/stage1/start-{top,bottom}-dark-fs100.png`: w spoczynku
  identyczne z baseline; po przewinięciu lista ucina się równo pod nagłówkiem.

Niezweryfikowane: powrót z Detail na urządzeniu (test pokrywa mechanizm
zapisu stanu, nie nawigację aplikacji), light, 200%, TalkBack. Twarda krawędź
listy pod nagłówkiem (bez separatora) do oceny w etapie 3.

## 12. Wynik etapu 2 (2026-09-24)

Wszystkie pięć hostów (`DOCUMENTS`, `DOCUMENT_LIST`, `FOLDERS`, `FAVORITES`,
`SETTINGS`) używa `TopLevelDestination`: pełny `padding(shellPadding)` +
`consumeWindowInsets(shellPadding)`, więc viewport kończy się nad całym
zmierzonym slotem, także u Reminders. `UnderBottomShellDestination`,
`BottomShellEdgeFade.kt`, `BeamEdgeFade` (bez konsumentów),
`BeamUi.topLevelContentBottomPadding`, `topLevelBottomShellFadeAbove`,
`bottomNavNestedCornerRadius`/`BeamRadius.bottomShellInner` oraz parametr
`bottomShellHeight` w `DocumentsRouteChrome`, `DocumentsScreenBinding`,
`SettingsRouteChrome` i `SettingsScreen` usunięte. Listy dostają tylko
`topLevelBottomShellListPadding` (24 dp).

Shell: `BottomShellSlot` rysuje jedną powierzchnię `palette.surface` przed
`navigationBarsPadding()` (wypełnia też inset), tylko gdy jakaś warstwa jest
na ekranie (alpha 1 przy żywej warstwie, przy wygaszaniu ostatniej razem z
nią). `AppShellComponents.kt` (538 linii) podzielony: `BottomNavScanAction.kt`
(Scan przeniesiony bez zmian logiki), `BottomNavTabs.kt` (zakładki bez
kapsuły i obrysu; wskaźnik 64 dp wokół ikony, etykieta pod nim, w
`RowPerItem` obok). Kolumna warstwy nawigacji: górny odstęp `space8`, Scan,
`space12`, zakładki, dolny `space4`. Scan zachowuje cień FAB.

Snackbar: host przeniesiony ze slotu Scaffolda do nakładki nad nim (pod
scrimem menu, z tą samą alpha co Scaffold). `BottomShellSlot` zapisuje w
`BottomShellSnackbarAnchor` odległość od dołu slotu do górnej krawędzi
najwyższej umieszczonej warstwy (0, gdy żadnej; reset przy usunięciu slotu).
Odsunięcie hosta = max(IME, inset nawigacji + ta wartość).

Decyzja search: rezerwa slotu zostaje (brak zmiany viewportu, więc brak skoku
listy po zamknięciu, także na końcu listy); slot bez żywej warstwy nic nie
rysuje. Koszt: overlay search jest w granicach destynacji, więc przy
schowanej klawiaturze wyniki kończą się nad pustą (tłem) strefą rezerwy.
Zerowanie rezerwy przesunęłoby listę przewiniętą do końca (LazyColumn
dopełnia powiększony viewport i nie cofa tego po zmniejszeniu). Do oceny w
etapie 3.

Testy: `BottomShellSlotInstrumentedTest` przepisany na nowy kontrakt
(viewport.bottom <= shell.top, ostatni wiersz 24 dp nad shellem, slot i
viewport bez zmian przy zaznaczaniu, nieprzezroczysta powierzchnia obok Scan
i przy krawędzi okna, pusty slot bez tła i z tą samą wysokością, 4 taby / 1
zaznaczony / Scan jako Button, ukryta warstwa bez dotyku i dostępności,
kotwica snackbara dla nawigacji, zaznaczenia i braku warstwy). Nowy
`BottomNavTabsInstrumentedTest` (360/1,0; 320/1,5; 320/2,0; 280/2,0: 4 taby,
1 zaznaczony, wszystkie etykiety, cel >= 48 dp, wskaźnik <= 64 dp, etykieta
poza wskaźnikiem). Usunięte razem z implementacją: `BottomShellEdgeFadeTest`,
`BottomShellEdgeFadeInstrumentedTest`, `BottomNavPillShapeTest`.
`SharedSurfaceOwnershipTest` wskazuje nowego właściciela powierzchni
(`BottomShellSlot.kt`). Ratchet raw `.dp` obniżony 79 -> 78.

Korekta po QA Rafaela (2026-09-24, „belka powinna się kończyć razem z
nawigacją, a nie na Scan”): powierzchnia `palette.surface` obejmuje tylko pas
nawigacji - od `space8` nad zakładkami (wysokość zakładek raportowana przez
`onSizeChanged`) przez inset w dół; Scan stoi na tle strony nad nim. Viewport
nadal kończy się nad całym slotem (Scan nie zasłania kart). Obie warstwy
wyrównane do dołu slotu, więc pasek zaznaczania leży na pasie. Pure
`navigationBandTop` + `NavigationBandTopTest` (JVM).

Druga korekta po QA (2026-09-24, zatwierdzona przez Rafaela „rób”): pełny
wiersz Skanuj odcinał listę i zostawiał martwy pas, a granatowa belka mówiła
innym językiem niż góra. Zastępuje to kontrakt z sekcji 4 „Skanuj nie zasłania
dokumentów” i „viewport kończy się nad CAŁYM slotem”: slot zawiera tylko
zakładki na `background` z linią `bottomNavBorder` u góry; Skanuj to
`floatingActionButton` Scaffolda shellu (`ShellScanFloatingAction`, menu
importu i gating jak dotąd, `AnimatedVisibility`, bez fade przy reduced
motion); viewport kończy się nad zakładkami; listy (także Reminders) kończą
się `topLevelBottomShellListPadding` = wysokość Skanuj + 16 + 24 = 88 dp.
Snackbar: nad Skanuj (slot + Skanuj + 16 dp), inaczej nad warstwą slotu.
`navigationBandTop` i jego test usunięte. Wielkość ikon/etykiet oceniana
dopiero na tym tle (etap 3).

Weryfikacja: `codex_check.ps1 -Mode kotlin` zielony, `git diff --check`
czysty. A065 (Android 16, 420 dpi, gesty; Rafael zainstalował `installDebug` +
test APK z `6f53a8d1`, dane zachowane), `am instrument`:
`BottomShellSlotInstrumentedTest` + `BottomNavTabsInstrumentedTest` +
`BottomNavigationInstrumentedTest` 17/17 zielone. Pierwszy przebieg: 16/17 -
test kotwicy snackbara nie odejmował insetu paska gestów (aktywność testowa
jest edge-to-edge na Androidzie 16; kotwica celowo go pomija), poprawiony test,
nie kod. `HomeStartHeaderInstrumentedTest` 5/5 (`:feature:document`). Test
„pada bez poprawki” nie wykonany: mutacja kodu `:app` wymaga reinstalacji
aplikacji Rafaela. Niezweryfikowane: całe runtime QA etapu 2 (A065, light/dark, 200%, gesty i
3 przyciski, snackbar przy zamianie warstw, IME w search, TalkBack).

QA urządzenia (A065, 2026-09-24, wariant z pływającym Skanuj, commit
`356b159b`): Rafael potwierdził „QA zdane” dla kroków DÓŁ, ZAZNACZ, SNACK,
SZUKAJ, IMPORT, TABY (z Reminders), DETAIL, JASNY i 200. Testy instrumentalne
`:app` 18/18 (`BottomShellSlot`, `BottomNavTabs`, `BottomNavigation`). Do
etapu 3: ostra krawędź listy pod nagłówkiem Startu wobec linii nad zakładkami.

## 13. Wynik etapu 3 (2026-09-24)

Build na A065 = `c10d1055` (instalacja 10:58; `356b159b` zmienia tylko test).
Ta sama biblioteka i te same pozycje przewijania co baseline (sekcja 10).
Zrzuty lokalnie w `qa-fixed-shell/stage3/` (poza commitem), pary przed/po w
`qa-fixed-shell/stage3/compare/`: light i dark fs100 (start top/bottom,
folders, favorites, settings, settings-bottom), light fs200 (start top/bottom,
folders, settings), dark fs200 (seria jak fs100), krótki ekran i landscape.
Po zrzutach przywrócono „Dunkel”, `font_scale 1.0`, auto-rotację i
`wm size reset`.

### Pomiary geometrii

Urządzenie 1080x2412 px, 420 dpi (2,625 px/dp), język DE, gesty. Insets z
`dumpsys window`: status bar 126 px (48 dp), pasek gestów 63 px (24 dp).
Pomiar z pikseli zrzutów (profile kolumn), nie z hierarchii UI - bez zrzutu
tytułów dokumentów. Nagłówek liczony od góry okna, ZAWIERA status bar.
Shell = od linii `bottomNavBorder` do dołu okna, ZAWIERA inset gestów.
Viewport = od dołu nagłówka do linii shellu; żaden inset nie jest liczony
dwukrotnie. Skanuj pływa nad viewportem i go nie skraca.

| Konfiguracja | Nagłówek | Shell: zakładki + inset | Skanuj (wys. + odstęp) | Viewport | Viewport nad Skanuj |
| --- | --- | --- | --- | --- | --- |
| Portret, fs100 | 273 px / 104 dp | 247 px / 94 dp (184 + 63) | 126 + 43 px / 48 + 16 dp | 1892 px / 721 dp | 1724 px / 657 dp |
| Portret, fs200 | 273 px / 104 dp | 495 px / 189 dp (432 + 63), zakładki 2x2 | 126 + 42 px / 48 + 16 dp | 1644 px / 626 dp | 1476 px / 562 dp |
| Krótki ekran `wm size 1080x1920` (731 dp), fs200 | 273 px / 104 dp | 495 px / 189 dp | 126 + 42 px / 48 + 16 dp | 1152 px / 439 dp | 984 px / 375 dp |
| Landscape 2412x1080, fs200 | ok. 242 px / 92 dp (szac.: status 95 + 147) | 281 px / 107 dp, jeden rząd | 126 + 42 px | ok. 557 px / 212 dp | ok. 389 px / 148 dp |
| Landscape 2412x1080, fs100 | ok. 242 px / 92 dp (szac.) | 247 px / 94 dp | 126 + 43 px | ok. 591 px / 225 dp | ok. 423 px / 161 dp |

Reprezentatywne wiersze (portret, fs200, pełna szerokość): karta z 1-wierszowym
tytułem i chipem „Signierte Kopie” 302 px / 115 dp; karta z 3-wierszowym
tytułem i metadanymi 594 px / 226 dp. Baseline fs200 miał shell ok. 580 px /
221 dp, ale lista przewijała się pod nim; teraz zakładki zabierają 189 dp.

### Ocena

- Portret fs100/fs200: najwyższa karta mieści się w viewporcie 2,8x (fs200);
  pierwszy i ostatni dokument w pełni dostępne (koniec listy 88 dp nad
  shellem). Brak przenikania i gradientów; zakładki o stałej geometrii we
  wszystkich tabach. Pary przed/po bez regresji w Ordner, Favoriten,
  Einstellungen.
- Krótki ekran fs200: 439 dp, najwyższa karta mieści się ok. 1,9x. Ciasno, ale
  wiersz z metadanymi jest czytelny i obsługiwalny.
- **Landscape fs200 - punkt decyzyjny:** w spoczynku Start nie pokazuje ani
  jednego dokumentu (podsumowanie przypomnień i nagłówek sekcji wypełniają
  212 dp). Przy fs100 widać ok. 60 dp pierwszej karty, a Skanuj leży na jej
  ⋮. Przewijanie działa. Warianty z sekcji 5: (A) zostawić - landscape
  z 200% to przypadek brzegowy, koszt jak wyżej; (B) w szerokim oknie
  (≥ 600 dp szerokości, niska wysokość) zakładki jako NavigationRail z boku,
  Skanuj w nagłówku raila - zwalnia 107 dp wysokości, osobny etap, ta sama
  polityka tras; (C) chowanie shellu przy przewijaniu - odrzucone, przeczy
  celowi stałego shellu. Niczego nie zmieniano bez decyzji.
- **Skanuj w spoczynku przy 200%:** zakrywa ⋮ ostatniego folderu w Ordner i
  metadane karty na Starcie (`folders-light-fs200`, `start-top-light-fs200`).
  To zaakceptowany koszt pływającego Skanuj (sekcja 12); przewinięcie
  odsłania wszystko dzięki 88 dp końca listy. Do potwierdzenia przez Rafaela.
- **Góra vs dół:** dolny shell ma linię `bottomNavBorder`, nagłówek Startu
  (i Ordner/Favoriten) ucina listę bez żadnej granicy. Warianty: zostawić;
  stała linia pod nagłówkiem; linia tylko po przewinięciu listy (tym samym
  tokenem). Rekomendacja: linia tylko po przewinięciu - w spoczynku góra
  pozostaje spokojna, a przy przewiniętej liście obie krawędzie mówią tym
  samym językiem. Decyzja Rafaela.
- Search: wyniki kończą się na tle; pusta rezerwa slotu pod nimi jest
  niewidoczna (`search-results-dark-fs100`).

Niezweryfikowane: termin zaległy i długie nazwy PL (brak w bibliotece, a
syntetyczne dokumenty wymieszałyby się z danymi Rafaela); nawigacja
3-przyciskowa; TalkBack; landscape nagłówek mierzony szacunkowo.

### Decyzja (Rafael, 2026-09-24)

Landscape: wariant B. W szerokim, niskim oknie zakładki przechodzą do
NavigationRail z boku, Skanuj do nagłówka raila; ta sama polityka tras i
gating Skanuj. Osobny etap 6, po etapie 5; do tego czasu landscape bez zmian.
Skanuj w spoczynku przy 200%: bez zmian, koszt pływającego Skanuj przyjęty
w sekcji 12. Krawędź pod nagłówkiem: bez zmian w tym etapie, decyzja
(zostawić / stała linia / linia po przewinięciu) pozostaje otwarta.
Etap 3 zamknięty; następny krok: porównanie A/B kart (etap 4).

## 14. Wynik etapu 4 (2026-09-24)

Porównanie wyrenderowane w prawdziwym Compose na A065 (411 dp, 420 dpi, DE),
nie jako mockup: tymczasowy kod na lokalnej gałęzi `probe/card-ab` (nigdy
niewypychanej) i test biblioteczny `:feature:document` z syntetycznymi
dokumentami (długie PL/DE nazwy, podpisana kopia, ulubiony, termin dzisiaj
i zaległy, Unsortiert). Aplikacja i dane Rafaela nietknięte. Obrazy:
`qa-fixed-shell/stage4/compare_*.png` (ignorowane), kolumny Obecne | A | B,
jasny/ciemny, zaznaczenie, 200%.

- A: karta bez cienia, jasny `surface` + `neutralBorder`, ciemny `surfaceLow`.
- B: wiersze na tle strony, bez odstępu 12 dp, separator od kolumny tekstu,
  zaznaczenie jako tonalne tło w kształcie `documentCardRadius`.

Zastrzeżenie: render 200% skalował font liniowo (Density), Android skaluje
nieliniowo - obie kolumny przesadzone tak samo; to porównanie, nie pomiar.
Istniejąca (nie nowa) usterka: przy 200% długie niemieckie słowo łamie się
bez dzielenia („Jahresabrechnun|g”).

### Decyzja (Rafael, 2026-09-24)

Wariant B, separator wzmocniony (wybrano `borderSoft` + `borderHairline`,
tak jak wiersze Folderów; `divider` w ciemnym motywie był prawie niewidoczny).
Linia pod nagłówkiem Startu: nadal otwarta, „na razie poczekajmy”.
Rafael pokazał Lumę jako wzór wielkości i położenia miniatur (ok. 80 dp,
równo z marginesem strony) - osobny krok po etapie 5, do jego oceny.

## 15. Wynik etapu 5 (2026-09-24)

Wdrożone we wspólnym właścicielu (`HomeDocumentCard`), więc obejmuje Start,
listy dokumentów/Ulubione, wyszukiwanie w Folderach i Terminy.
`DocumentListGap.BetweenCards` przemianowane na `BetweenRows` (0 dp); o
separatorze decyduje lista przez `showSeparatorAbove`, jego wcięcie ma jedno
źródło (`documentRowTextStart`). Terminy: grupy bez `spacedBy(12)`, separator
od drugiego wiersza. Usunięte osierocone `PremiumContentCard`,
`documentCardShadowElevation`, `documentCardSelectedBorderWidth`.
Nowy test: `DocumentRowSeparatorInstrumentedTest` (styk wierszy, linia od
kolumny tekstu, kolumna miniatury czysta; jasny i ciemny).

Testy instrumentalne na A065 (font 1.0, 420 dpi), `:feature:document`:
DocumentRowSeparator, DocumentCardLargeText, DocumentCardTitleWrap,
DocumentCardReminderMenu, HomeStartHeader - zielone; 23 testy, 3 czerwone,
wszystkie w DocumentCardMarkersInstrumentedTest
(`aShortNameWithAChipGrowsToFitItsText`, `aFavoriteNameGetsTheWholeTextColumn`
212.0 vs 211.43 dp, `aOneLineNameReservesNoSecondLineAboveTheFolder`
40.67 vs 41.14 dp). Te same 3 padają identycznie na c24f17b9 (przed etapem 5):
istniejące wcześniej, nie z tego etapu; do osobnej naprawy.
Dowód nowego testu: na c24f17b9 pada na styku (`rows are 12.19 dp apart`);
na HEAD z wyłączonym rysowaniem linii pada na pikselach (`no separator at the
text column (contrast 0)`), w obu motywach.

Rafael po `installDebug`: „wygląda nieźle”.

Miniatura jak w Lumie (decyzja Rafaela po renderze porównawczym,
`qa-fixed-shell/stage5/thumb/compare_*.png`): 80 dp, równo z marginesem
strony, bez startowego wcięcia wiersza; wiersz min. 96 dp, menu nadal na
środku miniatury. Zastępuje miniaturę 64 dp z 2026-09-23. Koszt: przy 200%
linia folder/strony łamie się wcześniej. Testy kart na A065: jak wyżej - te
same 3 istniejące czerwone w Markers, reszta zielona.

QA urządzenia (Rafael, 2026-09-24, po `installDebug` z 0f876467): zaliczone.
Otwarte poza etapem 5: 3 istniejące czerwone testy w Markers (osobny slice),
linia pod nagłówkiem Startu (wstrzymana), etap 6.

Naprawione 2026-09-24 (`0a59bf88`, tylko test): 3 czerwone w Markers to wady
testu, nie kodu. Dwa sumowały dp, które layout kładzie w pełnych pikselach
(12 dp = 31,5 px przy 420 dpi), stąd błąd >1 px; teraz zaokrąglają każdy
składnik jak layout. Test wzrostu zakładał, że krótka nazwa z chipem przerasta
kartę - z miniaturą 80 dp już nie; teraz dwuwierszowa nazwa z chipem i
sprawdzenie odstępu pod chipem. A065: 9/9 zielone; mutacja (karta o stałej
wysokości) daje czerwony test wzrostu.

## 16. Etap 6 - plan przed kodem (2026-09-24)

Analiza kodu: `AppShellSurface.kt` (403 linie, ponad limit 400 - najpierw
ekstrakcja), `BottomShellSlot.kt`, `BottomNavTabs.kt`, `BottomNavScanAction.kt`,
`BottomShellState.kt`, `DetailWorkspaceLayout.kt`, `BulkActionBar` w
`:ui:document-contract`. Shell nie ma dziś żadnej logiki rozmiaru okna.

Warunek raila: ten sam co boczny układ Detail - szerokość >=
`mediumWidthBreakpoint` (600 dp) i wysokość < `compactHeightBreakpoint`
(480 dp); A065 w poziomie = 919 x 411 dp. Dziś ta reguła żyje tylko w
`detailWorkspaceLayoutFor`; wyodrębnić ją do `:core:ui` i wywołać z obu
miejsc (jedna reguła, jedno miejsce). Portret, krótki portret, tablety i
składane w pionie - bez zmian.

Układ w trybie raila:
- Rail po stronie start, na `background`, z linią `bottomNavBorder` na
  krawędzi end (lustro linii nad zakładkami). U góry Skanuj (te same
  `shouldShow/EnableEmbeddedScanAction`, tap/long-press i menu importu),
  pod nim cztery zakładki pionowo: wskaźnik 64 dp wokół ikony, etykieta pod
  nim, Role.Tab/selected jak dziś. Brak dolnego slotu i pływającego Skanuj.
- Zaznaczanie: rail zamienia warstwę zakładek na pionowe Przenieś /
  Udostępnij / Usuń - ten sam mechanizm co dolny slot (obie warstwy
  mierzone, szerokość = max, niewidoczna warstwa nieumieszczona, bez
  semantyki), więc lista nie skacze. Pionowy wariant akcji obok
  `BulkActionBar`, te same callbacki.
- Search, przejście do Detail, App Lock: rail zachowuje szerokość i nic nie
  rysuje (jak pusty dolny slot). Detail i fullscreen - bez raila.
- Insets: rail jest właścicielem insetów po stronie start (wcięcie ekranu,
  3-przyciskowy pasek po lewej) oraz status bar/gesty na swojej wysokości.
  Treść dostaje `shellPadding.start` = szerokość raila; po stronie end bez
  zmian (sprawdzić obecne zachowanie przy 3 przyciskach po prawej).
- Snackbar: w obszarze treści (od krawędzi raila), nad insetem/IME; kotwica
  dolnego slotu = 0.
- Koniec listy: 88 dp rezerwy pod pływające Skanuj zostaje w pierwszym
  wdrożeniu (nieszkodliwy oddech); zmiana na 24 dp wymaga przekazania trybu
  do list w modułach feature - osobna decyzja po QA.
- 200 % DE: „Einstellungen” nie mieści się w 80 dp. Rail rośnie do
  najszerszej etykiety z limitem, etykieta może zająć dwie linie, a gdy
  elementy nie mieszczą się w wysokości, rail się przewija. Do oceny w
  renderze - bez zmniejszania fontu i usuwania etykiet.

Kroki:
- 6a: render porównawczy w prawdziwym Compose (lokalna gałąź probe, test
  biblioteczny, A065 poziomo): rail vs obecny stan, fs100/fs200, DE,
  jasny/ciemny, zwykły i zaznaczenie. Wybór Rafaela.
- 6b: ekstrakcja z `AppShellSurface`, wspólny predykat w `:core:ui`,
  rail + testy: JVM predykatu (granice 600/480), instrumentalne w oknie
  919 x 411 (4 taby / 1 zaznaczony / Skanuj jako Button, treść zaczyna się
  za railem, brak dolnego slotu, zaznaczanie bez skoku, ukryta warstwa bez
  dotyku i semantyki, fs200 DE: wszystkie etykiety, cele >= 48 dp).
  Portret bez zmian (istniejące testy shellu zielone). Gate kotlin + ui.
- 6c: QA urządzenia (poziomo, gesty i 3 przyciski, obie strony obrotu,
  fs200, TalkBack jeśli możliwe).

Poza zakresem: trasy, polityka tras i gating Skanuj, nagłówek Startu,
linia pod nagłówkiem (wstrzymana), układ Detail (tylko przepięcie na
wspólny predykat, bez zmiany zachowania).

## 17. Wynik etapu 6 (2026-09-24)

6a: render porównawczy w prawdziwym Compose (lokalna gałąź `probe/rail`,
test biblioteczny, A065 poziomo, DE, fs100/fs200, jasny/ciemny, zaznaczenie;
`qa-fixed-shell/stage6/probe/compare_*.jpg`). Rafael wybrał rail z poprawką
dla 200 % (Skanuj bez podpisu od 170 %).

6b (`611da3db`, `947af9c5`, `6f71b2c8`): wspólny predykat
`isWideCompactHeightWindow` w `:core:ui` (Detail przepięty, zachowanie bez
zmian, `WindowShapeTest`). `AppShellSurface` 403 -> 318 linii: chrome w
`AppShellChrome.kt`, animacja warstw w `ShellLayerMotion.kt` (wspólna dla
dolnego slotu i raila), `navigateToShellDestination` jedno miejsce.
`ShellNavigationRail` + `ShellRailFrame` (treść dostaje szerokość raila jako
start padding, snackbar tylko nad treścią), `ShellRailScanAction` (ukryte
Skanuj zachowuje miejsce), `BulkActionRail` w `:ui:document-contract`
(wspólne `bulkActions`/`BulkActionStacked`, bez kopii). Kolumna zakładek:
bez paddingu elementu, odstępy 4 dp, ok. 328 dp - mieści się w 351 dp przy
100-115 %; większy tekst -> etykiety obok ikon, przewijanie na końcu. Wybór
z intrinsic height prawdziwej warstwy (pierwsza wersja z drugą kompozycją
dublowała zakładki w semantyce i nie mieściła kolumny - wyłapane na A065).

Weryfikacja: gate kotlin i ui zielone, `git diff --check` czysty. A065:
`NavigationRailInstrumentedTest` 7/7 + `BottomShellSlot`, `BottomNavTabs`,
`BottomNavigation` = 25/25. QA urządzenia (Rafael, 2026-09-24): zaliczone -
POZIOM, TABY, SKAN, ZAZNACZ, DETAIL, SNACK, OBRÓT, PORTRET, 3PRZ.

Otwarte: koniec listy w railu nadal 88 dp (zmiana na 24 dp to osobna
decyzja); linia pod nagłówkiem Startu (wstrzymana); TalkBack i fs200 na
urządzeniu nie sprawdzane ręcznie (fs200 pokryte testem instrumentalnym).
