# BeamDocs — kolejność prac (plan nadrzędny)

**Data:** 26.11.2026 (krok 1 zaktualizowany 28.11.2026) · **Status:** kolejność przyjęta przez Rafaela 26.11.2026 („tego będziemy się trzymali”).
**Baza:** `origin/main` `c6b5d22c` (#345, SEC2p).
**Rola pliku:** mówi tylko **co i w jakiej kolejności**. Szczegóły każdego punktu żyją w jego własnym planie, a decyzje produktowe w dokumentach właścicielskich (`docs/README.md` → Authority And Maintenance). Ten plik niczego nie rozstrzyga w obszarach chronionych z `AGENTS.md`: każdy punkt, który ich dotyka, najpierw dostaje własny plan i zgodę Rafaela na zakres.

**Zasada kolejności:** najpierw fundament wyglądu, potem nowe ekrany. Każdy nowy ekran budujemy raz, od razu w nowym stylu, zamiast przerabiać go po redesignie. Billing na końcu, bo dopiero wtedy wiadomo, co w ogóle trafia do Pro.

**Jak prowadzić ten plik:** po zamknięciu punktu wpisz datę i PR w kolumnie „Stan”. Zmiana kolejności tylko na decyzję Rafaela, z datą w sekcji 6.

## 1. Kolejność

| # | Krok | Stan |
|---|---|---|
| 0 | Rozgrzewka: liczba mnoga w komunikatach + zaległe sprawdzenia na telefonie | w toku: 0a zrobione 26.11 (#346); 0b zrobione (#347, scalone bez QA D0 na decyzję Rafaela); zaległe sprawdzenia na telefonie nadal odłożone (sekcja 6), przypomnieć przed krokiem 2 |
| 1 | Redesign B — domknięcie tablic i fundament w kodzie; równolegle obrót stron R0–R4 | w toku: decyzje zamknięte i zapisane 28.11 (`codex/redesign-b-docs`); ciemne tablice: bez kolejnych, ciemny tryb sprawdzamy w renderach Compose (decyzja 29.11, render dopiero w F4 i w slice'ach ekranów); fundament w `:core:ui` w czterech slice'ach F1–F4, F1 kolory scalone (#369), F2 typografia scalona (#370), F3 kształty scalone (#371), F4a przełącznik motywu i snackbar scalone (#372, `2639b885`), F4b token sheet scalony (#373, `12e0eda4`; wartości `derived` potwierdzone 29.11); R0–R4 i R3a–R3c scalone |
| 2 | Redesign B — ekrany | 2.0 emulator `BeamDocs_D2` (#374), 2.1 mechanizm + Start w B (#375), 2.2 struktura Startu B (#376, bdb6a66c) 2.3a shell w B (#377, 27708fbd) i 2.3b pasek zaznaczenia (#378, efdaca9b) i 2.3c osłony skanu (#379, 47090d1d) scalone; poprawki po 2.3 scalone: pasek statusu (#380), lint (#381), przewinięcie po anulowaniu skanu (#382), przewinięcie po zamknięciu Szukaj (#384), świeży podgląd Startu (#385, a2ad8114); kolejka „Poprawki po 2.3” (sekcja Krok 2): pozycje 1 (#386, a3272629) i 2 (#387, 0a2668c0) scalone, pozycja 3 odłożona do slice'a ekranu Szukaj (05.12), pozycja 4 (#388, 1887d8f5) scalona, pozycja 5 (#389, 5fb7fd4b) scalona, pozycja 6 (#390, 09801032) scalona, pozycja 7 zamknięta jako niepotwierdzona (06.12; układ PostScan w niskim oknie do slice'a ekranu PostScan), pozycja 8 (#394, ca961ea1) scalona, pozycja 9 zamknięta jako niepotwierdzona (06.12), pozycja 10 (#395, 567340ec) scalona, pozycja 11 (#396, 43efa4b1) scalona, pozycja 12 zamknięta jako potwierdzona i nieszkodliwa (06.12), pozycja 13 (#398, 7993b0f7) scalona; dalej (sekcja Krok 2): nawigacja v2 (S1–S4), kolejka „Poprawki przepływu” i efekty przy slice'ach ekranów, potem kolejne ekrany |
| 3 | Narzędzia stron — interfejs: obrót (R5) i zmiana kolejności stron | do zrobienia |
| 4 | Skan dowodu / paszportu | do zrobienia |
| 5 | Łączenie PDF | do zrobienia |
| 6 | Free/Pro i billing | do zrobienia |
| 7 | Przygotowanie wydania | do zrobienia |

Terminy obok kolejności (wchodzą między slice'y, nie przerywają otwartego slice'a):

- **01.12.2026** — ~~przywrócić wymagany check CI~~ (aktywny w odczytach ochrony gałęzi `main` z 05.12.2026 i 06.12.2026: wymagany check `Verify Android project`); **nadal otwarte:** włączyć alerty Dependabot z dependency submission (SEC4 / DQ9) — w odczycie z 06.12.2026 alerty są wyłączone, czeka na zgodę Rafaela.
- **Styczeń 2027** — dzień zależności T8 (Kotlin, AGP, compileSdk; TK1 jest warunkiem). Najlepiej, gdy żaden duży slice z UI nie jest otwarty: między krokiem 2 a 3 albo 3 a 4.

## 2. Kroki

### Krok 0 — rozgrzewka

1. **Liczba mnoga w komunikatach** (lokalizacja, niezależna od Free/Pro; klucze lokalizacji to obszar chroniony). Analiza 26.11 znalazła 8 miejsc; Rafael wybrał podział na dwa slice'y (wariant B):
   - **0a — lista dokumentów i folderów** (zrobione 26.11, #346): snackbar przeniesienia („1 dokumenty przeniesione”, znalezisko testera screen-0019), potwierdzenie usuwania wielu dokumentów („ten dokument”, uwaga z płótna 25.11), snackbar po usunięciu folderu („1 dokumenty zachowane”), dialog usuwania folderu („1 Dokumenty nie zostaną…”). 5 nowych `<plurals>` w 8 językach, 3 klucze usunięte.
   - **0b — kopia zapasowa, przywracanie i podpis** (osobny slice z własnymi scenariuszami QA): `restore_auto_preview_counts` (PL „1 PDF-ów”; może wystarczą neutralne etykiety liczników), `encrypted_backup_last_completed` i `_with_issues` (EN/DE „1 documents”), `signature_unavailable_too_many_pages_body` (PL „ma 32 stron”; osiągalne przy limicie 30), `backup_last_completed` (EN/DE „PDF(s)”). Zakres zatwierdzony 26.11 (`codex/plurals-backup-signature`): 4 klucze stają się `<plurals>` o tej samej nazwie, `restore_auto_preview_counts` zostaje stringiem z neutralnymi etykietami liczników; do tego `backup_last_completed_with_issues` i `restore_auto_result_summary` dostają etykiety w es/fr/it/pt („1 copiados”, „1 restaurés”).
   - Poza obydwoma: dialog folderu sklejany z trzech kawałków („Folder” + nazwa + „zostanie usunięty”) i uszkodzony apostrof w `values-it` `delete_confirm_message` („L?azione”) — osobne uwagi.
2. **Zaległe sprawdzenia na telefonie** (zamknąć, zanim redesign zmieni te ekrany, żeby stary błąd nie mieszał się z nowym):
   - Fill and Sign: TalkBack w edytorze i sprawdzenie LIMIT;
   - tekst przy zmianie arkusza podpisu;
   - błąd zapisu przy powiększeniu w edytorze.

### Krok 1 — Redesign B: domknięcie i fundament

Źródło: płótno „BeamDocs – 3 kierunki”, strona „B · Ekspresja” (prywatny artefakt Rafaela). Stan na 28.11:

- przyjęte: paleta **F1 Szafir i słonecznik** (18.11) z korektą kolorów folderów (24.11); tryb ciemny **„Granat przygaszony”** (28.11) na wszystkich 10 ciemnych tablicach głównych ekranów i w tablicy Komponenty — zastępuje ciemny F1 z 19.11 (Rafael: „dziecięco”); wariant „Stonowany” odrzucony (19.11);
- przyjęte: fonty **Roboto Flex** w tekście i **Bricolage Grotesque** w tytułach i dużych licznikach (28.11), Plus Jakarta Sans odpada; rozmiary: chipy 14, odznaka i meta 13, nawigacja 12, odstęp liter 0; kształty (squircle folderów, koło FAB, pigułki) i zaokrąglenia z tablicy Typografia; logo A „Granat nocny” (25.11); ikony folderów: zestaw 1, squircle;
- przyjęte decyzje ekranów (28.11): Start z bento zastępuje obecne zasady Startu, chipy filtrów w Ulubionych jako nowa funkcja, fragment rozpoznanego tekstu w Szukaj (Free/Pro później), nawigacja przy dużym foncie (etykiety najwyżej 1,3×, FAB nad paskiem), bento z minimalną wysokością i jedną kolumną od 1,5×, onboarding w 3 ekranach (wdrożenie dopiero z planem Free/Pro), grupa 2: błąd hasła w oknie przywracania, tonalny „Przywróć z kopii”, granatowy ekran blokady, kółko w przycisku „Utwórz backup” zamiast paska postępu;
- narysowane tylko w jasnym: puste stany, onboarding, grupa 1 (przeglądarka PDF, „Więcej”, Przenieś, Dodaj przypomnienie, Usuń, Zaznaczanie, tekst OCR i stany przycisku), grupa 2 (backup, hasło, przywracanie, podpis, prywatność, blokada, przygotowanie).

Do zrobienia w tym kroku:

1. ~~Ciemne wersje pustych stanów, onboardingu, grupy 1 i grupy 2~~ — zamknięte 29.11 (D5): **nie rysujemy więcej tablic**, ciemny tryb tych ekranów sprawdzamy w renderach Compose z tokenów „Granat przygaszony”. Samo sprawdzenie renderu jest jeszcze do zrobienia: token sheet w F4 i każdy slice ekranu w kroku 2.
2. ~~Decyzje Rafaela, które były otwarte~~ — zamknięte 28.11 (lista wyżej).
3. ~~Zapis decyzji w dokumentach właścicielskich~~ — zrobione 28.11 na `codex/redesign-b-docs`: `docs/design.md` → Redesign B i grupa `redesignB` (`supersedes` „Quiet Professional”), `docs/design.html`, `BeamDocs_App_Flow.md` (Redesign Decisions, Start, Ulubione, Szukaj, onboarding, grupa 2 w Settings), wskazania w `BeamDocs_UI_System.md` i `BeamDocs_Project_Memory.md`.
4. **Fundament w kodzie** w `:core:ui`, cztery slice'y (D6, 29.11). Ekrany jeszcze bez zmian: kolory B dochodzą obok Quiet Professional jako osobne palety i schematy (D1), a żaden ekran ich nie czyta, dopóki F4 nie doda przełącznika `ScannerAppTheme(design = ...)` (domyślnie Quiet Professional) i dopóki ekran nie przejdzie w kroku 2. `redesignB` zostaje osobną grupą w `docs/design.md` i przenosi się do `colors`/`typography`/`rounded` oraz tablic `docs/design.html` dopiero, gdy migruje ostatni ekran.
   - **F1 kolory** (PR `codex/redesign-b-colors`, bez urządzenia): `RedesignBColor.kt`, `RedesignBPalette.kt`, uzupełnione klucze `open` i `withoutTokenToday` (wartości spoza płótna z oznaczeniem `derived (F1)`, Rafael potwierdza je na renderze F4), mapa pól do ról, testy: mapa, kontrast, zgodność design.md ↔ Kotlin ↔ design.html i strażnik „żaden ekran nie czyta B”. Luki z płótna rozstrzygnięte w tokenach (D2: ciemna drabina powierzchni z progiem 1,07; D3: Smart; D4: snackbar, pigułka i tekst „po terminie”, `primary-label` i obrys w ciemnym, „Bez folderu”, scrim); podpięcie konsumentów (`BeamSnackbarHost`, obrys „Odrzuć”, scrim arkusza) to F4 albo slice ekranu.
   - **F2 typografia** (PR `codex/redesign-b-type`): Bricolage Grotesque w `res/font` (licencja OFL poza `res/font`), `RedesignBType.kt`; render na D1, PL/DE, 150% i 200%.
   - **F3 kształty** (PR `codex/redesign-b-shapes`, bez urządzenia): `RedesignBShape.kt` (`RedesignBRadius`, `RedesignBShapes`, squircle 29/100, 12-punktowy „słoneczny” kształt jako łamana 360 punktów), testy zgodności design.md ↔ Kotlin i geometrii względem ścieżki z płótna; promienie spoza płótna oznaczone `derived (F3)`; cienką otoczkę `Outline.Generic` pierwszy raz rysuje arkusz tokenów w F4.
   - **F4a przełącznik motywu i snackbar** (PR `codex/redesign-b-theme`, test instrumentowany na D1): `BeamDesign`, `ScannerAppTheme(design = ...)` (domyślnie Quiet Professional), `BeamColors.current` z wyborem palety po designie, host snackbara czytający role `snackbar-*`, strażnik „żaden ekran nie nazywa `BeamDesign`”; żaden ekran nie włącza B.
   - **F4b token sheet** (PR `codex/redesign-b-token-sheet`, test instrumentowany na D1; wartości `derived (F1/F2/F3)` potwierdzone przez Rafaela 29.11 na komplecie z `ea5379d7`): render arkusza tokenów (jasny/ciemny, 100/150/200%, PL/DE); tu Rafael potwierdza wartości `derived (F1)`, `derived (F2)` i `derived (F3)`; arkusz rysuje prawdziwe `RedesignBSunnyShape` (zamknięty obrys, także w polu prostokątnym) i `RedesignBFolderIconShape` obok ścieżek z płótna.
   - **Wspólne komponenty B** (bento, ikona squircle, chipy) przechodzą z tego punktu do pierwszego slice'a kroku 2, który ich potrzebuje (reguła „sprawdzone jako wielokrotnego użytku” z `BeamDocs_Development_Rules.md`); PL/DE i 150%/200% na prawdziwych ekranach należą do każdego slice'a kroku 2.

Otwarte poza tym krokiem: paywall czeka na plan Free/Pro; ilustracje pustych stanów to istniejące drawable aplikacji w nowych kolorach, nie odznaki z płótna; odstępy z tablicy Typografia (margines ekranu 16 zamiast 20) potwierdza render Compose.

**Równolegle (bez UI): obrót stron, etapy R0–R4** z `docs/codex/PAGE_TOOLS_PLAN.md`. P1–P7 rozstrzygnięte 26.11.2026 (sekcja 4.1 planu); R0 scalone 26.11.2026 (#348, `f05345d6`); R1 (#349, `837154b0`: model układu stron, kodek payloadu v3, zachowane archiwum `v4-f05345d6.bdbak`) i R2 (#350, `9aec0e50`: zapis układu w rewizji) scalone 26.11.2026; R4 (testy kopii zapasowej układu stron, bez zmiany kodu produkcyjnego) scalone 27.11.2026 (#351, `44b6201b`); R3 podzielone na R3a (pochodna baza edycji, bez zmian widocznych dla użytkownika), R3b (mapowanie K2 w edytorze, zdjęcie blokady R1) i R3c (komunikat o stronach bez OCR); R3a scalone 27.11.2026 (#352, `827bcd03`); R3b scalone 27.11.2026 (#355, `d8d7ee57`); R3c (numery wyświetlane w komunikacie o stronach bez OCR, wariant B) scalone 28.11.2026 (#357, `c916f2ec`). Dotyka danych, zapisu rewizji i kopii zapasowej (obszary chronione), nie wyglądu.

### Krok 2 — Redesign B: ekrany

Start, Foldery, Ulubione, Folder, PostScan, Podgląd (Detail), Szukaj, Ustawienia, Przypomnienia, Wypełnij i podpisz, potem grupa 1 i puste stany. Od 06.12 tę listę zmienia nawigacja v2 (niżej): Dokumenty i Terminy zamiast Folderów, Ulubionych i Przypomnień. Każdy ekran lub mała grupa to osobny slice z QA na urządzeniu (jasny/ciemny, PL/DE, 150%/200%). Skalę 200% sprawdzamy także na Androidzie poniżej 14 (Rafael, 29.11): Android 14+ skaluje czcionkę nieliniowo (pomiar na D1: 14 sp ×1,85, 30 sp ×1,27), a Android 10–13 liniowo, więc tytuły są tam wyraźnie większe; rendery F2 i F4b pokazują tylko wariant Androida 14.

**Podział Startu (Rafael, 29.11, „Tak, ruszaj”):** 2.0 emulator `BeamDocs_D2` (API 33) dla kryteriów 200% na Androidzie poniżej 14 (AVD, allowlista runnera QA, `COMMANDS.md`, `WORKER_BRIEF.md`; bez zmiany zachowania); 2.1 mechanizm włączania ekranów (`BeamScreenTheme` + rejestr `RedesignBScreens`, kontrakt w `docs/design.md` → Screen opt-in (step 2)) i Start w B w obecnym układzie, Szukaj przypięte w Quiet Professional; 2.2 struktura Startu B wg `BeamDocs_App_Flow.md` (nagłówek z tytułem Bricolage i `Dodaj plik`, stałe pole szukania, bento, `Ostatnio dodane` + `Wszystkie`); 2.3 shell w B, podzielony (30.11) na 2.3a (mechanizm `BeamScreen.Shell`, pasek nawigacji-pigułka, okrągły Skanuj, układy dużej czcionki A/B/C, odstęp końca list, snackbar shella, pasek statusu jako krok QA), 2.3b (pasek zaznaczenia) i 2.3c (osłony skanu); scrim menu dokumentu i szyna nawigacji odroczone. Kryteria 200% na Androidzie poniżej 14 sprawdzamy na `BeamDocs_D2`.

**Reguła zgodności z tablicą (Rafael, 29.11):** każdy slice ekranu przechwytuje swoją tablicę z kanwy HTML w szerokości telefonu oraz ekran Compose na emulatorze w tej samej szerokości dp z tą samą syntetyczną zawartością, pokazuje oba obok siebie z listą różnic (układ, odstępy, tokeny kolorów, rozmiary pisma; bez porównania pikseli) i dostaje zgodę Rafaela w czacie. Slice działa na przydzielonym emulatorze BeamDocs; wynik to „brak nierozstrzygniętej różnicy”, a każda zamierzona różnica powołuje się na regułę z dokumentu właścicielskiego albo zatwierdzoną decyzję. Prywatne zrzuty tablic nie trafiają do dowodów w PR. Dokumenty właścicielskie (tokeny `docs/design.md`, reguły 150/200%, dostępność) wygrywają z tablicą; tablice tylko jasne porównujemy w ciemnym z tokenami „Granat przygaszony”.

**Poprawki po 2.3 (Rafael, 02.12: „wpisz”, przed kolejnymi ekranami):** błędy znalezione w QA slice'ów #384 i #385, wcześniej rozrzucone jako karty sesji. Każda pozycja to zwykły slice (tabela zakresu → Codex → zgoda Rafaela), po kolei, nie równolegle:

1. ~~Wybór folderu w PostScan nie przewija się (blokuje zapis po skanie do folderu spoza ekranu).~~ — scalone 03.12.2026 (#386, a3272629).
2. ~~Start przy powrocie z zakładki / Wstecz: przez 1–2 klatki widać sam nagłówek bez listy.~~ — scalone 05.12.2026 (#387, 0a2668c0; QA PASS na D1 i D2). Dotyczyło tylko powrotów z resetem wejścia (Wstecz z zagnieżdżonej listy, zakładka Start przy otwartym folderze, Ulubione z filtrem w stanie VM).
3. ~~Klawiaturowe Wstecz z Szukaj przenosi fokus w głąb Startu zamiast na pole szukania / nagłówek.~~ — **odłożone 05.12.2026 do slice'a ekranu Szukaj** (Rafael: „Odłóż do slice'a Szukaj”), bez zmian w kodzie. Badanie na `BeamDocs_D2` (main 0a2668c0, dane syntetyczne; `tmp/search-back-focus/research.md`): **w zgłoszonej postaci niepotwierdzone** — lista nie rusza się w żadnej próbie (kotwica z #384 trzyma), fokus na kaflu terminów nieodtworzony. Potwierdzone: po wpisaniu zapytania klawiszami (klawiatura sprzętowa) i zamknięciu przez Wstecz fokus trafia na pierwszą kontrolkę zakładki — na Starcie „Dodaj plik” zamiast pola szukania, w Ulubionych i Folderach lupę (przypadek układu); po zamknięciu dotykiem nic nie ma fokusu. Żaden dokument właścicielski nie mówi, gdzie fokus trafia po zamknięciu nakładki (luka kontraktu, nie złamanie). Do slice'a Szukaj razem z tym: klawisz ESC nie zamyka nakładki (Rafael: „Razem z fokusem”). Do sprawdzenia tam (dziś niesprawdzone): widoczność fokusu na „Dodaj plik”, TalkBack / Switch Access, wyszukiwanie w zagnieżdżonych listach. `DocumentsScreen.kt` (362 linie) i `DocumentsScreenContent.kt` (364) są w progu ostrzeżenia 360–400 — slice, który je ruszy, planuje wydzielenie.
4. ~~Czerwony test przywracania `DocumentsListPageMotion` (błąd sprzed #384).~~ — poprawka testu 05.12.2026 (#388; Rafael: „Tak, ruszaj”). Przyczyna w teście, nie w produkcji: pomocniki liczyły kartę skomponowaną na zapas (prefetch), ale nieumieszczoną, jako w całości widoczną; teraz wymagają `layoutInfo.isPlaced`. Bez zmiany w `src/main`.
5. ~~Podgląd (Detail) miga komunikatem „plik niedostępny” przy usuwaniu.~~ — 05.12.2026 (#389; Rafael: „Pełna blokada dotyku”, „Tak, ruszaj”, „Tak, nakładka”). Podgląd usuwający własny dokument pokazuje go dalej i do wyjścia nie przyjmuje akcji ani dotyku (nakładka nad scaffoldem); kontrakt w `BeamDocs_App_Flow.md` → Document Detail.
6. ~~Uzupełnienie 2.3b: asercja `titleMedium` i notka o AVD w `docs/design.md`.~~ — scalone 06.12.2026 (#390, 09801032; Rafael: „Tak, wg rekomendacji”). Test `ShellBInstrumentedTest` sprawdza styl tytułu arkusza „Więcej” (16/22, grubość 700, odstęp 0, `AppFontFamily`); mutacje M1 (`titleSmall`) i M2 (grubość 600) dały czerwień na właściwej asercji we wszystkich czterech przypadkach. `docs/design.md` nazywa emulatory D1 (API 34) i D2 (API 33), datę i SHA pomiaru układu paska. Bez zmiany w `src/main`.
7. ~~PostScan w poziomie nie pokazuje formularza: widać tylko podgląd i Odrzuć/Zapisz, przesunięcie nie odsłania wiersza Folder (QA #386 na `BeamDocs_D2`).~~ — **zamknięte 06.12.2026 jako niepotwierdzone** (Rafael: „Zamykamy”), bez zmian w kodzie. Sprawdzenie na bazie na `BeamDocs_D2` (main a642655b, dane syntetyczne, obrót przez `cmd window user-rotation lock 1`, ekran 2400x1080, czcionka 1,0 / 1,3 / 2,0; dowody w `tmp/postscan-landscape-form/`): przesunięcie zaczęte w obszarze treści (na stronie, na tle podglądu, na bocznym marginesie) przewija ekran i przy każdej z trzech skal odsłania nazwę, wiersz Folder i notkę importu; podgląd nie przejmuje gestu, więc hipoteza z kodu odpada. Gest z QA #386 zaczynał się na pasku Odrzuć/Zapisz (y=950), który nie przewija treści; powtórzony na bazie też niczego nie rusza. Potwierdzone i zgodne z zapisanym kontraktem (`BeamDocs_UI_System.md`, limit wysokości podglądu: gdy minimum podglądu z formularzem nie mieści się nad akcjami, wszystko nad akcjami się przewija): na otwarciu w poziomie formularz leży cały poniżej widocznego obszaru, bo minimum podglądu (252 dp) jest większe niż obszar treści (207 dp przy 1,0; 96 dp przy 2,0, gdzie akcje stoją w stosie). **Do slice'a ekranu PostScan:** rozstrzygnąć układ w niskim oknie. Niesprawdzone: TalkBack, klawiatura sprzętowa, PL/DE, gest palcem (tylko `adb input swipe`), stan na otwarciu przy 1,3.
8. ~~Wstecz w trakcie przejścia (~220 ms, np. lista Bez folderu → Wstecz, zanim stary Start zszedł z ekranu): Start wraca tą samą instancją, nie przejmuje ponownie wspólnego stanu i zostaje na zatrzymanej stronie — późniejsze zmiany się nie pokażą.~~ — PR #394, scalone jako ca961ea1, 06.12.2026 (Rafael: „Tak, A'”). Powierzchnia, która znów jest zatwierdzonym bieżącym wpisem stosu (`NavBackStackEntry`, tożsamość wpisu, nie cel przejścia NavHost), przejmuje wspólny stan ponownie, raz, od pierwszej klatki powrotu; przewidywalny gest Wstecz działa dopiero po zatwierdzeniu. Kontrakt w `BeamDocs_App_Flow.md` → „Return to Start” (vi); test `BackDuringTransitionInstrumentedTest` na `BeamDocs_D1`.
9. ~~`HomeEmptyStateInstrumentedTest` odnotowany jako czerwony 25.10.2026 (`FILL_SIGN_UX_POLISH_PLAN.md:676`).~~ — **zamknięte 06.12.2026 jako niepotwierdzone** (Rafael: „Zamykamy”), bez zmian w kodzie. Na `BeamDocs_D1` (API 34, 1080×2400, 420 dpi) sama klasa przechodzi 2/2 na main ca961ea1 w 4 przebiegach z 4 i 2/2 na bazie z 25.10 (61b74daa), więc to nie błąd naprawiony po drodze; dowody w `tmp/home-empty-state-d1/`. Czerwony wynik z 25.10 pochodził z A065 (API 36) w pełnym przebiegu `:feature:document` (512/515). Z kodu oba stany mieszczą się z zapasem: motyw z treścią ok. 390 dp przy oknie 480 dp i progu 456 dp. Niesprawdzone: API 36+ (androidTest nie idzie na A065) i kolejność testów w pełnym przebiegu modułu — ten przebieg to nadal osobna praca.
10. ~~Systemowe Wstecz w trakcie ogona usuwania z Podglądu, a potem automatyczny powrót, mogą zdjąć dwie trasy, bo `navigateBackFromDocumentDetail` (`AppDestinations.kt:249-267`) robi bezwarunkowe `popBackStack()`.~~ — potwierdzone na `BeamDocs_D1` i zrobione w PR #395, scalone jako 567340ec (Rafael: „Tak, ruszaj”). Powrót z Podglądu działa tylko, gdy ten wpis Podglądu jest zatwierdzonym bieżącym wpisem stosu; powrót ze zdjętego (wychodzącego) lub zasłoniętego Podglądu nic nie robi. Na bazie Start był zdejmowany i tworzony od nowa, a nad Foldery lądowało się na Starcie; z poprawką zostaje ten sam wpis. Kontrakt „Detail leaves once” w `BeamDocs_App_Flow.md`; test `DetailReturnOnceInstrumentedTest` (8 przypadków, 6 czerwonych bez strażnika).
11. ~~Blokada strony przy otwartym panelu OCR (`DetailPreviewArea.kt:104`) używa `Modifier.detailInputBlocked`, który zużywa zdarzenia na rodzicu dopiero po dzieciach; prawdopodobnie przepuszcza dotyk do strony tam, gdzie panel jej nie zasłania.~~ — potwierdzone na `BeamDocs_D1` i zrobione w PR #396, scalone jako 43efa4b1 (Rafael: „Tak, ruszaj”). Przy otwartym panelu (Half) podwójne dotknięcie i szczypanie powiększały odsłoniętą część strony, a przesunięcie w poziomie zmieniało stronę — w pionie nad arkuszem i w układzie obok siebie. Poprawka: nad panelem podglądu leży `DetailTouchShield` (ten sam warunek: panel otwarty, poza edytorem), a semantyka strony jest czyszczona jak wcześniej; `detailInputBlocked` usunięty. Zdanie w `BeamDocs_App_Flow.md` → Document Detail; test `DetailOcrPanelPageBlockInstrumentedTest` (12 przypadków; bez poprawki czerwone dokładnie 6 przypadków Half, Collapsed zielone). Poza dowodem z D1: prawdziwy obrót, pozycja Expanded, przesuwanie już powiększonej strony.
12. ~~Podwójne dotknięcie „Usuń” na ekranie osieroconego dokumentu (plik już nie istnieje) może wysłać `NavigateBack` dwa razy, bo `deleteOrphan` (`DocumentDetailDocumentActions.kt:148-150`) wysyła zdarzenie po każdym wywołaniu.~~ — **zamknięte 06.12.2026 jako potwierdzone i nieszkodliwe** (Rafael: „Tak, zamknij i 13”), bez zmian w kodzie. Sonda na bazie 43efa4b1 (dowody w `tmp/orphan-double-delete/`): na `BeamDocs_D1` prawdziwy `DocumentDetailScreen` w stanie „plik niedostępny” przyjmuje oba dotknięcia (przycisk bez blokady powtórzeń, nigdy wyłączony); ViewModel (test JVM) wywołuje usuwanie dwa razy i wysyła dwa `NavigateBack`, bez komunikatu o błędzie; drugi `NavigateBack` odrzuca strażnik pozycji 10, więc Podgląd wychodzi raz, na ten sam wpis listy. Dane (D1, prawdziwy łańcuch `DeleteDocumentUseCase` → `DocumentDeletionCoordinator` na bazie w pamięci): drugie wywołanie nic nie zapisuje — po pierwszym nie ma czego usuwać, a w trakcie pierwszego jego transakcja jest odrzucana jako nieaktualna; razem jeden wpis dziennika, jeden usunięty wiersz, jeden usunięty plik, inny dokument nietknięty; na tej ścieżce nic nie jest logowane. Żaden istniejący test nie pilnuje podwójnego wywołania. Niesprawdzone: prawdziwy ViewModel z Hilt w NavHost (wyjście modelowane), podwójne anulowanie w prawdziwym WorkManagerze (z kodu), śmierć procesu między wywołaniami, TalkBack. Osobna uwaga UX, nie szkoda: brak potwierdzenia i postępu przy tym usuwaniu.
13. ~~Wychodzący Podgląd przyjmuje dotyk przez całe wyjście (~220 ms) (znalezisko sondy pozycji 12).~~ — potwierdzone na `BeamDocs_D1` dla załadowanego ekranu (Udostępnij dochodziło do `ShareClick`, Więcej otwierało arkusz) i zrobione w PR #398, scalone 07.12.2026 jako 7993b0f7 (Rafael: „Tak, ruszaj”, wariant A). Podgląd, który nie jest zatwierdzonym bieżącym wpisem (zdjęty i wysuwający się albo zasłonięty), wygląda tak samo, ale nie przyjmuje nowego dotyku i znika z drzewa dostępności — ta sama osłona i czyszczenie semantyki co przy usuwaniu, w `DocumentDetailScaffold`; jedna reguła `NavController.isCurrentEntry` (`CurrentBackStackEntry.kt`) także dla strażnika pozycji 10 i `documentsCurrentEntry`. Blokada zaczyna się w klatce po zatwierdzeniu (zmierzone: 1 klatka); dotyk już trwający, dotknięcie w klatce zatwierdzenia, klawiatura i systemowe Wstecz to wyjątki. Kontrakt „Detail takes no input once it is not the current entry” w `BeamDocs_App_Flow.md`; testy `DetailRouteHostInstrumentedTest` (T1/T2), `DetailExitInputBlockInstrumentedTest` (T3-T7), `DetailTakesInputWiringTest` (T8), wszystkie z mutacjami. Poza dowodem z D1: urządzenie fizyczne, ograniczony ruch, wyjście na Start, TalkBack. Do rozważenia osobno: własne obsługi Wstecz Podglądu pozostają włączone, gdy jest zasłonięty lub wychodzi (bez zmian, X4).

Pozycje 2–4 dotykają tych samych plików Startu i listy — jeden slice albo kolejne slice'y, nigdy równolegle.

Kafle bento na Starcie i chipy filtrów w Ulubionych: decyzje zapisane 28.11 w `BeamDocs_App_Flow.md` (Start / Home Route, Ulubione). Szczegóły zachowania (np. liczba wierszy „Ostatnio dodane”, wybór chipów) rozstrzyga plan każdego slice'a.

**Nawigacja v2 (Rafael, 06.12: „przejmujemy ten wzorzec”; zakres: „zakładki i znak BeamDocs tylko zamiast Start”; podział: „zatwierdzam”):** z propozycji „Start i nawigacja v2” (notatka na płótnie z 01.12, strona B, rząd y 20100) przyjęte są tylko dwie rzeczy: zakładki **Start, Dokumenty, Terminy, Opcje** (dziś Start, Foldery, Ulubione, Ustawienia) oraz znak BeamDocs w nagłówku Startu zamiast słowa „Start”. Ulubione przestają być zakładką i stają się filtrem w Dokumentach, Foldery są częścią Dokumentów, Terminy dostają własną zakładkę w miejscu Ulubionych. **Nieprzyjęte:** bento z dwóch kafli, pasek nawigacji na pełną szerokość z podpisanym Skanuj nad nim i eksperymenty kolorów; treść Startu i pasek-pigułka z 2.3a zostają. Zapisane w dokumentach właścicielskich w S1 (`BeamDocs_App_Flow.md` → Redesign Decisions); produkcja zmienia się dopiero w S2–S4: trasy nawigacji i klucze lokalizacji są chronione, więc S3 i S4 dostają własne tabele zakresu i zgodę. Slice'y po kolei:

- ~~**S1 — zapis decyzji (tylko dokumenty):** `BeamDocs_App_Flow.md` (Redesign Decisions, Core Loop, Navigation Map, Start, Foldery, Ulubione), `BeamDocs_Project_Memory.md` → Shell and navigation, notatka na płótnie; w tym samym slice wycofanie onboardingu w 3 ekranach (pozycja 9 kolejki „Poprawki przepływu”).~~ — PR #400, scalony 3cc75bd8
- **S2 — znak BeamDocs w nagłówku Startu** zamiast tytułu „Start”. — PR #401
- **S3 — zakładka Dokumenty:** nowy ekran B w miejscu Folderów: przełącznik „Wszystkie / Foldery” i filtry Ulubione, Z terminem, Bez folderu, Podpisane (propozycja: tablica B-Dokumenty-v2).
- **S4 — zakładka Terminy** w miejscu Ulubionych, usunięcie starego ekranu Ulubione, etykieta „Opcje” (brzmienie potwierdzić w zakresie S4).

Otwarte do S1 i S3: co dokładnie zawiera „Dokumenty”; czy „Ulubione” zmieniają nazwę na „Ważne” (propozycja z kroku 6); chipy filtrów Ulubionych z 28.11 przechodzą do filtrów Dokumentów. Skutek dla ekranów: Foldery i Ulubione **nie są budowane w B w starym kształcie**; lista ekranów kroku 2 to odtąd Start, Dokumenty (z listą folderu), Terminy, PostScan, Podgląd, Szukaj, Opcje, Wypełnij i podpisz, potem grupa 1 i puste stany. Do kroku 6 Terminy działają dla wszystkich.

**Poprawki przepływu (przegląd z 06.12; Rafael: „przyjmuję wszystkie propozycje”):** przegląd workflow na `main` 61262a39 z kodu, `BeamDocs_App_Flow.md` i pięciu raportów symulacji pierwszego użytkownika (`tmp/first-user/`, 10–11.2026). Aplikacja nie była tego dnia uruchamiana i nie ma testów z ludźmi, więc to przyjęte kierunki, nie potwierdzone błędy. Każda pozycja to zwykły slice (tabela zakresu → zgoda Rafaela); przy każdej stoi, z którym slice'em ekranu idzie:

1. **Jedno słowo na jedno pojęcie** (klucze lokalizacji, 8 języków; przed S4). Podpis: dziś „Podpisz” (menu wiersza), „Wypełnij” (Podgląd), „Wypełnij i podpisz” (edytor) → krótka etykieta „Podpisz”. Termin: dziś „Terminy” (kafel), „Przypomnienia” (ekran i skrót w Folderach), „Przypomnij”, „Dodaj przypomnienie” → „Termin”. Brak folderu: dziś „Nieprzypisane” (karta), „Brak folderu” (zapis skanu), „Bez folderu” (Foldery, kafel) → „Bez folderu”. Dokładne brzmienia w zakresie slice'a.
2. **Nazwa dokumentu.** Slice PostScan: przycisk czyszczenia w polu nazwy (`PostScanNameField` nie ma ikony końcowej; tester skleił nazwę, przebieg 12d635759959, screen-0007–0009). Slice Podgląd: dotknięcie tytułu otwiera zmianę nazwy (`DocumentDetailTopBar`), „Zmień nazwę” wyżej w „Więcej”.
3. **Potwierdzenie po zapisie skanu** (dziś po „Zapisz dokument” nie ma komunikatu): snackbar i podświetlenie nowego wiersza na Starcie, czyli efekt 3 z listy niżej; wcześnie. Akcja „Edytuj strony” w tym snackbarze dochodzi w kroku 3.
4. **Ulubione w Podglądzie** (slice Podgląd): gwiazdka w górnym pasku; `DetailOverflowSheetContent.kt` używa dziś tej samej ikony w obu stanach; komunikat po przełączeniu w czasie przeszłym (dziś powtarza etykietę akcji, `DocumentsRouteEvents.kt:82-84`; nowe klucze lokalizacji).
5. **„Więcej” w Podglądzie** (dziś 9–10 pozycji, z „Edytuj strony” 11; slice Podgląd albo grupa 1): trzy grupy — dokument (nazwa, folder, strony), wyjście (drukuj, otwórz zewnętrznie, oryginał), informacje; „Zmień typ dokumentu” przechodzi do „Informacje o dokumencie”. Bez drugiego, rozwijanego poziomu w menu.
6. **Skan z otwartego folderu** wstępnie wybiera ten folder na ekranie zapisu. Dziś trafia do „Bez folderu” (`BeamDocs_App_Flow.md` → Start, reguła widoczności Skanuj; trasa `scan` nie niesie folderu; na urządzeniu niesprawdzone). Semantyka zapisu skanu i pierwszeństwo wobec sugestii Smart → własny plan.
7. **Wstecz w Szukaj w dwóch naciśnięciach** (klawiatura, potem zamknięcie) zamiast trzech — do slice'a ekranu Szukaj razem z pozycją 3 kolejki „Poprawki po 2.3” (fokus, ESC). Zastępuje regułę z 16.09.2026 („Back first releases the focused field”, `InlineSearchBackHandler.kt`); zapis w `BeamDocs_App_Flow.md` w tym slice. Źródło tylko pośrednie (SAP Fiori dla Androida opisujące wzorzec Material 3).
8. **Ekran Pro z Ustawień** („Osiągnięto limit dokumentów” przy 2 dokumentach, brak ceny; trzy raporty) — bez zmian: krok 6.
9. **Onboarding zostaje jednym ekranem.** Kierunek „3 ekrany” z 28.11 wycofany (NN/g: samouczki nie poprawiają wyników zadań i są pomijane); wysiłek idzie w pusty Start. Zapis wycofania w S1; tablice B-Onboarding-1/2/3 zostają na płótnie jako nieużywane.

**Efekty i ruch (Rafael, 06.12: „przyjmiemy to do planu”):** drobne efekty jako mikro-slice'y obok slice'ów ekranów, w granicach `BeamDocs_UI_System.md` → Motion (bez pętli i ozdobników, wiersze pojawiają się w spoczynku, nic nie wjeżdża, ograniczony ruch respektowany).

- **Pierwszy zestaw:** (1) reakcja na dotyk kafli i wierszy: lekkie zmniejszenie i rozjaśnienie, 120 ms; (2) „pop” gwiazdki ulubionych, 320 ms, z krótką haptyką; (3) po zapisie skanu wiersz nowego dokumentu na Starcie podświetla się i gaśnie, bez wjazdu; (6) haptyczne tyknięcie przy każdej minętej pozycji podczas przeciągania w „Edytuj strony” i na liście łączenia.
- **Później:** (4) kółko w przycisku zmienia się w znak wyboru po sukcesie (backup, łączenie, zapis); (5) usunięty wiersz zwija się w 240 ms, przepływ usuwania bez zmian; (7) licznik w bento przewija się przy zmianie liczby.
- **Nie robimy:** pętli i ruchu ozdobnego, shimmera, gradientów i poświat, przesuwanych przejść zakładek, przelotu miniatury do Podglądu (wycofany 21.09), animowanego wejścia pustych stanów.
- Efekty oceniamy na buildzie zbliżonym do release: w debug ciężka pierwsza klatka zjada przejście 220 ms. Tablica próbna na płótnie: „Start v2 · efekty” (02.12).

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

## 3. Poza kolejnością (na decyzję Rafaela)

- **Świeży podgląd Startu po powrocie (`codex/start-preview-freshness`, slice 1)** — scalone 02.12.2026 (#385, `a2ad8114`); slice 2 niepotrzebny (pomiar AC7: 0 starych klatek). Poprawka poza kolejnością, zatwierdzona 02.12.2026 (Rafael: „tak”, zakres v4 z uzupełnieniem; F18: „B (rekomendacja)”). Termin: wg Rafaela, przed kolejnymi ekranami kroku 2. Zmienia główny przepływ (powrót na Start) i granicę zleceń miniatur (tylko przy widocznym Starcie). Inwarianty, właściciele i testy: App Flow → Start / Home Route → „Return to Start”; slice 2 (zapis tuż przed automatycznym powrotem) tylko po pomiarze AC7.
- **Kopia A4 bez wejścia w interfejsie** — odłożona przy SEC2 (pozycja 1 ustaleń SEC2).
- **Otwarty PR #227** (izolowany tester pierwszego użytkownika).
- **Menu „⋮” przy dokumencie jako arkusz od dołu zamiast popupu** — może, zaparkowane do testów z użytkownikami (Rafael, 06.12: „zanotujemy to jako możliwe, że zrobimy, ale dopiero jak będę testował na userach i dostanę opinie”). Dziś `DocumentCardMenu.kt` (`BeamDropdownMenu`, do 7 wierszy). Pytanie do testerów: których akcji z menu dokumentu używali (aplikacja celowo nie ma analityki). Niezależnie od wyniku: bez rozwijanego drugiego poziomu w tym menu; nowe akcje (Edytuj strony, łączenie) idą do „Więcej” w Podglądzie i do zaznaczania.
- **Porządki:** zablokowane foldery worktree `BeamDocs-wt-d2` i `BeamDocs-wt-fill-sign-r6`, stare pliki dashboardu, lokalna gałąź `claude/gifted-hofstadter-0eef6c`.

## 4. Zasady obowiązujące w każdym kroku

- Gałąź `codex/<temat>` przed pierwszą edycją; jeden slice = jeden commit do cofnięcia jednym poleceniem.
- Obszar chroniony: najpierw analiza kodu, tabela zakresu i jedno pytanie do Rafaela.
- Przed PR pełna bramka `scripts/codex_check.ps1 -Mode kotlin`; scalanie tylko na świeże „scal”.
- Prywatność przed monetyzacją: nic z chmury, nic z danych dokumentów w logach.

## 5. Gdzie są szczegóły

| Temat | Plik |
|---|---|
| Narzędzia stron | `docs/codex/PAGE_TOOLS_PLAN.md` |
| Free/Pro (zarys) | `docs/design/MONETIZATION_REDESIGN_PLAN.md` |
| Testy wydania | `docs/qa/release-qa-matrix.md` (gałąź `codex/release-rollout-plan`) |
| Plan utrzymania | `docs/codex/MAINTAINABILITY_PLAN.md` (gałąź `codex/maintainability-plan`) |
| Redesign B | płótno „BeamDocs – 3 kierunki” (artefakt Rafaela) |

## 6. Historia zmian kolejności

- 26.11.2026 — pierwsza wersja; Redesign B wznowiony (nie jest już wstrzymany), billing odłożony na krok 6, dodane: zmiana kolejności stron, skan dowodu/paszportu, łączenie PDF.
- 26.11.2026 — zaległe sprawdzenia na telefonie z kroku 0 (punkt 2) odłożone. Rafael: „te sprawdzenia narazie pominiemy”. Przypomnieć przed krokiem 2, zanim redesign zmieni te ekrany.
- 28.11.2026 — krok 1: decyzje Redesign B zamknięte przez Rafaela i zapisane w dokumentach właścicielskich (`codex/redesign-b-docs`); kolejność bez zmian.
- 29.11.2026 — krok 1, D1 (kolejność przy „ekrany bez zmian”): kolory B jako osobna paleta obok Quiet Professional, żaden ekran ich nie czyta do F4 i migracji ekranu; `redesignB` zostaje osobną grupą do migracji ostatniego ekranu.
- 29.11.2026 — krok 1, D5: nie rysujemy więcej ciemnych tablic; ciemny tryb pustych stanów, onboardingu i grup 1–2 sprawdzamy w renderach Compose (F4 i slice'y ekranów), render jeszcze do zrobienia.
- 29.11.2026 — krok 1, D6: fundament w czterech slice'ach F1 kolory, F2 typografia z Bricolage, F3 kształty, F4 przełącznik motywu i token sheet; wspólne komponenty B (bento, ikona squircle, chipy) przeniesione do pierwszego slice'a kroku 2, który ich potrzebuje.
- 29.11.2026 — krok 2, reguła zgodności z tablicą (Rafael: „Dopisz”): każdy slice ekranu pokazuje tablicę z kanwy i render Compose obok siebie z listą różnic, na przydzielonym emulatorze BeamDocs.
- 29.11.2026 — krok 2, podział Startu na 2.0 (emulator D2), 2.1 (mechanizm + Start w B w obecnym układzie), 2.2 (struktura Startu) i 2.3 (shell) (Rafael: „Tak, ruszaj”); kolejność kroków bez zmian.
- 30.11.2026 — krok 2: 2.2 scalone (#376) z decyzjami D1–D3 i D5, AC8 przyjęte; 2.3 podzielone na 2.3a / 2.3b / 2.3c, decyzje D1–D3 slice'a 2.3a zatwierdzone (Rafael: „Tak, wg rekomendacji”); kolejność kroków bez zmian.
- 30.11.2026 — krok 2: 2.3a scalone (#377), AC8 2.3a przyjęte (Rafael: „akceptuje roznice”).
- 01.12.2026 — krok 2: zakres 2.3b zatwierdzony, D1–D4 wg rekomendacji (Rafael: „Tak, wg rekomendacji”).
- 01.12.2026 — krok 2: 2.3b scalone (#378), AC8 2.3b przyjęte (Rafael: „Akceptuję, scal”).
- 01.12.2026 — krok 2: zakres 2.3c zatwierdzony, D1–D2 wg rekomendacji (Rafael: „Tak, wg rekomendacji”).
- 01.12.2026 — krok 2: poprawka po QA 2.3a `codex/status-bar-transparent` (pas Quiet Professional nad Startem w B na API ≤ 34; pasek stanu przezroczysty na każdym API, kontrakt w `docs/design.md` → Theme switch (F4a) → Status bar), zakres v2 zatwierdzony (Rafael: „Tak, po 2.3b”).
- 01.12.2026 — krok 2: poprawka po QA 2.3a `codex/start-scan-cancel-offset` (anulowany skan ML Kit przesuwał listę Startu na końcu listy; nagłówek zakładki i dolna powłoka na wcięciach pasków niezależnych od widoczności na API ≥ 30), zakres v3 wariant B zatwierdzony (Rafael: „Tak, B po 2.3b”).
- 02.12.2026 — poza kolejnością: `start-preview-freshness` slice 1 (powrót na Start bez starej klatki), zakres v4 zatwierdzony (Rafael: „tak”), F18 wariant B (Rafael: „B (rekomendacja)”); kolejność kroków bez zmian.
- 02.12.2026 — krok 6: dopisane uzupełnienie z przeglądu 01–02.12 (propozycja, nie decyzja; Rafael: „dopisz”); konto Play Console i próba płatności bez `INTERNET` dopiero na końcu, przed testami w Sklepie Play (decyzja Rafaela, 01.12); kolejność kroków bez zmian.
- 02.12.2026 — krok 2: #380–#382, #384 i #385 scalone; pięć nieruszonych kart sesji i uzupełnienie 2.3b zebrane w jedną kolejkę „Poprawki po 2.3” przed kolejnymi ekranami (Rafael: „pospraztaj i wpisz”); sesje poboczne nie zakładają już własnych sesji (`WORKER_BRIEF.md` → Roles).
- 05.12.2026 — krok 2, kolejka „Poprawki po 2.3”: pozycja 2 scalona (#387); pozycja 3 (fokus po klawiaturowym Wstecz z Szukaj) po badaniu odłożona do slice'a ekranu Szukaj razem z klawiszem ESC (Rafael: „Odłóż do slice'a Szukaj”, „Razem z fokusem”); następna pozycja 4; kolejność kroków bez zmian.
- 05.12.2026 — krok 2, kolejka „Poprawki po 2.3”: pozycja 4 (czerwony test przywracania listy) zatwierdzona („Tak, ruszaj”) i wykonana jako poprawka samego testu (#388); do kolejki dopisana pozycja 9 (niepotwierdzona); kolejność kroków bez zmian.
- 05.12.2026 — krok 2, kolejka „Poprawki po 2.3”: pozycja 4 scalona (#388, 1887d8f5); pozycja 5 (Podgląd przy usuwaniu) zatwierdzona („Pełna blokada dotyku”, „Tak, ruszaj”; po pomiarze na D1 mechanizm zmieniony na nakładkę: „Tak, nakładka”) i wykonana (#389); do kolejki dopisane pozycje 10 i 11 (obie niepotwierdzone); następna pozycja 6; kolejność kroków bez zmian.
- 06.12.2026 — krok 2, kolejka „Poprawki po 2.3”: pozycja 5 scalona (#389, 5fb7fd4b); pozycja 6 (uzupełnienie 2.3b) zatwierdzona (Rafael: „Tak, wg rekomendacji”) i wykonana (#390); zaległości w dokumentach z przeglądu pozycji 6 idą do osobnego PR tylko z dokumentami; następna pozycja 7; kolejność kroków bez zmian.
- 06.12.2026 — krok 2, kolejka „Poprawki po 2.3”: pozycja 6 scalona (#390, 09801032; Rafael: „Scal”); zaległości w dokumentach (decyzja D2 z zakresu pozycji 6): termin 01.12 — wymagany check CI aktywny w odczytach z 05.12 i 06.12, alerty Dependabot nadal wyłączone; `PROJECT_HARNESS.md` opisuje ochronę gałęzi `main`; do kolejki dopisana pozycja 12 (niepotwierdzona); następna pozycja 7; kolejność kroków bez zmian.
- 06.12.2026 — krok 2, kolejka „Poprawki po 2.3”: pozycja 7 (PostScan w poziomie) po sprawdzeniu na bazie na `BeamDocs_D2` (main a642655b) zamknięta jako niepotwierdzona (Rafael: „Zamykamy”), bez zmian w kodzie; układ PostScan w niskim oknie przeniesiony do slice'a ekranu PostScan; następna pozycja 8; kolejność kroków bez zmian.
- 06.12.2026 — krok 2, kolejka „Poprawki po 2.3”: pozycja 9 (`HomeEmptyStateInstrumentedTest`) po przebiegach na `BeamDocs_D1` (main ca961ea1 i baza z 25.10, 61b74daa — wszystkie zielone) zamknięta jako niepotwierdzona (Rafael: „Zamykamy”), bez zmian w kodzie; następna pozycja 10; kolejność kroków bez zmian.
- 06.12.2026 — krok 2, kolejka „Poprawki po 2.3”: pozycja 10 (podwójny powrót z Podglądu) potwierdzona na `BeamDocs_D1` i zrobiona w #395 (Rafael: „Tak, ruszaj”); powrót z zasłoniętego Podglądu też nic nie robi (zatwierdzone); pozycja 12 zostaje otwarta z notą o strażniku; następna pozycja 11; kolejność kroków bez zmian.
- 06.12.2026 — krok 2, kolejka „Poprawki po 2.3”: pozycja 10 scalona (#395, 567340ec); pozycja 11 (dotyk strony przy otwartym panelu OCR) potwierdzona na `BeamDocs_D1` i zrobiona w #396 (Rafael: „Tak, ruszaj”); następna pozycja 12; kolejność kroków bez zmian.
- 06.12.2026 — krok 2, kolejka „Poprawki po 2.3”: pozycja 11 scalona (#396, 43efa4b1; Rafael: „Tak, scal”); pozycja 12 (podwójne „Usuń” na osieroconym dokumencie) po sondzie na `BeamDocs_D1` i JVM zamknięta jako potwierdzona i nieszkodliwa (Rafael: „Tak, zamknij i 13”), bez zmian w kodzie; do kolejki dopisana pozycja 13 (wychodzący Podgląd przyjmuje dotyk, niepotwierdzona dla załadowanego ekranu); następna pozycja 13; kolejność kroków bez zmian.
- 07.12.2026 — krok 2: pozycja 13 scalona (#398, 7993b0f7); kolejka „Poprawki po 2.3” wyczerpana (pozycja 3 czeka na slice ekranu Szukaj). Dopisane ustalenia z rozmowy 06.12: nawigacja v2 — zakładki Start, Dokumenty, Terminy, Opcje i znak BeamDocs w nagłówku Startu, podział S1–S4 (Rafael: „przejmujemy ten wzorzec”, „zatwierdzam”); kolejka „Poprawki przepływu”, 9 pozycji (Rafael: „przyjmuję wszystkie propozycje”), w tym dwie zmiany wcześniejszych decyzji: onboarding wraca do jednego ekranu (zamiast 3 z 28.11) i Wstecz w Szukaj w dwóch naciśnięciach (zamiast reguły z 16.09); lista efektów (Rafael: „przyjmiemy to do planu”); arkusz zamiast popupu menu dokumentu zaparkowany do testów z użytkownikami; propozycje na płótnie dla kroków 3, 5 i 6 odnotowane jako nieprzyjęte. Lista ekranów kroku 2 zmieniona (Dokumenty i Terminy zamiast Folderów, Ulubionych i Przypomnień); kolejność kroków 0–7 bez zmian. Dokumenty właścicielskie zmienia dopiero S1 i slice'y, które te punkty wdrażają.
