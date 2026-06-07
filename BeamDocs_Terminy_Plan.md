# BeamDocs: Terminy - Plan I Slice'y

## Summary

Ten plik jest roboczym zrodlem prawdy dla dalszego rozwoju terminow w
BeamDocs. Zbiera aktualny stan funkcji, decyzje produktowe, logiczne slice'y,
acceptance criteria, out of scope i odlozone decyzje.

Ten dokument nie implementuje funkcji. Implementacja powinna isc kolejnymi
malymi slice'ami.

## Current Baseline

- `Dodaj termin` dziala w `PostScanReview`.
- Termin jest lokalny i user-confirmed.
- Data jest wybierana przez DatePicker.
- Przypomnienie ma opcje: none/same day/1/3/7 days.
- OCR moze zasugerowac mocny termin, ale nigdy nie tworzy go automatycznie.
- Przeszle daty nie sa wybieralne.
- Scheduling dziala lokalnie przez WorkManager bez exact alarms.
- Termin moze istniec lokalnie bez aktywnego systemowego przypomnienia.

## Product Direction

- Obietnica: uzytkownik skanuje dokument i moze od razu dopilnowac terminu.
- Najpierw pokazujemy zapisane terminy w istniejacym flow.
- Nie dodajemy jeszcze bottom navigation ani osobnej zakladki `Terminy`.
- Najblizszy rekomendowany implementation slice: Home sekcja `Nadchodzace
  terminy`.
- Jesli pozniejsza implementacja Slice 01/02 ujawni brakujace pola, query lub
  indeksy, zmiany modelowe powinny byc ocenione w dedykowanym PR
  implementacyjnym, nie dopowiadane automatycznie z tego planu.

## Status Semantics

- `today` oznacza lokalna date kalendarzowa wedlug device timezone, liczona na
  poziomie dnia, bez godzin i minut.
- `Po terminie`: `dueDate < today`.
- `Dzis`: `dueDate == today`.
- `Jutro`: `dueDate == today + 1 day`.
- `Nadchodzace`: `today <= dueDate <= today + 7 days`.
- `Pozniej`: `dueDate > today + 7 days`.
- `Dzis` i `Jutro` sa podstatusami prezentacyjnymi w obrebie grupy
  `Nadchodzace`; nie tworza osobnych sekcji grupowania na liscie.
- Dla grupowania w Slice 02:
  - `Po terminie` zawiera tylko `dueDate < today`.
  - `Nadchodzace` zawiera `today <= dueDate <= today + 7 days`.
  - `Pozniej` zawiera `dueDate > today + 7 days`.
- Status jest wyliczany wzgledem lokalnej daty urzadzenia.
- Status nie zalezy od WorkManager, permission state ani tego, czy aktywne
  przypomnienie jest zaplanowane.

## Slice 01: Home Nadchodzace Terminy

### Goal

Uzytkownik po wejsciu do aplikacji widzi najblizsze wazne terminy bez szukania
ich w dokumentach.

### Behavior

- Home pokazuje maks. 3 najblizsze terminy z grup `Po terminie` i
  `Nadchodzace`.
- Sortowanie: najpierw `Po terminie` rosnaco po `dueDate`, potem
  `Nadchodzace` rosnaco po `dueDate`.
- Item pokazuje tytul terminu, nazwe dokumentu, date i status.
- Tap w item otwiera powiazany `Document Detail`.
- Jesli brak terminow z grup `Po terminie` i `Nadchodzace`, sekcja jest
  ukryta.
- Status jest tekstowy; kolor jest opcjonalnym wsparciem wizualnym.

### Acceptance Criteria

- Home pokazuje maks. 3 terminy.
- Home nie pokazuje terminow z grupy `Pozniej`.
- Kazdy item pokazuje: tytul terminu, nazwe dokumentu, date i status.
- Terminy sa posortowane wedlug regul z `Behavior`.
- Tap w item otwiera powiazany dokument.
- Przy braku terminow z grup `Po terminie` i `Nadchodzace` sekcja nie zajmuje
  miejsca na Home.
- Home nie pozwala edytowac ani usuwac terminu.

### Out Of Scope

- Osobny ekran/lista wszystkich terminow.
- Edycja i usuwanie terminow z Home.
- Bottom navigation.
- Osobna zakladka `Terminy`.
- Zmiany w OCR suggestion card.

## Slice 02: Lista Zapisanych Terminow

### Goal

Uzytkownik moze zobaczyc wszystkie zapisane terminy w jednym miejscu, gdy sekcja
Home nie wystarcza.

### Behavior

- Wejscie z Home przez `Zobacz wszystkie`.
- Link `Zobacz wszystkie` pojawia sie tylko, gdy istnieje wiecej zapisanych
  terminow niz Home aktualnie pokazuje.
- Lista pokazuje wszystkie zapisane terminy.
- Grupy: `Po terminie`, `Nadchodzace`, `Pozniej`.
- Status wynika z `dueDate`, zgodnie z `Status Semantics`.
- W kazdej grupie sortowanie jest rosnace po `dueDate`.
- Tap w item otwiera powiazany `Document Detail`.
- Uzytkownik moze usunac termin z listy.

### Acceptance Criteria

- Home ma wejscie `Zobacz wszystkie`, jesli istnieje wiecej zapisanych terminow
  niz pokazane na Home.
- Lista pokazuje wszystkie terminy.
- Terminy sa pogrupowane wedlug `Status Semantics`.
- W kazdej grupie sortowanie jest rosnace po `dueDate`.
- Tap w item otwiera powiazany dokument.
- Uzytkownik moze usunac termin z listy.
- Usuniecie terminu usuwa lokalny rekord terminu i wykonuje best-effort cleanup
  powiazanego scheduling work; zrodlem prawdy pozostaje lokalny stan terminu,
  nie WorkManager.

