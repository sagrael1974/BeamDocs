# BeamDocs — kolejność prac (plan nadrzędny)

**Status:** kolejność przyjęta przez Rafaela 26.11.2026 („tego będziemy się trzymali”); plik skrócony 25.12.2026.
**Rola pliku:** mówi tylko, **co jest następne i co zostało otwarte**. Szczegóły każdego punktu żyją w jego własnym planie, a decyzje produktowe w dokumentach właścicielskich (`docs/README.md` → Authority And Maintenance). Ten plik niczego nie rozstrzyga w obszarach chronionych z `AGENTS.md`.
**Historia:** numery PR, daty, cytaty decyzji i pełne opisy otwartych pozycji są w `docs/codex/WORK_ORDER_HISTORY.md` (stan na 25.12.2026, już nieuzupełniany).

**Zasada kolejności:** najpierw fundament wyglądu, potem nowe ekrany. Każdy nowy ekran budujemy raz, od razu w nowym stylu. Billing na końcu, bo dopiero wtedy wiadomo, co trafia do Pro.

**Jak prowadzić ten plik:** po scaleniu zmień stan kroku i usuń zamkniętą pozycję; dowody i przebieg zostają w PR. Nowa otwarta pozycja to jedna linia: co i gdzie. Zmiana kolejności tylko na decyzję Rafaela. Plik ma zostać poniżej ok. 25 KB; gdy rośnie, zamknięte rzeczy wylatują, a nie dostają dopisków.

## 1. Kolejność

