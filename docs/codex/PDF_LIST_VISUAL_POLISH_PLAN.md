# Karty PDF, grupy dat i pływający dół — plan wdrożenia

Status: etap 0 ukończony 2026-09-15. Właściciel: `:feature:document` dla
prezentacji listy/karty, `:app` dla shellu.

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
- Shell pozostaje właścicielem czterech opisanych zakładek i osobnego działania
  `Skanuj`. Treść przewija się pod kontrolkami; jej końcowy padding to jedna
  zmierzona wysokość dolnego obszaru z insetem systemowym + 24 dp. Między
  kontrolkami nie powstaje panel, rozmycie ani gradient blokujący listę.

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