### Out Of Scope

- Bottom navigation.
- Zaawansowane filtry.
- Kalendarz miesieczny.
- Wiele widokow listy.
- Edycja terminu.

### Deferred Note

- Edycja terminu moze uzyc istniejacego bottom sheetu w osobnym pozniejszym
  slice, po potwierdzeniu, ze reuse nie komplikuje PostScanReview draft
  lifecycle.

## Slice 03: Lepsza Karta Sugestii OCR

### Goal

Sugestia OCR w `PostScanReview` ma wygladac bardziej wiarygodnie i spokojnie
oraz jasno pokazywac, dlaczego aplikacja proponuje termin.

### Behavior

- Karta pokazuje spokojna sugestie, np. `Mozliwy termin platnosci: 15.06.2026`.
- Karta pokazuje krotki kontekst zrodla, np. `Wykryto z tekstu: zahlbar
  innerhalb 7 Tagen`.
- Akcje: `Dodaj termin`, `Ignoruj`.
- `Dodaj termin` otwiera istniejacy bottom sheet z prefilled date.
- OCR nadal tylko prefilluje date; uzytkownik musi potwierdzic zapis.

### Acceptance Criteria

- Karta pojawia sie tylko dla jednego mocnego kandydata.
- Karta nie pojawia sie przy kilku konkurujacych datach.
- Karta nie pojawia sie przy slabym OCR.
- `Dodaj termin` otwiera bottom sheet z data z OCR.
- `Ignoruj` usuwa sugestie z biezacego review flow.
- `Save document` pozostaje jedyna sticky primary CTA.

### Out Of Scope

- Automatyczne tworzenie terminu.
- Zmiana progu OCR bez testow regresji.
- Nowy ekran terminow.
- Zmiany w scheduling.

## Slice 04: Quick Actions W Menu Skanu

### Goal

Uzytkownik ma szybszy dostep do wariantow wejscia bez oslabiania glownej akcji
`Skanuj`.

### Behavior

- Glowna akcja `Skanuj` nadal uruchamia zwykly scan.
- Quick actions sa pozniejszym dodatkiem ergonomicznym.
- Opcje startowe: `Skanuj dokument`, `Importuj PDF`.
- `Importuj zdjecie` zostaje opcja pozniejsza, jesli pasuje do flow.

### Acceptance Criteria

- Primary scan action nadal dziala jednym tapnieciem.
- Quick actions nie blokuja ani nie zastepuja glownego skanu.
- Opcje sa lokalizowane.
- Menu jest czytelne w PL/DE i przy 150%/200% font scale.
- Nie zmienia sie save/discard flow w `PostScanReview`.

### Out Of Scope

- Terminy.
- OCR suggestion card.
- Nowa bottom navigation.
- Import zdjec, jesli wymaga osobnego pipeline'u OCR/import.

## Decisions

### Locked UX Decisions

- Home empty state dla terminow: ukryty, bez mini-sekcji.
- Status terminu: wyliczany z `dueDate`, nie z reminder state.
- `Dzis` i `Jutro`: podstatusy prezentacyjne, nie osobne grupy.
- Tap w termin: otwiera `Document Detail`, nie konkretne miejsce w PDF.
- Home: tylko podglad, bez edycji/usuwania.
- Slice 02 edycja: deferred.
- Wiele terminow dla jednego dokumentu: UI traktuje kazdy termin jako osobny
  item.

### Deferred Architecture/Product Decisions

- Czy dodac widoczny folder/kategorie `Terminy`.
- Czy dodac osobna zakladke `Terminy` w bottom navigation.
- Czy status ma dostac mocniejsze kolory/ikony.
- Czy obslugiwac wiele reminderow dla jednego terminu.
- Czy quick actions maja byc long-press, overflow menu, czy sheet.
- Czy pozniejsze `Violation Notice Intelligence` powinno tworzyc osobna
  kategorie/folder `Mandaty i oplaty`.

## Test Plan

- Ten krok dokumentacyjny:
  - `git diff --check`.
- Przy implementacji Slice 01:
  - repository/UI-state tests dla maks. 3 terminow, sortowania i ukrytego empty
    state.
  - tests dla statusow: `Po terminie`, `Dzis`, `Jutro`, `Nadchodzace`,
    `Pozniej`.
  - smoke Home PL/DE, light/dark, 150%/200% font scale.
  - `:app:compileDebugKotlin --console=plain`.
- Przy implementacji Slice 02:
  - tests dla grupowania `Po terminie` / `Nadchodzace` / `Pozniej`.
  - tests dla usuwania terminu i best-effort anulowania scheduling work.
  - smoke listy PL/DE i duzych fontow.
- Przy implementacji Slice 03:
  - OCR candidate tests dla mocnego, slabego i wieloznacznego kandydata.
  - UI smoke `PostScanReview`.
  - sprawdzenie, ze `Save document` zostaje jedyna sticky primary CTA.
- Przy implementacji Slice 04:
  - UI smoke menu skanu.
  - sprawdzenie, ze primary scan action nadal dziala bez dodatkowego wyboru.

## Assumptions

- Ten plik dotyczy terminow; `Violation Notice Intelligence` zostaje osobnym
  pozniejszym kandydatem.
- `BeamDocs_App_Flow.md` nie wymaga aktualizacji na etapie samego planu, bo
  realny flow aplikacji jeszcze sie nie zmienia.
- `BeamDocs_Roadmap.md` moze trzymac tylko krotki link do tego pliku, jesli
  roadmapa ma zostac indeksem planow.
