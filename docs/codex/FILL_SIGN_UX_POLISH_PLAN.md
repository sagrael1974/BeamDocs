# BeamDocs — plan poprawy podglądu oraz „Wypełnij i podpisz”

**Wersja:** 2.4 · **Data:** 24.10.2026 (rejestr R3: 25.10.2026) · **Autor planu:** Codex dla Rafaela; rewizje 2.1–2.3: Claude\
**Status:** kierunek projektowy zaakceptowany przez Rafaela; wersja 2.1 koryguje zakres, kolejność i priorytety po przeglądzie kodu i źródeł zewnętrznych (sekcja 2a). Decyzje zastępujące reguły zatwierdzone na urządzeniu (sekcja 1, „Zastępowane decyzje”) wymagają osobnej zgody Rafaela przed etapem, który ich dotyczy; S1 ma ją od 22.10.2026. **2.2:** R8A odrzucony przez Rafaela (sugestia nazwy bez zmian); dodany kierunek wizualny edytora (sekcja 4a) i etap R0V z renderami Compose (zrobiony, wybrany K2V). **2.3:** wersja porządkująca po wzajemnym przeglądzie Claude i kolegi — usuwa sprzeczności, oznacza reguły pakietem A/B, doprecyzowuje kryterium R6 i dodaje sprawdzenie techniczne R6P. Nowe paski (Edytuj/Rozmiar, regulacja rozmiaru) i obsługa Back są **proponowanym doprecyzowaniem** do zatwierdzenia przez Rafaela; zbieżność ocen agentów nie zastępuje jego decyzji. Wszystkie etapy implementacji pozostają TODO. Kod aplikacji nie został zmieniony. **2.4 (24.10.2026):** R1 i R2 wdrożone (rejestr, sekcja 11). Rafael wybrał nowy kierunek sterowania: płaski pasek narzędzi K1 w kolorze Grafit plus pływający pasek akcji przy zaznaczonym elemencie (A1) — sekcja 4a „Decyzja 2.4”. Zastępuje K2V i układ paska zaznaczenia z 4b; zgoda na S5 udzielona.\
**Repozytorium:** `sagrael1974/BeamDocs` · **Baza analizy:** `main`, commit `18700d5a21544fd6e0a9701df088d080622e3694` (#229). **Sprawdzone 22.10.2026 względem `origin/main` `6b08b0ce` (#230):** od bazy doszły wyłącznie zmiany animacji list; żaden plik podpisu, Detail, viewera, zoomu ani stempla tekstu się nie zmienił. Twierdzenia z sekcji 2 potwierdzono w kodzie. Przed implementacją obowiązuje R0.\
**Miejsce w repo:** `docs/codex/FILL_SIGN_UX_POLISH_PLAN.md`, z wpisem w `docs/README.md`, od R0 (23.10.2026). Ten plik jest źródłem planu; kopia v2.3 poza repo jest nieaktualna.

## 1. Cel, wybrany kierunek i granice pracy

Docelowy edytor pozwala pisać bezpośrednio na kartce, precyzyjnie ustawiać podpis z pomocą przybliżenia i lupy oraz korzystać z jednego kompaktowego paska dopasowanego do zaznaczenia. Dokument zajmuje główną część ekranu. Płynność wynika ze stabilnej geometrii, przewidywalnych gestów i krótkich przejść stanów.

### Decyzje wersji 2.0

| Obszar | Decyzja do wdrożenia | Zmiana wobec 1.0 |
|---|---|---|
| Wpisywanie | Rzeczywiste pole tekstowe z kursorem w miejscu wstawienia na stronie; ustawienia nad IME | Zastępuje osobny główny input w dolnym panelu. **2.1:** dopiero po spike'u R0S, w osobnym planie pakietu B |
| Precyzja | Element zachowuje rozmiar na ekranie podczas pisania, widoczny Fit; lupa platformowa podczas przesuwania/resize (2.3: na każdym wspieranym API, `minSdk = 29`) | **2.1:** utrzymanie zoomu (R6) ma najmocniejsze uzasadnienie i trafia do pakietu A; lupa spada do P1. **2.3:** kryterium to rozmiar ekranowy, nie wartość `scale` (sekcja 2, R6P) |
| Gesty | Pinch zaczęty na tle lub na *niezaznaczonym* elemencie steruje widokiem; pinch na zaznaczonym obiekcie — do decyzji (sekcja 1, „Zastępowane decyzje”) | **2.1:** zastępuje „dwa palce zawsze sterują dokumentem” wariantem pośrednim. **2.3:** rekomendacja (b), decyzja Rafaela przed R5 |
| Sterowanie | Jeden adaptacyjny pasek: Edytuj/Zmień · Rozmiar · ⋯ · Gotowe; regulacja: Wstecz · − · + · Gotowe; główne akcje z etykietą tekstową | Zastępuje rozbudowany panel z osobnymi blokami akcji. **2.1:** w pakiecie A tylko stany bez IME. **2.3:** zachowuje dzisiejszy bezpośredni dostęp do Edytuj/Zmień (proponowane doprecyzowanie). **2.4: ZASTĄPIONE** — dolny pasek zawsze pokazuje narzędzia; akcje elementu w pływającym pasku A1 przy elemencie (sekcja 4a „Decyzja 2.4”) |
| Sugestia nazwy | Bez zmian — karta zostaje dokładnie jak teraz | **2.2:** R8A odrzucony przez Rafaela |
| Wygląd edytora | Tryb edycji wyraźnie odróżniony od podglądu: **K2V**, pływająca pigułka narzędzi w wariancie vibrant (Sage), wybrana przez Rafaela z renderów Compose (R0V) | **2.2:** nowe — obecny wygląd oceniony jako „nudny, mało nowoczesny”; sekcja 4a. **2.4: ZASTĄPIONE** — K1 Grafit (płaski dokowany pasek), bo pigułka byłaby jedynym zaokrąglonym paskiem w aplikacji płaskich pasków (ten sam argument co przy odrzuceniu pływającej szyny w Detail 10.10) |
| Podpowiedzi | Krótka instrukcja w stałym slocie; tooltipy tylko uzupełniają etykiety | Dymek z grotem jest opcjonalną prezentacją. **2.1:** bez trwałej jednorazowej wskazówki |
| Odbiór | Działający prototyp pisania, pinch, lupy i przejść bez przeskoków | Same statyczne screeny nie zamykają odbioru |

### Zastępowane decyzje (2.1) — każda wymaga osobnej zgody Rafaela

Plan zmienia reguły, które przeszły QA na urządzeniu. Każda zmiana dostaje datowany wpis `supersedes` w dokumencie właścicielskim w R0 i jest zatwierdzana osobno, przed etapem, który jej dotyczy. **2.3:** S1 jest wpisywane jako „zatwierdzone 22.10.2026, niewdrożone”; S2–S4 jako „planowane, czeka na zgodę”. Brak zgody na jedną z nich nie blokuje pozostałych etapów.

| ID | Obecna reguła i źródło | Zmiana w planie | Etap | Rekomendacja |
|---|---|---|---|---|
| S1 | „While typing, the page shrinks to fit above the keyboard” (Rafael, 2026-10-18; `BeamDocs_App_Flow.md`, sekcja Fill and sign) | Zoom i punkt pracy zostają przy otwarciu IME; strona odsłania pole zamiast kurczyć się do Fit | R6 | **ZATWIERDZONE przez Rafaela 22.10.2026** („jeśli ludzie narzekają, to musimy to zrobić dobrze”); **wdrożone w R6 25.10.2026**, wpis `supersedes` w App Flow (R6f) |
| S2 | Gest należy do elementu, na którym wylądował pierwszy palec, dla wszystkich palców (Slice Z, QA 2026-10-19; App Flow) | Wariant pośredni: pinch na tle i niezaznaczonym elemencie → widok. Pinch na zaznaczonym obiekcie: **(a)** skaluje obiekt (zgodne z Apple HIG) albo **(b)** zawsze widok, rozmiar tylko uchwytem i paskiem (konwencja aplikacji PDF) | R5 | Wariant pośredni. **2.3: rekomendacja (b)** — scenariusz precyzji: po zaznaczeniu podpisu użytkownik chce przybliżyć miejsce, a w (a) ten gest zmienia rozmiar; rozmiar zapewniają już uchwyt i „Rozmiar”, więc jedna reguła „dwa palce = widok” jest prostsza. Decyduje Rafael przed R5 |
| S3 | Tap pustej strony przesuwa nowy draft tekstu (`SignDocumentSession.kt:84`) | Tap poza draftem nie przenosi pola | R6A | Zmienić razem z inputem na kartce, nie wcześniej |
| S4 | Text/Date używają panelu wejścia nad klawiaturą z podglądem na stronie (App Flow; UI System) | Rzeczywiste pole na stronie | R6A | Decyzja po wyniku R0S |
| S5 | Akcje zaznaczonego elementu są nad paskiem narzędzi, nie nad tekstem dokumentu (`BeamDocs_UI_System.md`, Fill and sign; `SigningSelectionRow`) | Pływający pasek akcji tuż nad zaznaczonym elementem (pod nim, gdy nad nim brak miejsca); ikony bez widocznych etykiet, z etykietą TalkBack i podpowiedzią po przytrzymaniu | R3 | **ZATWIERDZONE przez Rafaela 24.10.2026** (wybór A1 z płótna wariantów: „A1 byłoby optymalne”). Koszt świadomie przyjęty: pasek może przykryć sąsiednią treść strony na czas zaznaczenia |

Karta sugestii nazwy (UI System 2026-10-09) zostaje bez zmian (2.2, decyzja Rafaela); R8A odrzucony. Zwykły Detail zachowuje kafle akcji zatwierdzone 2026-10-10; zmiana wyglądu (4a) dotyczy tylko trybu edycji.

Łączymy trzy wygenerowane koncepcje: „Edycja bezpośrednio na kartce”, „Przybliżenie i lupa” oraz „Kompaktowy pasek kontekstowy”. Są to orientacyjne makiety, nie specyfikacja pikselowa. Wielkości, pozycje, kontrast i zachowanie trzeba zweryfikować w Compose na urządzeniu. Widoczne na makietach kolory pisma, liczba 12 pt, linie formularza i ikony historii nie dowodzą istnienia tych funkcji. Nie wdrażać ich automatycznie przez kopiowanie obrazu.

### Zachowujemy

- Edycję w tym samym podglądzie PDF, bez nowej trasy i drugiego renderera dokumentu.
- Jeden właściciel dolnego chrome i transformacji strony. Kompaktowy pasek ma stabilny obszar przy dolnej krawędzi, a przy klawiaturze nad IME; nie jest swobodnie przeciąganym panelem na papierze.
- Równorzędne akcje zwykłego podglądu; „Przypomnij” pozostaje. Nie wyróżniamy stale „Wypełnij”.
- „Gotowe” zatwierdza draft albo kończy zaznaczenie; „Zapisz” zapisuje rewizję tego samego dokumentu.
- Oryginał, aktualną rewizję, share, ochronę niezapisanej sesji i zachowanie po błędzie zapisu.
- Zapisane podpisy, Draw/Scan/Photo, limity elementów i świadomy opt-in zapisania podpisu.
- Local First, App Lock, szyfrowanie, brak nowych uploadów, SDK, uprawnień i analityki.
- Minimum 48 dp dla celów dotyku, TalkBack, osiem języków i jasny/ciemny motyw.

### Granice zakresu

Bez przebudowy OCR, skanera, baz danych, backupu, billing/Pro, przypomnień czy nawigacji aplikacji. Tekst pozostaje pojedynczym wierszem z limitem 80 punktów kodowych. Kolory pisma, wybór fontów, pola wielowierszowe, automatyczne rozpoznawanie formularzy i pełna edycja źródłowej treści PDF są poza zakresem. Edycja na kartce dotyczy elementów sesji BeamDocs; drukowanego tekstu źródłowego nie można przez nią zmieniać.

Nie obiecujemy automatycznego przyciągania do linii zeskanowanego formularza. Lupa i wskaźnik położenia działają bez rozpoznawania pól. Detekcja linii oraz snap wymagają osobnej specyfikacji i walidacji.

Wersja 2.0 zastępuje ograniczenia 1.0 dotyczące głównego inputu nad klawiaturą i rozbudowanego panelu zaznaczenia. Zachowuje stabilną geometrię hosta, ale dopuszcza kompaktową wizualną powierzchnię paska oraz tymczasową lupę nad dokumentem. To świadoma zmiana produktu: odpowiednie reguły UI System/App Flow trzeba zaktualizować przy wdrożeniu. Nie przedstawiać poprzedniego zachowania jako błędu implementacji.

## 2. Potwierdzony stan obecny

| Obszar | Co jest w kodzie | Wniosek dla planu |
|---|---|---|
| Zaznaczenie | `SigningElementFrame`: ramka 1,5 dp, kółko o promieniu 7 dp w narożniku; obszar dotyku minimum 48 dp, wielkości ekranowe kompensowane przez zoom | Poprawić wizualną geometrię i zsynchronizować hit testing; nie usuwać istniejących zabezpieczeń |
| Zmiana rozmiaru | `SigningSelectionRow` wywołuje zmianę szerokości o ±0,02 szerokości strony | Krótkie napisy dostają nieproporcjonalnie duże skoki |
| Instrukcja | `SigningContextNote`: `bodySmall`, kolor `textSub` | Główna instrukcja ma wygląd pomocniczego przypisu |
| Dolny obszar | `DetailEditorDock` wyświetla ContextRow oraz pasek narzędzi; ukrywa narzędzia przy edycji tekstu | Po zaznaczeniu użytkownik widzi dwa poziomy sterowania |
| Gesty | Pierwszy palec na elemencie przypisuje cały gest elementowi; pinch skaluje element | To obecna, celowa reguła i istnieją testy, które ją utrwalają |
| Klawiatura | `SigningTextDraftPanel`: pole nad IME, focus, Gotowe/Anuluj; tekst ma podgląd na stronie | Zachować model draftu, zastąpić prezentację aktywnym polem na stronie w R6A |
| Geometria docka | Rezerwa wysokości współdzielona z podglądem, żeby kartka nie skakała przy wejściu do edycji | Nie usuwać pustego miejsca przez przypadkowe zmniejszenie wysokości |
| Tekst | `TextStampRenderer` renderuje bitmapę przy bazowym `textSize = 96 px`, a umieszczenie określa rozmiar końcowy | 96 px nie oznacza 96 pt w PDF; rzeczywiste pt wymagają metryk i wymiarów strony |
| Zapis | `canSave` zależy od zmian i braku otwartego draftu; sukces kończy edycję | Zachować semantykę; panel nie zapisuje samodzielnie PDF |
| Kontrakt resize (2.1) | `onResize(Long, Float)` przyjmuje przyrost w ułamku szerokości strony; wywołania: `SigningElementFrame.kt:179/182` (akcje dostępności), `SigningSelectionRow.kt:51/54`, `SignDocumentSession.kt:171` | Zmiana na mnożnik to zmiana znaczenia parametru; wszystkie trzy miejsca w jednym commicie |
| Sugestia nazwy (2.1) | `DetailActionRail.kt:64` dodaje `DetailSmartSuggestionTray` warunkowo; `DetailWorkspaceLayout` daje podglądowi `weight(1f)`. Po akceptacji karta znika i podgląd rośnie | Potwierdzona przyczyna skoku; UI System rezerwuje wysokość tylko od pierwszej klatki, nie po akceptacji |
| Rozmiary plików (2.1) | `PdfViewerPageContent.kt` 362/400 linii; `ZoomableDocumentTransformBox.kt` 316, współdzielony z PostScan; `SignatureGrabGestures.kt` 249 | R6/R6B dopisujące do `PdfViewerPageContent` muszą najpierw wydzielić odpowiedzialność |
| minSdk (2.1) | `minSdk = 26` → **2.3: `minSdk = 29`** (decyzja Rafaela 23.10.2026, osobny slice `codex/min-sdk-29` przed planem) | `Modifier.magnifier` działa od API 28, konfiguracja rozmiaru od 29 — po zmianie oba dostępne zawsze |
| Akcje zaznaczenia (2.3) | `SigningSelectionRow`: −/+ dla każdego elementu (alternatywa bez drag, WCAG 2.2 SC 2.5.7), potem **bezpośrednio** Zmień (podpis) albo Edytuj (tekst/data), Usuń; przy dużym foncie rząd przewija się w bok | Edytuj/Zmień są dziś jednym tapnięciem; przeniesienie ich do „⋯” byłoby regresją. Nowy pasek zachowuje tę zaletę |
| Zoom a viewport (2.3) | `ZoomableDocumentTransformBox`: `scale` to mnożnik `graphicsLayer` nad stroną dopasowaną do viewportu; `onSizeChanged` zachowuje mnożnik i tylko ogranicza przesunięcie do nowych granic (komentarz w kodzie: klawiatura zmniejsza viewport, skala zostaje). `MinScale = 1`, `MaxScale = 4`, `DoubleTapScale = 2`. Box współdzielony z PostScan | Zachowanie samej wartości `scale` **to dzisiejsze kurczenie strony**: mniejszy viewport = mniejsza baza Fit = mniejszy element na ekranie. Kompensacja na poziomie mnożnika dochodzi do limitu 4× (przy 4× i bazie zmniejszonej o połowę potrzeba 8×) i musi przeliczyć przesunięcie. Rozwiązanie wybiera R6P |

**Granica dowodów:** stan kodu w tabeli pochodzi z analizy źródeł dla wersji 1.0 i czterech screenów Rafaela; w 2.1 każde twierdzenie z tabeli sprawdzono w `origin/main` `6b08b0ce`. Wersja 2.0 wykorzystuje również późniejsze makiety i opis przeskoku po sugestii. Nie uruchomiono aplikacji, kompilacji ani testów. Nie potwierdzono przyczyny ucięcia nagłówka faktury. Testy wymienione dalej są istniejącymi punktami rozszerzenia albo jawnie oznaczonymi propozycjami nowych testów.

## 2a. Uzasadnienie zewnętrzne (2.1)

Przegląd 22.10.2026: wytyczne (Apple HIG, NN/g, web.dev, Material 3), dokumentacja konkurencji (Adobe Fill & Sign, Apple Markup, Xodo), badanie HCI i wpisy z forów Adobe/App Store. Fora to anegdoty, nie statystyka; brak danych od użytkowników BeamDocs.

| Etap | Co mówią źródła | Wpływ na plan |
|---|---|---|
| R6 zoom przy pisaniu | Użytkownicy Adobe Fill & Sign skarżą się, że widok wraca do małego po tapnięciu pola i pisaniu; Acrobat desktop: dokument kurczy się przy pisaniu; Adobe radzi przybliżyć miejsce wypełniania | Najmocniej uzasadniony etap → pakiet A, przed gestami |
| R4 instrukcja | NN/g: informacja potrzebna do zadania ma być na ekranie; tooltipy nie działają na dotyku; ikony z etykietami; coach marki często zbędne | Instrukcja w stałym slocie; bez trwałej jednorazowej wskazówki; etykiety zamiast samych ikon |
| R8A skok układu | web.dev CLS: nieoczekiwane przesunięcia prowadzą do zgubienia miejsca i błędnych tapnięć; przesunięcie bezpośrednio po akcji jest akceptowalne, gdy związek jest jasny | **2.2: etap odrzucony przez Rafaela.** Przesunięcie po akcji użytkownika jest wg web.dev akceptowalne |
| R6A pisanie na kartce | Adobe i Markup piszą w polu na stronie; dolne pole jest nietypowe. Fora: znikający tekst po przejściu do innego pola, kasowany tekst RTL, wyłączone podpowiedzi klawiatury i wklejanie na Androidzie | Kierunek uzasadniony; ryzyko IME realne → spike R0S przed planem B |
| R2 wielkość | Adobe: względne kroki (małe/duże „A”), bez pt; skargi „tekst za duży do pola” | Kroki względne wystarczą; suwak opcjonalny; pt (R7) bez pilnej potrzeby |
| R3 pasek | Material 3: floating toolbar dla akcji kontekstowych, nadmiar do menu | Uzasadnione; główne akcje z etykietą tekstową |
| R1 ramka | Badania „fat finger”: palec zasłania cel; cele < ok. 9–10 mm coraz bardziej zawodne | Uzasadnione, niskie ryzyko |
| R5 pinch | Apple HIG: pinch zmienia zoom widoku *albo* skaluje zaznaczony obiekt — obie konwencje standardowe. Narzędzia PDF/rysunkowe: rozmiar adnotacji uchwytem, pinch = zoom | Pełne „zawsze dokument” nie jest wymuszone; wariant pośredni (S2) |
| R6B lupa | Shift (Vogel, Baudisch, CHI 2007): podgląd zasłoniętego miejsca obok palca wyraźnie zmniejsza błędy przy małych celach; Adobe Android pokazuje symbol lupy przy przytrzymaniu pola; Markup ma tylko ręczną lupę | Uzasadniona, ale zoom z R6 rozwiązuje większość problemu → P1 |
| R7 pt | Konkurencja w Fill & Sign nie pokazuje pt; brak skarg na brak pt | P2, osobny plan |
| R9 Undo | Skargi na skasowany tekst bez cofnięcia (Adobe), brak undo (RuneSigner) | Potrzeba realna; BeamDocs łagodzi ją pytaniem Zapisz/Odrzuć/Kontynuuj → P2 bez zmian |

Źródła: [Adobe Fill & Sign Android](https://www.adobe.com/devnet-docs/acrobat/android/en/forms.html), [Adobe Fill & Sign App Store](https://apple.co/37lABdt), [Acrobat — zoom przy pisaniu](https://community.adobe.com/t5/acrobat-discussions/fill-sign-causes-pdf-to-zoom-out-shrink/m-p/10255150), [Adobe — tekst ucięty w polu](https://community.adobe.com/t5/acrobat-reader-mobile-discussions/fill-and-sign/td-p/12710608), [Adobe — tekst na Androidzie](https://community.adobe.com/questions-15/cannot-fill-text-with-fill-sign-function-in-adobe-reader-mobile-for-android-3348), [Acrobat Users — samouczek](https://acrobatusers.com/tutorials/how-to-use-adobe-fill-sign-dc-mobile-app/), [Adobe — tekst skasowany](https://community.adobe.com/questions-671/deletes-text-when-i-try-to-edit-fill-sign-875513), [RuneSigner](https://apps.apple.com/app/id509859345), [Apple HIG — gesty](https://developer-rno.apple.com/design/human-interface-guidelines/inputs/touchscreen-gestures), [Apple Markup](https://support.apple.com/en-euro/119875), [pdf-tools — gesty](https://pdf-tools.com/docs/pdf-web-viewer/interface/touch), [Amadine — gesty](https://amadine.com/support/help-ios/workspace-and-program-interface-gestures), [Vogel, Baudisch — Shift](https://projects.csail.mit.edu/hci-reading/papers/chi2007-vogel.pdf), [Compose magnifier](https://developer.android.com/reference/kotlin/androidx/compose/foundation/magnifier.modifier), [NN/g — instructional overlays](https://www.nngroup.com/articles/mobile-instructional-overlay/), [NN/g — tooltips](https://www.nngroup.com/articles/tooltip-guidelines/), [web.dev — CLS](https://web.dev/articles/cls), [M3 Expressive toolbars](https://9to5google.com/2025/05/18/material-3-expressive-toolbars/).

## 3. Docelowy przepływ i model stanów

Jeden stan prezentacji wyprowadzony z sesji. Nie przechowywać niezależnych flag `showTools`, `showSelection` i `showHint`, które mogą pokazać sprzeczne operacje. Stan draftu, pole IME i podgląd mają jedno źródło treści.

**2.3 — oznaczenia pakietów:** **[A]** obowiązuje w pakiecie A (R1–R4, R6P, R6); **[B]** to wejście do osobnego planu pakietu B i **nie jest** wdrażane w A, nawet jeśli dotyczy plików zmienianych w A. Wpis bez oznaczenia nie istnieje — R3 wdraża wyłącznie [A].

| Stan | Dokument | Kompaktowy pasek / przejście | Pakiet |
|---|---|---|---|
| Ładowanie | Stabilny viewport | Nieaktywne sterowanie; po załadowaniu narzędzia | A |
| Narzędzia | Podgląd, brak zaznaczenia | Tekst · Data · Zaznacz · Podpis, bez osobnych dużych kafli | A |
| Umieszczanie | Oczekiwanie na tap pustej części strony | Wybrane narzędzie, krótka instrukcja, Anuluj | A |
| Zaznaczony tekst/data | Ramka, uchwyt, bez klawiatury | Edytuj · Rozmiar · ⋯ (Usuń) · Gotowe | A (2.3, proponowane) |
| Zaznaczony podpis | Ramka i uchwyt | Zmień · Rozmiar · ⋯ (Usuń, opcje zachowania) · Gotowe | A (2.3, proponowane) |
| Zaznaczone ✓ | Ramka i uchwyt | Rozmiar · ⋯ (Usuń) · Gotowe | A (2.3, proponowane) |
| Regulacja rozmiaru (2.3) | Zaznaczenie bez zmiany skali i położenia widoku; zmiana widoczna na żywo | Wstecz · − · + · Gotowe, z widoczną etykietą „Rozmiar”; regulacja zostaje otwarta przy kolejnych naciśnięciach | A (2.3, proponowane) |
| Draft tekstu/daty — A | Obecny podgląd na stronie, pole w `SigningTextDraftPanel` nad IME | Bez zmian w A; pigułka niewidoczna równocześnie z panelem draftu | A |
| Draft tekstu/daty — B | Aktywny input z kursorem dokładnie w miejscu elementu | Pasek nad IME: rozmiar, dostępne Anuluj i Gotowe | B |
| Przesuwanie / resize | Tymczasowa geometria; lupa po rozpoczęciu drag tylko w B | Bez nowych paneli i bez zmiany wysokości chrome | A (lupa: B) |
| Pinch dokumentu | Zmiana widoku, bez mutacji elementów | Po powiększeniu dostępny Fit; lupa wyłączona (B) | A (reguła gestów: B, R5) |
| Zapisywanie | Bieżący dokument, blokada mutacji | Informacja o zapisie; sukces → zwykły podgląd | A |
| Edycja niedostępna | Obecne wyjaśnienie | Wyjście bez narzędzi dodawania | A |

### Reguły przejść

1. **[A]** Uzbrojenie narzędzia czyści zaznaczenie; wybór istniejącego elementu wyłącza narzędzie. Tap istniejącego obiektu podczas dodawania wybiera go i nie tworzy duplikatu.
2. **[A]** Tekst → tap pustej strony → draft → Gotowe → zaznaczony element. Kolejny tap tła kończy zaznaczenie; niczego nie duplikuje. **[B]** Draft to fokus i klawiatura z wpisywaniem bezpośrednio na kartce.
3. **[A]** Zwykły tap istniejącego tekstu go zaznacza; „Edytuj” w pasku otwiera draft jednym tapnięciem (dostępne także dla TalkBack). Nie wprowadzać double tap powiększającego stronę w edytorze. **[B]** Kolejny tap zaznaczonego tekstu, bez przeciągnięcia, uruchamia edycję.
4. **[B]** W aktywnym inpucie jeden palec obsługuje kursor i zaznaczenie tekstu. Przesunięcie całego pola wymaga Gotowe i drag jego ramki/obiektu. Tap poza draftem nie przenosi już pola; zachowuje draft do Gotowe/Anuluj. To świadoma zmiana obecnego zachowania tap-to-move draftu (S3).
5. **[A]** Gotowe w drafcie stosuje zmianę w sesji; Gotowe przy zaznaczeniu i w regulacji rozmiaru kończy pracę z elementem (usuwa zaznaczenie) — nie zapisuje PDF; zapis wykonuje wyłącznie górne Zapisz. Zapisz pozostaje nieaktywne podczas draftu. Nie ma automatycznego zapisu ani zatwierdzania po utracie fokusu.
6. **[A]** Anuluj nowy draft usuwa niezastosowany element. Anuluj edycję istniejącego przywraca treść sprzed draftu. **[B]** Zmiana rozmiaru podczas wpisywania należy do tej samej transakcji draftu.
7. **[A]** Ponowny tap aktywnego narzędzia lub Anuluj wyłącza dodawanie. Po zakończonym wstawieniu narzędzie jest wyłączone.
8. **[A]** Skuteczna zmiana strony usuwa zaznaczenie i anuluje umieszczanie. **[B]** Przy otwartym drafcie pager jest zablokowany do Gotowe/Anuluj.
9. **[A]** IME Back chowa klawiaturę i zachowuje draft; dotknięcie pola ponownie ją otwiera. X zachowuje ochronę sesji Save/Discard/Keep editing. Nie dodawać niejawnego zapisu przy zamykaniu.
10. **[A]** Opcja zachowania jednorazowego podpisu i komunikat limitu pozostają dostępne. Opt-in jest jawny i domyślnie wyłączony; nie znika podczas upraszczania chrome.
11. **[A]** Fokus, pinch i Fit są stanami widoku; **[B]** lupa również. Nie zmieniają dirty state ani historii dokumentu.
12. **[A] (2.3, proponowane)** Systemowy Back, w kolejności: otwarte menu „⋯” → zamyka menu; regulacja rozmiaru → wraca do paska zaznaczenia i **zachowuje** zmianę rozmiaru; poza tymi stanami obowiązuje dotychczasowa ochrona niezapisanej sesji. „Wstecz” w pasku regulacji działa tak samo jak systemowy Back w tym stanie.
13. **[A] (2.3, proponowane)** TalkBack: fokus przenosimy tylko przy świadomym przejściu między trybami paska, nie przy każdej aktualizacji. Wejście w regulację → fokus na ustaloną kontrolkę regulacji; powrót → fokus na „Rozmiar”. Naciskanie −/+ (także na min/max) nie może gubić fokusu.

## 4. Wytyczne wizualne i instrukcje

### Dokument i kompaktowy pasek

- Papier jest głównym obszarem pracy. Usunąć ciężkie tła poszczególnych kafli; zachować ikony, czytelne etykiety narzędzi i cele minimum 48 dp.
- Jeden pasek zmienia zawartość zależnie od stanu. Nie dodawać równocześnie osobnego rzędu Edytuj/Usuń, paska dodawania i wielkiego przycisku Gotowe.
- Dla zaznaczenia (2.3): Edytuj/Zmień bezpośrednio, Rozmiar, menu dodatkowe, Gotowe; regulacja rozmiaru jako osobny stan tego samego paska. Pełna specyfikacja: sekcja 4b. Główne akcje mają etykietę tekstową, nie tylko ikonę.
- Rozmiar przy R2 jest względny („Rozmiar”; nazwa robocza 2.3, wcześniej „Wielkość”, ostateczne copy w R4), z krokami i dostępnym sterowaniem alternatywnym. Pt pojawiają się dopiero po R7. Suwak odłożony; jeśli powstanie, nie zmienia geometrii zaznaczenia w chwili samego otwarcia.
- Menu „⋯”: Usuń oraz właściwe opcje zachowania podpisu. Edytuj i Zmień **nie** trafiają do menu (2.3). Usuwanie nie może dominować wizualnie nad kończeniem edycji.
- Przy IME ten sam właściciel paska umieszcza go nad klawiaturą. Głównego inputu nie duplikować w pasku. Anuluj draft jest bezpośrednio dostępne.
- Adaptacja układu (2.3): wszystkie cztery narzędzia pozostają widoczne i podpisane; układ dobieramy do dostępnej szerokości i wysokości — w pionie przy dużym foncie 2×2, w poziomie istniejąca kolumna boczna zamiast dwóch rzędów. Nie upychać akcji przez zmniejszanie fontu lub celów dotyku. Szczegóły: sekcja 4b.
- Rezerwa wysokości wynika z mierzonej konfiguracji, języka i skali tekstu. W obrębie tej samej konfiguracji zmiana zaznaczenia, regulacji rozmiaru lub instrukcji nie zmienia constraints PDF. Nie rezerwować stale wysokości największej dawnej karty. (2.3: karta sugestii nazwy jest poza tą regułą — R8A odrzucony.)
- Zachować tokeny `BeamUi`, `BeamColors`, `BeamRadius`, `BeamIcons`; dla zmienionej powierzchni paska zaktualizować UI System. Nie wymuszać ciemnego motywu tylko dlatego, że taki mają makiety (wyjątek tylko jako świadomie wybrany wariant K3 w R0V).

### Wpisywanie bezpośrednio na kartce — [B]

- Aktywne pole jest wizualnie zintegrowane z umieszczanym tekstem: kursor, zaznaczenie i wpisywane znaki w tym samym miejscu, bez drugiego obrazu tych znaków pod spodem.
- Zwykły tekst jest zaznaczonym obiektem; aktywny tekst jest prawdziwym polem edycyjnym. Kursora nie symulować animacją na bitmapie.
- Rozmiar eksportowany i powiększenie widoku pozostają oddzielne. Jeżeli tekst jest za mały do wpisywania, odsłonić/przybliżyć miejsce pracy zamiast powiększać tekst w PDF.
- Po otwarciu IME zachować punkt pracy. Ruch widoku wykonuje się raz po ustabilizowaniu geometrii, później tylko gdy kursor wyszedł poza bezpieczny obszar. Nie centrować strony przy każdym znaku.
- Narzędzia kolorów/fontów z mockupu nie są częścią wydania.

### Lupa i precyzja — [B]

- Lupa pojawia się po rozpoczęciu faktycznego drag/resize elementu, a nie przy każdym dotknięciu. Pokazuje otoczenie punktu pracy z aktualnym elementem.
- Jest odsunięta od palca i nie zasłania docelowego miejsca. Przełącza stronę przy krawędzi; nie wychodzi pod nagłówek, IME ani dolny pasek. W małym viewportcie może się ukryć; gest i sterowanie alternatywne pozostają dostępne.
- Początkowe parametry do prototypu: średnica 96–120 dp, powiększenie około 1,5–2× względem bieżącego widoku, odległość od palca dobrana na urządzeniu. To propozycje, nie sztywna specyfikacja. Rozmiar i zaokrąglenie lupy platformowej są konfigurowalne od API 29, czyli od `minSdk` (2.3).
- **2.1/2.3:** lupa wyłącznie platformowa (`Modifier.magnifier`). Od decyzji Rafaela z 23.10.2026 `minSdk = 29`, więc lupa jest dostępna na każdym wspieranym urządzeniu; nie ma wariantu „bez lupy” dla starszych API. Bez własnego próbkowania renderu/cache i bez kopii bitmap. Nie może generować pełnego PDF co klatkę ani zapisywać zrzutów na dysk.
- Działanie lupy w oknie z `FLAG_SECURE` (Detail) sprawdzić na A065 w R6B; jeśli lupa jest pusta lub czarna, etap zatrzymać i opisać.
- Przy pinch, zakończeniu/anulowaniu gestu, zmianie strony, App Lock i wyjściu lupa znika. W inpucie tekstowym używać zachowania kursora platformy; nie nakładać jednocześnie lupy obiektowej.
- Pomocniczy celownik oznacza faktyczny punkt zakotwiczenia. Linie sugerujące wykrycie formularza/snap nie są dodawane bez takiej funkcji.

### Podpowiedzi i tooltipy

- Instrukcja umieszczania jest krótka i trwała do działania/anulowania: „Dotknij dokumentu, aby wpisać tekst”, „Dotknij miejsca na datę”, „Dotknij miejsca, które chcesz zaznaczyć”. Nie wygasa sama.
- Umieszczenie w stałym obszarze chrome poza papierem. Dymek z grotem tylko gdy rzeczywiście wskazuje aktywną kontrolkę; przy małym ekranie prosty tekst z Anuluj. Wyświetlenie/zniknięcie nie przelicza rozmiaru strony.
- **2.1:** bez jednorazowej wskazówki przesuwania i bez trwałej flagi „obejrzane”. NN/g: coach marki są często zbędne; nowa trwała preferencja to konfiguracja o wartości „nice-to-have”. Ewentualny powrót wymaga osobnej decyzji.
- Tooltip po przytrzymaniu tylko uzupełnia etykietę (np. „Dopasuj stronę”). Główne akcje mają widoczny tekst; tooltip nie jest jedynym nośnikiem znaczenia (NN/g: tooltipy nie działają niezawodnie na dotyku).
- TalkBack ogłasza nowy tryb raz, udostępnia Anuluj, dodanie na środku strony, przesunięcie/resize bez drag. Przy 200% fontu instrukcja może się zawijać.
- „Ptaszek” → „Zaznacz” w wartości PL, z zachowaniem klucza, jeśli znaczenie techniczne się nie zmienia.

### Ramka, uchwyt i ruch

- Wyjściowe parametry do QA: odsunięcie ramki 3–4 dp, obrys 1,5–2 dp, uchwyt 18–20 dp; hitbox minimum 48 dp niezależnie od zoomu. Uchwyt nie zasłania liter.
- Rysowanie i hit testing używają wspólnej polityki; przy krawędziach uchwyt pozostaje osiągalny. Kroki −/+ w pasku i akcje dostępności zapewniają alternatywę.
- Ramka, kursor, lupa, celownik, tooltip i pasek nigdy nie trafiają do eksportu.
- Przejścia paska używają istniejących tokenów ruchu i respektują reduced motion. Nie animować zmiany rozmiaru PDF w odpowiedzi na zniknięcie karty. Skala nie zmienia się od samego zaznaczenia.

## 4a. Kierunek wizualny edytora (2.2)

### Diagnoza obecnego stanu

Na podstawie screenów Rafaela z A065 (22.10.2026): zwykły Detail i edytor „Wypełnij i podpisz” z uzbrojonym narzędziem Tekst.

- Edytor wygląda prawie jak zwykły podgląd: te same cztery kafle na dole, ta sama strona, a zmienia się tylko wypełnienie jednego kafla. Wejście w tryb edycji jest słabo odczuwalne.
- Cztery równe, wypełnione kafle (ok. 70 dp) dominują dół ekranu i czytają się jak siatka ustawień, a nie jak narzędzia.
- Biały papier na prawie białym tle z cienką ramką sprawia, że strona wygląda płasko: kontrast między papierem a tłem jest mały.
- Strona zajmuje ok. 55–60% wysokości, a nad dolnym paskiem zostaje pusty pas.
- Instrukcja to mały szary przypis z ikoną (i).
- „Zapisz” to szary tekst; nie ma wyraźnego stanu „jest co zapisać”.

### Zasady niezależne od wariantu

Wynikają z „Design North Star” w UI System: spokojna hierarchia, mało szumu, precyzja.

- Tryb edycji wizualnie odróżnia się od podglądu: inna powierzchnia narzędzi i przejście chrome z istniejącymi tokenami ruchu (reduced motion respektowany).
- Strona jest większa: mniejsze marginesy boczne, bez zbędnej rezerwy chrome, z zachowaniem proporcji strony (całej strony nie da się pokazać bez kadrowania i jednocześnie wypełnić wysokiego telefonu). Geometria pozostaje stała w obrębie konfiguracji. **Właściciel: R3** (rezerwa w `DetailChromeMetrics`).
- Papier oddziela od tła miękka elewacja zamiast samej linii. **2.3: odłożone do R8 (pakiet C)** — wygląd papieru należy do współdzielonego viewera i zmieniłby też zwykły Detail; K2V w pakiecie A tego nie obejmuje.
- Instrukcja to czytelna pigułka z Anuluj w stałym slocie poza papierem. **Właściciel: R4.** Tekst instrukcji nie mniejszy niż zwykła treść UI (render R0V pokazał, że sama kapsuła nie zapewnia czytelności).
- „Zapisz” po pierwszej zmianie staje się wypełnionym przyciskiem Sage; przed zmianami i przy otwartym drafcie jest nieaktywny. **Właściciel: R4** (`DetailEditorTopBar.kt`); semantyka `canSave` bez zmian.
- Zaznaczenie: ramka odsunięta od treści, jeden uchwyt (R1).
- Narzędzia zachowują etykiety tekstowe (NN/g); ikony bez etykiet tylko jako dodatek.
- Zwykły Detail zostaje z kaflami zatwierdzonymi 2026-10-10 (wariant 3 z czterech renderów Compose). Pływający pasek odrzucono wtedy dla Detail, bo kolidował z dolną nawigacją. Edytor nie ma dolnej nawigacji, więc ten argument go nie dotyczy, a inna powierzchnia narzędzi jest tu zaletą: sygnalizuje tryb.

### Warianty do porównania w R0V

| Wariant | Opis | Za | Przeciw |
|---|---|---|---|
| K0 — obecny | Cztery wypełnione kafle w dokowanej powierzchni | Zatwierdzony, spójny z Detail | Oceniony jako „nudny”; tryb edycji niewyraźny |
| K1 — płaski pasek narzędzi | Ta sama dokowana powierzchnia, ale jeden niski wiersz: ikona nad etykietą, bez wypełnień kafli; aktywne narzędzie ze wskaźnikiem Sage, jak aktywny wskaźnik M3 navigation bar | Najmniejsza zmiana, zgodna z decyzją 10-10; więcej miejsca dla strony | Nadal blisko obecnego wyglądu |
| K2 — pływająca pigułka narzędzi | M3 floating toolbar tylko w edytorze: zaokrąglona pigułka nad dolną krawędzią z czterema narzędziami i etykietami. Po zaznaczeniu ta sama pigułka zmienia zawartość: typ · wielkość · menu · Gotowe | Wyraźny tryb „narzędzia”; nowoczesny; M3 przewiduje floating toolbar dla akcji kontekstowych; naturalnie realizuje R3 | Nowy wzorzec w aplikacji; trzeba sprawdzić 200% fontu, DE i landscape |
| K3 — K2 + ciemny stół roboczy | Jak K2, a tło wokół papieru w edytorze jest grafitowe niezależnie od motywu; papier zostaje biały | Najmocniejszy sygnał trybu edycji; najbliżej makiet kolegi | Wymusza ciemne tło w jasnym motywie — świadoma decyzja produktowa; mniejsza spójność z resztą aplikacji |
| K2V — K2 w wariancie vibrant (dodany po researchu) | Jak K2, ale pigułka ma tło `primaryContainer` (Sage), a aktywne narzędzie wskaźnik `primary` | Sygnał trybu w obu motywach bez przyciemniania ekranu; tylko istniejące tokeny | Subtelniejszy w jasnym motywie |

**Wybór (22.10.2026): K2V** — szczegóły w „Decyzja: K2V” niżej. Pierwotna rekomendacja przed renderami brzmiała: K2 jako główny kandydat, K3 gdyby było „za mało”, K1 jako fallback.

### Decyzja: K2V — pływająca pigułka w wariancie vibrant (Rafael, 22.10.2026) — ZASTĄPIONA 24.10.2026 przez „Decyzja 2.4”

Wybrana z renderów Compose na A065 (R0V): K0–K3 oraz K2V, w jasnym i ciemnym motywie PL i w DE 200%. Rendery i test renderujący leżą lokalnie w ignorowanym `qa-fill-look-probe/` w głównym checkoucie.

**Specyfikacja kierunku:**

- **Kolory:** pigułka ma tło `primaryContainer` (Sage), treść `onPrimaryContainer`. Aktywne narzędzie dostaje wskaźnik `primary` z ikoną `onPrimary`. W Material vibrant to po prostu `primaryContainer`, więc nie dodajemy nowych kolorów.
- **Kształt:** pigułka tylko w edytorze, nad dolną krawędzią, bez obramowania, z elewacją `raised`.
- **Stan narzędzi:** cztery narzędzia z etykietami, w tej samej kolejności co dziś: Tekst, Data, Zaznacz, Podpis. Zmienia się wygląd, nie układ.
- **Stan zaznaczenia (2.3, zastępuje układ z renderów):** Edytuj/Zmień · Rozmiar · ⋯ · Gotowe; regulacja: Wstecz · − · + · Gotowe (sekcja 4b). Gotowe to wypełniony przycisk `primary` na końcu paska, jako jedyna wyróżniona akcja. Render pokazywał „typ · − Wielkość + · ⋯ · Gotowe” — etykieta typu niczego nie robi i zabiera miejsce, a Edytuj/Zmień trafiały do menu, co cofało dzisiejszy bezpośredni dostęp.
- **Instrukcja:** pigułka w standardowej powierzchni nad paskiem, z Anuluj (R4).
- **Wspólne zasady z 4a:** większa strona (R3), „Zapisz” Sage po pierwszej zmianie (R4), ramka zaznaczenia odsunięta z jednym uchwytem (R1); elewacja papieru odłożona do R8.
- **Duży font (2.3):** render DE 200% uciął „Fertig” do „Fert”. Reguła adaptacji jest w sekcji 4b: pełne etykiety i widoczne Gotowe przez zmianę układu (2×2 w pionie, kolumna boczna w poziomie), nie przez chowanie narzędzi do menu. Nie zmniejszać fontu ani celów dotyku.
- **Granice renderów R0V:** arkusz jest wyborem stylistycznym, nie wzorcem ekranu. Napis na kartce w próbie używał `17.sp`, więc przy 200% zawyżał tekst dokumentu (w aplikacji tekst na stronie to bitmapa w koordynatach strony, niezależna od fontu UI). Kontenery −/+/… miały 40 dp jako statyczne elementy; docelowy pasek trzeba zmierzyć z rzeczywistymi kontrolkami i celami ≥48 dp, bez nakładania się rozszerzonych obszarów dotyku.
- **Widoczność:** pigułka nie chowa się przy przesuwaniu i zoomie strony. Jeśli kiedyś miałaby się chować, nigdy przy TalkBack (tak robi Material).
- **Implementacja:** Compose ma `HorizontalFloatingToolbar` z `vibrantFloatingToolbarColors`, ale jako eksperymentalne API Material 3 Expressive. Repo (BOM 2026.06.01) jeszcze go nie używa. Decyzja w R3: własna pigułka na tokenach BeamDocs (jak w renderach) albo pierwszy `@OptIn(ExperimentalMaterial3ExpressiveApi)` — z uzasadnieniem w UI System.
- **K2V w ciemnym motywie** wyróżnia się najwyraźniej. W jasnym jest subtelniejsza (blada Sage), ale nadal odróżnia edytor od podglądu.

### Decyzja 2.4: K1 Grafit + pływający pasek akcji A1 (Rafael, 24.10.2026)

**Zastępuje** „Decyzja: K2V” powyżej oraz układy paska U2, U4–U8 i zachowania B3, B5 oraz część B8 o trybie regulacji z sekcji 4b. Źródło: płótno wariantów (szkice HTML: K1, K1V, K2V, kolory, menu FAB, przemiana docku, pasek przy elemencie A1–A3 i B1–B3) oraz render Compose K1 Grafit/Odwrócony na A065 (`qa-fill-look-probe/bar-look/`, ignorowane). Rafael odrzucił pigułkę, bo nie pasuje do płaskich pasków reszty aplikacji, a zielony kontener w ciemnym motywie uznał za wątpliwy. Jako punkt odniesienia pokazał edytor innej aplikacji PDF z pływającym paskiem nad elementem. Kopiujemy wzorzec, nie wygląd.

- **Dolny pasek (K1 Grafit):** płaski, dokowany na całą szerokość jak dock w Detail. Tło: jasny `#E8EDF3`, ciemny `#27334A` (wartości `surfaceRaised`). Zawsze pokazuje cztery narzędzia z etykietami: Tekst · Data · Zaznacz · Podpis. Nie zmienia zawartości po zaznaczeniu, więc geometria strony zostaje stała (G1). Aktywne narzędzie ma neutralny wskaźnik i pogrubioną etykietę, bez zieleni. Zielone są tylko akcje kończące: „Gotowe” i „Zapisz”. Wiersz z nazwą trybu nad narzędziami („Wypełnianie · strona 1 z 4”) był w renderze; jest opcjonalny, decyzja w R3.
- **Pasek akcji przy elemencie (A1):** pojawia się po zaznaczeniu, tuż nad elementem, ze strzałką wskazującą element. Gdy nad elementem brak miejsca, przechodzi pod niego (A3). Ciemna powierzchnia `#20262D` w obu motywach, bo leży na białym papierze. Same ikony, cele dotyku co najmniej 48 dp, etykieta w semantyce i podpowiedź po przytrzymaniu.
  - tekst i data: Edytuj · Zmniejsz · Powiększ · Usuń · Gotowe;
  - podpis: Zmień · Zmniejsz · Powiększ · Usuń · Gotowe;
  - ptaszek: Zmniejsz · Powiększ · Usuń · Gotowe.
  - Zmniejsz i Powiększ to krok ×1,10 z R2 (`ResizeFactor`, `resizeReach`); na granicy przycisk jest nieaktywny. Nie ma osobnego trybu „Rozmiar” ani menu „⋯”: Usuń jest bezpośrednio w pasku.
  - Gotowe odznacza element i niczego nie zapisuje. Tap tła też odznacza (B9).
- **Otwarte w R3 (T):** zachowanie paska A1 przy zoomie i przesuwaniu strony (podąża za elementem albo chowa się na czas gestu), przy elemencie wyższym niż wolne miejsce, w poziomie i przy DE 200% (pasek musi zmieścić się w szerokości strony); fokus TalkBack po zaznaczeniu; zmierzony kontrast `#20262D` na białym papierze i ikon na nim.
- **Właściciele przy wdrożeniu (R3):** `BeamDocs_UI_System.md` — wpis z jawnym supersedes reguły „akcje nad paskiem narzędzi, nie nad tekstem” (S5) i wyboru K2V; `BeamDocs_Project_Memory.md` — decyzja produktu.

### Wnioski ze źródeł (22.10.2026)

| Wniosek | Źródło | Wpływ |
|---|---|---|
| Floating toolbar jest do akcji związanych z bieżącą stroną. Domyślnie ma kolor „standard” (`surfaceContainer`); vibrant (`primaryContainer`) ustawia się świadomie | Material Components — FloatingToolbar | Uzasadnia K2V |
| Vibrant jako sygnał tymczasowej zmiany trybu, np. edycji | 9to5Google o M3 Expressive (z drugiej ręki; nie ma tego w dokumentacji komponentu) | Wspiera K2V; nie traktować jako normy |
| Przy braku miejsca elementy przechodzą do menu przepełnienia z etykietami | Material Components — FloatingToolbar | Wzorzec dopuszczalny dla akcji drugorzędnych; **2.3:** dla DE 200% plan wybiera zmianę układu (sekcja 4b, D1–D6), bo narzędzia i główne akcje mają zostać widoczne |
| Chowanie przy przewijaniu jest wyłączone przy TalkBack | Material Components — FloatingToolbar | Reguła widoczności |
| Ukryte tryby powodują pomyłki; krótkotrwałe tryby mniej | NN/g — modes | K2V jako widoczny wskaźnik trybu; narzędzie wyłącza się po wstawieniu (już tak jest) |
| Przebudowa edytora Google Photos (kategorie narzędzi) spotkała się z oporem; Google testuje przywrócenie podstawowych narzędzi na dół | 9to5Google, Android Authority | Zmieniamy wygląd, nie kolejność i nazwy narzędzi |
| iOS 26: pływające, grupowane paski; jedna wyróżniona akcja na końcu | MacStories, Apple Landmarks, poradnik z drugiej ręki | Gotowe jako jedyny wypełniony przycisk na końcu |
| Adobe wycofał osobną aplikację Fill & Sign i przeniósł funkcję do dolnego paska Acrobat Reader | Adobe Community, Adobe HelpX | Potwierdza edycję w tym samym podglądzie |

Źródła: [Material Components — FloatingToolbar](https://raw.githubusercontent.com/material-components/material-components-android/master/docs/components/FloatingToolbar.md), [9to5Google — M3 Expressive toolbars](https://9to5google.com/2025/05/18/material-3-expressive-toolbars/), [composables.com — HorizontalFloatingToolbar](https://composables.com/jetpack-compose/androidx.compose.material3/material3/components/HorizontalFloatingToolbar.md), [NN/g — UI modes](https://www.nngroup.com/videos/ui-modes-modals/), [NN/g — spring-loaded modes](https://www.nngroup.com/alertbox/springload.html), [9to5Google — edytor Google Photos](https://9to5google.com/2025/09/05/google-photos-editor-redesign-android/), [Android Authority — wycofanie redesignu](https://www.androidauthority.com/google-photos-redesign-reverse-3650090), [MacStories — iOS 26](https://www.macstories.net/stories/ios-and-ipados-26-the-macstories-review/3), [Apple — Landmarks toolbars](https://developer.apple.com/documentation/swiftui/landmarks-refining-the-system-provided-glass-effect-in-toolbars.md), [Adobe Community — wycofanie Fill & Sign](https://community.adobe.com/announcements-14/adobe-retires-fill-sign-switch-to-acrobat-reader-6729), [Adobe HelpX — migracja](https://helpx.adobe.com/acrobat/migrating-from-fill-and-sign.html).

### Makiety kolegi (22.10.2026) — co przyjmujemy

Trzy makiety są koncepcjami, nie zrzutami z aplikacji: treść dokumentu różni się między ekranami. Są referencją kierunku, nie specyfikacją.

**Przyjmujemy:**

- Pisanie na kartce z kursorem; strona nie kurczy się przy klawiaturze (ekran 2 → S1/S4, pakiet B).
- Ramka odsunięta od tekstu z jednym uchwytem; licznik strony poza kartką (ekran 3 → R1, R8).
- Wyraźne „Gotowe” z etykietą i wypełnione „Zapisz” (ekran 1 → R3, 4a).
- Lupa odsunięta od palca, z celownikiem (ekran 1 → R6B, P1).

**Nie przyjmujemy:**

- Ośmiu uchwytów: uchwyty na środkach boków sugerują rozciąganie nieproporcjonalne, a BeamDocs skaluje proporcjonalnie.
- Linii pomocniczych przez stronę ani podkreślenia całego pola: sugerują snap lub rozpoznanie formularza.
- Kolorów pisma, „12 pt” przed R7, Cofnij/Ponów przed R9.
- Uchwytu arkusza: sugeruje przeciągany panel.
- Braku Anuluj przy pisaniu, zatwierdzenia ✓ bez etykiety, trzech rzędów w „kompaktowym” pasku.
- Aktywnego „Zapisz” przy otwartym drafcie.

## 4b. Specyfikacja UX pakietu A (2.3)

Jedno miejsce opisujące zachowanie edytora po pakiecie A — do oceny przez Rafaela przed kodowaniem. Pozostałe sekcje odsyłają tutaj; przy sprzeczności dla pakietu A obowiązuje 4b. Pakiet B (pisanie na kartce, nowa reguła pinch, lupa) nie jest tu opisany; czeka na R0S.

**Statusy:**

- **Z — zatwierdzone** przez Rafaela albo obecne, zatwierdzone zachowanie aplikacji, które A zachowuje (źródło w nawiasie).
- **P — propozycja do zatwierdzenia:** rekomendacja agentów (Claude i kolega, 23.10.2026). Zbieżność ocen nie jest decyzją; Rafael zatwierdza albo odrzuca przed etapem.
- **T — do sprawdzenia technicznego:** wymagany efekt jest ustalony, sposób albo wartość potwierdza R6P, render lub urządzenie. Wynik może zmienić zapis.

**2.4 (24.10.2026):** wiersze U2 i U4–U8 oraz B3, B5 i część B8 o trybie regulacji są **zastąpione** przez sekcję 4a „Decyzja 2.4” (dolny pasek K1 Grafit zawsze z narzędziami, akcje w pływającym pasku A1 przy elemencie). E2 dla paska A1: widoczne etykiety zastępuje etykieta w semantyce i podpowiedź po przytrzymaniu. D2–D6 dotyczą już tylko dolnego paska narzędzi. Pozostałe wiersze obowiązują.

### Układy paska

| ID | Stan | Zawartość | Status | Etap |
|---|---|---|---|---|
| U1 | Narzędzia | Tekst · Data · Zaznacz · Podpis; ikona + etykieta; kolejność bez zmian | Z (K2V, 22.10) | R3 |
| U2 | Wygląd paska | Pływająca pigułka tylko w edytorze: tło `primaryContainer`, treść `onPrimaryContainer`, aktywne narzędzie `primary`/`onPrimary`, elewacja `raised`; nie chowa się przy pan/zoom ani przy TalkBack | Z (K2V, 22.10) | R3 |
| U3 | Umieszczanie | Instrukcja w pigułce nad paskiem z Anuluj; aktywne narzędzie wyróżnione kolorem i stanem semantycznym | Z (K2V); brzmienie instrukcji P | R4 |
| U4 | Zaznaczony tekst/data | Edytuj · Rozmiar · ⋯ · Gotowe | P | R3 |
| U5 | Zaznaczony podpis | Zmień · Rozmiar · ⋯ · Gotowe | P | R3 |
| U6 | Zaznaczone ✓ | Rozmiar · ⋯ · Gotowe | P | R3 |
| U7 | Regulacja rozmiaru | Wstecz · − · + · Gotowe, z widoczną etykietą „Rozmiar”; bez suwaka (może wrócić po teście na urządzeniu) | P | R3 (kroki: R2) |
| U8 | Menu „⋯” | Usuń; dla podpisu opcje zachowania; Edytuj i Zmień nie trafiają do menu | P | R3 |
| U9 | Draft tekstu/daty | Obecny `SigningTextDraftPanel` nad IME bez zmian; pigułka nie jest widoczna równocześnie z panelem | Z (zakres A + R0S, 22.10) | — |
| U10 | Nazwa „Ptaszek” → „Zaznacz” | Zmiana wartości PL, klucz bez zmian | Z (K2V, 22.10) | R4 |

### Zachowanie akcji

| ID | Akcja | Zachowanie | Status | Etap |
|---|---|---|---|---|
| B1 | Edytuj | Otwiera draft istniejącego tekstu/daty jednym tapnięciem | Z (obecne zachowanie); miejsce w pigułce P | R3 |
| B2 | Zmień | Otwiera wybór źródła podpisu jednym tapnięciem | Z (obecne); miejsce w pigułce P | R3 |
| B3 | Rozmiar | Przełącza pasek w regulację; nie zmienia elementu, skali ani położenia widoku | P | R3 |
| B4 | − / + | Mnożnik 1/1,10 i 1,10 bieżącego rozmiaru, punkt zakotwiczenia zachowany, istniejący clamp; na min/max akcja nieaktywna ze stanem w semantyce; ta sama polityka w akcjach dostępności ramki | Z (Rafael, 24.10: 1,10 zamiast proponowanego 1,05); wartość — T na urządzeniu | R2 |
| B5 | Wstecz (regulacja) | Wraca do paska zaznaczenia i zachowuje zmianę rozmiaru | P | R3 |
| B6 | Gotowe | Draft: stosuje zmianę. Zaznaczenie i regulacja: kończy pracę z elementem (odznacza). Nigdy nie zapisuje PDF | Z (draft, zaznaczenie — obecne); regulacja P | R3 |
| B7 | Zapisz | Jedyny zapis PDF; nieaktywne bez zmian i przy otwartym drafcie; po pierwszej zmianie wypełnione Sage | Z (semantyka obecna; wygląd K2V, 22.10) | R4 |
| B8 | Systemowy Back | Otwarte menu → zamyka menu; regulacja → pasek zaznaczenia z zachowaną zmianą; poza tym dotychczasowa ochrona niezapisanej sesji | P | R3 |
| B9 | Tap tła przy zaznaczeniu | Kończy zaznaczenie, niczego nie wstawia | Z (obecne) | — |
| B10 | Cofnij/Ponów | Brak w A; R9 ma wyższy priorytet niż R7 w dalszym rozwoju, osobny plan | Z (zakres A + R0S); priorytet P | R9 |

### Adaptacja

| ID | Sytuacja | Reguła | Status | Etap |
|---|---|---|---|---|
| D1 | Zasada | Wszystkie akcje danego stanu pozostają widoczne i podpisane; układ wynika z dostępnej szerokości i wysokości | P | R3 |
| D2 | Pion, duży font lub wąski ekran — narzędzia | Jeden rząd → 2×2 na tej samej powierzchni Sage | P | R3 |
| D3 | Pion — zaznaczenie i regulacja | Jeden rząd → 2×2; Gotowe zawsze widoczne z pełną etykietą | P; czy jeden rząd mieści się przy 360 dp PL 100% — T (render) | R3 |
| D4 | Poziom | Istniejąca kolumna boczna zamiast dwóch rzędów | P; dostępna wysokość — T | R3 |
| D5 | Zakazy | Bez zmniejszania fontu i celów dotyku | Z (zasady repo) | R3 |
| D6 | Zakazy | Bez ucinania etykiet, przewijania paska w bok (dziś `SigningSelectionRow` przewija) i chowania narzędzi do menu | P | R3 |

### Geometria dokumentu

| ID | Sytuacja | Co pozostaje nieruchome | Status | Etap |
|---|---|---|---|---|
| G1 | Zmiana stanu paska (narzędzia ↔ umieszczanie ↔ zaznaczenie ↔ regulacja) | Strona, skala i przesunięcie. Rezerwa wysokości = największy stan paska w danej konfiguracji (język, font, orientacja) | Z (obecna reguła geometrii docka); dobór rezerwy dla 2×2 P | R3 |
| G2 | Samo zaznaczenie | Skala widoku | Z (obecna reguła) | — |
| G3 | Otwarcie klawiatury (draft) | Edytowany element zachowuje **rozmiar na ekranie**; widok przesuwa się tylko tyle, ile trzeba, żeby odsłonić element nad panelem; bez Fit | Z (S1, 22.10); mechanizm T (R6P) | R6 |
| G4 | Zamknięcie klawiatury, IME Back, Gotowe | Rozmiar ekranowy i punkt pracy; brak automatycznego Fit | Z (S1); T (R6P) | R6 |
| G5 | Zoom 1×, 2×, 4× | G3–G4 obowiązują przy każdym; limit 4× nie powoduje skoku | T (R6P) | R6 |
| G6 | Dolna część strony przy otwartej klawiaturze | Osiągalna przez pan; poprawne ograniczenia przesuwania | T (R6P) | R6 |
| G7 | Dopasuj stronę | Widoczne przy powiększeniu, w stałym miejscu chrome poza papierem; resetuje scale/pan strony, nie dotyka elementów ani dirty state | Fit Z (kierunek 2.0); miejsce P | R6 |
| G8 | Przybliż element | Jawna akcja; bez automatycznego zwiększania zoomu według progu czytelności | P (2.3 usuwa auto-próg) | R6 |
| G9 | Inne hosty | PostScan i zwykły podgląd bez zmiany zachowania zoomu | Z (granice planu) | R6P/R6 |

### Dostępność

| ID | Reguła | Status | Etap |
|---|---|---|---|
| E1 | Cele dotyku ≥48 dp w każdym układzie i przy każdym zoomie, mierzone na rzeczywistych kontrolkach, bez nakładania się rozszerzonych obszarów | Z (zasady repo) | R1/R3 |
| E2 | Każda akcja paska ma widoczną etykietę; − / + mają opis w semantyce (np. „Zmniejsz podpis”) | Z (etykiety: K2V); brzmienie P | R3/R4 |
| E3 | Fokus TalkBack przenosimy tylko przy świadomym przejściu trybów paska: wejście w regulację → ustalona kontrolka; powrót → „Rozmiar”; −/+ (także na min/max) nie gubią fokusu | P | R3 |
| E4 | Nowy tryb ogłaszany raz; Anuluj, dodanie na środku strony oraz move/resize przez akcje dostępności | Z (obecne) | R3/R4 |
| E5 | Kolejność fokusu: instrukcja, akcje paska, Gotowe | P | R3/R4 |
| E6 | Kontrast zmierzony: tekst ≥4,5:1, granice i stany ≥3:1 — szczególnie blada Sage w jasnym motywie | Z (zasady); pomiar T | R3 |
| E7 | Przejścia paska respektują reduced motion | Z (zasady repo) | R3 |

Ręcznego TalkBack nie da się sprawdzić na A065; E3–E5 weryfikuje test semantyki, a brak ręcznej próby trzeba wpisać w raporcie jako lukę.

### Odbiór pakietu A

Status listy: **P** (Rafael zatwierdza kryteria razem z 4b). Każdy scenariusz na A065, PL i DE, font 100% i 200%, jasny i ciemny motyw, chyba że opisano inaczej. Statyczny render nie zamyka odbioru.

| ID | Scenariusz | Musi zajść |
|---|---|---|
| O1 | Tekst → instrukcja → tap → wpisanie „Te” → Gotowe | Element zaznaczony, litery niezasłonięte, uchwyt osiągalny |
| O2 | Zaznaczony tekst → Edytuj → zmiana → Gotowe | Draft otwiera się jednym tapnięciem |
| O3 | Zaznaczony podpis → Rozmiar → 5 × „+” → Wstecz | Rozmiar zachowany, widok nieruchomy, dostępne Zmień |
| O4 | Regulacja → systemowy Back; osobno: otwarte menu → Back | Powrót do paska zaznaczenia z zachowaną zmianą; menu zamyka się jako pierwsze |
| O5 | „+” na „Te” i na długim tekście; min/max | Porównywalny względny skok; nieaktywna akcja na granicy |
| O6 | Przy 1×, 2× i 4×: Edytuj → klawiatura → IME Back → Gotowe | Element ma ten sam rozmiar na ekranie (tolerancja z R6P), jest widoczny nad panelem, brak Fit |
| O7 | Element przy dolnej krawędzi strony → klawiatura | Element widoczny; dół strony osiągalny |
| O8 | Przełączanie narzędzia, zaznaczenia i regulacji | Granice strony identyczne przed i po (pomiar) |
| O9 | DE 200% w pionie, A065 i viewport ok. 360 dp | Pełne etykiety, Gotowe widoczne, cele ≥48 dp |
| O10 | Poziom | Kolumna boczna, wszystkie akcje dostępne |
| O11 | Test semantyki | Fokus zgodnie z E3–E5 |
| O12 | Zapis → ponowne wejście → eksport w niezależnym viewerze | Te same elementy i rozmiary; brak ramek i chrome w PDF |
| O13 | Powiększenie → Dopasuj stronę | Reset widoku, brak dirty state |
| O14 | PostScan i zwykły podgląd | Zoom zachowuje się jak przed zmianą |

## 5. Architektura i odpowiedzialność

### Podział modułów

- `:feature:document` nadal posiada nagłówek, dock, układ podglądu, akcję zapisu i otwieranie źródeł podpisu.
- `:feature:signatures` posiada stan edycji, wybór, operacje na obiektach, draft i elementy nakładane na stronę.
- `:ui:signing-contract` przekazuje wyłącznie potrzebny stan i polecenia między modułami. Bez zależności feature → feature.
- `:ui:document-contract` / `:ui:pdf-viewer` pozostają właścicielami transformacji widoku oraz geometrii workspace. Nie tworzyć drugiego zoom state w edytorze.
- `:domain:signatures` i istniejący renderer odpowiadają za wspólne reguły rozmiaru tekstu; UI nie duplikuje metryk czcionki.

### Rozszerzenie istniejącego kontraktu

Proponowane nowe symbole, nazwy do sprawdzenia przez `rg` przed dodaniem:

- `SigningPanelMode` — stan prezentacji, np. Tools, Placing, Selection, SizeAdjust (2.3), TextDraft, Loading, Saving, Unavailable.
- **2.3:** nowy typ kroku rozmiaru zamiast gołego `Float` w `onResize` (np. value class `ResizeFactor`). Wywołania przekazują dziś `Float` pozycyjnie, więc sama zmiana nazwy parametru nie zatrzyma starego wywołania; dopiero zmiana typu zmusza kompilator do aktualizacji wszystkich miejsc, łącznie z akcjami dostępności.
- Jawne `clearSelection()` / `cancelPlacement()` albo odpowiadające im metody sesji. Host nie powinien odczytywać całego `SigningElement` ani mutować kolekcji.
- Informacja o wybranym typie potrzebna hostowi do układu, bez treści dokumentu.
- Docelowy kontrakt żądania widoku: identyfikator zdarzenia, strona i znormalizowany prostokąt, oraz żądanie Fit. To polecenia widoku, nie zmiany dokumentu.

Stan panelu wyprowadzać w jednym miejscu. Dopuszczalne zachowanie nazwy `ContextRow` i renderowanie w niej pełnego panelu zaznaczenia; nie zmieniać API tylko dla kosmetyki nazw. Nowe parametry metod Composable w `InPlaceSigningUi` nie mogą mieć wartości domyślnych: repo dokumentuje problem mostków Compose prowadzący do `AbstractMethodError`.

### Własność inputu, lupy i geometrii

- Aktywny input i model draftu należą do `:feature:signatures`; host nadal zarządza chrome i IME insetami. Proponowane `SigningInlineTextEditor` zastępuje prezentację `SigningTextDraftPanel`, nie tworzy równoległego draftu.
- Wspólny kontrakt geometrii udostępnia transformacje strona ↔ ekran, obszar widoczny i klip. Ta sama geometria obsługuje input, ramkę, drag i punkt kotwiczenia lupy. Nie liczyć ponownie macierzy w każdym komponencie.
- **2.1:** lupa platformowa powiększa powierzchnię okna, więc nie potrzebuje dostępu do renderu. Sygnatury podają tylko punkt kotwiczenia w koordynatach ekranu ze wspólnej geometrii. Nie przekazywać cache PDF ani surowych ścieżek przez publiczne API. Nakładka próbkująca render jest poza zakresem.
- Input korzysta z tej samej czcionki, baseline i paddingu co renderer końcowy. Korekcji rozjazdu nie wykonywać magicznym offsetem tylko dla jednego telefonu.
- IME composing region, zaznaczenie i treść nie mogą być nadpisywane przez opóźniony wynik renderowania. Render bitmapy jest pochodną draftu; nie jest źródłem tekstu.
- Stan i prezentacja sugestii nazwy pozostają bez zmian (R8A odrzucony w 2.2).

### Rzeczywista wielkość tekstu

Etap szybkiej poprawy używa uczciwej etykiety „Rozmiar” (2.3; wcześniej „Wielkość”) i proporcjonalnych kroków (suwak odłożony), bez pozornych pt. Jeśli wyświetlany jest procent, 100% oznacza jasno określony rozmiar referencyjny obiektu dla bieżącego zaznaczenia; sam odczyt nie zmienia geometrii. Do czasu R7 można pominąć liczbę zamiast sugerować fizyczną jednostkę. Etap precyzyjny wymaga:

1. Rzeczywistych wymiarów obszaru strony PDF w jednostkach fizycznych, zgodnych z zapisem: CropBox/MediaBox, obrót, ewentualny UserUnit.
2. Metryk renderera, w tym bazowej wielkości fontu i pełnej szerokości bitmapy z paddingiem.
3. Jednej dwukierunkowej funkcji konwersji: geometria elementu ↔ nominalny rozmiar fontu w pt.
4. Braku zależności od rozdzielczości ekranu, zoomu i font scale interfejsu.

Dla jednolitego skalowania, po potwierdzeniu zgodności osi: `rozmiarPt = bazowyRozmiarFontuPx × (fizycznaSzerokośćUmieszczeniaPt / szerokośćBitmapyPx)`. To model do zweryfikowania z rendererem i stamperem, nie gotowy wzór dla każdej rotacji i ścieżki zapisu. Metryk nie kopiować na sztywno jako „96” w UI.

Jeżeli dane geometryczne są niepełne, nie zgadywać A4. Pozostać przy względnym „Rozmiar” do zakończenia etapu precyzyjnego. Zachować zapis przez istniejącą geometrię, jeśli pozwala uniknąć migracji. Konieczność nowego pola trwałego lub migracji oznacza osobny zakres, nie ukrytą część poprawki wyglądu.

## 6. Etapy wdrożenia

Każdy etap kończy się osobnym, działającym commitem. Stan początkowy wszystkich etapów: **TODO**. Mapę pełnych ścieżek zawiera aneks A. Nazwy nowych klas i testów są propozycjami, nie istniejącymi plikami.

### R0 — baza, specyfikacja i przypadki kontrolne

**Cel:** utrwalić stan przed zmianą i nie powtórzyć wcześniejszych regresji.

**Zadania:**

- Sprawdzić aktualny HEAD i lokalne zmiany; porównać wskazane pliki z bazą tego planu. Pracować na `codex/fill-sign-ux-polish`, nigdy bezpośrednio na main.
- Przeczytać `AGENTS.md`, `TASK_ROUTING`, `AI_LESSONS`, właściwe części Project Memory, UI System, App Flow, Development Rules i `GIT_WORKFLOW` przed commitem.
- Dodać plan do repo i indeksu dokumentacji przy faktycznym rozpoczęciu wdrożenia.
- Zapisać baseline czterech stanów ze screenów Rafaela, stanu z klawiaturą; używać syntetycznych dokumentów.
- **2.1:** prototyp przeniesiony do osobnego etapu R0S. R0 jest wyłącznie dokumentacyjny.
- Dodać wpisy do App Flow / UI System: S1 jako „zatwierdzone 22.10.2026, niewdrożone”, S2–S4 jako „planowane, czeka na zgodę”, K2V jako „zatwierdzony kierunek, niewdrożony”, punkty P z sekcji 4b jako „proponowane” (albo „zatwierdzone”, jeśli Rafael je przyjął przed R0). Nie usuwać obecnych reguł.
- Fixtures: A4 pion, poziom, strona nie-A4, obrócona/cropped; krótki tekst „Te”, długi tekst, data, ✓, szeroki i pionowy podpis.
- Zanotować wymiary viewportu, skalę, wersję aplikacji, język i font scale. Sprawdzić istniejące testy wskazane w sekcji 8.
- W dokumentach właścicielskich opisać target jako planowany. Gdy etap ląduje, oznaczyć konkretną część jako wdrożoną; starych reguł nie usuwać zanim kod je zastąpi.

**Pliki:** dokumentacja; istniejące fixtures/testy tylko jeśli potrzebne do odtworzenia ryzyka.\
**Chronione:** R0 nie zmienia zachowania wydawanej aplikacji.\
**Odbiór:** powtarzalny scenariusz przed/po, lista ograniczeń środowiska i kompletna mapa zmian.\
**Weryfikacja:** diff dokumentacji, `git diff --check`; nie deklarować baseline z urządzenia bez urządzenia.

**Wynik R0 (23.10.2026, `codex/fill-sign-ux-polish`, baza `origin/main` `16683576`):**

- **Baza:** od `6b08b0ce` doszły tylko #231 (animacja podstron Settings) i #232 (`minSdk = 29`); żaden plik podpisu, Detail, viewera, zoomu ani stempla tekstu się nie zmienił. Pliki z sekcji 2 istnieją z tymi samymi liczbami linii (`PdfViewerPageContent.kt` 362, `ZoomableDocumentTransformBox.kt` 316, `SignatureGrabGestures.kt` 249). Wywołania `onResize` są tam, gdzie wskazuje sekcja 2: `SigningElementFrame.kt:179/182`, `SigningSelectionRow.kt:51/54`, `SignDocumentSession.kt:171`. `SigningContextNote` to prywatna funkcja w `SigningContextRow.kt`.
- **Testy:** każdy test, który plan nazywa istniejącym, jest w repo. Brakuje tylko testów oznaczonych „propozycja”: `SigningPlacementHintInstrumentedTest`, `SigningInlineTextEditorInstrumentedTest`, `SigningMagnifierPlacementPolicyTest`, `SigningMagnifierInstrumentedTest`, `TextStampSizePolicyTest`, `SigningEditHistoryTest`. `TextStampRendererTest` i `TextStampSaveTest` leżą w `data/signatures/src/androidTest`, więc `-Mode kotlin` ich nie uruchamia.
- **Dokumenty właścicielskie:** wpis w `BeamDocs_App_Flow.md` → Sign Document (S1 zatwierdzone, niewdrożone; S2–S4 planowane; punkty P pakietu A proponowane) i w `BeamDocs_UI_System.md` (K2V zatwierdzony kierunek, niewdrożony; punkty P proponowane). Obecne reguły zostają w mocy do wdrożenia etapów. Indeks: `docs/README.md`.
- **Baseline z urządzenia:** zebrany 23.10.2026, wynik poniżej.

**Baseline z urządzenia (R0, 23.10.2026, Rafael na A065):**

Środowisko: A065, Android API 36, 1080×2412 px, gęstość 420 (viewport 411×919 dp w pionie), font 1,0, język PL, ciemny motyw; build debug z `3ae00d17` (zainstalowany przez `adb install -r`, dane zachowane). Dokument: syntetyczny 4-stronicowy formularz (A4 pion, A4 poziom, Letter, A4 z `/Rotate 90` i `CropBox`), wygenerowany skryptem, bez prywatnych treści. Zrzuty `b00`–`b27` leżą lokalnie w ignorowanym `qa-fill-baseline/` worktree; nie są commitowane. Pomiary w pikselach fizycznych ze zrzutów; zoom liczony z odstępu linii formularza. TalkBack nie sprawdzany (A065). Eksport do niezależnego viewera (O12) pominięty — wymaga udostępnienia pliku na zewnątrz; do zrobienia przy odbiorze.

| Obszar | Stan dziś | Etap / scenariusz |
|---|---|---|
| Geometria strony | Podgląd: strona 952 px szer., góra y=430. Wejście w edycję: **+11 px w dół** (y=441). Uzbrojony Tekst i zaznaczony tekst: bez ruchu. Wiersz „Zapisz ten podpis na przyszłość” bez zaznaczenia: **−11 px** (y=429). Zaznaczony podpis (wiersz akcji + wiersz zapisu): **−84 px** (y=356) | G1, O8, R3 |
| Mały element | Ramka „Te” ok. 25 px, kółko uchwytu ok. 40 px zasłania ją całą; tak samo data (zasłonięty rok), ✓ (zasłonięty cały znak) i koniec długiego tekstu | R1 |
| Krok rozmiaru | +2% szer. strony (≈19 px) na tapnięcie: „Te” po 5× „+” ≈4,5× (25→115 px), długi tekst ×1,35 (275→370 px). Na minimum „−” zostaje aktywne (`enabled=true`, ten sam kolor) | R2, B4, O5 |
| Cele −/+ | 126×126 px = 48 dp | E1 |
| Klawiatura | Strona kurczy się do 59% (952→564 px) przy 1×, ok. 1,6× i 4× — element na ekranie traci ok. 40% (np. 436→261 px przy 1,6×). Przy 4× widok przeskakuje w bok: początek edytowanego tekstu poza kadrem. IME Back: panel zostaje, strona wraca do 952 px. Pole przy dolnej krawędzi przy 1× widoczne nad panelem | S1, R6P, R6, G3–G6, O6–O7 |
| Draft | Znacznik miejsca zasłania krótki draft („Te”, „Dol”). Draft bez „Gotowe” nie wraca po zamknięciu aplikacji; zatwierdzone elementy wracają | R1; obserwacja |
| Podpis | Po narysowaniu wstawia się sam (środek strony pod linią „Podpis:”), zaznaczony; tap w tło odznacza. „Zmień” jednym tapnięciem wymienia podpis w tym samym miejscu | B2, B9, O3 |
| Zapis | Zapis i ponowne wejście: te same elementy, PDF bez ramek, „Zapisz” nieaktywne | B7, O12 (część) |
| Strony nie-A4 | A4 poziom 952×672 (0,706), Letter 952×1232 (1,294), obrót + crop 952×651 (0,684) — proporcje zgodne, CropBox działa | fixtures |
| DE, duży font | Odczyt: `font_scale` 1,3 + gęstość nadpisana 540 (ok. 1,65× tekstu UI, nie 200%). Tytuł „Ausfüllen und…”, wiersz zaznaczenia ucięty („Entfe…”, przewija się w bok), czwarty kafel ucięty („Untersch…”) | D2–D6, O9 |
| Poziom | Kolumna boczna jest; „Entferne…” i „Unterschri…” nadal ucięte | D4, D6, O10 |
| PostScan | Podwójne tapnięcie przybliża stronę | G9, O14 |

### R0S — spike wykonalności pakietu B (2.1)

**Zależność:** R0. Może biec równolegle z pakietem A. **Priorytet:** warunek wstępny planu B.

**Cel:** odpowiedzieć na pytania, bez których pakietu B nie da się rzetelnie zaplanować.

- Gałąź `codex/fill-sign-spike`, **nigdy nie scalana**. Kod jest jednorazowy; wynikiem jest notatka, nie commit na main.
- Pytania: (1) czy `BasicTextField` wewnątrz przeskalowanej strony zachowuje kursor, uchwyty zaznaczenia, composing region i wklejanie; (2) czy pinch zaczęty na aktywnym polu da się oddać rodzicowi bez utraty treści; (3) czy font, baseline i padding pola dają się zgrać z `TextStampRenderer`; (4) czy `Modifier.magnifier` działa w oknie z `FLAG_SECURE` na A065.
- Na każde pytanie: tak / nie / tak z warunkiem, z nagraniem z urządzenia.

**Odbiór:** notatka z odpowiedziami i ryzykami → wejście do osobnego planu pakietu B. Jeśli (1) lub (2) daje „nie”, R6A zostaje skorygowany przed planowaniem, a stare pole nad klawiaturą nie jest ogłaszane jako edycja na kartce.

### R0V — warianty wyglądu edytora jako rendery Compose (2.2)

**Zależność:** R0. **Priorytet:** P0, przed R3 i R4. Decyzja wizualna należy do Rafaela.

**Cel:** wybrać wygląd edytora na prawdziwych renderach Compose, nie na makietach. To ta sama procedura, którą wybrano dock Detail 2026-10-10.

**Zadania:**

- Lokalna gałąź `probe/fill-sign-look`, niescalana. Tymczasowy przełącznik wariantu. Library androidTest przechwytuje `captureToImage()` na A065 z syntetycznym dokumentem; nie instalować `:app`, nie dotykać danych użytkownika.
- Warianty K0–K3 z sekcji 4a, razem z zasadami wspólnymi: większa strona, elewacja papieru, pigułka instrukcji, „Zapisz” Sage.
- Stany: narzędzia; uzbrojone narzędzie z instrukcją; zaznaczony tekst; zaznaczony podpis.
- Jasny i ciemny motyw; PL 100% i DE 200%.
- Arkusz porównawczy, warianty obok siebie, dla Rafaela. Po wyborze gałąź usunąć.

**Status: ZAKOŃCZONY.** **Wynik (22.10.2026):** rendery K0–K3 i K2V wykonane na A065. Rafael wybrał **K2V**. Gałąź probe usunięta; test renderujący i arkusze zachowane lokalnie w ignorowanym `qa-fill-look-probe/`. Granice renderów: sekcja 4a, „Decyzja: K2V”.\
**Odbiór:** wybrany wariant zapisywany w UI System w R0. R3 i R4 implementują K2V według sekcji 4b.\
**Chronione:** brak zmian w kodzie produkcyjnym i w danych urządzenia.\
**Weryfikacja:** rendery z urządzenia; skalowanie fontu w renderze bywa liniowe — opisać to przy arkuszu.

### R1 — widoczna ramka i uchwyt

**Zależność:** R0. **Priorytet:** P0.

**Pliki:** `SigningElementFrame.kt`, `SignatureGrabPolicy.kt`; tokeny i ikony w istniejącym właścicielu tylko jeśli brakuje właściwego tokenu.

**Zadania:**

- Rozdzielić prostokąt treści, wizualne zaznaczenie oraz prostokąty dotyku. Wszystkie wyliczać z jednej polityki geometrii.
- Dodać padding ramki oraz odsunięty uchwyt, utrzymując wielkości ekranowe przy 1×–4×.
- Zsynchronizować rysowanie, wybór move/resize i ograniczenia przy krawędzi.
- Nie powiększać samego napisu ani podpisu, żeby poprawić widoczność.
- Zachować kolejność warstw, wybór najwyższego obiektu i semantykę TalkBack.

**Chronione:** zapis, model umieszczenia i źródła podpisu.\
**Testy:** rozszerzyć `SignatureGrabPolicyTest`, `SigningZoomedElementInstrumentedTest`; mały tekst, nakładanie, cztery krawędzie, różne zoomy.\
**Odbiór:** litery nie są zasłonięte; uchwyt działa tam, gdzie jest widoczny; zwykłe przesuwanie małego obiektu nadal możliwe.\
**Wycofanie:** revert R1 przywraca wyłącznie poprzednią prezentację i hit testing.

### R2 — przewidywalna regulacja wielkości

**Zależność:** R0; może być wdrożona po R1. **Priorytet:** P0.

**Pliki:** `SignatureScalePolicy.kt`, `SigningElementsReducer.kt`, `SigningElementCommands.kt`, `SigningSelectionRow.kt`, `SigningElementLabels.kt`, `SigningElementFrame.kt` (akcje dostępności), `SignDocumentSession.kt` (podpięcie `onResize`).

**Zadania:**

- Zastąpić stały krok szerokości strony proporcjonalną zmianą obiektu: mnożnik 1,10 dla „+” i 1/1,10 dla „−”, aby operacje były odwracalne poza clampem. **24.10.2026 (Rafael):** 1,10 zamiast proponowanego 1,05 — przy 1,05 podwojenie tekstu wymagało 14 naciśnięć, a −/+ to jedyna zmiana rozmiaru bez przeciągania.
- **2.1:** to zmiana znaczenia parametru `onResize(Long, Float)` z przyrostu na mnożnik. Zmienić kontrakt i wszystkie wywołania w jednym commicie: `SigningElementFrame.kt:179/182`, `SigningSelectionRow.kt:51/54`, `SignDocumentSession.kt:171`. **2.3:** zmienić **typ** (np. value class `ResizeFactor`), nie samą nazwę — wywołania przekazują `Float` pozycyjnie, więc przemianowanie parametru niczego nie złapie (sekcja 5).
- **2.1/2.3:** suwak odłożony (R3, tylko po teście na urządzeniu). R2 zmienia tylko politykę kroków.
- Stosować tę samą politykę z przycisków i akcji dostępności. Nie zostawić starego kroku 0,02 w alternatywnej ścieżce.
- Zachować punkt zakotwiczenia elementu; przy ograniczeniach strony pozwolić istniejącemu clampowi wykonać minimalną korektę.
- Opisać −/+ w semantyce według elementu (np. „Zmniejsz podpis”, „Powiększ tekst”); widoczna etykieta stanu to „Rozmiar” (sekcja 4b, E2). Nie wyświetlać pt przed R7.
- Na min/max wyłączyć niedostępną akcję i udostępnić stan w semantyce, zamiast udawać działający przycisk.

**Chronione:** format zapisanych danych, renderer tekstu, rozmiary już zapisanych elementów.\
**Testy:** `SignatureScalePolicyTest`, `SignDocumentElementsTest`; krótkie/długie teksty, min/max, granice strony, brak NaN/Infinity, przywrócenie po „+” i „−”.\
**Odbiór:** względny skok taki sam dla małego i dużego obiektu, bez nieoczekiwanego podwojenia.\
**Wycofanie:** zmienia się wyłącznie zachowanie następnych naciśnięć; istniejące dokumenty pozostają kompatybilne.

### R3 — kompaktowy adaptacyjny pasek kontekstowy

**Zależność:** R1–R2 dla docelowego zestawu funkcji; wariant wyglądu wybrany w R0V: **K2V** (sekcja 4a, „Decyzja: K2V”); zachowanie według sekcji 4b — punkty P muszą być zatwierdzone przez Rafaela przed commitem R3. **2.4:** wygląd i układ według sekcji 4a „Decyzja 2.4” (K1 Grafit + pasek A1); zadania poniżej dotyczące pigułki i trybu „Rozmiar” czytać przez tę decyzję. **Priorytet:** P0.

**Pliki:** `DetailEditorDock.kt`, `DetailEditorToolbar.kt`, `DetailChromeMetrics.kt`, `SigningContextRow.kt`, `SigningSelectionRow.kt`, `SignDocumentSession.kt`, `SigningElementsReducer.kt`, `InPlaceSigningUi.kt`, jego implementacja i testowe implementacje kontraktu.

**Zadania:**

- Wprowadzić stan prezentacji i przejścia z sekcji 3 — **wyłącznie reguły oznaczone [A]**. Zaktualizować kontrakt oraz wszystkich konsumentów w tym samym etapie.
- Zaznaczenie zastępuje narzędzia dodawania; „Gotowe” oraz tap tła przywracają narzędzia.
- Uporządkować stany: uzbrajanie czyści zaznaczenie, zaznaczanie rozbraja; zmiana strony nie zostawia akcji dla niewidocznego elementu.
- Zbudować układy U1–U8 i zachowanie B1–B8 z sekcji 4b: Edytuj/Zmień · Rozmiar · ⋯ · Gotowe oraz regulacja Wstecz · − · + · Gotowe; usunąć ciężkie kafle i osobny rząd akcji. Edytuj/Zmień zostają jednym tapnięciem. Wszystkie akcje nadal mają cele ≥48 dp, mierzone na rzeczywistych kontrolkach. Główne akcje zachowują etykietę tekstową; makiety z samymi ikonami nie są specyfikacją.
- Systemowy Back według B8 (menu → regulacja → ochrona sesji); fokus TalkBack według E3.
- Adaptacja według D1–D6: 2×2 w pionie, kolumna boczna w poziomie; bez przewijania paska w bok.
- Suwak rozmiaru odłożony (2.3). Wraca tylko, jeśli kroki −/+ okażą się niewystarczające na urządzeniu; wtedy: wartość względem snapshotu z początku przeciągania, jedno przeciągnięcie = jedna operacja.
- Utrzymać jawny opt-in zachowania jednorazowego podpisu w odpowiednim menu/pickerze oraz czytelną informację o limitach. Nie zgadzać się na zapis podpisu w imieniu użytkownika.
- **2.1:** R3 obejmuje tylko stany bez IME. Stan draftu i `SigningTextDraftPanel` zostają bez zmian do R6A, żeby nie budować układu nad klawiaturą dwa razy. Pasek nie może się jednak pokazywać równocześnie z panelem draftu.
- Wyznaczyć wspólną rezerwę wysokości dla stanów bez IME; mierzyć faktyczne etykiety. Przy dużych fontach dopuszczać zawijanie/więcej wierszy; w landscape wykorzystać istniejącą kolumnę boczną.
- Nie resetować renderera, widocznej strony ani powiększenia przy zmianie panelu.

**Chronione:** Save/Discard, źródła podpisu, nawigacja i granice modułów.\
**Testy:** `SigningTapToPlaceTest`, `SigningTextDraftTest`, `SigningAddElementReachabilityInstrumentedTest`, `DetailEditorHostInstrumentedTest`, `DetailSigningStateRecreationInstrumentedTest`, testy architektury; **2.3:** test semantyki fokusu przy wejściu/wyjściu z regulacji i przy −/+, test Back (menu, regulacja), pomiar granic strony przy zmianie stanu paska.\
**Odbiór:** tylko jeden zestaw głównych operacji; żadna istotna akcja nie znika przy 200% fontu; obrót nie gubi draftu; scenariusze O2–O5 i O8–O11 z sekcji 4b.\
**Wycofanie:** kontrakt i jego implementacje odwracać razem; nie cofać samego interfejsu przy pozostawieniu nowych callerów.

### R4 — instrukcje, tooltipy i wykończenie paska

**Zależność:** R3. **Priorytet:** P0.

**Pliki:** `SigningContextRow.kt`, `DetailEditorDock.kt`, `DetailEditorToolbar.kt`, `DetailEditorTopBar.kt` (2.3: wygląd „Zapisz”), zasoby `core/ui/src/main/res/values*/strings.xml`; proponowany `SigningPlacementHint.kt`. **2.1:** bez zmian w preferencjach.

**Zadania:**

- Zastąpić mały szary przypis czytelną instrukcją z sekcji 4, z akcją Anuluj. Grot jest opcjonalny; stały slot i stabilny viewport obowiązkowe.
- Wyróżnić aktywne narzędzie kolorem i stanem semantycznym; zwykłe tooltipy ikon nie zastępują etykiet.
- Wprowadzić „Zaznacz”, „Rozmiar”, „Wstecz”, opisy ikon i tłumaczenia we wszystkich ośmiu zestawach zasobów (nowe klucze sprawdzić `rg`; istniejące klucze bez zmiany znaczenia).
- **2.3:** „Zapisz” po pierwszej zmianie jako wypełniony przycisk Sage (B7); semantyka `canSave` bez zmian.
- Uprościć wizualnie panel, korzystając z istniejących powierzchni; ruch nie może powodować podwójnych aktywnych kontrolek.
- **2.1:** bez jednorazowych wskazówek i flag „obejrzane” (sekcja 4).

**Chronione:** brak analityki oglądania podpowiedzi, brak nowych preferencji.\
**Testy:** nowe `SigningPlacementHintInstrumentedTest` (propozycja), lokalizacja, ręczny TalkBack, PL/DE 100/150/200%, zmiana narzędzia i odtworzenie ekranu.\
**Odbiór:** instrukcja pozostaje do działania; nie zasłania papieru; anulowanie działa; dymek nie pozostaje po wstawieniu.\
**Wycofanie:** prezentacja i copy mogą wrócić niezależnie od algorytmu skalowania.

### R5 — pinch poza zaznaczonym obiektem steruje dokumentem (2.1)

**Zależność:** R1–R4, zgoda Rafaela na S2 z wyborem wariantu (a) lub (b). **Priorytet:** P1, pakiet B; największe ryzyko interakcyjne.

**2.1 — zakres:** Apple HIG dopuszcza pinch jako zoom widoku *albo* skalowanie zaznaczonego obiektu, więc pełne „dwa palce zawsze na dokument” nie jest wymuszone. Zgłoszony problem to pinch zaczęty na *niezaznaczonym* elemencie, który zabiera gest widokowi. Poniższe zadania obowiązują w całości dla tła i niezaznaczonych elementów. Dla zaznaczonego obiektu: wariant (a) zachowuje obecne skalowanie, wariant (b) stosuje zadania także do niego.

**Pliki:** `SignatureGrabGestures.kt`, `SignaturePlacementGestures.kt`, `SignatureOverlay.kt`, `SigningElementFrame.kt`, `ZoomableDocumentTransformBox.kt`; kontrakty transformacji tylko w potrzebnym zakresie.

**Zadania:**

- Zastąpić regułę „pierwszy palec wybiera właściciela na cały gest” wspólną arbitrażową obsługą pinch dla edytora.
- Jeden palec na obiekcie: przesuwanie; jeden na uchwycie: resize. Dwa palce na tle lub niezaznaczonym elemencie: zoom/pan widoku, nigdy resize obiektu. Dwa palce na zaznaczonym obiekcie: według wariantu S2.
- Przy dołożeniu drugiego palca anulować tymczasową mutację obiektu z bieżącego gestu i przywrócić snapshot z jego początku; pinch rozpoczyna się od bieżącej pozycji palców. To zapobiega przypadkowej zmianie dokumentu przy zwykłym przybliżaniu.
- Po powrocie z dwóch palców do jednego nie wznawiać przesuwania obiektu aż do podniesienia wszystkich palców.
- Dotyczy również startu na uchwycie, niewybranym obiekcie i jego powiększonym celu dotyku.
- Nie wystarczy usunąć mnożenia skali: obecny element konsumuje pierwszy down, a rodzic kończy obsługę pinch dla consumed down. Trzeba zmienić współpracę handlerów, zapewniając jednego właściciela transformacji strony.
- Po dodaniu inputu w R6A objąć arbitrażem także aktywne pole tekstowe. Jeśli drugi palec przejmuje gest po ruchu kursora, zachować treść/composing region i odtworzyć zaznaczenie sprzed tego gestu; nie usuwać znaków wpisanych przez IME. Ustawić test integracyjny, nie zakładać, że standardowy TextField odda gest rodzicowi.
- Zachować blokadę pagera podczas zoomu i brak przypadkowego wstawienia po pinch. Zwykły podgląd zachowuje double tap; edytor pozostaje bez double tap.

**Chronione:** inne powierzchnie używające wspólnego zooma, geometria zapisu, postoje App Lock.\
**Testy:** zmienić oczekiwania `SigningGestureOwnershipInstrumentedTest`, rozszerzyć `SigningZoomedElementInstrumentedTest`, `DetailEditorZoomInstrumentedTest`. Nie usuwać testów tylko dlatego, że utrwalają dawną regułę.\
**Odbiór:** pinch poza zaznaczonym obiektem (w wariancie (b): każdy pinch) zmienia wyłącznie viewport, brak dirty state po czystym pinch; przejścia 1→2→1 bez skoków i mutacji dokumentu.\
**Wycofanie:** atomowo kod arbitrażu, dokumentacja i nowe oczekiwania testów. R1–R4 i R6 nadal mogą działać ze starą regułą.

### R6P — sprawdzenie techniczne: rozmiar ekranowy przy klawiaturze (2.3)

**Zależność:** R0; może biec równolegle z R1–R4. **Należy do pakietu A**, nie do R0S. **Priorytet:** P0, warunek R6.

**Cel:** wybrać mechanizm spełniający G3–G6 z sekcji 4b, zanim R6 dotknie współdzielonego `ZoomableDocumentTransformBox`. Sekcja 2 („Zoom a viewport”) pokazuje, że zachowanie samej wartości `scale` to dzisiejsze kurczenie strony.

**Warianty do porównania:**

1. **Kompensacja skali:** przy zmianie viewportu przeliczyć mnożnik tak, żeby element zachował rozmiar ekranowy, i przeliczyć przesunięcie wokół punktu pracy. Do rozstrzygnięcia: limit `MaxScale = 4` (przy 4× i bazie zmniejszonej o połowę potrzeba 8×), oddzielenie powiększenia użytkownika od kompensacji układu, powrót przy zamknięciu IME.
2. **Klawiatura zasłania stronę bez zmniejszania obszaru układu:** skala się nie zmienia; widok przesuwa się, żeby odsłonić element nad panelem. Do rozstrzygnięcia: dostęp do dolnej części dokumentu, poprawne ograniczenia pan, współpraca z `SigningTextDraftPanel` i insetami. Limit 4× sam nie przesądza o przewadze tego wariantu.

**Zadania:** jednorazowy kod na niescalanej gałęzi `codex/fill-sign-ime-check` albo w pierwszym commicie R6 za flagą testową — decyzja w R0. Pomiar rozmiaru ekranowego elementu przed/po otwarciu i zamknięciu IME przy 1×, 2×, 4×; element przy dolnej krawędzi; PostScan bez zmian. Ustalić tolerancję pomiaru dla O6.\
**Odbiór:** notatka z wyborem wariantu, pomiarami i nagraniem z A065; wpis do rejestru. Jeśli żaden wariant nie spełnia G3–G6 bez zmiany zachowania innych hostów, zatrzymać R6 i opisać konkretny brak.\
**Chronione:** zachowanie zoomu w PostScan i zwykłym podglądzie, trwałe współrzędne.

**Wynik R6P (25.10.2026, niescalona gałąź `codex/fill-sign-ime-check` `b9ffa376`, baza `origin/main` `61b74daa`):**

- **Wariant:** 1, kompensacja skali (wybór Rafaela 25.10: „ok wariant 1”). Wariantu 2 nie mierzono.
- **Mechanizm:**
  - `DocumentPageTransformState` rozdziela zoom użytkownika (`scale`, limity 1–4×) od kompensacji układu (`layoutCompensation` = szerokość strony sprzed klawiatury / obecna szerokość).
  - Strona jest rysowana w iloczynie obu wartości. Granice przesuwania i skala przekazywana nakładce liczą się od tej rysowanej skali, więc przesuwanie działa także przy 1× z klawiaturą, a przy 4× nie ma skoku.
  - Punkt pracy (środek edytowanego elementu, nowe `InPlaceSigningSession.editingFocus`) zostaje w tym samym miejscu okna strony.
  - Host włącza kompensację parametrem boxa. Domyślnie jest wyłączona, więc PostScan i zwykły podgląd idą dotychczasową ścieżką kodu.
- **Najważniejsze odkrycie:** warunek „klawiatura otwarta” trzeba czytać w fazie layoutu (lambda wywoływana w `onSizeChanged`). Flaga z kompozycji `DetailPreviewArea` docierała do strony w pagerze dopiero po animacji: 15 klatek kurczenia przychodziło z `false`, więc pierwsze otwarcie zachowywało się jak dziś (−40,7%). R6 musi przejąć ten sposób.
- **Środowisko:** A065, API 36, 1080×2412 px, 420 dpi, pion, font 1,0, prawdziwa klawiatura Gboard.
- **Test:** `DetailEditorImeScreenSizeInstrumentedTest`, uruchomiony na prawdziwej treści Detail i prawdziwym viewerze.
  - Chrome jak w aplikacji: `DetailEditorTopBar` w `Scaffold` jak w `DocumentDetailScaffold`.
  - Panel tekstu o układzie `SigningTextDraftPanel`.
  - Syntetyczny element na 30% szerokości strony, bez prywatnych danych.
  - Geometria zgodna z R0: strona 952×1347 px od y=441; z klawiaturą okno strony ma 564×798 px (59%).

| Przypadek | Szerokość przed | Z klawiaturą | IME Back | Gotowe po IME Back | Gotowe z klawiatury | Odchylenie w klatkach animacji | Skala rysowana z klawiaturą |
|---|---|---|---|---|---|---|---|
| 1×, środek | 285 px | 285 | 285 | 285 | 285 | −0,3% / +0,2% | 1,688 |
| 1×, dół (93% wysokości) | 285 | 285, widoczny nad panelem | 285 | 285 | 285 | −0,3% / +0,2% | 1,688 |
| 2×, środek | 570 | 571 | 570 | 570 | 570 | −0,3% / +0,2% | 3,376 |
| 4×, środek | 1140 | 1141 | 1140 | 1140 | 1140 | −0,3% / +0,2% | 6,752 |

Bez kompensacji (pierwszy przebieg z flagą z kompozycji) element tracił 40,7% (285 → 169 px, 570 → 338 px, 1140 → 676 px), czyli tyle samo co w R0.

- **Tolerancja dla O6:** ±1% szerokości elementu na ekranie. Zmierzone maksimum to 0,3% w każdej klatce; reszta to zaokrąglenie do pikseli.
- **G3–G6:**
  - Rozmiar spełniony przy 1×, 2× i 4× (G3, G5); przy 4× brak skoku.
  - G4 spełnione dla IME Back, Gotowe po IME Back i Gotowe z klawiatury.
  - G6: element przy dolnej krawędzi widoczny nad panelem; pan dostępny przy 1× z klawiaturą. Samego gestu pan do dołu strony nie mierzono.
  - G3 „tylko tyle, ile trzeba”: spike trzyma punkt pracy w tym samym miejscu okna i nie liczy minimalnego odsłonięcia. To zadanie R6.
- **G9:** PostScan i zwykły podgląd nie włączają kompensacji. Regresja: `:feature:document` androidTest 512/515, a 3 błędy w liście i ekranie startowym (`DocumentsListPageMotionInstrumentedTest` ×2, `HomeEmptyStateInstrumentedTest` ×1) występują tak samo na `origin/main`; testy zoomu podpisu 20/20 (`SigningZoomedElementInstrumentedTest` 10, `SigningGestureOwnershipInstrumentedTest` 6, `SigningSelectionToolbarInstrumentedTest` 4); test pomiarowy 4/4. W repo nie ma testu zoomu PostScan.
- **Ograniczenie do decyzji przed R6:**
  - Strona w Detail to `Surface` A4, która przycina zoom do własnego prostokąta. Z klawiaturą okno ma 564×798 px, czyli 35% powierzchni sprzed klawiatury; po bokach zostaje po 258 px tła tacy.
  - Element zachowuje rozmiar, ale przy 2× element o szerokości 30% strony (571 px) nie mieści się już w całości (środek widoczny), a przy 4× widać tylko jego fragment.
  - Kierunki dla R6: (a) przyjąć tak; (b) kompensacja plus rysowanie strony w szerokości tacy podczas pisania (zmiana w `:ui:pdf-viewer`); (c) wariant 2. Nierozstrzygnięte.
- **Nie objęto:** poziom, font 200%, DE, klawiatura sprzętowa, obrót przy otwartej klawiaturze, prawdziwa `SignatureOverlay` (w teście nakładka zastępcza).
- **Nagranie:** `screenrecord` przebiegu testu na A065, z syntetyczną treścią. Leży lokalnie, poza repo.

### R6 — wygodny widok miejsca pracy i „Dopasuj stronę”

**Zależność:** R3, **R6P** (2.3). Zgoda Rafaela na S1: **udzielona 22.10.2026**. **2.1:** bez zależności od R5 — Fit i utrzymanie zoomu działają przy obecnych gestach. **Priorytet:** P0, pakiet A; najmocniej uzasadniony etap (sekcja 2a).

**2.1 — warunek rozmiaru:** `PdfViewerPageContent.kt` ma 362/400 linii. Przed dopisaniem wydzielić odpowiedzialność (np. obsługę żądań widoku) do osobnego pliku w tym samym module. Zmiany w `ZoomableDocumentTransformBox` sprawdzić także w PostScan.

**2.1 — do czasu R6A** pole tekstowe zostaje nad klawiaturą (`SigningTextDraftPanel`). R6 zmienia tylko to, co dzieje się ze stroną: zamiast kurczyć się (S1), edytowany element **zachowuje rozmiar na ekranie**, a widok przesuwa się tylko tyle, ile trzeba, żeby odsłonić element nad panelem (2.3: kryterium dotyczy rozmiaru ekranowego, nie wartości `scale`; mechanizm z R6P).

**Pliki:** `PdfViewerPageContent.kt`, `PdfWorkspaceContent.kt`, `ZoomableDocumentTransformBox.kt`, `DetailPreviewArea.kt`, `SigningTextDraftPanel.kt`, kontrakty żądań widoku.

**Zadania:**

- Dodać „Dopasuj stronę”, widoczne przy powiększeniu, w stałym miejscu chrome poza papierem (G7). Akcja resetuje scale/pan aktualnej strony; nie obrót i nie geometrię obiektów.
- Udostępnić jawne „Przybliż element” (G8). Przy rozpoczęciu pisania odsłonić miejsce. **2.3:** bez automatycznego zwiększania zoomu według progu czytelności — to nieprzetestowana wartość zmieniająca widok bez działania użytkownika; wraca tylko po pomiarze na urządzeniu i decyzji Rafaela. Nie zmniejszać istniejącego zoomu ani nie walczyć z późniejszym ręcznym pan/pinch. Brak automatycznego zwiększania treści w PDF.
- Po Gotowe nie wykonywać niespodziewanego Fit; zachować punkt pracy przy chowaniu IME. Dopasuj stronę pozostaje świadomą akcją.
- Po otwarciu pola i ustabilizowaniu IME minimalnie odsłonić jego położenie; nie centrować ponownie po każdym znaku.
- Używać zmierzonego viewportu, insetów i jednego transform state strony. Przekazywać prostokąt elementu przez typowany kontrakt, bez surowej treści lub ścieżek.
- Zmiana klawiatury i orientacji nie może zmieniać zapisanych współrzędnych. Jeśli obecna geometria sztywnego A4 nie odwzorowuje realnej strony, nie obchodzić tego lokalnym przelicznikiem; zidentyfikować współdzielonego właściciela i wydzielić naprawę.

**Chronione:** render/cache lifecycle, trwałe współrzędne, zwykły viewer i inne hosty.\
**Testy:** `DetailEditorZoomInstrumentedTest`, `DetailEditorHostInstrumentedTest`, `PdfWorkspaceTrayGeometryInstrumentedTest`; dolna krawędź strony, IME Back, hardware keyboard, obrót.\
**Odbiór:** pole widoczne nad IME, Fit nie zmienia dokumentu, wpisywanie nie powoduje ciągłego ruchu strony; **2.3:** scenariusze O6, O7, O13, O14 z sekcji 4b — element zachowuje rozmiar ekranowy przy otwarciu i zamknięciu IME przy 1×, 2× i 4×.\
**Wycofanie:** usunąć akcje i żądania widoku bez modyfikowania danych.

#### Plan wdrożenia R6 (2.4, 25.10.2026, po R6P)

**Decyzja Rafaela 25.10.2026:** wariant (b) — kompensacja skali z R6P plus rysowanie strony na szerokość tacy podczas pisania. Z klawiaturą okno strony ma wtedy ok. 952×798 px (cała szerokość tacy bez odstępu 4 dp; strona w pionie jest dziś ograniczona szerokością) zamiast 564×798 px, więc element szeroki na 30% strony mieści się w całości przy 2× (571 px).

**Wynik:** przy otwartej klawiaturze edytowany element zachowuje rozmiar na ekranie (±1%) przy 1×, 2× i 4×, jest widoczny nad panelem, a widok przesuwa się tylko tyle, ile trzeba. Po IME Back i Gotowe nie ma Fit. „Dopasuj stronę” jest widoczne przy powiększeniu. PostScan i zwykły podgląd działają jak dziś (G3–G7, G9; O6, O7, O13, O14; QA11, QA32).

**Ustalenia z R6P, które wiążą wdrożenie:**

- Warunek „klawiatura otwarta” trzeba czytać w fazie layoutu, jako lambdę wywoływaną przy zmianie rozmiaru. Flaga z kompozycji dociera do strony w pagerze po animacji (zmierzone na A065).
- Zoom użytkownika (`scale`, 1–4×) i kompensacja układu to dwie osobne wartości. Strona jest rysowana w ich iloczynie, a granice przesuwania, nakładka i blokada pagera liczą się od tej rysowanej skali.
- Kompensację włącza tylko host Detail w trybie edycji. Domyślne wartości parametrów zostawiają PostScan i zwykły podgląd na dotychczasowej ścieżce kodu.
- Nowe ustalenie: dziś klawiatura zmniejsza tacę, a viewer renderuje stronę od nowa w szerokości 600 px zamiast 1000 px (`pdfWorkspaceTargetWidthPx` → `onVisiblePageChanged`). Z kompensacją ten bitmap byłby rysowany 1,6× większy. Patrz R6d.

**Etapy** (każdy to osobny commit, kompiluje się i przechodzi swoje testy; jeden PR dla całego R6):

| Etap | Cel | Pliki | Weryfikacja |
|---|---|---|---|
| R6a | Tylko wydzielenie, bez zmiany zachowania. `DocumentPageTransformState` do własnego pliku razem z matematyką (`coerceToBounds`, `initialZoomOffset`, dopasowanie do proporcji) jako funkcjami `internal`. `PdfViewerPageItem` z jego klasami stanu do `PdfViewerPageItem.kt`. Testy charakteryzujące obecne zachowanie (pinch, pan, double tap, granice, zmiana viewportu bez kompensacji) | `ZoomableDocumentTransformBox.kt` (316 → ok. 200), nowe `DocumentPageTransformState.kt`, `PdfViewerPageContent.kt` (362 → ok. 230), nowy `PdfViewerPageItem.kt`, testy JVM w `ui/document-contract/src/test` | testy JVM; `DetailEditorZoomInstrumentedTest`, testy zoomu podpisu i `:ui:pdf-viewer` androidTest na A065 bez zmian |
| R6b | Kompensacja (wariant 1 z R6P, dopracowany). Punkt pracy to **prostokąt** elementu: typowane `InPlaceSigningSession.editingBounds: Rect?` w ułamkach strony, bez treści. Element zachowuje położenie na ekranie (`onPlaced`, współrzędne okna). Gdy wypadłby poza okno, widok przesuwa się minimalnie z marginesem `space16`. Fokus czytany tylko przy zmianie rozmiaru, więc wpisywanie znaków nie rusza strony. Blokada pagera i pan według rysowanej skali | box i stan z R6a, `PdfViewerPageItem.kt`, `PdfWorkspaceContent.kt` (parametry konfiguracji), `InPlaceSigningUi.kt`, `SignDocumentSession.kt`, `DetailPreviewArea.kt`, `DetailPreviewPanel.kt` | testy JVM matematyki (rozmiar ±1%, 4× bez skoku, minimalne odsłonięcie, element przy dolnej krawędzi, powrót przy zamykaniu); `DetailEditorImeScreenSizeInstrumentedTest` przeniesiony ze spike'a jako stały test (prawdziwa klawiatura, próbkowanie każdej klatki); trafienie tapnięciem w punkt strony przy kompensacji; mutacja „flaga z kompozycji zamiast lambdy” musi wywrócić test na A065 |
| R6c | Wariant (b). Podczas kompensacji strona jest rysowana na szerokość tacy: zewnętrzne okno przycinania wypełnia tacę, papier (kolor; `pageShape` jest prostokątem) leży wewnątrz zoomu na dopasowanym prostokącie A4, a granice liczone są z `contentAspectRatio`. O rozmiarze decyduje modyfikator layoutu czytający tę samą lambdę. Bez kompensacji okno = papier, piksel w piksel jak dziś | `PdfViewerPageItem.kt`, box (granice z proporcją) | test: z klawiaturą okno ≥ szerokość tacy − 2 × odstęp, element 30% przy 2× cały w oknie; test charakteryzujący: bez kompensacji granice strony i obcięcie identyczne jak przed zmianą (Detail, PostScan, zwykły podgląd); zrzut porównawczy przed i po na A065 |
| R6d | **Chronione: cykl życia renderu.** Gdy strona jest kompensowana, szerokość renderu zostaje taka jak przed klawiaturą. Klawiatura nie powoduje dwóch ponownych renderów, a strona nie jest rozmyta. Najpierw pomiar: liczba i szerokości żądań renderu w cyklu klawiatury na A065. Zmiana dotyczy tylko liczenia `targetWidthPx` w `PdfWorkspaceContent`; cache i kolejka renderu bez zmian | `PdfWorkspaceContent.kt` (lub `PdfWorkspaceAppearance.kt`) | test: w cyklu klawiatury brak żądania renderu o innej szerokości; bez kompensacji te same żądania co dziś |
| R6e | „Dopasuj stronę” (G7). Mała pigułka w lewym górnym rogu tacy, lustro licznika stron, tylko w edytorze i tylko przy zoomie użytkownika > 1. Resetuje zoom i przesunięcie bieżącej strony, nie zmienia kompensacji, elementów ani stanu „niezapisane”. Rysuje ją moduł viewera, jak licznik stron; host włącza ją parametrem. Nowy klucz `fill_sign_fit_page` w 8 lokalizacjach (PL „Dopasuj stronę”, DE „Seite einpassen”) | `PdfWorkspaceContent.kt`, nowy plik pigułki w `:ui:pdf-viewer`, `DetailPreviewPanel.kt`, `core/ui/.../values*/strings.xml` | O13; cel ≥ 48 dp; etykieta TalkBack; DE przy foncie 200% bez ucięcia; brak pigułki w PostScan i zwykłym podglądzie |
| R6f | Dokumenty: App Flow („strona kurczy się nad klawiaturą” → zastąpione przez S1, wdrożone), UI System (pigułka Fit, okno szerokie podczas pisania), Project Memory, rejestr planu | dokumenty właścicielskie | `git diff --check` |

**G8 „Przybliż element”:** proponuję nie robić w R6 (P). Kompensacja z R6b–R6c i pinch dają już czytelny rozmiar. Osobny przycisk w pasku A1 zmieniłby zatwierdzony zestaw akcji 2.4. Wraca tylko po zgłoszeniu z urządzenia.

**Odbiór na A065** (PL i DE, font 100% i 200%, jasny i ciemny motyw):

- O6 i QA32 przy 1×, 2× i 4×: Edytuj → klawiatura → IME Back → Gotowe oraz Gotowe prosto z klawiatury;
- O7 i QA11: element przy dolnej krawędzi, dół strony osiągalny przez pan;
- O13: Dopasuj stronę;
- O14: PostScan i zwykły podgląd jak przed zmianą;
- poziom (kolumna boczna; wysokość okna z klawiaturą to T);
- klawiatura sprzętowa (bez wysokości IME → bez kompensacji);
- obrót z otwartym draftem: zoom wraca do 1×, bo aktywność jest odtwarzana, a draft i współrzędne zostają;
- ostrość strony z klawiaturą (R6d).

**Ryzyka:**

- R6c zmienia budowę strony we współdzielonym module. Ochroną są test charakteryzujący (bez kompensacji te same granice i obcięcie), zrzut przed i po oraz domyślnie wyłączone parametry.
- W poziomie klawiatura zabiera prawie całą wysokość. Kompensacja może sięgnąć ok. 3–4×, a okno może mieć ok. 300 px wysokości. Jeśli na urządzeniu to nie działa, w poziomie zostaje dzisiejsze zachowanie, a różnica zostaje opisana.
- Przy kompensacji pager jest zablokowany i podczas pisania nie da się przewinąć strony. To zamierzone: draft dotyczy bieżącej strony.
- Prawdziwy test z klawiaturą zależy od IME urządzenia, więc nie biegnie w CI. Matematykę pokrywają testy JVM.

**Wycofanie:** każdy etap osobno, odwrotnie do kolejności. Bez kompensacji (R6b) wracamy do zachowania sprzed R6. Danych ani trwałych współrzędnych żaden etap nie zmienia.

### R6A — edycja tekstu bezpośrednio na stronie

**Zależność:** wynik R0S, zgoda na S3 i S4, R3, R5, R6; wspólne metryki tekstu sprawdzić z zakresem R7. **Priorytet:** P0 pakietu B; główna zmiana doświadczenia użytkownika. **2.1:** szczegóły tego etapu przepisać w osobnym planie B po R0S; poniższa lista jest wejściem, nie gotową specyfikacją.

**Pliki:** `SigningTextDraft.kt`, `SigningTextDraftPanel.kt`, `SignatureOverlay.kt`, `SigningContextRow.kt`, `SigningElementsReducer.kt`, kontrakt geometrii/IME; proponowany `SigningInlineTextEditor.kt`. Zmiany pomiaru przez istniejące kontrakty domenowe.

**Zadania:**

- Umieścić rzeczywisty input Compose na stronie, związany z draftem. Zachować obecne walidacje, pojedynczy wiersz i limit 80 punktów kodowych, z obsługą tekstu w trakcie IME composition.
- Obsłużyć kursor, zaznaczanie, kopiowanie/wklejanie i klawiaturę sprzętową. Widok ma jedną semantykę pola; podgląd bitmapy aktywnego tekstu jest ukryty, pozostałe obiekty pozostają widoczne.
- Uzgodnić baseline, font i padding z rendererem; porównać aktywne pole, stan po Gotowe oraz zapisany PDF. Zoom i font scale interfejsu nie zmieniają nominalnej wielkości pisma w dokumencie.
- Zastąpić główny input dolnego panelu paskiem ustawień nad IME. Fokus po tap pustej strony nie wymaga drugiego tapu w dolny formularz.
- Wdrożyć reguły draftu z sekcji 3: ponowny tap zaznaczonego tekstu otwiera input, tap tła nie przestawia aktywnego pola, Gotowe/Anuluj obejmuje również zmianę wielkości, pager zablokowany podczas draftu.
- Zachować stan treści, selekcji i composing region przy rekompozycji; obrót zgodnie z ViewModel, bez trwałego zapisywania treści dokumentu do preferencji. Stare wyniki pomiaru/renderowania odrzucać po nowszej edycji.
- Zweryfikować 1→2→1 palec w aktywnym inpucie: kursor i selekcja dla jednego palca, viewport dla dwóch, bez niezamierzonego przesunięcia elementu.
- Przy TalkBack lub nieobsługiwanym połączeniu IME/wersji Androida dopuszczalny dostępny formularz zastępczy oparty na tym samym drafcie. Nie oznaczać etapu jako ukończonego, jeśli podstawowy dotykowy flow nadal używa tylko starego panelu.

**Chronione:** zapis rewizji, limit tekstu, semantyka draftu, brak edycji tekstu źródłowego PDF.\
**Testy:** rozszerzyć `SigningTextDraftTest`, `DetailSigningStateRecreationInstrumentedTest`, `TextStampSaveTest`; nowe `SigningInlineTextEditorInstrumentedTest` (propozycja): polskie/niemieckie znaki, emoji, composition, paste >80 codepoints, kursor, Anuluj, dolna krawędź, 1×/4×, IME Back i pinch.\
**Odbiór:** pisanie odbywa się na kartce; nie ma podwójnego tekstu ani przesunięcia po Gotowe; stara treść wraca po Anuluj; eksport zgodny z pozycją i rozmiarem. Różnicę rasteryzacji oceniać osobno od zmiany geometrii.\
**Wycofanie:** pozostawić dotychczasową prezentację draftu jako ścieżkę awaryjną do zakończenia odbioru; rollback nie może utworzyć drugiego modelu draftu. Problemy podstawowego inputu blokują oznaczenie pakietu jako pełne 2.0.

### R6B — lupa podczas przesuwania i zmiany wielkości

**Zależność:** R1, R5, R6, wynik R0S (pytanie 4), integracja z R6A. **Priorytet:** **2.1: P1** — badanie Shift uzasadnia lupę, ale zoom z R6 rozwiązuje większość problemu precyzji.

**Pliki:** `SignatureGrabGestures.kt`, `SignatureOverlay.kt`, wąski kontrakt punktu lupy; proponowane `SigningMagnifier.kt` i `SigningMagnifierPlacementPolicy.kt`. **2.1:** bez zmian w `PdfViewerPageContent.kt` i właścicielu renderu.

**Zadania:**

- **2.1/2.3:** lupa platformowa (`Modifier.magnifier`) na każdym wspieranym API (`minSdk = 29`), bez alternatywnej implementacji. Lupa platformowa pokazuje powierzchnię okna, więc bieżący element jest widoczny bez dodatkowej pracy.
- Start po przekroczeniu progu drag/resize. Lupa śledzi punkt kotwiczenia, nie zmienia geometrii obiektu; widoczna treść odpowiada temu, co trafi pod palec.
- Ograniczyć pozycję lupy do obszaru bezpiecznego; przy krawędziach wybrać stronę bez skakania co klatkę. Ukrywać gdy nie można jej pokazać bez zasłonięcia sterowania/punktu pracy.
- Po drugim palcu wyłączyć lupę i oddać gest zoomowi zgodnie z R5. Po lift/cancel wyłączyć natychmiast; nie zapisywać jej do historii.
- Nie renderować całej strony na każdą klatkę, nie kopiować bitmap i nie utrzymywać prywatnego podglądu po App Lock. Bez screenshotów na dysku. Sprawdzić zachowanie z `FLAG_SECURE`.
- Podczas wpisywania pozostawić kursor i ewentualną lupę tekstową platformy; nie uruchamiać lupy obiektu. Dla TalkBack dostępne akcje przesuwania/rozmiaru pozostają podstawową alternatywą.

**Testy:** nowy `SigningMagnifierPlacementPolicyTest` i `SigningMagnifierInstrumentedTest` (propozycje), istniejące testy zoom/gestures: cztery krawędzie, 1×/4×, obrót, klawiatura, App Lock, cancel, 1→2→1, urządzenie lub emulator z API 29 (najstarsze wspierane). Na urządzeniu porównać płynność i alokacje drag z lupą/bez; nie deklarować stałego FPS bez pomiaru.\
**Odbiór:** punkt pracy widoczny mimo palca, lupa nie przesuwa dokumentu, brak utrzymywanego obrazu po wyjściu, eksport nie zawiera lupy.\
**Wycofanie:** lupa może być wyłączona niezależnie od geometrii zapisu. Wydanie bez niej oznaczyć jako częściowe, nie jako realizację wszystkich trzech koncepcji.

### R7 — rzeczywisty rozmiar tekstu w punktach

**Zależność:** R2 oraz potwierdzenie poprawnej geometrii stron. **Priorytet:** **2.1: P2**, osobny plan. Konkurencja w trybie Fill & Sign używa względnych kroków i nie znaleziono skarg na brak pt (sekcja 2a).

**Pliki:** `TextStampMeasurer.kt`, `TextStampRenderer.kt`, `TextStampImageUseCase.kt`, `SigningElementsReducer.kt`, `SigningSelectionRow.kt`; istniejący kontrakt wymiarów strony i jego dostawca do wskazania po inspekcji `SourcePdfStamper.kt` oraz sesji PDF. Nie zakładać nowej zależności feature → data.

**Zadania:**

- Zweryfikować fizyczne wymiary strony używane przez obie strategie zapisu. Bitmapa preview i stały `DefaultPdfPageAspectRatio` nie są dowodem na A4.
- Wystawić metryki renderera przez kontrakt domenowy i zbudować wspólną konwersję opisaną w sekcji 5.
- Dla tekstu/daty pokazać wartość pt oraz krok 1 pt; respektować obecne ograniczenia czytelności i granice strony. Jeśli wartość po clampie różni się od żądanej, wyświetlić rzeczywistą, a nie żądaną.
- Po zmianie treści zachować nominalny rozmiar, o ile mieści się na stronie; jawnie testować długi wiersz i ograniczenia szerokości.
- Zapis/ponowne otwarcie odtwarza ten sam rozmiar. Nie zmieniać starych umieszczeń przy samym otwarciu.
- Domyślny rozmiar nowego tekstu pozostawić zgodny z dotychczasową polityką do osobnej decyzji, zamiast przy okazji zmieniać go globalnie na arbitralne 12 pt.

**Chronione:** oryginalne strony, format rewizji i brak migracji w podstawowym zakresie.\
**Testy:** nowe `TextStampSizePolicyTest` (propozycja), istniejące `TextStampRendererTest`, `TextStampSaveTest`, `SignaturePlacementPdfMappingTest`; A4, Letter/nie-A4, obrót, CropBox i niestandardowy UserUnit w zakresie obsługiwanym przez importer.\
**Odbiór:** pt odpowiada eksportowi, niezależnie od zoomu i telefonu; stary dokument nie zmienia się bez działania użytkownika.\
**Warunek zatrzymania tego etapu:** jeśli poprawna konwersja wymaga nieobjętej zakresem migracji lub zmiany renderera strony, opisać rozszerzenie i zachować działające sterowanie z R2. Nie blokuje wydania wcześniejszych etapów ze względną „Wielkością”; zgodność geometrii aktywnego inputu i eksportu nadal jest obowiązkowa dla R6A.

### R8 — dopracowanie zwykłego podglądu

**Zależność:** R0; zalecane po pierwszej paczce edytora. **Priorytet:** P2.

**Pliki:** `PdfWorkspaceAppearance.kt`, `PdfWorkspaceContent.kt`, `PdfViewerPageContent.kt`, `DetailOcrDock.kt`, pomiary docka i testy współdzielonej powierzchni.

**Zadania:**

- Delikatniejsza rama kartki, wyraźne oddzielenie białego papieru od tła; papier zachowuje kolor źródła również w dark mode.
- Umieścić licznik w obszarze chrome poza treścią strony. Współdzielony viewer pozostaje właścicielem licznika; nie dublować go w hoście.
- Uprościć główną etykietę OCR do „Odczytany tekst”; usunąć liczbę słów tylko z głównego wejścia, nie usuwać statusów dostępności/błędu/częściowego OCR.
- Zachować obecne akcje Share/Fill/Reminder/More, nazwę dokumentu z ellipsis i jej funkcje.
- Zdiagnozować ucięty nagłówek przez porównanie źródłowego PDF z renderem. Jeżeli ucięcie jest w źródle, nie „naprawiać” go cropem UI. Jeżeli to fit/layout, wydzielić poprawkę i porównać inne formaty stron.
- Rezerwę miejsca przeliczyć wspólnie z edytorem, zamiast odbierać ją tylko jednemu stanowi.

**Chronione:** OCR, share, przypomnienia, metadane i treść dokumentu.\
**Testy:** `DetailOcrActionChipInstrumentedTest`, `DetailOcrCoverageNoticeInstrumentedTest`, `DetailLayoutMetricsInstrumentedTest`, `PdfWorkspaceTrayGeometryInstrumentedTest`, wszystkie znalezione hosty wspólnego viewer.\
**Odbiór:** nic nie zasłania treści, OCR zachowuje statusy, brak zmiany akcji i przypadkowego kadrowania.\
**Wycofanie:** osobny commit wizualny; naprawę rzeczywistej geometrii wydzielić, jeśli okaże się potrzebna.

### R8A — sugestia nazwy bez przeskoku podglądu PDF — ODRZUCONY (2.2)

**Decyzja Rafaela 22.10.2026:** karta sugestii nazwy zostaje dokładnie taka jak teraz (UI System 2026-10-09), łącznie z jej znikaniem po akceptacji lub odrzuceniu. Etap nie jest realizowany.

**Świadomie zaakceptowane zachowanie** (żeby kolejny agent go nie „naprawiał”): po akceptacji/odrzuceniu karta znika, a podgląd PDF rośnie (`DetailActionRail.kt:64` + `weight(1f)` w `DetailWorkspaceLayout`). Przesunięcie następuje bezpośrednio po akcji użytkownika, co web.dev uznaje za akceptowalne. Rzadszy przypadek — karta pojawia się sama, gdy OCR skończy się w trakcie oglądania — też zostaje bez zmian. Powrót do tematu wymaga nowej decyzji Rafaela.

### R9 — Cofnij/Ponów

**Zależność:** stabilne R1–R6 oraz R6A i R6B. **Priorytet:** **2.3: przed R7 w dalszym rozwoju** (sekcja 2a: realne skargi na brak cofania, brak skarg na brak pt; „Odrzuć” odrzuca całą sesję, a nie jedną pomyłkę). Osobne rozszerzenie i osobny plan; **nie** rozszerza bieżącego zakresu A + R0S.

**Pliki:** `SigningElementCommands.kt`, `SignDocumentViewModel.kt`, `SignDocumentSession.kt`, `InPlaceSigningUi.kt`, `DetailEditorTopBar.kt`; proponowany `SigningEditHistory.kt`.

**Zadania:**

- Historia w pamięci sesji; proponowany limit 50 operacji. Nie zapisywać treści do logów, SavedStateHandle ani analityki.
- Jedno wstawienie, usunięcie, zatwierdzenie tekstu, zakończony drag/resize lub przeciągnięcie suwaka = jeden krok. Nie zapisywać każdego zdarzenia palca.
- Zoom, przewijanie, zaznaczenie, wybór narzędzia i dymki nie trafiają do historii.
- W trakcie draftu aplikacyjne Undo/Redo nie cofają dokumentu; edycja tekstu zostaje przy polu/IME. Historia dokumentu otrzymuje zmianę dopiero po Gotowe.
- Zmiana po Undo usuwa gałąź Redo. Przywrócić stabilne ID, treść, geometrię i kolejność warstw; nie powodować kolizji kolejnego ID.
- Uwzględnić podpis i jego zasób: przywrócenie usuniętego/zastąpionego podpisu wymaga nadal dostępnego prywatnego assetu. Nie przechowywać pełnych bitmap w każdym snapshotcie. Retencja i cleanup referencji muszą być zaplanowane przed włączeniem Undo podpisu.
- Utrzymać bazę `opened` i prawidłowe `hasChanges`: cofnięcie do stanu otwarcia wyłącza Save. Sukces zapisu kończy historię; błąd jej nie usuwa.
- Rotacja zachowuje historię przez ViewModel; śmierć procesu zachowuje dotychczasową regułę utraty niezapisanej sesji. App Lock nie może ujawnić podglądów w historii.
- Umieścić dostępne, opisane akcje Cofnij/Ponów w stabilnym obszarze chrome bez wypychania Save ani dobudowywania dużego rzędu. Przy wąskim ekranie przewidzieć menu adaptacyjne; zmiana dostępności historii nie zmienia viewportu. Przed R9 nie pokazywać martwych ikon z mockupu.

**Chronione:** format rewizji, publiczny zapis podpisu, polityka bezpieczeństwa. Jeżeli assets wymagają zmiany lifecycle danych, potraktować to jako wydzieloną część R9 i rozszerzyć testy prywatności, nie jako szczegół UI.\
**Testy:** nowe `SigningEditHistoryTest` (propozycja), `SignDocumentElementsTest`, `SigningExitTest`, `DetailSigningSaveInstrumentedTest`; przywrócenie podpisu po zmianie źródła, limit pamięci, Undo→nowa zmiana→brak Redo.\
**Odbiór:** jeden gest = jeden krok; Undo przywraca również możliwość poprawnego zapisu, nie tylko obraz na ekranie.\
**Wycofanie:** wyłączenie historii nie wpływa na format zapisanych dokumentów; cleanup zasobów musi pozostać bezpieczny.

### R10 — odbiór całości i zamknięcie dokumentacji

**Zależność:** etapy wybrane do danego wydania.

- Wykonać macierz z sekcji 8 na docelowym buildzie i syntetycznych dokumentach.
- Uruchomić pełny gate Kotlin; testy instrumentalne uruchomić na urządzeniu, nie poprzestać na ich kompilacji.
- Porównać screeny i krótkie nagrania interakcji z R0: te same dokumenty, strona, zoom, język i font scale. Statyczna makieta nie wystarcza. **Pakiet A (2.3):** scenariusze O1–O14 z sekcji 4b; bez lupy i nowej reguły pinch. **Pakiet B:** ciąg dodanie tekstu → IME → Gotowe → przesunięcie podpisu z lupą → pinch → Fit, według planu B.
- Sprawdzić eksport w niezależnym viewerze: brak ramek/dymków, prawidłowe rozmiary i pozycje.
- Zaktualizować Project Memory, UI System, App Flow i statusy etapów. Wskazać dokładnie, co zostało odłożone.
- Dodać do opisu PR: problem, rezultat, weryfikacja, ograniczenia, zmiana reguł gestów.
- Nie deklarować wszystkich etapów jako ukończonych, jeśli wydano tylko pierwszą paczkę.

## 7. Kolejność i zakres wydań

Identyfikatory R0–R10 zachowano dla ciągłości z 1.0; nowe etapy to R6A, R6B, R8A (odrzucony w 2.2), R0S, R0V i R6P (2.3). Kolejność realizacji wynika z zależności, nie z numeru. Każdy etap pozostaje osobnym, działającym commitem.

| Paczka | Etapy w kolejności | Rezultat | Ryzyko / zakres odbioru |
|---|---|---|---|
| A — fundament i stabilność | R0 → R0V (zrobiony) → R1 → R2 → R3 → R4 → R6P → R6 (R6P może biec równolegle z R1–R4) | Wybrany nowy wygląd edytora, czytelny obiekt, przewidywalny rozmiar, kompaktowy pasek, instrukcje, element zachowuje rozmiar ekranowy przy pisaniu | Średnie; każdy etap wydawalny osobno. Ryzyka: odsunięty uchwyt przy krawędziach (R1), stabilna geometria adaptacyjnego paska i fokus TalkBack po zmianie jego zawartości (R3), mechanizm IME (R6P) |
| S — spike | R0S (równolegle z A) | Odpowiedzi na cztery pytania wykonalności pakietu B | Kod jednorazowy, niescalany; A od niego nie zależy |
| B — praca na kartce | R5 → R6A → R6B | Pinch poza zaznaczeniem, input na stronie, lupa | Wysokie; **osobny plan po R0S** |
| D — historia zmian | R9 | Cofnij/Ponów obejmujące również podpisy | 2.3: wyższy priorytet niż C w dalszym rozwoju; historia i lifecycle prywatnych assetów |
| C — precyzja i wykończenie | R7 → R8 | Rzeczywiste pt, dopracowany zwykły podgląd, elewacja papieru (2.3: przeniesiona z K2V) | P2; pt zależy od fizycznej geometrii strony |
| Odbiór każdej paczki | Odpowiednia część R10 | Udokumentowany wynik na urządzeniu | Nie mylić kompilacji testów z ich uruchomieniem |

**2.1 — zakres tego planu: A + R0S.** Pakiet A ma najmocniejsze uzasadnienie (sekcja 2a) i nie odwraca gestów zatwierdzonych w Slice Z. Pakiet B to praca badawcza: jego szczegółowy plan powstaje dopiero po wyniku R0S, a etapy R5, R6A i R6B w tym dokumencie są wejściem do tamtego planu. Pełny kierunek 2.0 (pisanie na kartce) wymaga A + B; samo A to uczciwie nazwana częściowa poprawa. R7 nie blokuje A ani B, jeśli rozmiar jest uczciwie względny. R9 pozostaje osobnym rozszerzeniem (2.3: przed R7, ale poza zakresem tego planu); nie dodawać nieaktywnych przycisków historii jako ozdoby.

Jeśli R0S ujawni blokadę techniczną, opisać ją konkretnie, zachować działające A i skorygować plan B; nie ogłaszać starego pola nad klawiaturą realizacją edycji na kartce.

Nie podajemy sztywnych godzin przed R0. Największa niepewność dotyczy inputu na transformowanej stronie, współpracy gestów, lupy, fizycznych pt i retencji assetów dla Undo.

## 8. Weryfikacja i kryteria akceptacji

### Polecenia zgodne z repo

Podczas implementacji, z katalogu repo w PowerShell:

```powershell
.\gradlew.bat :app:compileDebugKotlin --console=plain
git diff --check
```

Przed nazwaniem etapu z kodem Androida zakończonym albo przed PR:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
```

Ten gate kompiluje również źródła testowe i uruchamia unit testy modułów. **Nie uruchamia testów instrumentalnych.** Ich wynik trzeba zebrać osobno na urządzeniu. Dla lokalizacji i granic modułów:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "*localization*" --console=plain
.\gradlew.bat :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.architecture.*" --console=plain
```

Dla prac UI oraz dokumentacji wykorzystać odpowiednie tryby istniejącego harnessu:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode ui
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode docs
```

Targetowane unit/instrumentation należy uruchamiać w modułach, do których należą pliki z aneksu. Przed wpisaniem konkretnego taska sprawdzić jego obecność w konfiguracji Gradle; nie zakładać, że sam test `:app` obejmuje testy feature. Chronić dane urządzenia: zachować `android.injected.androidTest.leaveApksInstalledAfterRun=true`, zgodność podpisu APK i zasady QA repo; nie czyścić danych użytkownika.

### Macierz funkcjonalna

| ID | Scenariusz | Oczekiwany wynik | Etap |
|---|---|---|---|
| QA01 | Wejście z podglądu do edycji | Ta sama strona i stabilny dokument, bez nowego renderera | R3 |
| QA02 | Tekst → oczekiwanie | Instrukcja czytelna, nie znika po czasie | R4 |
| QA03 | Anuluj lub ponowny tap narzędzia | Bez obiektu, bez dirty state, brak dymka | R3–R4 |
| QA04 | Tap pustej strony, wpisanie „Te”, Gotowe | Obiekt w wybranym miejscu, czytelne zaznaczenie | R1–R4 |
| QA05 | Zaznaczenie istniejącego elementu przy uzbrojonym narzędziu | Wybór obiektu, brak duplikatu i wyłączony tryb dodawania | R3 |
| QA06 | „+” na małym i dużym obiekcie | Porównywalny względny skok | R2 |
| QA07 | Cztery krawędzie, 1×/2×/4×, nakładające się obiekty | Osiągalny uchwyt, stabilna geometria, prawidłowa kolejność wyboru | R1 |
| QA08 | Pinch zaczęty na tle i niezaznaczonym tekście/podpisie; osobno na zaznaczonym obiekcie i uchwycie | Tło i niezaznaczone: zmiana widoku, brak zmiany dokumentu. Zaznaczone: według wariantu S2 | R5 |
| QA09 | Sekwencja jeden→dwa→jeden palec | Brak przypadkowego move/resize lub wstawienia | R5 |
| QA10 | Powiększenie i próba przewinięcia stron | Pan bez przypadkowej zmiany strony; Fit odblokowuje zwykły pager | R5–R6 |
| QA11 | Edycja przy dolnej krawędzi, IME, IME Back | Pole widoczne, draft zachowany, bez zmiany współrzędnych; dół strony osiągalny (O7) | R6P/R6 |
| QA12 | Obrót podczas draftu i zmiana panelu | Treść zachowana; brak ponownej inicjalizacji dokumentu | R3/R6 |
| QA13 | Zapis i ponowne wejście | Te same elementy, rozmiary i położenia | Wszystkie |
| QA14 | Nieudany zapis / Keep editing | Sesja i zoom pozostają, możliwy ponowny zapis | Wszystkie |
| QA15 | Zapis oryginału/aktualnej wersji i share | Dotychczasowy wybór źródła, brak overlay UI w PDF | R7–R8 |
| QA16 | Mała strona, CropBox, obrót, nie-A4 | Konwersja pt zgodna z realnym PDF, brak zgadywania A4 | R7 |
| QA17 | Undo usunięcia/zmiany podpisu, potem Save | Zasób podpisu dostępny, PDF poprawny | R9 |
| QA18 | Undo do stanu otwarcia | Save nieaktywne; zoom i zaznaczenie nie tworzą historii | R9 |
| QA19 | Limit elementów, niedostępna edycja, import podpisu | Komunikaty i wyjście dostępne, brak aktywnych mutacji podczas save/import | R3–R4 |
| QA20 | Jednorazowy podpis i opcja zachowania | Opt-in nadal widoczny i respektowany | R3/R9 |
| QA21 | Tap pustej strony → wpisywanie | Kursor i tekst na kartce, brak drugiego inputu/bitmapy aktywnego tekstu | R6A |
| QA22 | PL/DE, composing region, emoji, wklejenie >80 codepoints | Poprawna edycja i walidacja, brak uszkodzenia znaków lub cofania przez stary render | R6A |
| QA23 | Zmiana tekstu i rozmiaru → Anuluj | Przywrócony pełny stan sprzed draftu; nowy draft nie zostawia obiektu | R6A |
| QA24 | Gotowe → ponowne wejście → eksport | Zgodne położenie/baseline/rozmiar, bez podwójnego tekstu | R6A/R7 |
| QA25 | Dwa palce zaczynają na aktywnym inpucie | Zoom strony, brak utraty treści/composition i ruchu pola | R5/R6A |
| QA26 | Drag/resize przy każdej krawędzi | Lupa pokazuje punkt pracy, omija palec i chrome, uchwyt działa | R6B |
| QA27 | Lupa → drugi palec/cancel/App Lock/wyjście | Lupa znika, prywatna zawartość nie pozostaje na ekranie | R6B |
| QA28 | Kroki −/+ (oraz suwak, jeśli powstał w R3) → Undo | Jedna operacja na krok lub przeciągnięcie; granice i etykieta zgodne z rzeczywistym rozmiarem | R2/R3/R9 |
| QA32 | Klawiatura pojawia się i znika przy 1×, 2× i 4× | Element zachowuje rozmiar na ekranie (tolerancja z R6P), punkt pracy zachowany, bez arbitralnego Fit lub centrowania po każdym znaku (O6) | R6P/R6/R6A |
| QA33 | Lupa w Detail z `FLAG_SECURE` na A065 i na API 29 | Lupa pokazuje treść, nie czarny prostokąt (2.3: wariant API 26–27 usunięty, `minSdk = 29`) | R0S/R6B |
| QA35 | Każdy etap z S1–S4 | Wpis `supersedes` w dokumencie właścicielskim i zgoda Rafaela przed commitem etapu | R0/R5/R6/R6A |
| QA36 | Pigułka K2V przy DE 200%, ok. 360 dp i w poziomie — narzędzia, zaznaczenie, regulacja | Pełne etykiety, Gotowe widoczne; 2×2 w pionie, kolumna boczna w poziomie; cele ≥48 dp zmierzone na rzeczywistych kontrolkach (2.3: zastępuje regułę menu przepełnienia; O9, O10) | R3 |
| QA37 | Pigułka K2V przy TalkBack, pan i zoom strony | Pigułka cały czas widoczna; kolejność fokusu: instrukcja, akcje, Gotowe (E5) | R3/R4 |
| QA38 | Zaznaczony tekst/podpis → Edytuj/Zmień | Jedno tapnięcie, bez menu (O2) | R3 |
| QA39 | Rozmiar → −/+ → Wstecz; regulacja → systemowy Back; menu → Back | Zmiana zachowana, widok nieruchomy, menu zamyka się pierwsze (O3, O4) | R3 |
| QA40 | Fokus semantyki przy wejściu/wyjściu z regulacji i przy −/+ na min/max | Zgodnie z E3; bez utraty fokusu (O11) | R3 |
| QA41 | Zmiana stanu paska w obrębie jednej konfiguracji | Granice strony identyczne przed i po (O8) | R3 |

### Macierz wyglądu i dostępności

- PL i DE, jasny i ciemny motyw, font scale 100/150/200%; kompletność zasobów we wszystkich ośmiu językach.
- Referencyjny Nothing Phone 2/A065 oraz wąski viewport około 360 dp; pion i landscape. Osobno sprawdzić większą gęstość wyświetlania, bo to nie to samo co font scale.
- TalkBack: kolejność, aktywne narzędzie, instrukcja, anulowanie, move/resize bez drag, focus po zamknięciu panelu.
- Klawiatura systemowa i sprzętowa, nawigacja gestami i przyciskami; reduced motion.
- Docelowo kontrast zwykłego tekstu co najmniej 4,5:1 i istotnych granic/stanu 3:1; zmierzyć kolory, nie deklarować zgodności na podstawie screenów.
- Minimum 48 dp celów dotyku także przy zoomie; widoczna ikona może być mniejsza.
- Obraz PDF nie zmienia koloru w dark mode; UI i treść mają oddzielne role.

### Warunki zakończenia paczki

- [ ] Kryteria wszystkich zawartych etapów spełnione.
- [ ] Gate Kotlin przeszedł; uruchomione testy odróżnione od tylko skompilowanych.
- [ ] QA na urządzeniu ma zapisany build, język, skalę i wynik.
- [ ] Eksport sprawdzony niezależnie od preview.
- [ ] Brak nowych zależności feature → feature i duplikacji logiki geometrii.
- [ ] Bez przypadkowych zmian billing, OCR, podpisów trwałych, oryginału i share.
- [ ] Brak surowej treści dokumentu/podpisu w logach i preferencjach.
- [ ] Dokumentacja opisuje rzeczywisty stan, a niewykonane etapy pozostają TODO.
- [ ] Pakiet B ma nagranie pisania na kartce, pinch i lupy; same mockupy nie są dowodem realizacji.
- [ ] Wygląd edytora odpowiada wariantowi wybranemu w R0V, w jasnym i ciemnym motywie.
- [ ] Makiety nie wprowadziły nieuzgodnionych fontów, kolorów, snap do formularza ani pozornych pt.

## 9. Ryzyka, decyzje techniczne i wycofanie

| Ryzyko | Jak ograniczyć | Sygnał wymagający korekty |
|---|---|---|
| Ładniejszy uchwyt nie pokrywa hitboxa | Jedna polityka geometrii dla rysowania i dotyku | Trzeba dotykać obok symbolu |
| Pinch nadal konsumowany przez obiekt | Wspólny arbitraż i testy obu kolejności dotknięcia | Dirty state lub zmiana położenia po zoomie |
| Nowy panel zmniejsza kartkę | Wspólne, mierzone wysokości i stabilne constraints | Skok skali przy samym zaznaczeniu |
| Dymek zasłania mały viewport | Slot poza papierem; adaptacyjny fallback bez grotu | Niedostępne miejsce wstawiania/Anuluj |
| Fałszywa wartość pt | Metryki renderera i fizyczna geometria strony | Różny eksport przy tej samej liczbie |
| Przybliżenie zmienia zapis | Oddzielone viewport i współrzędne dokumentu | Różny eksport po samym Fit/zoom |
| Undo gubi podpis lub rośnie pamięć | Historia referencji, ograniczenie liczby kroków, kontrolowany cleanup | Przywrócony obraz nie daje się zapisać |
| Zmiana współdzielonego viewer psuje inne hosty | `rg` po wszystkich callerach, testy także poza Detail | Regresja PostScan/preview |
| Input na stronie rozjeżdża się z eksportem | Wspólne metryki fontu, baseline i macierz strona ↔ ekran | Tekst przeskakuje po Gotowe |
| IME gubi composing region lub przejmuje pinch | Jedno źródło draftu, odrzucanie starych renderów, integracyjny test gestów inputu | Znikające znaki lub brak zoomu nad polem |
| Lupa klatkuje albo jest pusta przy `FLAG_SECURE` | Tylko lupa platformowa, test w R0S, profil drag (2.3: `minSdk = 29`, brak wariantu bez lupy) | Czarna lupa na A065 lub duże alokacje przy drag |
| Nowe API nie aktualizuje fake’ów testów | Kompilacja wszystkich test sources w pełnym gate | Runtime bridge lub błędy androidTest |
| Zachowana wartość `scale` nadal kurczy stronę przy IME (2.3) | Kryterium rozmiaru ekranowego, R6P przed R6, pomiar przy 1×/2×/4× | Element mniejszy na ekranie po otwarciu klawiatury; skok przy limicie 4× |
| Kompensacja zmienia zoom PostScan (2.3) | Kompensacja włączana przez hosta; test PostScan w R6P | Inne zachowanie zoomu w PostScan |
| Fokus TalkBack ginie po zmianie zawartości paska (2.3) | Fokus tylko przy świadomym przejściu trybów (E3), test semantyki | Fokus wraca na początek ekranu po −/+ lub Wstecz |
| Rekomendacje agentów wdrożone jako decyzje (2.3) | Statusy Z/P/T w sekcji 4b; punkty P zatwierdzane przed etapem | Commit etapu z punktem P bez zgody Rafaela |

**Wycofanie:** pojedynczy commit dla etapu i odpowiadających mu testów/doców. Przed `git revert` sprawdzić zależności późniejszych etapów; nie obiecywać dowolnej kolejności cofania zmian kontraktów. Bez migracji zapisane dokumenty pozostają czytelne po wycofaniu. Po rozpoczęciu zmian asset lifecycle w R9 rollback musi zachować zasoby nadal używane przez dokumenty.

## 10. Aktualizacje dokumentacji właścicielskiej

| Dokument | Zmiana po wdrożeniu |
|---|---|
| `BeamDocs_UI_System.md` | Kompaktowy pasek, input na kartce, lupa, wybrany wariant wyglądu edytora (R0V), geometria, copy i adaptacja; jawne zastąpienie dawnych zasad panelu |
| `BeamDocs_App_Flow.md` | Wyłączność stanów, tap do edycji, blokada pagera w drafcie, Gotowe/Anuluj, nowy pinch, fokus/Fit, lupa i zakres Undo |
| `BeamDocs_Project_Memory.md` | Aktualne decyzje produktu i jawne supersedes dla zmienionych zasad |
| `docs/README.md` | Link i stan tego planu |
| Ten plan | Commit etapu, faktyczne testy, wyniki urządzenia, odstępstwa i TODO |

W App Flow znajdują się historyczne opisy tworzenia signed copy i nieaktualne nagłówki target/runtime. Bieżący kod zapisuje rewizję tego samego dokumentu. Przy aktualizacji sekcji rozdzielić historię od aktualnej reguły; nie przywracać starego przepływu.

## 11. Rejestr realizacji

| Etap | Status | Commit | Weryfikacja / odstępstwa |
|---|---|---|---|
| R0 | ZROBIONY (dokumentacja) | commit R0 na `codex/fill-sign-ux-polish` | 23.10.2026: plan w repo, wpisy App Flow/UI System, sprawdzenie bazy i testów; baseline z urządzenia zebrany na A065 (wynik R0 w sekcji 6); O12 eksport i TalkBack otwarte |
| R0S | TODO | — (gałąź niescalana) | Spike wykonalności pakietu B — nowy w 2.1 |
| R0V | ZROBIONY | — (gałąź probe usunięta) | 22.10.2026: rendery K0–K3 + K2V na A065; wybór Rafaela: K2V |
| R6P | ZROBIONY (pomiar na A065) | spike `b9ffa376` na niescalonej `codex/fill-sign-ime-check` | 25.10.2026: wariant 1 (kompensacja skali, wybór Rafaela). Element zachowuje szerokość na ekranie przy 1×, 2×, 4× i przy dolnej krawędzi, przy IME Back i obu drogach Gotowe; w klatkach animacji −0,3%/+0,2%; tolerancja O6 ±1%. Warunek klawiatury czytany w layoucie, nie w kompozycji. Otwarte przed R6: okno strony z klawiaturą 564×798 px, przy 2× szeroki element nie mieści się w całości (sekcja R6P, „Wynik R6P”) |
| R1 | ZROBIONY (kod + O1-A na A065) | commity R1 na `codex/fill-sign-ux-polish` | 23.10.2026: ramka 4 dp od treści, uchwyt poza rogiem (treść cała przesuwa), dotyk 48 dp wokół uchwytu; rysowanie i hit testing z `SignatureGrabPolicy.zones`; przy krawędzi uchwyt wchodzi do środka i działa tam, gdzie jest widoczny. Po O1-A (Rafael): uchwyt 18 → 12 dp; niezaznaczony element bez pola uchwytu; naprawiony błąd sprzed R1 — zmiana rozmiaru urywała się po kilku krokach (nowy `ViewConfiguration` przy każdej rekompozycji restartował `pointerInput`) i gubiła kroki między rekompozycjami, także przy przesuwaniu. Testy: `SignatureGrabPolicyTest` 12/12, `SigningZoomedElementInstrumentedTest` 10/10 na A065; testy „niezasłonięty element” i „jedno przeciągnięcie” padają przy starym kodzie. 24.10.2026 O1-A powtórzone na buildzie `fff92411` (Rafael): litery niezasłonięte, rozmiar jednym pociągnięciem, przesuwanie, ptaszek wstawiony ok. 1 cm obok tekstu, uchwyt ptaszka w prawym dolnym rogu strony powiększa i zmniejsza. Obserwacja do R2: domyślny ptaszek (wysokość 1,8% strony) jest tuż nad progiem czytelności `StampSizeBounds.Text` (1,2%), więc zmniejszanie od razu po wstawieniu daje ok. 8 px na ekranie przy 1× i wygląda jak brak reakcji. PL/DE 200% nie dotyczy R1 (ramka i uchwyt w dp, bez tekstu) — zostaje w O9/R3 |
| R2 | ZROBIONY (kod + QA na A065) | commit R2 na `codex/fill-sign-r2` | 24.10.2026: `ResizeFactor` (value class, ×1,10 / ÷1,10) zamiast przyrostu 0,02 szerokości strony; zmieniony typ `onResize`, wszystkie wywołania w jednym commicie; lewy górny róg zostaje, przy krawędzi koryguje istniejący clamp. Na granicy przycisk −/+ w wierszu zaznaczenia nieaktywny, akcja TalkBack pominięta — oba z `SignatureScalePolicy.resizeReach`. Etykiety semantyki bez nowych kluczy (istniejące „Zmniejsz/Powiększ podpis/element”). Testy: `SignatureScalePolicyTest` 21/21 (ten sam względny skok dla krótkiego i długiego tekstu, odwracalność, min/max, NaN, świeży ptaszek osiąga próg w 5 naciśnięciach), `SignDocumentElementsTest` 18/18, cały moduł 172/172. Nowy test instrumentowany `atTheReadabilityFloorShrinkIsOffInTheRowAndForTalkBack` naciska „−”, aż się wyłączy, i sprawdza próg dla strony w zmierzonych proporcjach (pierwsza wersja ustawiała próg dla 0,7071 i padła na A065 — błąd testu); `SigningElementsInstrumentedTest`, `SigningAddElementReachabilityInstrumentedTest`, `SigningZoomedElementInstrumentedTest`, `SigningGestureOwnershipInstrumentedTest` razem 63/63 na A065. Obserwacja z R1 (ptaszek przy progu): próg 1,2% bez zmian; „−” daje teraz widoczne kroki, przeciąganie uchwytu tuż po wstawieniu nadal mieści się w touch slop. 24.10.2026 QA na A065 (Rafael), PL 100%, jasny motyw: TEKST — „Te” i długi tekst rosną w podobnym tempie; GRANICE — „−” na „Te” wyszarza się na progu, wraca po „+”, długi tekst przy wyszarzonym „+” cały na stronie; PODPIS — 5 × „+” i 5 × „−” wraca do rozmiaru, widok nieruchomy, Zmień dostępne. Zrzuty niemożliwe (`FLAG_SECURE`), wynik z relacji Rafaela i `uiautomator dump`. DE, 200% i ciemny motyw nie sprawdzane — R2 nie zmienia układu ani tekstów |
| R3 | ZROBIONY (kod + QA na A065) | commity R3a i R3b na `codex/fill-sign-r3` | 25.10.2026, według 4a „Decyzja 2.4” i wariantu A (Rafael 25.10: pasek podąża za elementem, znika tylko poza widokiem). **R3a:** pasek A1 `SigningSelectionToolbar` zamiast `SigningSelectionRow` (usunięty); kontrakt `InPlaceSigningUi` dostał slot `SelectionToolbar`, a `ContextRow` stracił `onChangeSignature`; host kładzie slot na całym podglądzie, poza zoomem strony (strona w `Surface` ucinałaby pasek). Położenie: czysta `SelectionToolbarPlacement` (nad / pod / na elemencie, w granicach widoku, nic poza widokiem). Ramka raportuje obraz przez `onLayoutRectChanged`: `onGloballyPositioned` nie odpala przy pan/zoom w `graphicsLayer` i pasek zostawał w starym miejscu (zmierzone na A065). Widoczność decydowana w kompozycji: nieumieszczony pasek był nadal w drzewie semantyki. Uzbrojenie czyści zaznaczenie, zaznaczenie rozbraja. Bez nowych kluczy tekstów. **R3b:** dolny pasek K1 Grafit (`surfaceRaised`, płaskie narzędzia, neutralny wskaźnik, pogrubiona etykieta), nowy token `EditorToolIndicatorDark`. Wiersz trybu „Wypełnianie · strona 1 z 4” pominięty. Testy: `SelectionToolbarPlacementTest` 8/8, `SigningTapToPlaceTest` +2 (padają bez poprawki reducera), nowy `SigningSelectionToolbarInstrumentedTest` 3/3 (podąża przy 1×, 2× i po przesunięciu; znika poza widokiem i wraca; przy górze strony pod elementem), testy podpisu razem 69/69 i hosta Detail 240/240 na A065, w tym nowy test wyglądu `theToolsSitFlatOnTheGrafitBarAndOnlyTheArmedOneHasAPill` (pada przy powierzchni docka). 25.10.2026 QA na A065 (Rafael): PASEK, A1, PODĄŻA, KRAWĘDŹ zaliczone; DUŻY zaliczony poza układem poziomym — pływający pasek był szerszy od wąskiej strony i zasłaniał jej pola. **R3c** (Rafael: „tak”): w układzie obok strony te same akcje stoją w kolumnie bocznej nad narzędziami (`SelectionToolbarMode.Docked`, bez strzałki i podążania), w pionie bez zmian; testy `theElementToolbarDocksInTheColumnBesideTheLandscapePageAndFloatsUpright`, `uprightTheElementToolbarFloatsOverThePreview`, `theDockedToolbarCarriesTheSameActionsAndGoesWithTheSelection`. QA POZIOM (Rafael): ikony w kolumnie ok, ale pasek Grafit w poziomie „brzydki” i „styka się z podglądem” — pełnoszerokościowy pas wchodził bez odstępu w zaokrąglony podgląd i kończył się niżej. **R3d:** w kolumnie obok strony pasek jest kartą (12 dp od podglądu, 20 dp od krawędzi okna, dół równo z dołem podglądu, promień jak podgląd); test `besideThePageTheEditorBarIsACardClearOfThePageAndLevelWithIt` pada bez poprawki (18/18). QA KARTA (Rafael, 25.10.2026): wszystko ok. Otwarte: punkty 4b D2–D6 i E3/E5 bez zmian w tym etapie, ręczny TalkBack niemożliwy na A065 |
| R4 | ZROBIONY (kod + QA na A065) | commit R4 na `codex/fill-sign-r4` | 25.10.2026, zakres zatwierdzony przez Rafaela („tak”). **Instrukcja:** nowa `SigningPlacementHint` — pigułka na `surfaceRaised` z tekstem `bodyMedium` w kolorze zwykłej treści i Anuluj (ponowne uzbrojenie tego samego narzędzia, jak drugi tap narzędzia) zamiast szarego przypisu `bodySmall` z (i); ten sam slot nad paskiem Grafit, poza papierem; bez wygasania i flag „obejrzane”. Teksty instrukcji bez zmian. **Zapisz:** jeden przycisk; po pierwszej zmianie wypełniony `primary` (Sage) i taki zostaje w trakcie zapisu, bez zmian i przy otwartym drafcie płaski i nieaktywny; `canSave` bez zmian (B7). **Zaznacz (U10):** odstępstwo od „klucz bez zmian” — `stamp_menu_check` nazywa też wstawiony element w TalkBack („Ptaszek, strona 1, …”), więc narzędzie dostało własny klucz `fill_sign_tool_check` (PL „Zaznacz”, pozostałe 7 języków = dotychczasowa wartość); warunek z sekcji 4 („jeśli znaczenie techniczne się nie zmienia”) nie był spełniony. Rozmiar/Wstecz nieaktualne po 2.4; wyróżnienie aktywnego narzędzia i podpowiedzi po przytrzymaniu zrobione w R3. Testy: nowy `SigningPlacementHintInstrumentedTest` 5/5 (instrukcja nie znika po 10 s; przy zwykłym foncie mieści się w 56 dp slotu, także w dwóch liniach; Anuluj nic nie wstawia i nie zmienia dokumentu; znika po wstawieniu; przy tekście ustępuje polu klawiatury), `SigningElementsInstrumentedTest` 26/26, `DetailEditorHost` + `DetailLandscapeWorkspace` 282/282 na A065, w tym nowy `saveTurnsFilledSageOnceThereIsSomethingToSave`. Mutacje: bez pigułki padają 4 z 5 testów `SigningPlacementHintInstrumentedTest` (piąty sprawdza tylko jej brak), bez Sage pada test „Zapisz” we wszystkich trzech wariantach. 25.10.2026 QA na A065 (Rafael): PIGUŁKA (PL 100%, pion: „Zaznacz”, pigułka czytelna, zostaje po 10 s, Anuluj, „Zapisz” szare → Sage po wstawieniu) — „jest super”; DUŻY (DE, największa czcionka, pion: pigułka cała, „Abbrechen” nieucięte, strona nie skacze przy uzbrojeniu, „Häkchen” bez zmian, „Speichern” Sage) — „wszystko pasuje”; POZIOM (DE duża czcionka w poziomie: pigułka w kolumnie nad kartą; PL ciemny motyw: pigułka i Sage „Zapisz” czytelne) — „wszystko gra”. Otwarte: E4/E5 bez zmian, ręczny TalkBack niemożliwy na A065 |
| R5 | TODO | — | — |
| R6 | ZROBIONY (kod + QA na A065) | PR #237 (merge `df4365ff`), tag `device-ok/2026-10-25-fill-sign-polish-r6` | 25.10.2026: Rafael zatwierdził zakres R6a–R6f („tak, zakres R6 jak w tabeli”), wariant (b); G8 poza R6. **R6a** (tylko wydzielenie): `DocumentPageTransformState.kt` (149 linii) z `ZoomableDocumentTransformBox.kt` (316 → 179), `PdfViewerPageItem.kt` (205) z `PdfViewerPageContent.kt` (362 → 175); ruch sprawdzony skryptem (zmieniły się tylko `private` → `internal` dwóch funkcji). Nowy `DocumentPageTransformStateTest` 12/12 (mutacja granic: 3/12 padają). A065: `DetailEditorZoomInstrumentedTest` 9/9, zoom podpisu 20/20, `:ui:document-contract` 7/7, `:ui:pdf-viewer` 7/9 — 2 błędy `PdfWorkspaceTrayGeometryInstrumentedTest` (oczekiwane 449,3 dp, jest 411,4) występują tak samo na `origin/main` `61b74daa`. **R6b** (kompensacja): `DocumentPageTransformState` trzyma osobno zoom użytkownika i `layoutCompensation`; strona jest rysowana w ich iloczynie, a pan, granice, blokada pagera i nakładka liczą się od rysowanej skali. `onViewportPlaced` (wołane w `onPlaced`, pozycja w oknie odświeżana w `onGloballyPositioned`) trzyma prostokąt elementu w tym samym miejscu okna i przesuwa go tylko o tyle, żeby był `space16` wewnątrz okna strony; element szerszy od okna tylko je pokrywa. Granice strony mają pierwszeństwo, więc przy 1× element podnosi się o tyle, o ile wyżej zaczyna się okno (A065: 136 px). Sam ruch i nowy prostokąt przy tym samym rozmiarze nie ruszają strony. Geometria w nowym `DocumentPageCompensation.kt`; `InPlaceSigningSession.editingBounds: Rect?` (`SigningTextDraftReducer.editingBounds`, tylko geometria). Detail: `DetailPreviewPage` grupuje zoom, nakładkę i kompensację (bramka 8 parametrów). Testy: `DocumentPageCompensationTest` 15/15 (JVM), `SigningTextDraftTest` +2, stały `DetailEditorImeScreenSizeInstrumentedTest` 5/5 na A065 (każda klatka −0,3%/+0,2% przy 1×, 2×, 4× i dole strony; element nad klawiaturą; tapnięcie w skompensowaną stronę trafia w punkt strony). Bez kompensacji padają 5/5. **Mutacja „flaga z kompozycji zamiast lambdy” przeżyła** w dwóch wariantach (flaga liczona w `DetailPreviewArea` i Boolean czytany w kompozycji samego boxa): w obecnym kształcie kodu flaga dociera w tej samej klatce, więc opóźnienia z R6P nie dało się odtworzyć. Odczyt w layoucie zostaje jako bezpieczny. Regresja na A065: `:feature:document` 516/516 (3 wcześniejsze błędy listy i ekranu startowego tym razem przeszły), podpis 77/77, `:ui:pdf-viewer` 9/9, `:ui:document-contract` 7/7; bramka `kotlin` zielona. **R6c** (okno szerokości tacy): nowy `DocumentPageWindow.kt` w `:ui:document-contract` — `Modifier.documentPageWindow` (okno strony; podczas kompensacji całe miejsce, czytane w layoucie tą samą lambdą co kompensacja) i `fittedPageSize`, jedna reguła dopasowania A4 w całych pikselach (pełna wysokość, gdy szerokość się mieści, inaczej pełna szerokość; zastosowana do własnego wyniku zwraca go bez zmian). `ZoomableDocumentTransformBox` z `contentAspectRatio` układa treść na papierze; kompensacja liczy się od szerokości papieru, nie okna. `PdfViewerPageItem`: zewnętrzne okno przycina, `Surface` papieru leży w zoomie; host nie podaje już modyfikatora `aspectRatio`. Testy: `DocumentPageWindowTest` 8/8 (JVM); nowy `PdfWorkspacePageWindowInstrumentedTest` 3/3 na A065 — bez kompensacji okno i papier identyczne co do piksela z dosłowną kopią układu sprzed R6c w 9 rozmiarach pagera i 3 listy, bez zoomu i przy 2×; mutacja „okno bez centrowania w pionie” wywraca test pagera; z klawiaturą okno 946 px (taca − 2 × 4 dp), element 30% przy 2× cały; na kodzie R6b ten test pada (okno 560 px, element 564 px). Zrzut przed/po z tego testu (syntetyczna treść) poza repozytorium. `DetailEditorImeScreenSizeInstrumentedTest` 5/5: okno z klawiaturą 952×798 zamiast 564×798, przy 2× element 571 px cały (253–824 w oknie 64–1016), każda klatka −0,3%/+0,2%. Regresja na A065: `:feature:document` 516/516, podpis 77/77, PostScan 8/8, `:ui:pdf-viewer` 12/12, `:ui:document-contract` 7/7; bramka `kotlin` zielona. **R6d** (szerokość renderu, chronione): pomiar na A065 przed zmianą — taca kurczy się z animacją, więc jedno otwarcie i zamknięcie klawiatury dawało 8 żądań `onVisiblePageChanged` (900→800→700→600→700→800→900→1000), w teście z dwoma cyklami 15–16; każde anulowało poprzedni render widocznej strony. Zmiana tylko w liczeniu `targetWidthPx`: nowy `PdfWorkspaceRenderWidth` (`PdfWorkspaceAppearance.kt`) — podczas kompensacji zostaje szerokość z ostatniego pomiaru w spoczynku, bez kompensacji szerokość zmierzona jak dotąd; cache i kolejka bez zmian. Flaga czytana w `BoxWithConstraints` przez `Snapshot.withoutReadObservation`, czyli razem z rozmiarem tacy: zwykły odczyt dawał przy zwolnieniu klawiatury rekompozycję jeszcze ze starym, wąskim rozmiarem i jedno zbędne żądanie (zmierzone: `[1000, 1000]`). Testy: `PdfWorkspaceTargetWidthTest` +3 (JVM, 7/7); `PdfWorkspacePageWindowInstrumentedTest` +2 — z kompensacją `[1000]`, bez kompensacji `[1000, 600, 1000]` jak przed zmianą; na kodzie R6c test z kompensacją pada (`[1000, 600, 1000]`). `DetailEditorImeScreenSizeInstrumentedTest` 5/5 z prawdziwą klawiaturą: w cyklu klawiatury 0 żądań (przed: 4/4 przypadki padały), każda klatka −0,3%/+0,2%. Regresja na A065: `:ui:pdf-viewer` 12/14, `:ui:document-contract` 7/7, PostScan 8/8, podpis 73/77, `:feature:document` 513/516; wszystkie 9 błędów (`PdfWorkspaceTrayGeometryInstrumentedTest` 2, `SigningPlacementHintInstrumentedTest` 4, ruch listy 2, pusty ekran startowy 1) powtarzają się tak samo na kodzie R6c (zmiany produkcyjne R6d w stashu), więc nie pochodzą z R6d; przy R6c przechodziły, a telefon jest teraz w trybie ciemnym — do wyjaśnienia osobno. Bramka `kotlin` zielona. **R6e** („Dopasuj stronę”, G7): nowy `PdfViewerFitPagePill.kt` w `:ui:pdf-viewer` — pigułka w lewym górnym rogu tacy, wyglądem jak licznik stron, widoczna tylko przy zoomie użytkownika > 1 bieżącej strony; obszar tapnięcia sięga od rogu tacy poza pigułkę (≥ 48 dp), etykieta zawija się do 2 linii zamiast ucinać, szerokość do połowy tacy. Akcja to istniejące `DocumentPageTransformState.resetZoom()`: zoom i przesunięcie użytkownika znikają, kompensacja klawiatury zostaje; ani sesja, ani elementy, ani stan „niezapisane” nie są dotykane. Workspace trzyma stan zoomu każdej skomponowanej strony (`PdfViewerPageItemCallbacks.onTransformStateChanged`); host włącza pigułkę `PdfWorkspaceConfig.offersFitPage` (domyślnie wyłączone, więc PostScan i zwykły podgląd bez zmian), Detail przez `DetailPreviewPage.offersFitPage = signing.signingMode`. Nowy klucz `fill_sign_fit_page` w 8 lokalizacjach (EN „Fit page”, PL „Dopasuj stronę”, DE „Seite einpassen”). Testy na A065: nowy `PdfWorkspaceFitPageInstrumentedTest` 3/3 (EN/PL/DE przy foncie 1× i 2×: rola Button, cel ≥ 48 dp, etykieta bez ucięcia, lewa połowa tacy, tap → skala 1 i pigułka znika; przy klawiaturze tap zostawia kompensację 1,68×; host bez parametru nie pokazuje pigułki); mutacje „pigułka bez parametru hosta” i „tap nic nie robi” wywracają 3/3. `DetailEditorZoomInstrumentedTest` +2 (11/11): Fit w edytorze przywraca 1× i pager znowu przewija; zwykły podgląd Detail bez pigułki. Regresja na A065: `:ui:pdf-viewer` 17/17, `:feature:document` 518/518, podpis 77/77, PostScan 8/8, `:ui:document-contract` 7/7 — 9 błędów z R6d tym razem nie wystąpiło, po zmianie motywu na telefonie przez Rafaela (przyczyna nadal niepotwierdzona). Bramka `kotlin` zielona. **R6f** (dokumenty): App Flow — S1 wdrożone, wpis `supersedes` przy „While typing, the page shrinks to fit above the keyboard” (2026-10-18), „Dopasuj stronę” w regule zoomu edytora; UI System — nowy wpis 2026-10-25 (strona przy klawiaturze, okno na szerokość tacy, pigułka Fit); Project Memory — decyzja R6 z G8 poza zakresem; ten rejestr i wiersz S1. `git diff --check` czysty. **QA na A065 25.10.2026** (Rafael, build `3ef7c811`, baza v33 przez `install -r`), 8 bloków zaliczonych: JEDEN/DWA/CZTERY — O6/QA32 przy 1×, 2×, 4× (rozmiar elementu przy klawiaturze, IME Back i Gotowe bez Fit, strona stoi przy wpisywaniu, przy 4× bez skoku); DÓŁ — O7/QA11 (element nad panelem, dół strony osiągalny, pozycja bez zmian); FIT — O13 (reset widoku, pager znowu przewija, przy klawiaturze kompensacja zostaje, sam Fit nie daje pytania przy zamknięciu); DE200 — „Seite einpassen” i „Dopasuj stronę” przy maksymalnej czcionce bez ucięcia, jasny motyw (adb po bloku pokazał już przywrócone 1.0 i tryb ciemny, ustawienia potwierdzone przez Rafaela); INNE — O14 (zwykły podgląd i PostScan bez pigułki, zoom jak dotąd); POZIOM — ostrość przy klawiaturze bez ponownego renderu, obrót z otwartym polem (QA12), poziomo, fizyczna klawiatura. TalkBack na żywo niesprawdzony (A065), semantyka z testów instrumentalnych. Wpisy dokumentów zmienione z „device QA open” na datę QA. Bramka `ui` zielona, CI na PR zielone; PR #237 scalony 25.10.2026 |
| R6A | TODO | — | Input na kartce — nowy etap 2.0 |
| R6B | TODO | — | Lupa — nowy etap 2.0 |
| R7 | TODO | — | — |
| R8 | TODO | — | — |
| R8A | ODRZUCONY | — | Decyzja Rafaela 22.10.2026: sugestia nazwy bez zmian |
| R9 | TODO | — | — |
| R10 | TODO | — | — |

## 12. Instrukcja dla agenta wdrażającego

Zacznij od R0, porównaj HEAD z bazą planu i wskaż drift. Następnie wykonuj małe etapy w ustalonej kolejności pakietu A: R1 → R2 → R3 → R4 → R6P → R6 (R0V jest zakończony, wybrany K2V). Zachowanie edytora opisuje sekcja 4b: punkty **Z** wdrażaj, punktów **P** nie commituj bez zgody Rafaela, punkty **T** rozstrzygnij pomiarem przed etapem. Wdrażaj wyłącznie reguły oznaczone [A]. S1 jest zatwierdzone (22.10.2026); przed etapem, którego dotyczy S2–S4, zatrzymaj się i poproś Rafaela o zgodę na konkretną zastępowaną regułę. Uwaga na rozmiary: `PdfViewerPageContent.kt` 362/400 linii, `ZoomableDocumentTransformBox.kt` współdzielony z PostScan. Używaj istniejących kontraktów i tokenów; nowe symbole sprawdzaj przed utworzeniem. Przed rozszerzeniem dużego pliku sprawdź limity repo: plik ekranu do 400 linii, Composable do 120 linii i do 8 parametrów; ViewModel do 400 linii i 8 zależności, z zasadami wyjątków z Development Rules. Wydziel odpowiedzialność przed rozbudową.

Nie oznaczaj etapu jako skończonego na podstawie samej kompilacji. Jeśli urządzenie, pełny gate lub weryfikacja PDF są niedostępne, zapisz to jako konkretny brak. Nie dodawaj telemetryki ani pełnej przebudowy aplikacji. Utworzenie tego planu nie jest wykonaniem etapów ani publikacją zmian w repo.

## Aneks A. Mapa plików istniejących w bazowym commicie

Poniższe ścieżki zweryfikowano w drzewie repo. Główne pliki implementacji poddano analizie; lista testów wskazuje istniejące miejsca rozszerzenia, nie oznacza ich uruchomienia. Nowe symbole proponowane w planie nie są na tej liście.

- [SigningElementFrame.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningElementFrame.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningElementFrame.kt`
- [SignatureGrabPolicy.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/policy/SignatureGrabPolicy.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/policy/SignatureGrabPolicy.kt`
- [SignatureScalePolicy.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/policy/SignatureScalePolicy.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/policy/SignatureScalePolicy.kt`
- [SignaturePlacementGestures.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/policy/SignaturePlacementGestures.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/policy/SignaturePlacementGestures.kt`
- [SignatureGrabGestures.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignatureGrabGestures.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignatureGrabGestures.kt`
- [SignatureOverlay.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignatureOverlay.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignatureOverlay.kt`
- [SigningSelectionRow.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningSelectionRow.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningSelectionRow.kt`
- [SigningContextRow.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningContextRow.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningContextRow.kt`
- [SigningElementLabels.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningElementLabels.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningElementLabels.kt`
- [SigningElementsReducer.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningElementsReducer.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningElementsReducer.kt`
- [SigningElementCommands.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningElementCommands.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningElementCommands.kt`
- [SignDocumentUiState.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentUiState.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentUiState.kt`
- [SignDocumentSession.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentSession.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentSession.kt`
- [SignDocumentViewModel.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentViewModel.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentViewModel.kt`
- [InPlaceSigningSession.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/InPlaceSigningSession.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/InPlaceSigningSession.kt`
- [SigningTextDraft.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningTextDraft.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningTextDraft.kt`
- [SigningTextDraftPanel.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningTextDraftPanel.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningTextDraftPanel.kt`
- [SigningExit.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningExit.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SigningExit.kt`
- [DetailEditorDock.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/content/DetailEditorDock.kt) — `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/content/DetailEditorDock.kt`
- [DetailEditorToolbar.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailEditorToolbar.kt) — `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailEditorToolbar.kt`
- [DetailChromeMetrics.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailChromeMetrics.kt) — `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailChromeMetrics.kt`
- [DetailEditorTopBar.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DetailEditorTopBar.kt) — `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DetailEditorTopBar.kt`
- [DetailSigningHost.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/content/DetailSigningHost.kt) — `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/content/DetailSigningHost.kt`
- [DetailPreviewArea.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/content/DetailPreviewArea.kt) — `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/content/DetailPreviewArea.kt`
- [DetailOcrDock.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailOcrDock.kt) — `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailOcrDock.kt`
- [InPlaceSigningUi.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/ui/signing-contract/src/main/java/com/rafaelpaula/beamdocs/signing/ui/InPlaceSigningUi.kt) — `ui/signing-contract/src/main/java/com/rafaelpaula/beamdocs/signing/ui/InPlaceSigningUi.kt`
- [ZoomableDocumentTransformBox.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/ZoomableDocumentTransformBox.kt) — `ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/ZoomableDocumentTransformBox.kt`
- [PdfViewerPageContent.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/ui/pdf-viewer/src/main/java/com/rafaelpaula/beamdocs/pdf/ui/viewer/PdfViewerPageContent.kt) — `ui/pdf-viewer/src/main/java/com/rafaelpaula/beamdocs/pdf/ui/viewer/PdfViewerPageContent.kt`
- [PdfWorkspaceContent.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/ui/pdf-viewer/src/main/java/com/rafaelpaula/beamdocs/pdf/ui/viewer/PdfWorkspaceContent.kt) — `ui/pdf-viewer/src/main/java/com/rafaelpaula/beamdocs/pdf/ui/viewer/PdfWorkspaceContent.kt`
- [PdfWorkspaceAppearance.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/ui/pdf-viewer/src/main/java/com/rafaelpaula/beamdocs/pdf/ui/viewer/PdfWorkspaceAppearance.kt) — `ui/pdf-viewer/src/main/java/com/rafaelpaula/beamdocs/pdf/ui/viewer/PdfWorkspaceAppearance.kt`
- [TextStampMeasurer.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/domain/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/domain/render/TextStampMeasurer.kt) — `domain/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/domain/render/TextStampMeasurer.kt`
- [TextStampRenderer.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/data/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/data/TextStampRenderer.kt) — `data/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/data/TextStampRenderer.kt`
- [TextStampImageUseCase.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/usecase/TextStampImageUseCase.kt) — `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/usecase/TextStampImageUseCase.kt`
- [TextStampSpec.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/domain/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/domain/model/TextStampSpec.kt) — `domain/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/domain/model/TextStampSpec.kt`
- [SourcePdfStamper.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/data/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/data/SourcePdfStamper.kt) — `data/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/data/SourcePdfStamper.kt`
- [SignatureGrabPolicyTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/test/java/com/rafaelpaula/beamdocs/signatures/policy/SignatureGrabPolicyTest.kt) — `feature/signatures/src/test/java/com/rafaelpaula/beamdocs/signatures/policy/SignatureGrabPolicyTest.kt`
- [SignatureScalePolicyTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/test/java/com/rafaelpaula/beamdocs/signatures/policy/SignatureScalePolicyTest.kt) — `feature/signatures/src/test/java/com/rafaelpaula/beamdocs/signatures/policy/SignatureScalePolicyTest.kt`
- [SignDocumentElementsTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/test/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentElementsTest.kt) — `feature/signatures/src/test/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentElementsTest.kt`
- [SigningTapToPlaceTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/test/java/com/rafaelpaula/beamdocs/signatures/ui/SigningTapToPlaceTest.kt) — `feature/signatures/src/test/java/com/rafaelpaula/beamdocs/signatures/ui/SigningTapToPlaceTest.kt`
- [SigningTextDraftTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/test/java/com/rafaelpaula/beamdocs/signatures/ui/SigningTextDraftTest.kt) — `feature/signatures/src/test/java/com/rafaelpaula/beamdocs/signatures/ui/SigningTextDraftTest.kt`
- [SigningExitTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/test/java/com/rafaelpaula/beamdocs/signatures/ui/SigningExitTest.kt) — `feature/signatures/src/test/java/com/rafaelpaula/beamdocs/signatures/ui/SigningExitTest.kt`
- [SigningZoomedElementInstrumentedTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/androidTest/java/com/rafaelpaula/beamdocs/signatures/ui/SigningZoomedElementInstrumentedTest.kt) — `feature/signatures/src/androidTest/java/com/rafaelpaula/beamdocs/signatures/ui/SigningZoomedElementInstrumentedTest.kt`
- [SigningGestureOwnershipInstrumentedTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/androidTest/java/com/rafaelpaula/beamdocs/signatures/ui/SigningGestureOwnershipInstrumentedTest.kt) — `feature/signatures/src/androidTest/java/com/rafaelpaula/beamdocs/signatures/ui/SigningGestureOwnershipInstrumentedTest.kt`
- [SigningAddElementReachabilityInstrumentedTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/signatures/src/androidTest/java/com/rafaelpaula/beamdocs/signatures/ui/SigningAddElementReachabilityInstrumentedTest.kt) — `feature/signatures/src/androidTest/java/com/rafaelpaula/beamdocs/signatures/ui/SigningAddElementReachabilityInstrumentedTest.kt`
- [DetailEditorHostInstrumentedTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/document/src/androidTest/java/com/rafaelpaula/beamdocs/documents/ui/detail/DetailEditorHostInstrumentedTest.kt) — `feature/document/src/androidTest/java/com/rafaelpaula/beamdocs/documents/ui/detail/DetailEditorHostInstrumentedTest.kt`
- [DetailEditorZoomInstrumentedTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/document/src/androidTest/java/com/rafaelpaula/beamdocs/documents/ui/detail/DetailEditorZoomInstrumentedTest.kt) — `feature/document/src/androidTest/java/com/rafaelpaula/beamdocs/documents/ui/detail/DetailEditorZoomInstrumentedTest.kt`
- [DetailSigningStateRecreationInstrumentedTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/document/src/androidTest/java/com/rafaelpaula/beamdocs/documents/ui/detail/DetailSigningStateRecreationInstrumentedTest.kt) — `feature/document/src/androidTest/java/com/rafaelpaula/beamdocs/documents/ui/detail/DetailSigningStateRecreationInstrumentedTest.kt`
- [DetailSigningSaveInstrumentedTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/document/src/androidTest/java/com/rafaelpaula/beamdocs/documents/ui/detail/DetailSigningSaveInstrumentedTest.kt) — `feature/document/src/androidTest/java/com/rafaelpaula/beamdocs/documents/ui/detail/DetailSigningSaveInstrumentedTest.kt`
- [DetailLayoutMetricsInstrumentedTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/document/src/androidTest/java/com/rafaelpaula/beamdocs/documents/ui/detail/DetailLayoutMetricsInstrumentedTest.kt) — `feature/document/src/androidTest/java/com/rafaelpaula/beamdocs/documents/ui/detail/DetailLayoutMetricsInstrumentedTest.kt`
- [DetailOcrActionChipInstrumentedTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/document/src/androidTest/java/com/rafaelpaula/beamdocs/documents/ui/detail/DetailOcrActionChipInstrumentedTest.kt) — `feature/document/src/androidTest/java/com/rafaelpaula/beamdocs/documents/ui/detail/DetailOcrActionChipInstrumentedTest.kt`
- [DetailOcrCoverageNoticeInstrumentedTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/feature/document/src/androidTest/java/com/rafaelpaula/beamdocs/documents/ui/detail/DetailOcrCoverageNoticeInstrumentedTest.kt) — `feature/document/src/androidTest/java/com/rafaelpaula/beamdocs/documents/ui/detail/DetailOcrCoverageNoticeInstrumentedTest.kt`
- [PdfWorkspaceTrayGeometryInstrumentedTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/ui/pdf-viewer/src/androidTest/java/com/rafaelpaula/beamdocs/pdf/ui/viewer/PdfWorkspaceTrayGeometryInstrumentedTest.kt) — `ui/pdf-viewer/src/androidTest/java/com/rafaelpaula/beamdocs/pdf/ui/viewer/PdfWorkspaceTrayGeometryInstrumentedTest.kt`
- [TextStampRendererTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/data/signatures/src/androidTest/java/com/rafaelpaula/beamdocs/signatures/data/TextStampRendererTest.kt) — `data/signatures/src/androidTest/java/com/rafaelpaula/beamdocs/signatures/data/TextStampRendererTest.kt`
- [TextStampSaveTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/data/signatures/src/androidTest/java/com/rafaelpaula/beamdocs/signatures/data/TextStampSaveTest.kt) — `data/signatures/src/androidTest/java/com/rafaelpaula/beamdocs/signatures/data/TextStampSaveTest.kt`
- [SignaturePlacementPdfMappingTest.kt](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/domain/signatures/src/test/java/com/rafaelpaula/beamdocs/signatures/domain/render/SignaturePlacementPdfMappingTest.kt) — `domain/signatures/src/test/java/com/rafaelpaula/beamdocs/signatures/domain/render/SignaturePlacementPdfMappingTest.kt`

## Aneks B. Źródła zasad i ustaleń

- [AGENTS.md](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/AGENTS.md)
- [AI_LESSONS.md](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/AI_LESSONS.md)
- [docs/codex/TASK_ROUTING.md](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/docs/codex/TASK_ROUTING.md)
- [docs/codex/ANALYSIS_AND_PLANNING.md](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/docs/codex/ANALYSIS_AND_PLANNING.md)
- [docs/codex/COMMANDS.md](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/docs/codex/COMMANDS.md)
- [docs/README.md](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/docs/README.md)
- [BeamDocs_Project_Memory.md](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/BeamDocs_Project_Memory.md)
- [BeamDocs_UI_System.md](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/BeamDocs_UI_System.md)
- [BeamDocs_App_Flow.md](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/BeamDocs_App_Flow.md)
- [BeamDocs_Development_Rules.md](https://github.com/sagrael1974/BeamDocs/blob/18700d5a21544fd6e0a9701df088d080622e3694/BeamDocs_Development_Rules.md)

Materiał wizualny: cztery screeny Rafaela (podgląd, wejście do edycji, uzbrojone narzędzie tekstu, zaznaczony mały element), późniejsze zestawy makiet oraz trzy wygenerowane koncepcje: edycja na kartce, przybliżenie/lupa i kompaktowy pasek. Plik nie zawiera kopii prywatnego dokumentu ani traktowanych jako specyfikacja detali wygenerowanych obrazów.

## Aneks C. Historia decyzji planu

| Wersja | Data | Zmiana |
|---|---|---|
| 1.0 | 22.10.2026 | Pierwszy plan usprawnienia ramki, wielkości, panelu, instrukcji i gestów na podstawie repo |
| 2.0 | 22.10.2026 | Po akceptacji Rafaela: połączenie edycji na kartce, lupy i kompaktowego paska; nowy R8A usuwający skok sugestii; zmienione stany, priorytety, QA i granice makiet |
| 2.1 | 22.10.2026 | Po przeglądzie kodu (`origin/main` `6b08b0ce`) i źródeł zewnętrznych (sekcja 2a): zastępowane decyzje S1–S4 z osobną zgodą; R8A wąsko i jako pierwszy, bez zamiany karty na chip; R6 do pakietu A, bez zależności od R5; R5 w wariancie pośrednim (P1); lupa tylko platformowa API 28+ (P1); R7 → P2; prototyp wydzielony do spike'u R0S; R3 bez stanów IME; suwak z R2 do R3 jako opcja; bez trwałych jednorazowych wskazówek; zakres planu A + R0S, pakiet B w osobnym planie |
| 2.2 | 22.10.2026 | Rafael: sugestia nazwy zostaje jak jest → R8A odrzucony, jego QA usunięte; obecny edytor oceniony jako „nudny” → sekcja 4a (diagnoza, warianty K0–K3, ocena makiet kolegi) i etap R0V (rendery Compose przed R3/R4); pakiet A: R0 → R0V → R1 → R2 → R3 → R4 → R6 |
| 2.2 (uzupełnienie) | 22.10.2026 | R0V zrobiony: rendery K0–K3 i K2V na A065; Rafael wybrał K2V (pigułka vibrant). Dopisane: specyfikacja kierunku K2V, wnioski ze źródeł (Material floating toolbar, NN/g modes, Google Photos, iOS 26, Adobe), QA36–QA37 |
| 2.2 (S1) | 22.10.2026 | Rafael zatwierdził S1: przy pisaniu strona nie kurczy się do Fit, zoom i punkt pracy zostają (R6). S2–S4 nadal czekają na decyzję |
| 2.3 | 23.10.2026 | Po wzajemnym przeglądzie Claude i kolegi: nowa sekcja 4b „Specyfikacja UX pakietu A” ze statusami Z/P/T i scenariuszami odbioru O1–O14; reguły sekcji 3 oznaczone [A]/[B]; pasek zaznaczenia Edytuj/Zmień · Rozmiar · ⋯ · Gotowe i regulacja Wstecz · − · + · Gotowe (P — zachowuje dzisiejszy bezpośredni Edytuj/Zmień); systemowy Back i fokus TalkBack (P); adaptacja 2×2 w pionie i kolumna boczna w poziomie zamiast menu przepełnienia (P); kryterium R6 = rozmiar ekranowy, nie `scale` (kod: mnożnik nad Fit, limit 4×) i nowy etap R6P w pakiecie A; bez automatycznego progu czytelności; elewacja papieru odłożona do R8, „Zapisz” Sage do R4, większa strona do R3; `onResize` przez zmianę typu; S2 z rekomendacją (b); R9 przed R7 bez rozszerzania zakresu; usunięte sprzeczności S1/R0V/R8A; suwak odłożony |
| 2.3 (R0) | 23.10.2026 | Plan w repo jako `docs/codex/FILL_SIGN_UX_POLISH_PLAN.md`; wpisy „planowane” w App Flow i UI System; punkty P z 4b nadal proponowane (Rafael: R0 bez czekania na ich decyzję); baza sprawdzona względem `origin/main` `16683576` |
| 2.3 (minSdk) | 23.10.2026 | Rafael przyjął `minSdk = 29` jako osobny slice przed planem; lupa platformowa dostępna na każdym wspieranym API, zapisy o API 26–27 usunięte |
| 2.4 (R6 plan) | 25.10.2026 | Rafael wybrał wariant (b) dla okna strony przy klawiaturze; plan R6a–R6f z chronionym R6d (szerokość renderu), nowym kluczem „Dopasuj stronę” (R6e) i propozycją pominięcia G8 |
| 2.4 (R6P) | 25.10.2026 | Rafael wybrał wariant 1 (kompensacja skali) i niescaloną gałąź `codex/fill-sign-ime-check`. Pomiar na A065 spełnia G3–G6 co do rozmiaru; tolerancja O6 ±1%; otwarte ograniczenie okna strony z klawiaturą (wynik w sekcji R6P) |
| 2.4 (R4) | 25.10.2026 | Rafael zatwierdził zakres R4: pigułka instrukcji z Anuluj, „Zapisz” Sage, „Zaznacz” przez nowy klucz `fill_sign_tool_check` (U10 bez zmiany wartości `stamp_menu_check`, bo ten klucz nazywa też wstawiony element); rejestr w sekcji 11 |
| 2.4 (R3) | 25.10.2026 | Rafael wybrał wariant A zachowania paska A1 (podąża za elementem przy pan/zoom, znika tylko poza widokiem) i zatwierdził zakres R3a + R3b; R3 wdrożony, rejestr w sekcji 11 |
| 2.4 | 24.10.2026 | R2 wdrożony z krokiem ×1,10 (Rafael). Rafael wycofał K2V: dolny pasek K1 Grafit zawsze z narzędziami, akcje elementu w pływającym pasku A1 przy elemencie (same ikony, pod elementem przy braku miejsca). Nowe S5 zatwierdzone; w 4b zastąpione U2, U4–U8, B3, B5 i część B8 |

Aktualizacja 2.0 jest zmianą planu, nie implementacją ani potwierdzeniem wyników testów. Zachowano bazę źródłową i istniejące referencje; nowe nazwy komponentów/testów są propozycjami. Bieżący HEAD należy sprawdzić w R0.