| # | Krok | Stan |
|---|---|---|
| 0 | Rozgrzewka | zrobione (#346, #347); trzy sprawdzenia na telefonie odłożone, sekcja 3 |
| 1 | Redesign B — fundament; obrót stron R0–R4 bez interfejsu | zrobione (29.11) |
| 2 | Redesign B — ekrany | w toku: zostały Wypełnij i podpisz, puste stany |
| 3 | Narzędzia stron — interfejs: obrót (R5) i zmiana kolejności stron | do zrobienia |
| 4 | Skan dowodu / paszportu | do zrobienia |
| 5 | Łączenie PDF | do zrobienia |
| 6 | Free/Pro i billing | do zrobienia |
| 7 | Przygotowanie wydania | do zrobienia |

Terminy obok kolejności:

- **Styczeń 2027** — dzień zależności T8 (Kotlin, AGP, compileSdk; TK1 jest warunkiem), gdy żaden duży slice z UI nie jest otwarty.
- **Alerty Dependabot** (SEC4 / DQ9) — wyłączone w odczycie z 06.12.2026, czekają na zgodę Rafaela.

## 2. Kroki

### Krok 2 — Redesign B: ekrany

**Zrobione:** Start i powłoka, Dokumenty (lista, hub, wnętrze folderu), Terminy, PostScan, Podgląd, Szukaj, Opcje z kopią zapasową i podstronami, ekran blokady (#444, nowy wygląd #445, jasne ikony paska stanu). Nawigacja v2 (Start, Dokumenty, Terminy, Opcje) wdrożona.

**Zostało:**

1. **Wypełnij i podpisz** w B: część A, ekran edytora (`wypelnij-b-edytor`, #453). Zostaje część B (zakres zatwierdzony 26.12): pole tekstu i daty, arkusz wyboru podpisu, komunikaty, przyciski pytania o wyjście.
2. **Grupa 1 (zrobiona):** okna i arkusze. Wspólna ramka okien B i okno usuwania B-Usun (#448); okna neutralne: przyciski, ikony okien hasła, wspólne pole tekstowe z wierszem błędu (`okna-b-pola`, #449). Trzy arkusze (Więcej, Przenieś z wyborem folderu w PostScan i nowym folderem, Dodaj/Edytuj termin) (`arkusze-b`, #450). Przyciski pytania o wyjście z edytora: razem z „Wypełnij i podpisz”.
3. **Puste stany** — z ilustracjami; także motyw pustej listy „Bez folderu” (dziś lupa).
4. **Kolejka „Poprawki przepływu”** i **efekty** (niżej), każda pozycja przy swoim ekranie.

**Zasady tego kroku:**

- Tablica z płótna „BeamDocs – 3 kierunki” wygrywa z dokumentami właścicielskimi (Rafael, 12.12); nadpisana reguła dostaje notkę `supersedes` w tym samym slice'ie. Nadal pytamy o nieprawdziwy tekst i o późniejsze decyzje Rafaela.
- Tablica i ekran obok siebie z listą różnic powstają raz, przy pokazaniu działającego ekranu (`WORKER_BRIEF.md` → Look Check). Prywatne zrzuty tablic nie trafiają do PR.
- Ciemnych tablic już nie rysujemy; ciemny tryb sprawdzamy w działającym ekranie.

**Poprawki przepływu (Rafael, 06.12: „przyjmuję wszystkie propozycje”) — otwarte:**

- **3.** Potwierdzenie po zapisie skanu: komunikat i podświetlenie nowego wiersza na Starcie. W kroku 3 dochodzi akcja „Edytuj strony”.
- **6.** Skan z otwartego folderu wstępnie wybiera ten folder (dziś trafia do „Bez folderu”). Semantyka zapisu skanu i pierwszeństwo wobec sugestii Smart: własny plan.
- **8.** Ekran Pro z Opcji pokazuje „Osiągnięto limit dokumentów” przy 2 dokumentach: krok 6.
- **10.** Zaznaczony wiersz, który znika z listy przez zmianę w tle, zostaje zaznaczony: slice do ustalenia.

**Efekty i ruch (Rafael, 06.12: „przyjmiemy to do planu”)**, w granicach `BeamDocs_UI_System.md` → Motion, oceniane na buildzie zbliżonym do release:

- **Najpierw:** (1) reakcja kafli i wierszy na dotyk, 120 ms; (2) „pop” gwiazdki, 320 ms, z krótką haptyką; (3) podświetlenie wiersza po zapisie skanu, bez wjazdu; (6) haptyczne tyknięcie przy przeciąganiu w „Edytuj strony” i na liście łączenia.
- **Później:** (4) kółko w przycisku zmienia się w znak wyboru; (5) usunięty wiersz zwija się w 240 ms; (7) licznik w bento przewija się przy zmianie.
- **Nie robimy:** pętli i ruchu ozdobnego, shimmera, gradientów, przesuwanych przejść zakładek, przelotu miniatury do Podglądu, animowanego wejścia pustych stanów.

### Krok 3 — narzędzia stron: interfejs

Jeden ekran „Edytuj strony” z siatką miniatur (P4-b, R5 w `PAGE_TOOLS_PLAN.md`), z jedną sesją „Zapisz” / „Anuluj”:

1. **Obrót** stron.
2. **Zmiana kolejności stron** — Free. W zakresie `PAGE_TOOLS_PLAN.md` od 26.11.2026: układ stron rewizji to permutacja stron źródła plus obroty (K1). Elementy Fill and Sign podróżują ze stroną (K2), a OCR zostaje przy źródle z przeliczaniem numerów stron (K3, inwentarz w sekcji 4.3 planu).

Propozycja ekranu na płótnie (06.12; układ nieprzyjęty): strona B, rząd y 23100 — B-Strony-Po-Zapisie, B-Strony-Wejscie, B-Strony, B-Strony-Wybrana. Wejścia wybrane przez Rafaela („1 i 3 pasuje”): Podgląd → „Więcej” → „Edytuj strony” oraz snackbar po zapisie wielostronicowego skanu („Zapisano dokument · N stron” / „Edytuj strony”); bez skrótu na PostScan, semantyka zapisu skanu bez zmian. Otwarte: usuwanie strony (K1 je wyklucza), „Przepleć strony” dla skanów dwustronnych, strona z elementami Fill and Sign, dokumenty ponad limit, ciemny tryb i 200%.

### Krok 4 — skan dowodu / paszportu

Free. Plan do napisania. Decyzje już podjęte (26.11):

- dla dowodu osobistego, paszportu i podobnych dokumentów;
- **bez OCR** (i przez to bez Smart Organization); domyślna nazwa typu „Dowód osobisty” / „Paszport” + data, folder wybiera użytkownik.

Kierunek techniczny do potwierdzenia w planie:

- skan ML Kit z limitem stron (karta: 2, paszport: 1), tryb FULL; ML Kit nie ma trybu dowodu;
- złożenie na jednej stronie A4 **w skali 1:1**: karta ID-1 85,60 × 53,98 mm (dowód, prawo jazdy, karta pobytu), paszport ID-3 125 × 88 mm; inne formaty: dopasuj do strony;
- użyć istniejącej ścieżki `PdfDocument` / `PdfRenderer` (`PdfA4Normalizer`, `AndroidScanPdfOptimizer`), bez drugiej równoległej;
- opcjonalny napis „KOPIA” / „KOPIE” (DE: §20 PAuswG wymaga kopii rozpoznawalnej jako kopia);
- **„bez OCR” wymaga trwałego znacznika na dokumencie**: `OcrStatus.NONE` znaczy dziś „jeszcze nie próbowano” i wraca do kolejki (np. po przywróceniu kopii, w `DeleteDocumentUseCase`). Znacznik musi przetrwać backup/restore i ukryć ręczne uruchomienie OCR → model danych, migracja i format kopii (obszary chronione).

### Krok 5 — łączenie PDF

Kandydat do Pro (Adobe Scan ma łączenie tylko w Premium). Plan do napisania. Warunki znane już teraz:

- wynik to nowy dokument, oryginały zostają; usunięcie oryginałów tylko jako osobny, potwierdzony krok;
- do rozstrzygnięcia: OCR nowego dokumentu, dokumenty z podpisem (łączymy aktualny wynik), dokumenty zaszyfrowane, limity stron;
- dopóki billing nie istnieje, funkcja działa dla wszystkich; blokada Pro dochodzi w kroku 6.

Propozycja przepływu na płótnie (06.12; nieprzyjęta): strona B, rząd y 21600 — B-Polacz-Wejscie (zaznaczanie → „Więcej” → „Połącz w jeden PDF”), B-Polacz (nazwa, lista z kolejnością, „Dodaj dokument”), B-Polacz-Trwa (kółko w przycisku, bez „Anuluj”), B-Polacz-Wynik (nowy dokument w Podglądzie, snackbar z akcją „Usuń oryginały” → zwykłe potwierdzenie). Otwarte dodatkowo: folder docelowy, anulowanie w trakcie, akcje TalkBack do zmiany kolejności.

### Krok 6 — Free/Pro i billing

Punkt wyjścia: `docs/design/MONETIZATION_REDESIGN_PLAN.md` (08.2026) — według Rafaela tylko zarys. Plan przepisać dopiero teraz, gdy znamy wszystkie funkcje.

Kierunek z rozmowy 26.11 (propozycja, **nie decyzja**):

- **zawsze za darmo:** skan i import bez limitu dokumentów, bez znaku wodnego i reklam, foldery, udostępnianie, App Lock, ręczna szyfrowana kopia i przywracanie, zmiana kolejności stron, skan dowodu;
- **Pro:** wyszukiwanie po treści, Smart Organization (nazwy, foldery), podpis, terminy i przypomnienia, automatyczna kopia, łączenie PDF;
- OCR działa u wszystkich, Pro odblokowuje to, co z niego korzysta (zamiast wstrzymywać OCR w tle);
- darmowa próbka liczona w dokumentach, nie w dniach;
- jeden jednorazowy zakup, bez subskrypcji; weryfikacja zakupu na telefonie, bez serwera (ryzyko piractwa przyjęte świadomie).

Uzupełnienie z przeglądu 01–02.12 (Claude i GPT; nadal propozycja, **nie decyzja**; różnice wobec kierunku z 26.11):

- **Free szersze o trzy rzeczy:** oznaczanie dokumentów jako „Ważne” z filtrem, szukanie po nazwie i dacie, podgląd i kopiowanie tekstu jednego dokumentu;
- **szukanie w treści to główny powód zakupu:** Free widzi liczbę trafień („znaleziono też N dokumentów z tą frazą w treści”); licznik obejmuje tylko dokumenty znalezione dzięki treści OCR, bez tych, które są już w darmowych wynikach po nazwie;
- **podpis: 3 dokumenty za darmo.** Pozostała pula widoczna przed akcją, użycie liczone dopiero po udanym zapisie; anulowanie, błąd zapisu i poprawka tego samego dokumentu puli nie zużywają; usunięcie podpisanego dokumentu jej nie oddaje, przywrócenie z kopii jej nie zużywa;
- **terminy: 3 aktywne za darmo.** To pojemność odnawialna, nie próbka, żeby zakładka Terminy nie była ścianą dla Free;
- **Smart Organization: próbka w dokumentach, wielkość otwarta.** Ustalić testem na rzeczywistych dokumentach: numer dokumentu z pierwszą trafną sugestią i to, czy sugestia oszczędziła ręcznej zmiany nazwy albo wyboru folderu;
- **cena startowa 9,99 € jednorazowo.** Hipoteza z porównania (jednorazowe skanery ok. 3–10 USD, Genius Scan Ultra 39,99 USD rocznie z usługami chmurowymi), nie wynik testu;
- **oferta Pro bez twardego paywalla:** opcjonalne „Porównaj Free i Pro” w onboardingu, liczniki przed akcją, komunikat w wyszukiwarce;
- **próbki resetują się po reinstalacji, przyjąć świadomie.** Liczników nie dopisywać do `.bdbak`: kopia nie zawiera dziś liczników ani stanu Pro (`BdbakWorkspacePayload`), a `BeamDocs_App_Flow.md` wyklucza dane billing/Pro i DataStore z kopii folderowej.

Otwarte decyzje: kierunek modelu, cena, wielkość próbki, weryfikacja bez serwera.

Do zrobienia przy wdrożeniu:

- przegląd planu z sierpnia względem kodu (26.11): Fill and Sign zlikwidował podpisane kopie (próg „3 podpisane kopie” nie ma celu), OCR ma jednego właściciela `EnqueueDocumentOcrUseCase`, lista do usunięcia limitu 60 jest niepełna (`DocumentsDao`, `A4CopyRegistrar`, `SavePostScanReviewUseCase`, `DocumentDetailPostScanActions`), flaga `is_pro_unlocked` nie ma dziś żadnego zapisu;
- paywall w nowym stylu, osobna treść na każde wejście; **wejście z Ustawień bez chipa „Osiągnięto limit dokumentów”** (znalezisko testera, screen-0032; przyczyna: `PaywallContent.kt:48-51` mapuje każde źródło na treść limitu);
- liczba mnoga w komunikatach próbki od pierwszego dnia;
- integracja Google Play Billing (jeden produkt jednorazowy, potwierdzenie w 3 dni, zakupy oczekujące bez odblokowania); Play Billing Library 8 lub nowsza (wymóg Google Play od 31.08.2026, zakupy oczekujące włączane jawnie); prowizja w EOG od 30.06.2026: 10% opłaty serwisowej i 5% za płatności Google do pierwszego 1 mln USD rocznie (stan na 01.12, potwierdzić w Play Console);
- **próba płatności bez uprawnienia `INTERNET`** — razem z kontem Play Console dopiero na końcu, przed testami w Sklepie Play (decyzja Rafaela, 01.12). Manifest usuwa `INTERNET` i `ACCESS_NETWORK_STATE` przez `tools:node="remove"`, a `PrivacyBaselineConfigTest` czyta tylko manifest źródłowy, więc sprawdzić scalony manifest gotowego pakietu. Na koncie testera: zakup od PENDING do PURCHASED i Pro dopiero po zakupie; odzyskanie Pro po reinstalacji na tym samym koncie; Pro w trybie samolotowym po potwierdzonym zakupie (wynik zakupu zapisany lokalnie); zwrot z cofnięciem uprawnienia i czas, po którym Pro znika; inne konto Google. Do czasu próby zdanie o braku dostępu do internetu w opisie sklepu i na paywallu jest robocze;
- aktualizacja §Free vs Pro i §Billing w `BeamDocs_Project_Memory.md` oraz wierszy 41–43 i 85 w `PROTECTED_DECISION_REGISTRY.md`;
- onboarding: „Porównaj Free i Pro” czeka na ten krok — na jednym ekranie onboardingu (3 ekrany wycofane 06.12, kolejka „Poprawki przepływu”, pozycja 9);
- propozycja ekranu Pro na płótnie (06.12; pomysł Rafaela narysowany w stylu B, nieprzyjęta): strona B, rząd y 24600 — B-Pro-Wejscie (wiersz w Szukaj „Znaleziono też N dokumentów z tą frazą w treści”), B-Pro, B-Pro-Podpis, B-Pro-Ciemny. Tabela pokazuje tylko różnice Free/Pro; cena i limity na tablicach to przykłady. Otwarte: 200% i niemiecki przy trzech kolumnach, wejście z Ustawień, stan po zakupie.

### Krok 7 — przygotowanie wydania

1. **Debug Pro override poza buildem release** + test (K1, decyzja 22.11; wiersz 85 rejestru).
2. **Testy wydania Q3** — `docs/qa/release-qa-matrix.md` na gałęzi `codex/release-rollout-plan` (`e19d2219`); lista zestawów sprzed schematu 35, sprawdzić przed zakresem.
3. **Licencje open source w aplikacji** przed wydaniem: aplikacja nie ma dziś ekranu ani pliku z licencjami fontów (Roboto Flex, Source Serif 4, Bricolage Grotesque, OFL w `docs/licenses/fonts/`) ani bibliotek; luka istniała przed F2 (ustalona w F2, 29.11).
4. **Formater Q6** na sam koniec, tylko gdy nie ma otwartej gałęzi z kodem.

## 3. Otwarte pozycje

Jedna linia na pozycję; pełny opis i dowody w `WORK_ORDER_HISTORY.md` pod nazwą w nawiasie. To lista do wyboru, nie kolejność: slice bierze z niej tylko to, co zatwierdzi Rafael.

### Błędy i ryzyka

- Wybór motywu „Systemowy” po wymuszonym przeciwnym trybie zostawia stary wygląd do odtworzenia ekranu; zimny start w wymuszonym trybie może mignąć kolorem systemu (Opcje, M1 b).
- Prośba o wybór folderu kopii wysłana tuż przed odtworzeniem ekranu ginie; śmierć procesu przy otwartym wyborze bez dowodu (Opcje, B2 a, b).
- Utworzenie kopii odrzucone przez inną trwającą operację: okno zostaje puste, bez słowa (Opcje, B3 c).
- Compose trzyma wpisane hasło w `SemanticsProperties.InputText` także przy ukrytym haśle: ocenić inny komponent (Opcje, B3 d).
- Wybór pliku podczas tworzenia kopii nie jest strzeżony w koordynatorze; dziś nieosiągalne w interfejsie (Opcje, B4 c).
- Test okna hasła `anAppearingWrongPasswordTextIsBroughtIntoViewWithoutFocus` czerwony na D1 w niższym oknie, przyczyna nieustalona (Opcje, P3 f).
- Błąd odczytu w wyszukiwaniu w Dokumentach nie jest łapany (Szukaj, P5 c).
- Enter na wierszu folderu z fokusem niczego nie otwiera (Szukaj, P4 b).
- S4b (c): anulowany gest Wstecz nad pustym Startem ukrywa Skanuj na zakładce do następnej zmiany trasy (S4b c, m3a).
- Snackbar błędu lub terminu w Podglądzie blokuje Wstecz do swojego końca (Podgląd, P1–P3 e).
- `PdfViewerSessionCoordinator`: sprawdzić, czy Podgląd gubi stronę przy obrocie, jak PostScan przed P4 (PostScan, P4 a).
- Wcięcie paska nawigacji liczone dwa razy nad klawiaturą w PostScan (PostScan, P4 d).
- `DiscardFailed` nigdy nie jest wysyłane: nieudane odrzucenie skanu nie ma komunikatu (PostScan, P2 a).
- Kontrolki kurtyny przekazania przyjmują dotyk; dotknięcie nazwy może dać jej fokus (PostScan, P2 d).
- Zaległa data pokazana jako dziś w arkuszu edycji terminu, `AddOrEditReminderSheet.kt` (S4b e).
- Lista folderu po frazie: chwilowo nagłówek nad przefiltrowanymi wierszami, a bez trafień tekst pustego folderu; podobne stany po „Pokaż” (S3-B3 xxiii–xxv, xxviii, xxix).
- Nazwa folderu z twardą spacją może złamać się w słowie; zmiana reguły to decyzja Rafaela (Opcje, P3 b).
- Dokument typu `HOUSING_FEES` pokazuje „paragon”; po sugestii Smart wiersz typu może różnić się od kategorii (Podgląd, P4 b, c).

### Decyzje Rafaela

- Ekran „nie znaleziono pliku” usuwa osierocony wpis bez pytania o potwierdzenie (`DetailEmptyStates.kt:50`): czy ma pytać.
- Podgląd ostatnich aplikacji i powrót na tę samą kartę nie blokują aplikacji (blokada działa przy `ON_STOP`, `AppShellEffects.kt`), a karta pokazuje wtedy żywą treść mimo `FLAG_SECURE` i braku zgody na zrzuty. Zrzut jest zablokowany, a po wyjściu karta jest pusta. Zmierzone 24.12 tylko na D2 (API 33, gesty). Opisać jako zamierzone albo osobny zakres chroniony.
- Ekran blokady: nieaktywny przycisk (Rafael go jeszcze nie oceniał) i rysunek kłódki, pałąk przesunięty w prawo (Opcje, C1 e, g).
- Własny kolor, ikona i kolejność folderów; jedna migracja i jedna zmiana kopii (S3-B3 i, D9).
- Gwiazdka „Ważne” także w Oryginale (Podgląd, P4 a).
- Czy przeniesienie danych między urządzeniami ma być wykluczone (`applock-no-device-lock` f).
- Wstecz w oknie zewnętrznego skanera przenosi aplikację w tło na zakładce innej niż Start: czy tak ma być (S4b b).
- Teksty: „Systemowy” dwa razy obok siebie (Opcje, M1 c), „Włączony / Wyłączony” przy zapisie PDF-ów (Opcje, B1 b), „Backup i restore” na ekranie powitalnym (Opcje, P3 g).
- Usunięcie nieużywanych kluczy tekstów: `ocr_status_running` (S3-B2b e), cztery `folders_*` (S3-B3 xiv), sześć po Szukaj (Szukaj f).
- Szukaj: komunikat, że część dokumentów jest jeszcze rozpoznawana (Szukaj b); reguła linii przy kilku słowach i zapamiętywanie dopasowań (Szukaj, P5 d, i).
- Arkusz Smart przy pustej nazwie: podpowiedź albo wyłączone „Zastosuj” (PostScan, P2 e).
- Menu „⋮” dokumentu jako arkusz od dołu: dopiero po testach z użytkownikami (Rafael, 06.12). Bez drugiego poziomu w menu.
- Kopia A4 bez wejścia w interfejsie, odłożona przy SEC2.

### Wygląd, do zebrania w jeden lub dwa slice'y

- Wspólna karta dokumentu: grubość tytułu, miniatura, linie ikon (Szukaj, P2 b i P5 g).
- Wspólne pole tekstowe B z wierszem błędu: zrobione w pięciu miejscach (#449, #450); `OutlinedTextField` zostało w dwóch, sugestia Smart w Podglądzie i tekst podpisu (Opcje, B3 b). Wspólny przycisk-pigułka B (Opcje, C1 f).
- Ikony: brakujące w `BeamIcons`, kłódka, linia tekstu, glify zakładek poza siatką (Opcje, P3 d i C1 g; Szukaj, P5 f; S3-B3 ix, xvi).
- Duży tekst: łamanie w środku słowa na szynie i w bohaterze folderu, niemieckie złożenia, ikony stałej wielkości (S3-B3 viii, xvii; Opcje, P3 e, h; Podgląd, P6 d).
- Pusty pas ok. 110 dp pod wynikami Szukaj, najpierw pomiar (Szukaj a); przyciski poniżej widocznej części panelu OCR (Podgląd, P6 a–c).
- Pasek zagnieżdżonych list i chip ostatniego skanu w kolorze folderu (S3-B3 iii, iv); fokus klawiatury słabo widoczny w ciemnym (Szukaj, P4 c).
- Drobne: szkielet Startu i glif nieudanego OCR (S3-B2b d, f), szerokość tytułu „Dokumenty” (S3-B2a a), krążek folderu (Opcje, B1 d), kontrast wybranego motywu (Opcje, M1 d).

### Sprawdzenia ręczne

- Rafael, telefon (odłożone od 26.11): Fill and Sign z TalkBack i LIMIT; tekst przy zmianie arkusza podpisu; błąd zapisu przy powiększeniu w edytorze.
- TalkBack: Dokumenty, Szukaj, podstrony Opcji, ekran blokady, błąd złego hasła, nagłówki grup w Terminach.
- Fizyczny telefon i API 35+: ekran blokady, wynik skanu podpisu, klawiatura w Szukaj, Podgląd obok siebie i w poziomie.
- Zrzuty przy włączonej blokadzie aplikacji: sprawdzone 24.12 na D2 ze zgodą i po jej cofnięciu; brakuje próby bez wcześniejszej zgody (Szukaj, P5 b).
- D2 nie pobiera modułów skanera ML Kit, więc ścieżki skanu nie da się tam sprawdzić.

### Testy i sprzątanie

- Testy urządzeniowe czerwone już na `main` albo niestabilne: `DocumentsDokumentyBInstrumentedTest`, `DocumentsListPageMotionInstrumentedTest`, `DetailRouteHostInstrumentedTest` (4), `SearchFieldNestedBInstrumentedTest`, `InlineSearchFieldInstrumentedTest`, `DocumentsStartBInstrumentedTest` (przy 200%), `SearchFocusReturnInstrumentedTest`, `FolderPickerSheetInstrumentedTest`, `DetailEditorImeScreenSizeInstrumentedTest`, `ScanFlowCoversBInstrumentedTest`, `PostScanSurfacesBInstrumentedTest`, `DetailReturnOnceInstrumentedTest`. Naprawić albo usunąć jednym slice'em, bo każdy worker bada je od nowa.
- `DetailMoreGroupsInstrumentedTest`: 8 z 12 przypadków czerwonych na D2 także na `main` (eb0f8628); `Espresso.pressBack()` nie znajduje okna z fokusem, przyczyna nieustalona. Do naprawy: to jedyny test pytania o usunięcie w Podglądzie.
- Brakujące testy: czytnik folderu kopii z fałszywym dostawcą (Opcje, B1 a), `SecureWindowForRoute` (Szukaj, P5 e), lista ekranów ustawiania blokady (`applock-no-device-lock` b), Wstecz podczas skanu lub importu (S4b a).
- Martwy kod: stan szybkiego filtra i trasa `RECENT` (S3-B3 xv, xxvii), `HomeFolderRow.kt` (S3-B3 v), `SettingsClick` (S4b d), własny host snackbara Terminów (Terminy a), nieaktualne komentarze i nagłówki (S3-B3 xii, xxvi, xxxi; Opcje, B4 a).
- Podwójne reguły: porównanie zapytania w „Brak wyników” (Szukaj, P2 e), pomiar najszerszego słowa w `BulkActionBar.kt` (Opcje, P3 c), malowanie pigułki (Podgląd, P1–P3 a), pomocnik plakietki folderu (S3-B3 vi).
- `SettingsGroupedRow.kt` i `DocumentsScreen.kt` są blisko limitu rozmiaru.
- Porządki na dysku: pozostałe foldery `BeamDocs-wt-d2` i `BeamDocs-wt-fill-sign-r6`.

Pozycje niższej wagi, których tu nie ma, zostają w historii pod nagłówkami „Do kolejki z …”.

## 4. Zasady obowiązujące w każdym kroku

- Gałąź `codex/<temat>` przed pierwszą edycją; jeden slice = jeden commit do cofnięcia jednym poleceniem.
- Kroki slice'a według tego, co zmienia: `WORKER_BRIEF.md` → Steps By Slice Kind.
- Przed PR pełna bramka `scripts/codex_check.ps1 -Mode kotlin`; scalanie tylko na świeże „scal”.
- Prywatność przed monetyzacją: nic z chmury, nic z danych dokumentów w logach.

## 5. Gdzie są szczegóły

| Temat | Plik |
|---|---|
| Historia kroków 0–2 i pełne opisy pozycji | `docs/codex/WORK_ORDER_HISTORY.md` |
| Narzędzia stron | `docs/codex/PAGE_TOOLS_PLAN.md` |
| Free/Pro (zarys) | `docs/design/MONETIZATION_REDESIGN_PLAN.md` |
| Testy wydania | `docs/qa/release-qa-matrix.md` (nowsza wersja na gałęzi `codex/release-rollout-plan`) |
| Plan utrzymania | `docs/codex/MAINTAINABILITY_PLAN.md` (gałąź `codex/maintainability-plan`) |
| Redesign B | płótno „BeamDocs – 3 kierunki” (artefakt Rafaela) |

## 6. Zmiany kolejności

- 26.11.2026 — pierwsza wersja; Redesign B wznowiony, billing na kroku 6, dodane: zmiana kolejności stron, skan dowodu/paszportu, łączenie PDF.
- 07.12.2026 — nawigacja v2 i „Poprawki przepływu” weszły do kroku 2; onboarding zostaje jednym ekranem.
- 25.12.2026 — kolejność bez zmian; plik skrócony, historia przeniesiona (Rafael: „Cały pakiet”).
